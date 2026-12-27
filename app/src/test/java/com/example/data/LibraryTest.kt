package com.example.data

import com.example.data.model.BookmarkEntity
import com.example.data.model.EpisodeLabels
import com.example.data.model.Library
import com.example.data.model.LibrarySort
import com.example.data.model.MovieCard
import com.example.data.model.WatchHistoryEntity
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {

    private fun card(slug: String, episode: String) =
        MovieCard(slug = slug, title = slug, detailUrl = "https://source.test/$slug", latestEpisodeLabel = episode)

    private fun newEpisodes(saved: String, watched: String?, onSource: String): Int {
        val history = listOfNotNull(watched?.let { WatchHistoryEntity(slug = "a", episodeLabel = it) })
        val latest = Library.latestEpisodes(listOf(card("a", onSource)))
        return Library.followed(listOf(BookmarkEntity(slug = "a", latestEpisode = saved)), history, latest).single().newEpisodes
    }

    @Test
    fun `episode numbers are read from the labels the source uses`() {
        mapOf(
            "Tập 115" to 115, "115" to 115, "Tập 1 - 3" to 3, "Tập 26/52" to 26,
            "Tập 12 [4K]" to 12, "4K" to 0, "1080p" to 0, "Full" to 0, "" to 0
        ).forEach { (label, number) -> assertEquals(label, number, EpisodeLabels.lastNumber(label)) }
    }

    @Test
    fun `new episodes are the ones released after the last watched one`() {
        assertEquals(3, newEpisodes(saved = "Tập 100", watched = "112", onSource = "Tập 115"))
        assertEquals(0, newEpisodes(saved = "Tập 100", watched = "115", onSource = "Tập 115"))
        assertEquals(0, newEpisodes(saved = "Tập 1", watched = "Tập 1 - 3", onSource = "Tập 3"))
    }

    @Test
    fun `a Phim never opened counts from the day it was followed`() {
        assertEquals(1, newEpisodes(saved = "Tập 114", watched = null, onSource = "Tập 115"))
        assertEquals(0, newEpisodes(saved = "Tập 115", watched = null, onSource = "Tập 115"))
        assertEquals(0, newEpisodes(saved = "", watched = null, onSource = "Tập 115"))
    }

    @Test
    fun `an older list never hides a newer episode`() {
        val latest = Library.latestEpisodes(listOf(card("a", "Tập 9"), card("a", "Tập 10"), card("a", "Full")))
        assertEquals(mapOf("a" to "Tập 10"), latest)
    }

    @Test
    fun `search ignores accents and sorting follows the choice`() {
        fun saved(slug: String, title: String, followedAt: Long) =
            BookmarkEntity(slug = slug, title = title, latestEpisode = "Tập 5", createdAt = Timestamp(followedAt, 0))
        val watched = listOf(
            WatchHistoryEntity(slug = "b", episodeLabel = "Tập 4", updatedAt = Timestamp(10, 0)),
            WatchHistoryEntity(slug = "c", episodeLabel = "Tập 5", updatedAt = Timestamp(20, 0))
        )
        val movies = Library.followed(
            listOf(saved("a", "Đấu La Đại Lục", 3), saved("b", "Mục Thần Ký", 1), saved("c", "Ái Tình", 2)), watched, emptyMap()
        )
        fun order(sort: LibrarySort) = Library.arrange(movies, "", sort).joinToString("") { it.bookmark.slug }

        assertEquals("bac", order(LibrarySort.NEW_EPISODES))
        assertEquals("cba", order(LibrarySort.LAST_WATCHED))
        assertEquals("acb", order(LibrarySort.FOLLOWED))
        assertEquals("cab", order(LibrarySort.TITLE))
        assertEquals("Mục Thần Ký", Library.arrange(movies, "than ky", LibrarySort.TITLE).single().bookmark.title)
        assertTrue(Library.matches("Đấu La Đại Lục", "dau la"))
    }
}
