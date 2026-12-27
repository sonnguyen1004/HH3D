package com.example.data.alerts

import com.example.data.model.EpisodeLabels
import com.example.data.model.FollowedMovie

/** One notification: [count] Tập mới of [movie], the newest being number [newest]. */
data class NewEpisodeNotice(val movie: FollowedMovie, val newest: Int, val count: Int)

/** Decides what to announce so that no Tập is ever announced twice. */
object NewEpisodeNotices {

    data class Outcome(val notices: List<NewEpisodeNotice>, val announced: Map<String, Int>)

    /**
     * [announced] holds the newest Tập already dealt with per Phim, or null right after switching on:
     * that first check only takes note of what is out, so old Tập don't arrive all at once.
     */
    fun decide(followed: List<FollowedMovie>, announced: Map<String, Int>?): Outcome {
        val notices = mutableListOf<NewEpisodeNotice>()
        val next = mutableMapOf<String, Int>()
        followed.forEach { movie ->
            val slug = movie.bookmark.slug
            val newest = EpisodeLabels.lastNumber(movie.latestEpisode)
            val dealtWith = when {
                announced == null -> newest
                else -> announced[slug]
                    // Followed since the last check: count from the Tập that was newest at that moment.
                    ?: EpisodeLabels.lastNumber(movie.bookmark.latestEpisode).takeIf { it > 0 }
                    ?: newest
            }
            val watched = movie.lastWatched?.let { EpisodeLabels.lastNumber(it.episodeLabel) } ?: 0
            val from = maxOf(dealtWith, watched)
            if (newest > from) notices += NewEpisodeNotice(movie, newest, newest - from)
            next[slug] = maxOf(newest, dealtWith)
        }
        return Outcome(notices, next)
    }
}
