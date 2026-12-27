package com.example.data.scraper

import com.example.data.model.DomainCheckResult
import com.example.data.model.EpisodeServer
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.HomeFeed
import com.example.data.model.MovieCard
import com.example.data.model.MovieDetail
import com.example.data.model.RankPeriod
import com.example.data.model.ResolvedStream
import com.example.data.model.ScheduleDay
import com.example.data.preferences.LocalPrefsStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLEncoder

class Hh3dRepository(
    val network: Hh3dNetworkClient = Hh3dNetworkClient(),
    private val prefsStore: LocalPrefsStore,
    private val onPostIdDiscovered: ((slug: String, postId: Int) -> Unit)? = null
) {

    private val _activeDomain = MutableStateFlow(Hh3dCatalogDefaults.DEFAULT_DOMAIN)
    val activeDomain: StateFlow<String> = _activeDomain.asStateFlow()

    private val _domainStatusNotice = MutableStateFlow<String?>(null)
    val domainStatusNotice: StateFlow<String?> = _domainStatusNotice.asStateFlow()

    private var cachedSchedule: Map<ScheduleDay, List<MovieCard>> = emptyMap()
    private var cachedScheduleDomain: String = ""

    fun clearDomainNotice() {
        _domainStatusNotice.value = null
    }

    suspend fun syncInitialDomain(domainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(domainUrl)
        _activeDomain.value = normalized
    }

    /**
     * Automatically resolves https://bit.ly/hh3d (or user-configured shortlink) and saves
     * the new target domain whenever the site changes its TLD or gets ISP-blocked.
     */
    suspend fun autoUpdateDomainFromShortlink(customResolver: String? = null): DomainCheckResult {
        val resolver = customResolver?.trim()?.ifBlank { null }
            ?: prefsStore.getResolverUrl()
        val result = network.resolveLatestDomain(resolver)
        val resolvedOrigin = result.resolvedUrl
        if (!resolvedOrigin.isNullOrBlank() &&
            resolvedOrigin != Hh3dCatalogDefaults.normalizeOrigin(resolver)
        ) {
            val previous = _activeDomain.value
            _activeDomain.value = resolvedOrigin
            prefsStore.setActiveDomain(resolvedOrigin)
            if (resolvedOrigin != previous) {
                _domainStatusNotice.value = "Đã tự động cập nhật nguồn từ bit.ly/hh3d → $resolvedOrigin"
            }
        }
        return result
    }

    suspend fun checkDomainHealth(url: String): DomainCheckResult = network.pingDomain(url)

    suspend fun switchDomain(newDomainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(newDomainUrl)
        _activeDomain.value = normalized
        prefsStore.setActiveDomain(normalized)
        cachedSchedule = emptyMap()
        cachedScheduleDomain = ""
    }

    private suspend fun <T> withAutoDomainFailover(
        block: suspend (origin: String) -> T
    ): T {
        val current = prefsStore.getActiveDomain()
        _activeDomain.value = current
        return try {
            block(current)
        } catch (firstError: Exception) {
            val autoResolve = prefsStore.isAutoResolveEnabled()
            if (!autoResolve) throw firstError
            val resolved = autoUpdateDomainFromShortlink()
            val newOrigin = resolved.resolvedUrl
            if (!newOrigin.isNullOrBlank() && newOrigin != current &&
                newOrigin != Hh3dCatalogDefaults.normalizeOrigin(prefsStore.getResolverUrl())
            ) {
                block(newOrigin)
            } else {
                throw firstError
            }
        }
    }

    suspend fun fetchHomeFeed(page: Int = 1): Result<HomeFeed> = runCatching {
        withAutoDomainFailover { origin ->
            if (page > 1) {
                val res = network.fetchJson("$origin/wp-json/halim/v1/latest-updates?page=$page&per_page=20", referer = origin)
                val items = Hh3dJsonParser.parseLatestUpdates(res.html, res.finalOrigin)
                if (items.isNotEmpty()) {
                    return@withAutoDomainFailover HomeFeed(
                        domainUrl = res.finalOrigin,
                        bannerMovies = emptyList(),
                        latestUpdates = items,
                        ongoingMovies = emptyList(),
                        completedMovies = emptyList(),
                        topMovies = emptyList()
                    )
                }
                val htmlRes = network.fetchHtml("$origin/page/$page/", referer = origin)
                return@withAutoDomainFailover Hh3dParser.parseHomeFeed(htmlRes.html, htmlRes.finalOrigin)
            }

            // Load live hoathinh3d.si REST endpoints in parallel for rich, accurate HomeFeed
            val feed = coroutineScope {
                val latestDeferred = async {
                    runCatching {
                        val r = network.fetchJson("$origin/wp-json/halim/v1/latest-updates?page=1&per_page=20", referer = origin)
                        r.finalOrigin to Hh3dJsonParser.parseLatestUpdates(r.html, r.finalOrigin)
                    }.getOrNull()
                }
                val trendingDeferred = async {
                    runCatching {
                        val r = network.fetchJson("$origin/wp-json/halim/v1/trending-suggestions", referer = origin)
                        Hh3dJsonParser.parseTrendingSuggestions(r.html, r.finalOrigin)
                    }.getOrDefault(emptyList())
                }
                val ongoingDeferred = async {
                    runCatching {
                        val r = network.fetchJson("$origin/wp-json/halim/v1/ongoing?page=1&per_page=12", referer = origin)
                        Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Đang chiếu")
                    }.getOrDefault(emptyList())
                }
                val completedDeferred = async {
                    runCatching {
                        val r = network.fetchJson("$origin/wp-json/halim/v1/completed?page=1&per_page=12", referer = origin)
                        Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Hoàn thành")
                    }.getOrDefault(emptyList())
                }
                val topDeferred = async {
                    runCatching {
                        val r = network.fetchJson("$origin/wp-json/halim/v1/bxh-hh3d?type=day", referer = origin)
                        Hh3dJsonParser.parseRankingsResponse(r.html, r.finalOrigin)
                    }.getOrDefault(emptyList())
                }

                val latestResult = latestDeferred.await()
                val latest = latestResult?.second.orEmpty()
                val effectiveOrigin = latestResult?.first ?: origin
                val trending = trendingDeferred.await()
                val ongoing = ongoingDeferred.await()
                val completed = completedDeferred.await()
                val top = topDeferred.await()

                if (latest.isNotEmpty() || trending.isNotEmpty() || ongoing.isNotEmpty()) {
                    HomeFeed(
                        domainUrl = effectiveOrigin,
                        bannerMovies = (trending.ifEmpty { top.ifEmpty { latest } }).take(8),
                        latestUpdates = latest.ifEmpty { ongoing },
                        ongoingMovies = ongoing,
                        completedMovies = completed,
                        topMovies = top.ifEmpty { trending }.take(10)
                    )
                } else {
                    null
                }
            }

            if (feed != null) {
                if (feed.domainUrl != origin) {
                    _activeDomain.value = feed.domainUrl
                    prefsStore.setActiveDomain(feed.domainUrl)
                    _domainStatusNotice.value = "Tên miền đã tự chuyển sang ${feed.domainUrl}"
                }
                feed
            } else {
                // HTML fallback if REST API is disabled on a future mirror
                val res = network.fetchHtml(origin, referer = origin)
                if (res.finalOrigin != origin) {
                    _activeDomain.value = res.finalOrigin
                    prefsStore.setActiveDomain(res.finalOrigin)
                    _domainStatusNotice.value = "Tên miền đã tự chuyển sang ${res.finalOrigin}"
                }
                Hh3dParser.parseHomeFeed(res.html, res.finalOrigin)
            }
        }
    }

    suspend fun fetchSchedule(forceRefresh: Boolean = false): Result<Map<ScheduleDay, List<MovieCard>>> = runCatching {
        val currentDomain = prefsStore.getActiveDomain()
        if (!forceRefresh && cachedSchedule.isNotEmpty() && cachedScheduleDomain == currentDomain) {
            return@runCatching cachedSchedule
        }
        withAutoDomainFailover { origin ->
            // Real hoathinh3d.si schedule API: /wp-json/movie-schedule/v1/daily?day=<slug>
            val apiMap = coroutineScope {
                ScheduleDay.entries.map { day ->
                    async {
                        val items = runCatching {
                            val r = network.fetchJson(
                                "$origin/wp-json/movie-schedule/v1/daily?day=${day.key}",
                                referer = "$origin/lich-chieu"
                            )
                            Hh3dJsonParser.parseScheduleDay(r.html)
                        }.getOrDefault(emptyList())
                        day to items
                    }
                }.awaitAll().toMap()
            }

            val nonEmptyCount = apiMap.values.count { it.isNotEmpty() }
            val resultMap = if (nonEmptyCount > 0) {
                apiMap
            } else {
                // HTML fallback for mirrors without the schedule REST endpoint
                val res = network.fetchHtml("$origin/lich-chieu", referer = origin)
                Hh3dParser.parseSchedulePage(res.html, res.finalOrigin)
            }

            cachedSchedule = resultMap
            cachedScheduleDomain = origin
            resultMap
        }
    }

    suspend fun searchMovies(query: String, page: Int = 1): Result<List<MovieCard>> = runCatching {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        withAutoDomainFailover { origin ->
            if (page <= 1) {
                val live = runCatching {
                    val r = network.fetchHtml(
                        "$origin/wp-json/halim/v1/search?search=$encoded",
                        referer = origin
                    )
                    Hh3dJsonParser.parseLiveSearchHtml(r.html, r.finalOrigin)
                }.getOrDefault(emptyList())
                if (live.isNotEmpty()) return@withAutoDomainFailover live
            }

            val candidates = if (page <= 1) {
                listOf("$origin/search/$encoded", "$origin/?s=$encoded")
            } else {
                listOf("$origin/search/$encoded/page/$page/", "$origin/page/$page/?s=$encoded")
            }
            var parsed: List<MovieCard> = emptyList()
            var lastErr: Exception? = null
            for (u in candidates) {
                try {
                    val res = network.fetchHtml(u, referer = origin)
                    val grid = Hh3dParser.parseMovieGrid(res.html, res.finalOrigin)
                    if (grid.isNotEmpty()) {
                        parsed = grid
                        break
                    }
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            if (parsed.isEmpty() && lastErr != null) throw lastErr
            parsed
        }
    }

    suspend fun fetchByCategory(
        statusSlug: String,
        genreSlug: String?,
        page: Int = 1
    ): Result<List<MovieCard>> = runCatching {
        withAutoDomainFailover { origin ->
            // Prefer real JSON endpoints for status feeds when no genre filter is active
            if (genreSlug.isNullOrBlank() || genreSlug == "all") {
                when (statusSlug) {
                    "phim-dang-chieu" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/ongoing?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Đang chiếu")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@withAutoDomainFailover list
                    }
                    "phim-hoan-thanh" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/completed?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Hoàn thành")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@withAutoDomainFailover list
                    }
                    "hh3d-danh-gia-cao" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/top-rated?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Đánh giá cao")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@withAutoDomainFailover list
                    }
                    "all" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/latest-updates?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseLatestUpdates(r.html, r.finalOrigin)
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@withAutoDomainFailover list
                    }
                }
            }

            // Real hoathinh3d.si uses root-level genre & movie-list slugs (NO /the-loai/ prefix)
            val slugPath = when {
                !genreSlug.isNullOrBlank() && genreSlug != "all" -> "/$genreSlug"
                statusSlug.isNotBlank() && statusSlug != "all" -> "/$statusSlug"
                else -> ""
            }
            val url = if (page <= 1) "$origin$slugPath/" else "$origin$slugPath/page/$page/"
            val res = try {
                network.fetchHtml(url, referer = origin)
            } catch (_: Exception) {
                network.fetchHtml(if (page <= 1) origin else "$origin/page/$page/", referer = origin)
            }
            Hh3dParser.parseMovieGrid(res.html, res.finalOrigin)
        }
    }

    suspend fun fetchRankings(period: RankPeriod): Result<List<MovieCard>> = runCatching {
        withAutoDomainFailover { origin ->
            val apiItems = runCatching {
                val r = network.fetchJson(
                    "$origin/wp-json/halim/v1/bxh-hh3d?type=${period.slug}",
                    referer = "$origin/bang-xep-hang-hoat-hinh-trung-quoc"
                )
                Hh3dJsonParser.parseRankingsResponse(r.html, r.finalOrigin)
            }.getOrDefault(emptyList())
            if (apiItems.isNotEmpty()) return@withAutoDomainFailover apiItems

            val urls = listOf(
                "$origin/bang-xep-hang-hoat-hinh-trung-quoc",
                origin
            )
            var items: List<MovieCard> = emptyList()
            for (u in urls) {
                try {
                    val res = network.fetchHtml(u, referer = origin)
                    val parsed = Hh3dParser.parseRankings(res.html, res.finalOrigin)
                    if (parsed.isNotEmpty()) {
                        items = parsed
                        break
                    }
                } catch (_: Exception) {
                    // try next candidate
                }
            }
            items
        }
    }

    suspend fun fetchMovieDetail(detailUrl: String): Result<MovieDetail> = runCatching {
        val currentOrigin = prefsStore.getActiveDomain()
        val rewrittenUrl = rewriteToActiveDomain(detailUrl, currentOrigin)
        try {
            val res = network.fetchHtml(rewrittenUrl, referer = currentOrigin)
            Hh3dParser.parseMovieDetail(res.html, res.finalUrl).also { detail ->
                if (detail.postId > 0) onPostIdDiscovered?.invoke(detail.slug, detail.postId)
            }
        } catch (e: Exception) {
            if (!prefsStore.isAutoResolveEnabled()) throw e
            val resolved = autoUpdateDomainFromShortlink()
            val newOrigin = resolved.resolvedUrl ?: throw e
            val retryUrl = rewriteToActiveDomain(detailUrl, newOrigin)
            val res = network.fetchHtml(retryUrl, referer = newOrigin)
            Hh3dParser.parseMovieDetail(res.html, res.finalUrl).also { detail ->
                if (detail.postId > 0) onPostIdDiscovered?.invoke(detail.slug, detail.postId)
            }
        }
    }

    suspend fun resolveEpisodeStream(watchUrl: String): Result<Pair<ResolvedStream, List<EpisodeServer>>> =
        runCatching {
            val currentOrigin = prefsStore.getActiveDomain()
            val targetUrl = rewriteToActiveDomain(watchUrl, currentOrigin)
            val res = network.fetchHtml(targetUrl, referer = currentOrigin)
            val parsed = Hh3dParser.parseWatchPage(res.html, res.finalUrl)
            val stream = parsed.first
            if (stream is ResolvedStream.EmbedWebView && stream.embedUrl == res.finalUrl) {
                val ajaxIframe = resolveHalimAjaxIframe(res.html, res.finalUrl)
                if (!ajaxIframe.isNullOrBlank()) {
                    val host = runCatching { java.net.URI(res.finalOrigin).host.orEmpty() }.getOrDefault("")
                    val embedHost = runCatching { java.net.URI(ajaxIframe).host.orEmpty() }.getOrDefault("")
                    return@runCatching ResolvedStream.EmbedWebView(
                        embedUrl = ajaxIframe,
                        referer = res.finalOrigin,
                        allowedHosts = setOf(host, embedHost).filter { it.isNotBlank() }.toSet()
                    ) to parsed.second
                }
            }
            parsed
        }

    private suspend fun resolveHalimAjaxIframe(html: String, watchUrl: String): String? {
        val params = Hh3dParser.extractHalimAjaxParams(html, watchUrl) ?: return null
        val fields = linkedMapOf(
            "action" to "halim_ajax_player",
            "postid" to params.postId,
            "episode" to params.episodeSlug,
            "server" to params.serverIndex
        ).apply {
            if (params.nonce.isNotBlank()) put("nonce", params.nonce)
            if (params.subsvId.isNotBlank()) put("subsv_id", params.subsvId)
        }
        val payload = runCatching {
            network.postForm(
                url = params.ajaxUrl,
                formFields = fields,
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                referer = watchUrl
            ).html
        }.getOrNull() ?: return null
        return Hh3dParser.extractIframeFromAjaxPayload(payload, watchUrl)
    }

    private fun rewriteToActiveDomain(rawUrl: String, activeOrigin: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return activeOrigin
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return activeOrigin.trimEnd('/') + "/" + trimmed.trimStart('/')
        }
        return runCatching {
            val uri = java.net.URI(trimmed)
            val host = uri.host?.lowercase().orEmpty()
            if (host.contains("hoathinh3d") || host.contains("hh3d")) {
                val pathAndQuery = buildString {
                    append(uri.rawPath.orEmpty())
                    if (!uri.rawQuery.isNullOrBlank()) append("?${uri.rawQuery}")
                }
                activeOrigin.trimEnd('/') + pathAndQuery
            } else {
                trimmed
            }
        }.getOrDefault(trimmed)
    }
}
