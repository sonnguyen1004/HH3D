package com.example.data.model

data class MovieCard(
    val slug: String,
    val title: String,
    val originalTitle: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val detailUrl: String,
    val latestEpisodeLabel: String = "",
    val qualityBadge: String = "HD",
    val audioType: String = "Vietsub",
    val status: String = "",
    val rating: String = "",
    val viewCountLabel: String = "",
    val airTime: String = "",
    val rankPosition: Int = 0,
    val postId: Int = 0
)

data class EpisodeItem(
    val slug: String,
    val label: String,
    val episodeNumber: Int,
    val watchUrl: String,
    val serverIndex: Int = 1
)

data class EpisodeServer(
    val serverName: String,
    val audioType: String = "Vietsub",
    val episodes: List<EpisodeItem>
)

data class GenreTag(
    val name: String,
    val slug: String,
    val url: String = ""
)

data class MovieDetail(
    val slug: String,
    val title: String,
    val originalTitle: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val detailUrl: String,
    val synopsis: String = "",
    val year: String = "",
    val duration: String = "",
    val status: String = "",
    val latestEpisodeLabel: String = "",
    val qualityBadge: String = "HD",
    val audioType: String = "Vietsub",
    val rating: String = "",
    val country: String = "Trung Quốc",
    val genres: List<GenreTag> = emptyList(),
    val servers: List<EpisodeServer> = emptyList(),
    val relatedMovies: List<MovieCard> = emptyList(),
    val postId: Int = 0
)

data class HomeFeed(
    val domainUrl: String,
    val bannerMovies: List<MovieCard>,
    val latestUpdates: List<MovieCard>,
    val ongoingMovies: List<MovieCard>,
    val completedMovies: List<MovieCard>,
    val topMovies: List<MovieCard>
)

sealed interface ResolvedStream {
    data class DirectVideo(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val mimeType: String? = null,
        val sourcePageUrl: String = ""
    ) : ResolvedStream

    data class EmbedWebView(
        val embedUrl: String,
        val referer: String = "",
        val allowedHosts: Set<String> = emptySet(),
        val htmlSnippet: String? = null
    ) : ResolvedStream
}

data class DomainCheckResult(
    val url: String,
    val reachable: Boolean,
    val latencyMs: Long = -1L,
    val statusCode: Int = 0,
    val resolvedUrl: String? = null,
    /** The page carries the marks of the site theme this app knows how to read. */
    val looksLikeSource: Boolean = false,
    val message: String = ""
)

enum class ScheduleDay(val key: String, val label: String, val shortLabel: String, val calendarDay: Int) {
    SUNDAY("chu-nhat", "Chủ Nhật", "CN", java.util.Calendar.SUNDAY),
    MONDAY("thu-hai", "Thứ Hai", "T2", java.util.Calendar.MONDAY),
    TUESDAY("thu-ba", "Thứ Ba", "T3", java.util.Calendar.TUESDAY),
    WEDNESDAY("thu-tu", "Thứ Tư", "T4", java.util.Calendar.WEDNESDAY),
    THURSDAY("thu-nam", "Thứ Năm", "T5", java.util.Calendar.THURSDAY),
    FRIDAY("thu-sau", "Thứ Sáu", "T6", java.util.Calendar.FRIDAY),
    SATURDAY("thu-bay", "Thứ Bảy", "T7", java.util.Calendar.SATURDAY);

    companion object {
        fun today(): ScheduleDay {
            val todayCal = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
            return entries.firstOrNull { it.calendarDay == todayCal } ?: SUNDAY
        }
    }
}

enum class RankPeriod(val label: String, val slug: String) {
    DAY("Ngày", "day"),
    WEEK("Tuần", "week"),
    MONTH("Tháng", "month"),
    YEAR("Năm", "year")
}

enum class PlayerMode(val label: String) {
    AUTO("Tự động"),
    EXOPLAYER("ExoPlayer"),
    WEBVIEW("WebView");

    companion object {
        fun fromRaw(raw: String?): PlayerMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val causeHint: String = "") : UiState<Nothing>
}

object Hh3dCatalogDefaults {
    const val DEFAULT_DOMAIN = "https://hoathinh3d.si"

    val defaultGenres = listOf(
        GenreTag("Huyền Huyễn", "huyen-huyen"),
        GenreTag("Tiên Hiệp", "tien-hiep"),
        GenreTag("Trùng Sinh", "trung-sinh"),
        GenreTag("Xuyên Không", "xuyen-khong"),
        GenreTag("Cổ Trang", "co-trang"),
        GenreTag("Kiếm Hiệp", "kiem-hiep"),
        GenreTag("Hài Hước", "hai-huoc"),
        GenreTag("Hiện Đại", "hien-dai")
    )

    val statusFilters = listOf(
        GenreTag("Tất cả", "all"),
        GenreTag("Đang chiếu", "phim-dang-chieu"),
        GenreTag("Hoàn thành", "phim-hoan-thanh"),
        GenreTag("Phim lẻ", "phim-hoat-hinh-3d-le"),
        GenreTag("Đánh giá cao", "hh3d-danh-gia-cao")
    )

    fun sanitizeId(raw: String, fallback: String = "item"): String {
        val cleaned = raw
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(120)
        return cleaned.ifBlank { fallback }
    }

    fun normalizeOrigin(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isBlank()) return DEFAULT_DOMAIN
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = java.net.URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: "https"
            val host = uri.host ?: return withScheme
            val portPart = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$scheme://$host$portPart"
        }.getOrDefault(withScheme)
    }
}

object EpisodeOrderHelper {
    fun isDescending(episodes: List<EpisodeItem>): Boolean {
        if (episodes.size < 2) return false
        val firstNum = episodes.firstOrNull { it.episodeNumber > 0 }?.episodeNumber ?: return false
        val lastNum = episodes.lastOrNull { it.episodeNumber > 0 }?.episodeNumber ?: return false
        if (firstNum != lastNum) return firstNum > lastNum
        val numbered = episodes.filter { it.episodeNumber > 0 }
        if (numbered.size >= 2) {
            var descPairs = 0
            var ascPairs = 0
            for (i in 0 until numbered.size - 1) {
                val a = numbered[i].episodeNumber
                val b = numbered[i + 1].episodeNumber
                if (a > b) descPairs++ else if (a < b) ascPairs++
            }
            return descPairs > ascPairs
        }
        return false
    }

    fun chronological(episodes: List<EpisodeItem>): List<EpisodeItem> =
        if (isDescending(episodes)) episodes.reversed() else episodes

    fun newestFirst(episodes: List<EpisodeItem>): List<EpisodeItem> =
        if (isDescending(episodes)) episodes else episodes.reversed()
}

