package com.example.data

import com.example.data.model.MovieCard
import com.example.data.scraper.MoviePager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MoviePagerTest {

    private fun page(vararg slugs: String) =
        Result.success(slugs.map { MovieCard(slug = it, title = it, detailUrl = "https://source.test/$it") })

    @Test
    fun `pages are joined without repeats until one brings nothing new`() = runBlocking {
        val asked = mutableListOf<Int>()
        val pager = MoviePager { asked += it; if (it == 1) page("a", "b") else page("b", "c") }

        pager.loadNext()
        pager.loadNext()
        assertEquals(listOf("a", "b", "c"), pager.movies.map { it.slug })
        assertFalse(pager.reachedEnd)

        pager.loadNext()
        assertTrue(pager.reachedEnd)
        pager.loadNext()
        assertEquals(listOf(1, 2, 3), asked)
    }

    @Test
    fun `a failed page keeps the list and is asked for again`() = runBlocking {
        var online = true
        val pager = MoviePager { if (online) page("p$it") else Result.failure(IOException("offline")) }
        pager.loadNext()
        online = false
        assertTrue(pager.loadNext().isFailure)
        assertEquals(1, pager.movies.size)
        online = true
        assertEquals(listOf("p1", "p2"), pager.loadNext().getOrThrow().map { it.slug })
    }
}
