package com.example.data.scraper

import com.example.data.model.BookmarkEntity
import com.example.data.model.EpisodeItem
import com.example.data.model.EpisodeOrderHelper
import com.example.data.model.EpisodeServer
import com.example.data.model.GenreTag
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.HomeFeed
import com.example.data.model.MovieCard
import com.example.data.model.MovieDetail
import com.example.data.model.ResolvedStream
import com.example.data.model.ScheduleDay
import com.example.data.model.WatchHistoryEntity
import com.google.firebase.Timestamp
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.util.Date

data class Hh3dWebPageMeta(
    val loggedIn: Boolean = false,
    val restBase: String = "",
    val restNonce: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val postId: Int = 0
)

data class HalimAjaxPlayerParams(
    val ajaxUrl: String,
    val postId: String,
    val episodeSlug: String,
    val serverIndex: String,
    val nonce: String = "",
    val subsvId: String = ""
)

object Hh3dParser {

    fun parseHomeFeed(html: String, baseUrl: String): HomeFeed {
        val doc = Jsoup.parse(html, baseUrl)
        val bannerMovies = parseCarouselOrHot(doc, baseUrl)
        val allCards = parseMovieGrid(doc, baseUrl)

        val latestUpdates = extractSectionCards(
            doc = doc,
            baseUrl = baseUrl,
            keywords = listOf("mới cập nhật", "tập mới", "phim mới", "latest", "halim-advanced-widget")
        ).ifEmpty { allCards }

        val ongoingMovies = extractSectionCards(
            doc = doc,
            baseUrl = baseUrl,
            keywords = listOf("đang chiếu", "dang chieu", "phim bộ", "ongoing")
        ).ifEmpty { allCards.filterNot { it.status.contains("hoàn thành", ignoreCase = true) }.take(12) }

        val completedMovies = extractSectionCards(
            doc = doc,
            baseUrl = baseUrl,
            keywords = listOf("hoàn thành", "hoan thanh", "trọn bộ", "completed")
        ).ifEmpty { allCards.filter { it.latestEpisodeLabel.contains("END", ignoreCase = true) || it.latestEpisodeLabel.contains("Full", ignoreCase = true) }.take(12) }

        val topMovies = extractTopSidebar(doc, baseUrl)
            .ifEmpty { bannerMovies.ifEmpty { allCards }.take(10).mapIndexed { idx, card -> card.copy(rankPosition = idx + 1) } }

        return HomeFeed(
            domainUrl = Hh3dCatalogDefaults.normalizeOrigin(baseUrl),
            bannerMovies = bannerMovies.ifEmpty { latestUpdates.take(6) },
            latestUpdates = latestUpdates.distinctBy { it.slug }.take(24),
            ongoingMovies = ongoingMovies.distinctBy { it.slug }.take(12),
            completedMovies = completedMovies.distinctBy { it.slug }.take(12),
            topMovies = topMovies.distinctBy { it.slug }.take(10)
        )
    }

    fun parseMovieGrid(html: String, baseUrl: String): List<MovieCard> {
        val doc = Jsoup.parse(html, baseUrl)
        return parseMovieGrid(doc, baseUrl)
    }

    private fun parseMovieGrid(doc: Document, baseUrl: String): List<MovieCard> {
        val itemSelectors = listOf(
            "article.thumb .halim-item",
            ".halim_box .halim-item",
            ".halim-item",
            ".movie-item",
            ".list-film .item",
            "article.post"
        )
        val elements = itemSelectors.asSequence()
            .map { doc.select(it) }
            .firstOrNull { it.isNotEmpty() }
            ?: return emptyList()

        return elements.mapNotNull { parseMovieCardElement(it, baseUrl) }
            .distinctBy { it.slug }
    }

    fun parseSchedulePage(html: String, baseUrl: String): Map<ScheduleDay, List<MovieCard>> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = linkedMapOf<ScheduleDay, List<MovieCard>>()

        val dayKeywords = mapOf(
            ScheduleDay.SUNDAY to listOf("chủ nhật", "chu nhat", "sunday", "cn", "tab-0", "lich-chieu-0"),
            ScheduleDay.MONDAY to listOf("thứ hai", "thứ 2", "thu hai", "monday", "t2", "tab-1"),
            ScheduleDay.TUESDAY to listOf("thứ ba", "thứ 3", "thu ba", "tuesday", "t3", "tab-2"),
            ScheduleDay.WEDNESDAY to listOf("thứ tư", "thứ 4", "thu tu", "wednesday", "t4", "tab-3"),
            ScheduleDay.THURSDAY to listOf("thứ năm", "thứ 5", "thu nam", "thursday", "t5", "tab-4"),
            ScheduleDay.FRIDAY to listOf("thứ sáu", "thứ 6", "thu sau", "friday", "t6", "tab-5"),
            ScheduleDay.SATURDAY to listOf("thứ bảy", "thứ 7", "thu bay", "saturday", "t7", "tab-6")
        )

        // Match tab panels by ID/aria-labelledby/heading
        val tabLinks = doc.select("ul.nav-tabs a, .schedule-tabs a, .lich-chieu-tab a, button[data-bs-target], a[data-toggle=tab]")
        for (link in tabLinks) {
            val label = link.text().lowercase().trim()
            val targetId = (link.attr("href").ifBlank { link.attr("data-target").ifBlank { link.attr("data-bs-target") } })
                .removePrefix("#")
            if (targetId.isBlank()) continue
            val matchedDay = dayKeywords.entries.firstOrNull { (_, keys) ->
                keys.any { label.contains(it) || targetId.lowercase().contains(it) }
            }?.key ?: continue
            val panel = doc.getElementById(targetId) ?: continue
            val cards = panel.select(".halim-item, article, .movie-item, .item")
                .mapNotNull { parseMovieCardElement(it, baseUrl) }
                .distinctBy { it.slug }
            if (cards.isNotEmpty()) {
                result[matchedDay] = cards
            }
        }

        // Also check section containers with day headings
        if (result.isEmpty()) {
            val sections = doc.select(".tab-pane, .schedule-day, .lich-chieu-day, section")
            for (sec in sections) {
                val idAndHeader = (sec.id() + " " + sec.select("h2, h3, .section-title, .heading").text()).lowercase()
                val matchedDay = dayKeywords.entries.firstOrNull { (_, keys) ->
                    keys.any { idAndHeader.contains(it) }
                }?.key ?: continue
                val cards = sec.select(".halim-item, article, .movie-item, .item")
                    .mapNotNull { parseMovieCardElement(it, baseUrl) }
                    .distinctBy { it.slug }
                if (cards.isNotEmpty() && !result.containsKey(matchedDay)) {
                    result[matchedDay] = cards
                }
            }
        }

        // Fallback: if the site loads schedule items directly without tabs
        if (result.isEmpty()) {
            val generic = parseMovieGrid(doc, baseUrl)
            if (generic.isNotEmpty()) {
                result[ScheduleDay.today()] = generic
            }
        }

        return result
    }

    fun parseRankings(html: String, baseUrl: String): List<MovieCard> {
        val doc = Jsoup.parse(html, baseUrl)
        val top10 = parseTop10Cards(html, baseUrl)
        if (top10.isNotEmpty()) return top10
        val ranked = extractTopSidebar(doc, baseUrl)
        if (ranked.isNotEmpty()) return ranked
        return parseMovieGrid(doc, baseUrl).take(10).mapIndexed { i, c -> c.copy(rankPosition = i + 1) }
    }

    fun parseTop10Cards(html: String, baseUrl: String): List<MovieCard> {
        val doc = Jsoup.parse(html, baseUrl)
        val cards = doc.select("a.t10-card[href], .t10-grid a[href]")
        if (cards.isEmpty()) return emptyList()
        return cards.mapIndexedNotNull { idx, el ->
            val href = resolveAbsoluteUrl(el.attr("href"), baseUrl)
            if (href.isBlank()) return@mapIndexedNotNull null
            val title = el.selectFirst(".t10-movie-title")?.text()?.trim().orEmpty()
                .ifBlank { el.attr("title").trim() }
            if (title.isBlank()) return@mapIndexedNotNull null
            val img = resolveImageUrl(el.selectFirst("img"), baseUrl)
            val rankNum = el.selectFirst(".t10-rank-num")?.text()?.trim()?.toIntOrNull() ?: (idx + 1)
            val scoreText = el.selectFirst(".tr-score")?.text()?.replace("★", "")?.trim().orEmpty()
            MovieCard(
                slug = extractSlugFromUrl(href),
                title = title,
                posterUrl = img,
                bannerUrl = img,
                detailUrl = href,
                rating = scoreText,
                qualityBadge = "HD",
                audioType = "Vietsub",
                rankPosition = rankNum
            )
        }.distinctBy { it.slug }.take(10)
    }

    fun parseMovieDetail(html: String, pageUrl: String): MovieDetail {
        val doc = Jsoup.parse(html, pageUrl)
        val slug = extractSlugFromUrl(pageUrl)

        val title = doc.selectFirst("h1.entry-title, h1.title-1, h1.movie-title, .entry-title, h1")
            ?.text()?.trim().orEmpty()
            .ifBlank { doc.selectFirst("meta[property=og:title]")?.attr("content")?.substringBefore("|")?.trim().orEmpty() }
            .ifBlank { "Phim Hoạt Hình 3D" }

        val originalTitle = doc.selectFirst(".org_title, .original-title, .title-2, .name-en, p.title-english")
            ?.text()?.trim().orEmpty()

        val posterUrl = resolveImageUrl(
            doc.selectFirst(".info-hero__poster img, .movie-poster img, .halim-item-img img, .poster img, img.movie-thumb"),
            pageUrl
        ).ifBlank { doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty() }

        val bannerUrl = doc.selectFirst(".movie-trailer img, .banner img, .cover img, .backdrop img")
            ?.let { resolveImageUrl(it, pageUrl) }
            .orEmpty()
            .ifBlank { posterUrl }

        val synopsis = doc.selectFirst(
            ".info-block--story .item-content, .info-story .item-content, .entry-content .item-content, .item-content.toggle-content, .movie-content .content, .entry-content p, article.item-content, .film-content, .storyline"
        )?.text()?.trim().orEmpty()
            .ifBlank { doc.selectFirst("meta[property=og:description]")?.attr("content")?.trim().orEmpty() }

        val infoText = doc.select(".movie-info, .info-wrapper, .halim-list-info, .detail-info, .list-info, .info-hero").text()
        val year = Regex("""(20\d{2}|19\d{2})""").find(
            doc.select(".released, .release-year, .year, a[href*='/nam/'], a[href*='year']").text().ifBlank { infoText }
        )?.value.orEmpty()

        val duration = doc.selectFirst(".runtime, .duration, .movie-time, span:contains(phút)")
            ?.text()?.trim().orEmpty()

        val scheduleNote = doc.selectFirst(".info-schedule")?.text()?.trim().orEmpty()
        val status = doc.selectFirst(".status, .episode, .current-status, span:contains(Đang chiếu), span:contains(Hoàn thành)")
            ?.text()?.trim().orEmpty()
            .ifBlank { scheduleNote }

        val ratingScore = doc.selectFirst(".halim-rating-score, .halim_imdbrating, .dt_rating_vgs, .rating-value, .score, span[itemprop=ratingValue]")
            ?.text()?.trim().orEmpty()
        val ratingVotes = doc.selectFirst(".halim-rating-votes")?.text()?.trim().orEmpty()
        val rating = if (ratingScore.isNotBlank() && ratingVotes.isNotBlank()) {
            "$ratingScore $ratingVotes"
        } else {
            ratingScore
        }

        val qualityBadge = doc.selectFirst(".quality, .label-quality, .badge-quality")
            ?.text()?.trim().orEmpty()
            .ifBlank { if (title.contains("4K", true) || infoText.contains("4K", true)) "4K" else "HD" }

        val audioType = when {
            infoText.contains("Thuyết Minh", true) && infoText.contains("Vietsub", true) -> "Vietsub + TM"
            infoText.contains("Thuyết Minh", true) -> "Thuyết minh"
            else -> "Vietsub"
        }

        val genres = doc.select(".category a, .genres a, a[href*='/the-loai/'], a[rel='category tag']")
            .mapNotNull { el ->
                val name = el.text().trim()
                val href = el.absUrl("href")
                if (name.isBlank() || name.length > 30) null
                else GenreTag(name = name, slug = extractSlugFromUrl(href), url = href)
            }
            .distinctBy { it.name.lowercase() }

        val servers = parseServersAndEpisodes(doc, pageUrl)
        val latestEp = servers.firstOrNull()?.episodes?.let { EpisodeOrderHelper.newestFirst(it).firstOrNull()?.label }
            ?: doc.selectFirst(".latest-episode, .episode-latest, .episode")?.text()?.trim().orEmpty()

        val related = doc.select("#halim-carousel-related .halim-item, .related-movies .halim-item, .related-posts .halim-item, .halim-related .halim-item")
            .mapNotNull { parseMovieCardElement(it, pageUrl) }
            .filter { it.slug != slug }
            .distinctBy { it.slug }
            .take(12)

        val postId = extractPostId(doc, html)

        return MovieDetail(
            slug = slug,
            title = title,
            originalTitle = originalTitle,
            posterUrl = posterUrl,
            bannerUrl = bannerUrl,
            detailUrl = pageUrl,
            synopsis = synopsis,
            year = year,
            duration = duration,
            status = status,
            latestEpisodeLabel = latestEp,
            qualityBadge = qualityBadge,
            audioType = audioType,
            rating = rating,
            genres = genres,
            servers = servers,
            relatedMovies = related,
            postId = postId
        )
    }

    private fun parseServersAndEpisodes(doc: Document, pageUrl: String): List<EpisodeServer> {
        val servers = mutableListOf<EpisodeServer>()

        // Exact hoathinh3d.si pattern: ul.nav-tabs a[data-server] mapped to .tab-pane[data-server]
        val tabNames = mutableMapOf<String, String>()
        doc.select("ul.nav-tabs a[data-server], a[data-toggle=tab][data-server]").forEach { tab ->
            val key = tab.attr("data-server").trim()
            val label = tab.text().replace(Regex("\\s+"), " ").trim()
            if (key.isNotBlank() && label.isNotBlank()) {
                tabNames[key] = label
            }
        }

        val tabPanes = doc.select(".tab-pane[data-server], div.halim-server.tab-pane")
        if (tabPanes.isNotEmpty()) {
            for ((index, pane) in tabPanes.withIndex()) {
                val serverKey = pane.attr("data-server").trim()
                val serverName = tabNames[serverKey]
                    ?: pane.selectFirst(".halim-server-name, .server-name, span.title, h3")
                        ?.text()?.trim().orEmpty()
                    .ifBlank { "Server #${index + 1}" }
                val audio = if (serverName.contains("Thuyết", true) || serverName.contains("TM", true)) {
                    "Thuyết minh"
                } else {
                    "Vietsub"
                }
                val defaultServerIdx = serverKey.toIntOrNull() ?: (index + 1)
                val episodes = parseEpisodeLinks(pane.select("ul.halim-list-eps a, .halim-eps a, li a"), defaultServerIdx)
                if (episodes.isNotEmpty()) {
                    servers.add(EpisodeServer(serverName = serverName, audioType = audio, episodes = episodes))
                }
            }
        }

        // Fallback HalimMovies pattern: .halim-server blocks with server name + ul.halim-list-eps
        if (servers.isEmpty()) {
            val halimServers = doc.select(".halim-server")
            for ((index, block) in halimServers.withIndex()) {
                val serverName = block.selectFirst(".halim-server-name, .server-name, span.title, h3")
                    ?.text()?.trim().orEmpty()
                    .ifBlank { "Server #${index + 1}" }
                val audio = if (serverName.contains("Thuyết", true) || serverName.contains("TM", true)) {
                    "Thuyết minh"
                } else {
                    "Vietsub"
                }
                val episodes = parseEpisodeLinks(block.select("ul.halim-list-eps a, .halim-eps a, li a"), index + 1)
                if (episodes.isNotEmpty()) {
                    servers.add(EpisodeServer(serverName = serverName, audioType = audio, episodes = episodes))
                }
            }
        }

        // Generic server lists / episode wrappers
        if (servers.isEmpty()) {
            val listBlocks = doc.select("ul.halim-list-eps, .list-episode, .episode-list, #list-episodes, .halim-list-eps-wrap")
            for ((index, block) in listBlocks.withIndex()) {
                val episodes = parseEpisodeLinks(block.select("a"), index + 1)
                if (episodes.isNotEmpty()) {
                    val label = block.previousElementSibling()?.text()?.trim()?.take(40)
                        ?.ifBlank { "Server #${index + 1}" } ?: "Server #${index + 1}"
                    servers.add(
                        EpisodeServer(
                            serverName = label,
                            audioType = if (label.contains("Thuyết", true)) "Thuyết minh" else "Vietsub",
                            episodes = episodes
                        )
                    )
                }
            }
        }

        // Watch CTA link fallback if detail page only links to first episode /xem-phim
        if (servers.isEmpty()) {
            val watchBtn = doc.selectFirst("a.watch_button, a.btn-watch, a[href*='xem-phim'], a[href*='tap-']")
            val watchUrl = watchBtn?.absUrl("href").orEmpty()
            if (watchUrl.isNotBlank()) {
                servers.add(
                    EpisodeServer(
                        serverName = "Server Mặc Định",
                        audioType = "Vietsub",
                        episodes = listOf(
                            EpisodeItem(
                                slug = extractEpisodeSlugFromUrl(watchUrl),
                                label = watchBtn?.text()?.trim()?.take(24).orEmpty().ifBlank { "Xem ngay" },
                                episodeNumber = 1,
                                watchUrl = watchUrl,
                                serverIndex = extractServerIndexFromUrl(watchUrl)
                            )
                        )
                    )
                )
            }
        }

        return servers
    }

    private fun parseEpisodeLinks(
        elements: org.jsoup.select.Elements,
        defaultServerIdx: Int = 1
    ): List<EpisodeItem> {
        return elements.mapNotNull { el ->
            val href = el.absUrl("href").ifBlank { el.attr("data-href") }
            if (href.isBlank() || href == "#" || href.startsWith("javascript:")) return@mapNotNull null
            val label = el.text().trim().ifBlank { el.attr("title").trim() }.ifBlank { "Tập" }
            val num = Regex("""(\d+)""").find(label)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val epSlug = extractEpisodeSlugFromUrl(href).ifBlank { Hh3dCatalogDefaults.sanitizeId(label) }
            val svIdx = el.attr("data-server").toIntOrNull()
                ?: extractServerIndexFromUrl(href, defaultServerIdx)
            EpisodeItem(
                slug = epSlug,
                label = label,
                episodeNumber = num,
                watchUrl = href,
                serverIndex = svIdx.coerceAtLeast(1)
            )
        }.distinctBy { it.watchUrl }
    }

    /**
     * Extracts either a direct HLS/MP4 stream URL for ExoPlayer or a clean iframe embed URL for WebView.
     */
    fun parseWatchPage(html: String, watchUrl: String): Pair<ResolvedStream, List<EpisodeServer>> {
        val doc = Jsoup.parse(html, watchUrl)
        val origin = Hh3dCatalogDefaults.normalizeOrigin(watchUrl)
        val host = runCatching { URI(origin).host.orEmpty() }.getOrDefault("")
        val servers = parseServersAndEpisodes(doc, watchUrl)

        // 1. Direct <video> / <source> tags
        val directTag = doc.selectFirst("video source[src], video[src]")?.attr("src").orEmpty()
        if (isDirectMediaUrl(directTag)) {
            val resolved = resolveAbsoluteUrl(directTag, watchUrl)
            return ResolvedStream.DirectVideo(
                url = resolved,
                headers = mapOf("Referer" to origin, "Origin" to origin),
                mimeType = if (resolved.contains(".m3u8", true)) "application/x-mpegURL" else "video/mp4",
                sourcePageUrl = watchUrl
            ) to servers
        }

        // 2. Regex scan inside scripts for m3u8 / mp4 sources
        val scriptBlob = doc.select("script").joinToString("\n") { it.data() }
        val m3u8Regex = Regex("""https?://[^\s"'<>\\]+?\.m3u8(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
        val escapedM3u8Regex = Regex("""https?:\\/\\/[^\s"'<>]+?\.m3u8(?:\?[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
        val foundM3u8 = m3u8Regex.find(scriptBlob)?.value
            ?: escapedM3u8Regex.find(scriptBlob)?.value?.replace("\\/", "/")
        if (!foundM3u8.isNullOrBlank()) {
            return ResolvedStream.DirectVideo(
                url = foundM3u8,
                headers = mapOf("Referer" to origin, "Origin" to origin),
                mimeType = "application/x-mpegURL",
                sourcePageUrl = watchUrl
            ) to servers
        }

        val mp4Regex = Regex("""https?://[^\s"'<>\\]+?\.mp4(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
        val foundMp4 = mp4Regex.find(scriptBlob)?.value
        if (!foundMp4.isNullOrBlank() && !foundMp4.contains("ads", true)) {
            return ResolvedStream.DirectVideo(
                url = foundMp4,
                headers = mapOf("Referer" to origin, "Origin" to origin),
                mimeType = "video/mp4",
                sourcePageUrl = watchUrl
            ) to servers
        }

        // 3. Iframe embed player (DOM attributes or inline scripts)
        val domIframeUrl = doc.select(
            "#halim-player-wrapper iframe, .halim-player-wrapper iframe, #player-wrapper iframe, iframe[src], iframe[data-src]"
        ).map { el -> el.attr("src").ifBlank { el.attr("data-src") } }
            .firstOrNull { isValidPlayerEmbedUrl(it) }
            ?.let { resolveAbsoluteUrl(it, watchUrl) }

        val scriptIframeUrl = if (domIframeUrl.isNullOrBlank()) {
            extractIframeFromText(scriptBlob, watchUrl)
        } else null

        val iframeUrl = domIframeUrl ?: scriptIframeUrl
        val targetEmbed = iframeUrl ?: watchUrl
        val embedHost = runCatching { URI(targetEmbed).host.orEmpty() }.getOrDefault("")
        return ResolvedStream.EmbedWebView(
            embedUrl = targetEmbed,
            referer = origin,
            allowedHosts = setOf(host, embedHost).filter { it.isNotBlank() }.toSet()
        ) to servers
    }

    fun extractHalimAjaxParams(html: String, watchUrl: String): HalimAjaxPlayerParams? {
        val doc = Jsoup.parse(html, watchUrl)
        val origin = Hh3dCatalogDefaults.normalizeOrigin(watchUrl)
        val ajaxUrl = Regex("""(?:ajax_url|ajaxUrl)\s*[:=]\s*["']([^"']*admin-ajax\.php[^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.replace("\\/", "/")
            ?.let { resolveAbsoluteUrl(it, watchUrl) }
            ?: "$origin/wp-admin/admin-ajax.php"

        val activeEpEl = doc.selectFirst(
            "li.halim-episode.active a, .halim-episode.active a, .halim-list-eps li.active a, a[data-post-id][data-episode]"
        )
        val playerEl = doc.selectFirst("#halim-player-wrapper, .halim-player-wrapper, #player-wrapper")

        val postId = activeEpEl?.attr("data-post-id").orEmpty()
            .ifBlank { activeEpEl?.attr("data-post").orEmpty() }
            .ifBlank { playerEl?.attr("data-post-id").orEmpty() }
            .ifBlank { extractPostId(doc, html).takeIf { it > 0 }?.toString().orEmpty() }
            .ifBlank {
                Regex("""["']?post_id["']?\s*[:=]\s*["']?(\d+)["']?""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
            }

        val epSlug = activeEpEl?.attr("data-episode-slug").orEmpty()
            .ifBlank { activeEpEl?.attr("data-episode").orEmpty() }
            .ifBlank {
                Regex("""["']?episode_slug["']?\s*[:=]\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
            }
            .ifBlank { extractEpisodeSlugFromUrl(watchUrl) }

        val serverIdx = activeEpEl?.attr("data-server").orEmpty()
            .ifBlank {
                Regex("""["']?server["']?\s*[:=]\s*["']?(\d+)["']?""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
            }
            .ifBlank { extractServerIndexFromUrl(watchUrl, 1).toString() }

        val nonce = activeEpEl?.attr("data-nonce").orEmpty()
            .ifBlank {
                Regex("""["']?(?:nonce|halim_nonce|player_nonce)["']?\s*[:=]\s*["']([a-zA-Z0-9_-]+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
            }

        val subsvId = activeEpEl?.attr("data-subsv-id").orEmpty()
            .ifBlank { activeEpEl?.attr("data-subsv").orEmpty() }

        if (postId.isBlank() || epSlug.isBlank()) return null
        return HalimAjaxPlayerParams(
            ajaxUrl = ajaxUrl,
            postId = postId,
            episodeSlug = epSlug,
            serverIndex = serverIdx,
            nonce = nonce,
            subsvId = subsvId
        )
    }

    fun extractIframeFromAjaxPayload(payload: String, watchUrl: String): String? {
        if (payload.isBlank()) return null
        val trimmed = payload.trim()
        var htmlFragment = trimmed
        if (trimmed.startsWith("{")) {
            runCatching {
                val obj = JSONObject(trimmed)
                val dataNode = obj.opt("data")
                htmlFragment = when (dataNode) {
                    is JSONObject -> {
                        dataNode.optString("sources").ifBlank {
                            dataNode.optString("html").ifBlank {
                                dataNode.optString("iframe").ifBlank {
                                    dataNode.optString("url").ifBlank { payload }
                                }
                            }
                        }
                    }
                    is String -> dataNode
                    else -> obj.optString("html").ifBlank { obj.optString("url").ifBlank { payload } }
                }
            }
        }
        val doc = Jsoup.parseBodyFragment(htmlFragment, watchUrl)
        val domIframe = doc.select("iframe[src], iframe[data-src]")
            .map { el -> el.attr("src").ifBlank { el.attr("data-src") } }
            .firstOrNull { isValidPlayerEmbedUrl(it) }
            ?.let { resolveAbsoluteUrl(it, watchUrl) }
        return domIframe ?: extractIframeFromText(htmlFragment, watchUrl)
    }

    private fun extractIframeFromText(raw: String, baseUrl: String): String? {
        if (raw.isBlank()) return null
        val normalized = raw.replace("\\/", "/").replace("\\\"", "\"")
        val iframeRegex = Regex("""<iframe[^>]+(?:src|data-src)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        iframeRegex.findAll(normalized)
            .map { it.groupValues[1] }
            .firstOrNull { isValidPlayerEmbedUrl(it) }
            ?.let { return resolveAbsoluteUrl(it, baseUrl) }

        val fieldRegex = Regex(
            """["']?(?:embed_url|embedUrl|player_url|playerUrl|link_embed|iframe_url|iframeUrl)["']?\s*[:=]\s*["'](https?://[^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        fieldRegex.findAll(normalized)
            .map { it.groupValues[1] }
            .firstOrNull { isValidPlayerEmbedUrl(it) }
            ?.let { return resolveAbsoluteUrl(it, baseUrl) }

        return null
    }

    private fun isValidPlayerEmbedUrl(raw: String): Boolean {
        val src = raw.trim()
        if (src.isBlank()) return false
        val lower = src.lowercase()
        if (lower.startsWith("about:") || lower.startsWith("javascript:") || lower.startsWith("data:")) return false
        val blockedFragments = listOf(
            "facebook", "google", "doubleclick", "ads", "recaptcha",
            "shopee", "shope.ee", "tiktok", "lazada", "histats", "googletagmanager"
        )
        return blockedFragments.none { lower.contains(it) }
    }

    private fun parseCarouselOrHot(doc: Document, baseUrl: String): List<MovieCard> {
        val hotSelectors = listOf(
            "#halim_related_movies .halim-item",
            ".halim-carousel-widget .halim-item",
            ".owl-carousel .halim-item",
            ".slider-wrap .item",
            ".hot-movies .halim-item"
        )
        for (sel in hotSelectors) {
            val found = doc.select(sel).mapNotNull { parseMovieCardElement(it, baseUrl) }
                .distinctBy { it.slug }
            if (found.size >= 2) return found.take(8)
        }
        return emptyList()
    }

    private fun extractSectionCards(doc: Document, baseUrl: String, keywords: List<String>): List<MovieCard> {
        val sections = doc.select("section, .halim-panel, .section-bar, div.widget")
        for (sec in sections) {
            val heading = sec.selectFirst("h2, h3, .section-title, .heading-title, .widget-title")
                ?.text()?.lowercase().orEmpty()
            if (heading.isNotBlank() && keywords.any { heading.contains(it) }) {
                val cards = sec.select(".halim-item, article, .movie-item")
                    .mapNotNull { parseMovieCardElement(it, baseUrl) }
                    .distinctBy { it.slug }
                if (cards.isNotEmpty()) return cards
            }
        }
        return emptyList()
    }

    private fun extractTopSidebar(doc: Document, baseUrl: String): List<MovieCard> {
        val containers = doc.select("#halim-ajax-popular-post, .halim-popular-post, .popular-post, .top-view, .ranking-list")
        for (box in containers) {
            val items = box.select(".item, li, .halim-item")
            val cards = items.mapIndexedNotNull { idx, el ->
                parseMovieCardElement(el, baseUrl)?.copy(rankPosition = idx + 1)
            }.distinctBy { it.slug }
            if (cards.isNotEmpty()) return cards.take(10)
        }
        return emptyList()
    }

    private fun parseMovieCardElement(el: Element, baseUrl: String): MovieCard? {
        val link = el.selectFirst("a.halim-thumb, a[href]") ?: return null
        val href = resolveAbsoluteUrl(link.attr("href"), baseUrl)
        if (href.isBlank() || href == baseUrl || href.startsWith("javascript:")) return null

        val img = el.selectFirst("img")
        val posterUrl = resolveImageUrl(img, baseUrl)

        val title = el.selectFirst("h2.entry-title, p.entry-title, .entry-title, .title, .halim-post-title p, .name")
            ?.text()?.trim().orEmpty()
            .ifBlank { link.attr("title").trim() }
            .ifBlank { img?.attr("alt")?.trim().orEmpty() }
        if (title.isBlank()) return null

        val originalTitle = el.selectFirst("p.original_title, .original_title, .org_title, .sub-title")
            ?.text()?.trim().orEmpty()

        val epLabel = el.selectFirst(".episode, .ep, .latest-ep, span.status")
            ?.text()?.trim().orEmpty()

        val statusRaw = el.selectFirst(".status, .label-status")?.text()?.trim().orEmpty()
        val combinedText = (epLabel + " " + statusRaw + " " + el.text()).lowercase()

        val qualityBadge = when {
            combinedText.contains("4k") -> "4K"
            combinedText.contains("fhd") || combinedText.contains("1080") -> "FHD"
            else -> "HD"
        }

        val audioType = when {
            combinedText.contains("thuyết minh") || combinedText.contains("thuyet minh") -> "Thuyết minh"
            else -> "Vietsub"
        }

        val views = el.selectFirst(".viewsCount, .views, .view-count, .num-view")?.text()?.trim().orEmpty()
        val airTime = el.selectFirst(".time, .air-time, .schedule-time")?.text()?.trim().orEmpty()
        val rating = el.selectFirst(".halim-card-score-num, .tr-score, .rating, .imdb, .score")
            ?.text()?.replace("★", "")?.trim().orEmpty()

        return MovieCard(
            slug = extractSlugFromUrl(href),
            title = title,
            originalTitle = originalTitle,
            posterUrl = posterUrl,
            bannerUrl = posterUrl,
            detailUrl = href,
            latestEpisodeLabel = epLabel,
            qualityBadge = qualityBadge,
            audioType = audioType,
            status = statusRaw,
            rating = rating,
            viewCountLabel = views,
            airTime = airTime
        )
    }

    private fun resolveImageUrl(img: Element?, baseUrl: String): String {
        if (img == null) return ""
        val candidates = listOf(
            img.attr("data-src"),
            img.attr("data-original"),
            img.attr("data-lazy-src"),
            img.attr("src")
        )
        val chosen = candidates.firstOrNull { it.isNotBlank() && !it.startsWith("data:image") }.orEmpty()
        return if (chosen.isBlank()) "" else resolveAbsoluteUrl(chosen, baseUrl)
    }

    private fun resolveAbsoluteUrl(raw: String, baseUrl: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        if (trimmed.startsWith("//")) return "https:$trimmed"
        return runCatching { URI(baseUrl).resolve(trimmed).toString() }.getOrDefault(trimmed)
    }

    private fun isDirectMediaUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains(".mp4")
    }

    fun extractSlugFromUrl(url: String): String {
        val clean = url.substringBefore("?").substringBefore("#").trimEnd('/')
        val last = clean.substringAfterLast('/').removeSuffix(".html")
        return Hh3dCatalogDefaults.sanitizeId(last, fallback = "hh3d-item")
    }

    fun extractEpisodeSlugFromUrl(url: String): String {
        val clean = url.substringBefore("?").substringBefore("#").trimEnd('/')
        val last = clean.substringAfterLast('/')
            .removeSuffix(".html")
            .replace(Regex("""-sv\d+$""", RegexOption.IGNORE_CASE), "")
        return Hh3dCatalogDefaults.sanitizeId(last, fallback = "tap-1")
    }

    fun extractServerIndexFromUrl(url: String, fallback: Int = 1): Int {
        val match = Regex("""-sv(\d+)(?:\.html)?""", RegexOption.IGNORE_CASE).find(url)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: fallback
    }

    fun deriveMovieSlugAndDetailUrl(rawUrl: String, baseOrigin: String): Pair<String, String> {
        val origin = Hh3dCatalogDefaults.normalizeOrigin(baseOrigin)
        val abs = resolveAbsoluteUrl(rawUrl, origin)
        val path = runCatching { URI(abs).path.orEmpty() }.getOrDefault(abs)
        val segments = path.split('/').filter { it.isNotBlank() }
        val movieSegment = when {
            segments.isEmpty() -> ""
            segments[0].startsWith("xem-phim-", ignoreCase = true) -> {
                segments[0].removePrefix("xem-phim-")
                    .removeSuffix(".html")
                    .replace(Regex("""-sv\d+$""", RegexOption.IGNORE_CASE), "")
                    .let { raw ->
                        if (segments.size == 1) raw.replace(Regex("""-tap-[^-]+$""", RegexOption.IGNORE_CASE), "")
                        else raw
                    }
            }
            else -> segments[0].removeSuffix(".html")
        }
        val slug = Hh3dCatalogDefaults.sanitizeId(movieSegment, fallback = extractSlugFromUrl(abs))
        val detailUrl = if (movieSegment.isNotBlank()) "$origin/$movieSegment" else abs.substringBefore("?")
        return slug to detailUrl
    }

    fun extractPostId(doc: Document, html: String): Int {
        val attrCandidates = listOf(
            doc.selectFirst("#bookmark3")?.attr("data-post_id"),
            doc.selectFirst("#bookmark4")?.attr("data-post_id"),
            doc.selectFirst(".info-movie-v2")?.attr("data-post-id"),
            doc.selectFirst("[data-post-id]")?.attr("data-post-id"),
            doc.selectFirst("[data-post_id]")?.attr("data-post_id")
        )
        attrCandidates.firstNotNullOfOrNull { it?.trim()?.toIntOrNull() }?.let { if (it > 0) return it }

        val bodyClass = doc.body()?.className().orEmpty()
        Regex("""postid-(\d+)""").find(bodyClass)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let { if (it > 0) return it }

        Regex(""""post_id"\s*:\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let { if (it > 0) return it }

        val shortlink = doc.selectFirst("link[rel=shortlink]")?.attr("href").orEmpty()
        Regex("""[?&]p=(\d+)""").find(shortlink)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let { if (it > 0) return it }

        return 0
    }

    fun extractHh3dPageMeta(html: String, baseUrl: String): Hh3dWebPageMeta {
        val doc = Jsoup.parse(html, baseUrl)
        val jsonMatch = Regex("""var\s+hh3dData\s*=\s*(\{.*?\})\s*;""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1)
        var loggedIn = false
        var restBase = "${Hh3dCatalogDefaults.normalizeOrigin(baseUrl)}/wp-json"
        var restNonce = ""
        if (!jsonMatch.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(jsonMatch)
                val loggedRaw = obj.opt("loggedIn")
                loggedIn = when (loggedRaw) {
                    is Boolean -> loggedRaw
                    is Number -> loggedRaw.toInt() == 1
                    is String -> loggedRaw.isNotBlank() && loggedRaw != "0" && !loggedRaw.equals("false", true)
                    else -> false
                }
                val rb = obj.optString("restBase").trim()
                if (rb.startsWith("http")) restBase = rb.trimEnd('/')
                restNonce = obj.optString("restNonce").trim()
            }
        }

        val usernameCandidates = listOf(
            doc.selectFirst(".hh3d-user-name, .user-name, .nav-user-name, .account-name, .profile-name, .hh3d-profile-name")?.text(),
            doc.selectFirst("#user-dropdown .username, .header-user .name, .user-menu__name")?.text(),
            doc.selectFirst(".nav-account img, .user-avatar img, .hh3d-user-avatar img")?.attr("alt"),
            doc.selectFirst(".hh3d-profile-card h2, .hh3d-profile-header h1, .hh3d-profile-header h2")?.text()
        )
        val username = usernameCandidates
            .mapNotNull { it?.trim()?.takeIf { s -> s.isNotBlank() && !s.equals("Tài khoản", true) && !s.equals("Đăng nhập", true) } }
            .firstOrNull()
            .orEmpty()

        val avatarUrl = listOf(
            doc.selectFirst(".nav-account img, .user-avatar img, .hh3d-user-avatar img, #user-dropdown img, .hh3d-profile-avatar img")
        ).firstNotNullOfOrNull { el -> resolveImageUrl(el, baseUrl).takeIf { it.isNotBlank() } }.orEmpty()

        val postId = extractPostId(doc, html)
        return Hh3dWebPageMeta(
            loggedIn = loggedIn,
            restBase = restBase,
            restNonce = restNonce,
            username = username,
            avatarUrl = avatarUrl,
            postId = postId
        )
    }

    fun parseWebHistoriesHtml(html: String, baseUrl: String): List<WatchHistoryEntity> {
        if (html.isBlank()) return emptyList()
        val origin = Hh3dCatalogDefaults.normalizeOrigin(baseUrl)
        val doc = Jsoup.parse(html, origin)
        val rows = doc.select("article.hh3d-history-row, .hh3d-history-row")
        if (rows.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        return rows.mapIndexedNotNull { index, row ->
            val historyId = row.attr("data-history-id").trim()
            val postId = row.attr("data-post-id").trim().toIntOrNull()
                ?: row.attr("data-post_id").trim().toIntOrNull()
                ?: 0

            val linkEl = row.selectFirst("a.hh3d-history-row__resume[href], a.hh3d-history-row__thumb[href], a.hh3d-history-row__title[href]")
                ?: return@mapIndexedNotNull null
            val rawHref = linkEl.attr("href").trim()
            if (rawHref.isBlank()) return@mapIndexedNotNull null
            val absLink = resolveAbsoluteUrl(rawHref, origin)

            val tMatch = Regex("""[?&]t=(\d+)s?""", RegexOption.IGNORE_CASE).find(absLink)
            val urlResumeMs = (tMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L) * 1000L
            val cleanEpisodeUrl = absLink
                .replace(Regex("""([?&])t=\d+s?""", RegexOption.IGNORE_CASE), "$1")
                .replace("?&", "?")
                .trimEnd('?', '&')

            val (movieSlug, detailUrl) = deriveMovieSlugAndDetailUrl(cleanEpisodeUrl, origin)
            val title = row.selectFirst(".hh3d-history-row__title")?.text()?.trim()
                ?: linkEl.attr("title").trim()
            if (title.isBlank()) return@mapIndexedNotNull null

            val posterUrl = resolveImageUrl(row.selectFirst(".hh3d-history-row__thumb img"), origin)
            val epLabel = row.selectFirst(".hh3d-history-row__ep")?.text()?.trim()
                ?.ifBlank { "Tập 1" } ?: "Tập 1"
            val epSlug = extractEpisodeSlugFromUrl(cleanEpisodeUrl)
            val epNum = Regex("""(\d+)""").find(epLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: Regex("""(\d+)""").find(epSlug)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: 1

            val durationText = row.selectFirst(".hh3d-history-row__duration")?.text()?.trim().orEmpty()
            var (posMs, durMs) = parseDurationPair(durationText)
            if (urlResumeMs > posMs) {
                posMs = urlResumeMs
            }

            val stylePct = Regex("""width\s*:\s*(\d+(?:\.\d+)?)%""", RegexOption.IGNORE_CASE)
                .find(row.selectFirst(".hh3d-history-row__progress-fill")?.attr("style").orEmpty())
                ?.groupValues?.getOrNull(1)?.toFloatOrNull()
            if (durMs <= 0L && stylePct != null && stylePct > 0f) {
                durMs = 100_000L
                posMs = ((stylePct.coerceIn(0f, 100f) / 100f) * durMs).toLong()
            }
            if (posMs > durMs && durMs > 0L) {
                posMs = durMs
            }
            val completed = durMs > 0L && posMs >= (durMs * 0.95).toLong()
            val svIdx = extractServerIndexFromUrl(cleanEpisodeUrl, 1)
            val ts = Timestamp(Date(now - index * 1000L))

            WatchHistoryEntity(
                id = movieSlug,
                slug = movieSlug,
                title = title,
                posterUrl = posterUrl,
                detailUrl = detailUrl,
                episodeSlug = epSlug,
                episodeLabel = epLabel,
                episodeUrl = cleanEpisodeUrl,
                episodeIndex = epNum,
                positionMs = posMs,
                durationMs = durMs,
                serverName = "Server $svIdx",
                completed = completed,
                postId = postId,
                webHistoryId = historyId,
                createdAt = ts,
                updatedAt = ts
            )
        }.distinctBy { it.slug }
    }

    fun parseWebFollowsHtml(html: String, baseUrl: String): List<BookmarkEntity> {
        if (html.isBlank()) return emptyList()
        val origin = Hh3dCatalogDefaults.normalizeOrigin(baseUrl)
        val doc = Jsoup.parse(html, origin)
        val cards = doc.select("article.hh3d-follow-card, .hh3d-follow-card")
        if (cards.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        return cards.mapIndexedNotNull { index, card ->
            val postId = card.attr("data-id").trim().toIntOrNull()
                ?: card.selectFirst(".btn-remove-follow")?.attr("data-id")?.trim()?.toIntOrNull()
                ?: 0
            val linkEl = card.selectFirst(".hh3d-follow-card__title a[href], a.hh3d-follow-card__thumb[href]")
                ?: return@mapIndexedNotNull null
            val absLink = resolveAbsoluteUrl(linkEl.attr("href"), origin)
            if (absLink.isBlank()) return@mapIndexedNotNull null
            val (slug, detailUrl) = deriveMovieSlugAndDetailUrl(absLink, origin)
            val title = card.selectFirst(".hh3d-follow-card__title a, .hh3d-follow-card__title")?.text()?.trim()
                ?: linkEl.attr("title").trim()
            if (title.isBlank()) return@mapIndexedNotNull null
            val posterUrl = resolveImageUrl(card.selectFirst(".hh3d-follow-card__thumb img"), origin)
            val latestEp = card.selectFirst(".hh3d-follow-card__ep")?.text()?.trim().orEmpty()
            val ts = Timestamp(Date(now - index * 1000L))

            BookmarkEntity(
                id = slug,
                slug = slug,
                title = title,
                posterUrl = posterUrl,
                detailUrl = detailUrl,
                latestEpisode = latestEp,
                audioType = "Vietsub",
                sourceDomain = origin,
                postId = postId,
                createdAt = ts,
                updatedAt = ts
            )
        }.distinctBy { it.slug }
    }

    private fun parseDurationPair(raw: String): Pair<Long, Long> {
        if (!raw.contains('/')) return 0L to 0L
        val parts = raw.split('/')
        if (parts.size < 2) return 0L to 0L
        val pos = parseVietnameseTimeToMs(parts[0])
        val dur = parseVietnameseTimeToMs(parts[1])
        return pos to dur
    }

    private fun parseVietnameseTimeToMs(raw: String): Long {
        val text = raw.trim().lowercase()
        if (text.isBlank()) return 0L
        if (text.contains(':')) {
            val segs = text.replace(Regex("[^0-9:]"), "").split(':').mapNotNull { it.toLongOrNull() }
            return when (segs.size) {
                3 -> (segs[0] * 3600 + segs[1] * 60 + segs[2]) * 1000L
                2 -> (segs[0] * 60 + segs[1]) * 1000L
                1 -> segs[0] * 1000L
                else -> 0L
            }
        }
        var totalSeconds = 0L
        val hours = Regex("""(\d+)\s*(?:h|giờ)""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val mins = Regex("""(\d+)\s*(?:p|m|phút)""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val secs = Regex("""(\d+)\s*(?:s|giây)""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        totalSeconds += hours * 3600L + mins * 60L + secs
        if (totalSeconds == 0L) {
            Regex("""^(\d+)$""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
                totalSeconds = it
            }
        }
        return totalSeconds * 1000L
    }
}
