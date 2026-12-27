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
import com.example.data.model.SourceAddress
import com.example.data.preferences.LocalPrefsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.URLEncoder

class Hh3dRepository(
    val network: Hh3dNetworkClient = Hh3dNetworkClient(),
    private val prefsStore: LocalPrefsStore,
    private val onPostIdDiscovered: ((slug: String, postId: Int) -> Unit)? = null
) {

    private val _activeDomain = MutableStateFlow(Hh3dCatalogDefaults.DEFAULT_DOMAIN)
    val activeDomain: StateFlow<String> = _activeDomain.asStateFlow()

    private var cachedSchedule: Map<ScheduleDay, List<MovieCard>> = emptyMap()
    private var cachedScheduleDomain: String = ""

    suspend fun syncInitialDomain(domainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(domainUrl)
        _activeDomain.value = normalized
    }

    suspend fun checkDomainHealth(url: String): DomainCheckResult = network.pingDomain(url)

    suspend fun switchDomain(newDomainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(newDomainUrl)
        _activeDomain.value = normalized
        prefsStore.setActiveDomain(normalized)
        cachedSchedule = emptyMap()
        cachedScheduleDomain = ""
    }

    /** Reading whole pages is heavy work, so it stays off the thread that draws the screen. */
    private suspend fun <T> onSource(block: suspend (origin: String) -> T): T = withContext(Dispatchers.Default) {
        val current = prefsStore.getActiveDomain()
        _activeDomain.value = current
        block(current)
    }

    suspend fun fetchHomeFeed(page: Int = 1): Result<HomeFeed> = runCatching {
        onSource { origin ->
            if (page > 1) {
                val res = network.fetchJson("$origin/wp-json/halim/v1/latest-updates?page=$page&per_page=20", referer = origin)
                val items = Hh3dJsonParser.parseLatestUpdates(res.html, res.finalOrigin)
                if (items.isNotEmpty()) {
                    return@onSource HomeFeed(
                        domainUrl = res.finalOrigin,
                        bannerMovies = emptyList(),
                        latestUpdates = items,
                        ongoingMovies = emptyList(),
                        completedMovies = emptyList(),
                        topMovies = emptyList()
                    )
                }
                val htmlRes = network.fetchHtml("$origin/page/$page/", referer = origin)
                return@onSource Hh3dParser.parseHomeFeed(htmlRes.html, htmlRes.finalOrigin)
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
                feed
            } else {
                // HTML fallback if REST API is disabled on a future mirror
                val res = network.fetchHtml(origin, referer = origin)
                Hh3dParser.parseHomeFeed(res.html, res.finalOrigin)
            }
        }
    }

    /** A day missing from the map could not be loaded; an empty one has no Phim. */
    suspend fun fetchSchedule(forceRefresh: Boolean = false): Result<Map<ScheduleDay, List<MovieCard>>> = runCatching {
        val currentDomain = prefsStore.getActiveDomain()
        if (!forceRefresh && cachedSchedule.isNotEmpty() && cachedScheduleDomain == currentDomain) {
            return@runCatching cachedSchedule
        }
        onSource { origin ->
            // Real hoathinh3d.si schedule API: /wp-json/movie-schedule/v1/daily?day=<slug>
            suspend fun loadDay(day: ScheduleDay): List<MovieCard>? = runCatching {
                val r = network.fetchJson(
                    "$origin/wp-json/movie-schedule/v1/daily?day=${day.key}",
                    referer = "$origin/lich-chieu"
                )
                Hh3dJsonParser.parseScheduleDay(r.html)
            }.getOrNull()

            // The source drops some requests when a whole week is asked for at once.
            val slots = Semaphore(3)
            val apiMap = coroutineScope {
                ScheduleDay.entries.map { day -> async { day to slots.withPermit { loadDay(day) } } }.awaitAll()
            }.mapNotNull { (day, items) -> (items ?: loadDay(day))?.let { day to it } }.toMap()

            val nonEmptyCount = apiMap.values.count { it.isNotEmpty() }
            val resultMap = if (nonEmptyCount > 0) {
                apiMap
            } else {
                // HTML fallback for mirrors without the schedule REST endpoint
                val res = network.fetchHtml("$origin/lich-chieu", referer = origin)
                Hh3dParser.parseSchedulePage(res.html, res.finalOrigin)
            }

            if (ScheduleDay.entries.all { it in resultMap }) {
                cachedSchedule = resultMap
                cachedScheduleDomain = origin
            }
            resultMap
        }
    }

    /** The lists where every newly released Tập shows up. Fails only when none of them could be read. */
    suspend fun fetchLatestEpisodeCards(): Result<List<MovieCard>> {
        val updates = (1..3).map { fetchByCategory("all", null, it) }
        val week = fetchSchedule().map { it.values.flatten() }
        val lists = updates + week
        return if (lists.all { it.isFailure }) lists.first() else Result.success(lists.flatMap { it.getOrDefault(emptyList()) })
    }

    suspend fun searchMovies(query: String, page: Int = 1): Result<List<MovieCard>> = runCatching {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        onSource { origin ->
            if (page > 1) return@onSource searchPage(origin, encoded, page)
            // The quick search answers with only a few Phim, so the full results page completes it.
            coroutineScope {
                val full = async { runCatching { searchPage(origin, encoded, page) } }
                val live = runCatching {
                    val r = network.fetchHtml(
                        "$origin/wp-json/halim/v1/search?search=$encoded",
                        referer = origin
                    )
                    Hh3dJsonParser.parseLiveSearchHtml(r.html, r.finalOrigin)
                }.getOrDefault(emptyList())
                val rest = full.await()
                if (live.isEmpty()) rest.getOrThrow() else (live + rest.getOrDefault(emptyList())).distinctBy { it.slug }
            }
        }
    }

    private suspend fun searchPage(origin: String, encoded: String, page: Int): List<MovieCard> {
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
        if (parsed.isEmpty() && lastErr != null && !(page > 1 && isMissingPage(lastErr))) throw lastErr
        return parsed
    }

    /** Asking past the last page of a list answers 404: that is its end, not a failure. */
    private fun isMissingPage(error: Throwable): Boolean = (error as? WebApiHttpException)?.statusCode == 404

    suspend fun fetchByCategory(
        statusSlug: String,
        genreSlug: String?,
        page: Int = 1
    ): Result<List<MovieCard>> = runCatching {
        onSource { origin ->
            // Prefer real JSON endpoints for status feeds when no genre filter is active
            if (genreSlug.isNullOrBlank() || genreSlug == "all") {
                when (statusSlug) {
                    "phim-dang-chieu" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/ongoing?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Đang chiếu")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@onSource list
                    }
                    "phim-hoan-thanh" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/completed?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Hoàn thành")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@onSource list
                    }
                    "phim-hoat-hinh-3d-le" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/movies?sortby=default&page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html)
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@onSource list
                    }
                    "hh3d-danh-gia-cao" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/top-rated?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseMovieItemsResponse(r.html, statusHint = "Đánh giá cao")
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@onSource list
                    }
                    "all" -> {
                        val list = runCatching {
                            val r = network.fetchJson("$origin/wp-json/halim/v1/latest-updates?page=$page&per_page=20", referer = origin)
                            Hh3dJsonParser.parseLatestUpdates(r.html, r.finalOrigin)
                        }.getOrDefault(emptyList())
                        if (list.isNotEmpty()) return@onSource list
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
            } catch (e: Exception) {
                if (page > 1 && isMissingPage(e)) return@onSource emptyList()
                throw e
            }
            Hh3dParser.parseMovieGrid(res.html, res.finalOrigin)
        }
    }

    suspend fun fetchRankings(period: RankPeriod): Result<List<MovieCard>> = runCatching {
        onSource { origin ->
            val apiItems = runCatching {
                val r = network.fetchJson(
                    "$origin/wp-json/halim/v1/bxh-hh3d?type=${period.slug}",
                    referer = "$origin/bang-xep-hang-hoat-hinh-trung-quoc"
                )
                Hh3dJsonParser.parseRankingsResponse(r.html, r.finalOrigin)
            }.getOrDefault(emptyList())
            if (apiItems.isNotEmpty()) return@onSource apiItems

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
        onSource { origin ->
            val res = network.fetchHtml(SourceAddress.rebase(detailUrl, origin), referer = origin)
            Hh3dParser.parseMovieDetail(res.html, res.finalUrl).also { detail ->
                if (detail.postId > 0) onPostIdDiscovered?.invoke(detail.slug, detail.postId)
            }
        }
    }

    suspend fun resolveEpisodeStream(watchUrl: String): Result<Pair<ResolvedStream, List<EpisodeServer>>> =
        runCatching {
            onSource { origin ->
                val res = network.fetchHtml(SourceAddress.rebase(watchUrl, origin), referer = origin)
                Hh3dParser.parseWatchPage(res.html, res.finalUrl)
            }
        }
}
