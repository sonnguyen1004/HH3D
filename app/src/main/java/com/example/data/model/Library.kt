package com.example.data.model

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** One Phim in Theo dõi together with what is known about its Tập mới. */
data class FollowedMovie(
    val bookmark: BookmarkEntity,
    val latestEpisode: String,
    val newEpisodes: Int,
    val lastWatched: WatchHistoryEntity?
)

enum class LibrarySort(val label: String) {
    NEW_EPISODES("Tập mới trước"),
    LAST_WATCHED("Vừa xem"),
    FOLLOWED("Mới theo dõi"),
    TITLE("Tên A-Z")
}

object Library {

    /** The newest label seen for each Phim across the lists the app has already loaded. */
    fun latestEpisodes(cards: Iterable<MovieCard>): Map<String, String> {
        val latest = mutableMapOf<String, String>()
        cards.forEach { card ->
            val slug = Hh3dCatalogDefaults.sanitizeId(card.slug)
            val number = EpisodeLabels.lastNumber(card.latestEpisodeLabel)
            if (number > EpisodeLabels.lastNumber(latest[slug].orEmpty())) latest[slug] = card.latestEpisodeLabel
        }
        return latest
    }

    fun followed(
        bookmarks: List<BookmarkEntity>,
        history: List<WatchHistoryEntity>,
        latestEpisodes: Map<String, String>
    ): List<FollowedMovie> {
        val watchedBySlug = history.associateBy { it.slug }
        return bookmarks.map { bookmark ->
            val watched = watchedBySlug[bookmark.slug]
            val savedNumber = EpisodeLabels.lastNumber(bookmark.latestEpisode)
            val seenLabel = latestEpisodes[bookmark.slug].orEmpty()
            val latestLabel = if (EpisodeLabels.lastNumber(seenLabel) > savedNumber) seenLabel else bookmark.latestEpisode
            // A Phim never opened has no watched Tập to compare with: count from the day it was followed.
            val reached = if (watched == null) savedNumber else EpisodeLabels.lastNumber(watched.episodeLabel)
            val newest = EpisodeLabels.lastNumber(latestLabel)
            FollowedMovie(
                bookmark = bookmark,
                latestEpisode = latestLabel,
                newEpisodes = if (reached > 0) (newest - reached).coerceAtLeast(0) else 0,
                lastWatched = watched
            )
        }
    }

    fun arrange(movies: List<FollowedMovie>, query: String, sort: LibrarySort): List<FollowedMovie> {
        val found = movies.filter { matches(it.bookmark.title, query) }
        val watchedAt = { it: FollowedMovie -> it.lastWatched?.updatedAt?.toDate()?.time ?: 0L }
        return when (sort) {
            LibrarySort.NEW_EPISODES -> found.sortedByDescending { it.newEpisodes > 0 }
            LibrarySort.LAST_WATCHED -> found.sortedByDescending(watchedAt)
            LibrarySort.FOLLOWED -> found.sortedByDescending { it.bookmark.createdAt?.toDate()?.time ?: 0L }
            LibrarySort.TITLE -> {
                val collator = Collator.getInstance(Locale("vi", "VN"))
                found.sortedWith { a, b -> collator.compare(a.bookmark.title, b.bookmark.title) }
            }
        }
    }

    /** "than ky" finds "Mục Thần Ký". */
    fun matches(title: String, query: String): Boolean = plain(title).contains(plain(query))

    private fun plain(text: String): String =
        Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')
}
