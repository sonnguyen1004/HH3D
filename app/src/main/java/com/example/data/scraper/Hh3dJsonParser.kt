package com.example.data.scraper

import com.example.data.model.MovieCard
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * Parsers for the real REST JSON endpoints discovered on hoathinh3d.si:
 * - /wp-json/halim/v1/latest-updates?page=N&per_page=20
 * - /wp-json/halim/v1/trending-suggestions
 * - /wp-json/halim/v1/ongoing
 * - /wp-json/halim/v1/completed
 * - /wp-json/halim/v1/top-rated
 * - /wp-json/halim/v1/bxh-hh3d?type=day|week|month|year
 * - /wp-json/halim/v1/search?search=QUERY
 * - /wp-json/movie-schedule/v1/daily?day=chu-nhat|thu-hai|...
 */
object Hh3dJsonParser {

    fun parseLatestUpdates(jsonText: String, baseUrl: String): List<MovieCard> {
        return runCatching {
            val root = JSONObject(jsonText)
            val itemsHtml = root.optString("items_html")
            if (itemsHtml.isBlank()) return emptyList()
            Hh3dParser.parseMovieGrid(itemsHtml, baseUrl)
        }.getOrDefault(emptyList())
    }

    fun parseTrendingSuggestions(jsonText: String, baseUrl: String): List<MovieCard> {
        return runCatching {
            val trimmed = jsonText.trim()
            val arr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val permalink = obj.optString("permalink").trim()
                    val title = obj.optString("title").trim()
                    if (permalink.isBlank() || title.isBlank()) continue
                    val ratingVal = obj.optDouble("rating", obj.optDouble("average_rating", 0.0))
                    val ratingStr = if (ratingVal > 0.0) formatRating(ratingVal) else ""
                    add(
                        MovieCard(
                            slug = Hh3dParser.extractSlugFromUrl(permalink),
                            title = title,
                            originalTitle = obj.optString("original_title").trim(),
                            posterUrl = obj.optString("poster_url").trim(),
                            bannerUrl = obj.optString("poster_url").trim(),
                            detailUrl = permalink,
                            rating = ratingStr,
                            qualityBadge = "HD",
                            audioType = "Vietsub",
                            rankPosition = i + 1
                        )
                    )
                }
            }.distinctBy { it.slug }
        }.getOrDefault(emptyList())
    }

    fun parseMovieItemsResponse(jsonText: String, statusHint: String = ""): List<MovieCard> {
        return runCatching {
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("items") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val permalink = obj.optString("permalink").trim()
                    val title = obj.optString("title").trim()
                    if (permalink.isBlank() || title.isBlank()) continue
                    val ratingVal = obj.optDouble("average_rating", obj.optDouble("rating", 0.0))
                    val ratingStr = if (ratingVal > 0.0) formatRating(ratingVal) else ""
                    val ratingCount = obj.optInt("rating_count", 0)
                    val scheduleText = obj.optString("schedule_text").trim()
                    val updatedAt = obj.optString("updated_at").trim()
                    val latestEp = obj.optString("latest_episode").trim()
                        .ifBlank { if (statusHint.contains("Hoàn thành", true)) "Full" else "" }
                    val rank = obj.optInt("rank", 0)
                    add(
                        MovieCard(
                            slug = Hh3dParser.extractSlugFromUrl(permalink),
                            title = title,
                            originalTitle = obj.optString("original_title").trim(),
                            posterUrl = obj.optString("poster_url").trim(),
                            bannerUrl = obj.optString("poster_url").trim(),
                            detailUrl = permalink,
                            latestEpisodeLabel = latestEp,
                            qualityBadge = "HD",
                            audioType = "Vietsub",
                            status = statusHint,
                            rating = ratingStr,
                            viewCountLabel = if (ratingCount > 0) "$ratingCount lượt" else "",
                            airTime = scheduleText.ifBlank { updatedAt },
                            rankPosition = rank
                        )
                    )
                }
            }.distinctBy { it.slug }
        }.getOrDefault(emptyList())
    }

    fun parseScheduleDay(jsonText: String): List<MovieCard> {
        return runCatching {
            val root = JSONObject(jsonText)
            val result = mutableListOf<MovieCard>()

            val early = root.optJSONArray("early_movies") ?: JSONArray()
            for (i in 0 until early.length()) {
                val obj = early.optJSONObject(i) ?: continue
                parseScheduleMovie(obj, isEarly = true)?.let { result.add(it) }
            }

            val regular = root.optJSONArray("regular_movies") ?: JSONArray()
            for (i in 0 until regular.length()) {
                val obj = regular.optJSONObject(i) ?: continue
                parseScheduleMovie(obj, isEarly = false)?.let { result.add(it) }
            }

            result.distinctBy { it.slug }
        }.getOrDefault(emptyList())
    }

    private fun parseScheduleMovie(obj: JSONObject, isEarly: Boolean): MovieCard? {
        val permalink = obj.optString("permalink").trim()
        val title = obj.optString("title").trim()
        if (permalink.isBlank() || title.isBlank()) return null
        val poster = obj.optString("thumbnail").trim()
            .replace("?w=200", "?w=300")
        val rawEp = obj.optString("latest_episode").trim()
        val epLabel = if (rawEp.matches(Regex("""\d+(\s*[-–]\s*\d+)?"""))) "Tập $rawEp" else rawEp
        val earlyTime = obj.optString("early_screening_time").trim()
        val updatedAt = obj.optString("updated_at").trim()
        val airLabel = when {
            isEarly && earlyTime.isNotBlank() -> "Chiếu sớm • $earlyTime"
            isEarly -> "Chiếu sớm"
            updatedAt.isNotBlank() -> updatedAt
            else -> ""
        }
        return MovieCard(
            slug = Hh3dParser.extractSlugFromUrl(permalink),
            title = title,
            posterUrl = poster,
            bannerUrl = poster,
            detailUrl = permalink,
            latestEpisodeLabel = epLabel,
            qualityBadge = "HD",
            audioType = "Vietsub",
            status = if (isEarly) "Chiếu sớm" else "Lịch chiếu",
            airTime = airLabel
        )
    }

    fun parseRankingsResponse(jsonText: String, baseUrl: String): List<MovieCard> {
        return runCatching {
            val root = JSONObject(jsonText)
            val html = root.optString("html")
            if (html.isBlank()) return emptyList()
            Hh3dParser.parseTop10Cards(html, baseUrl)
        }.getOrDefault(emptyList())
    }

    fun parseLiveSearchHtml(html: String, baseUrl: String): List<MovieCard> {
        val doc = Jsoup.parse(html, baseUrl)
        val items = doc.select("li.exact_result a[href], .hh3d-live-item")
        return items.mapNotNull { node ->
            val link = if (node.tagName() == "a") node else node.closest("a") ?: return@mapNotNull null
            val href = link.absUrl("href").ifBlank { link.attr("href") }
            if (href.isBlank() || href.startsWith("javascript:")) return@mapNotNull null
            val title = node.selectFirst(".label")?.text()?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val orig = node.selectFirst(".enName")?.text()?.trim().orEmpty()
            val img = node.selectFirst("img")?.let {
                it.attr("src").ifBlank { it.attr("data-src") }
            }.orEmpty()
            val rate = node.selectFirst(".hh3d-live-rate")?.text()?.replace(Regex("[^0-9.]"), "")?.trim().orEmpty()
            val ep = node.selectFirst(".hh3d-live-ep, .episode")?.text()?.trim().orEmpty()
            MovieCard(
                slug = Hh3dParser.extractSlugFromUrl(href),
                title = title,
                originalTitle = orig,
                posterUrl = img,
                bannerUrl = img,
                detailUrl = href,
                latestEpisodeLabel = ep,
                rating = rate,
                qualityBadge = "HD",
                audioType = "Vietsub"
            )
        }.distinctBy { it.slug }
    }

    private fun formatRating(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}
