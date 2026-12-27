package com.example.data.scraper

import com.example.data.model.MovieCard

enum class LoadMoreState { IDLE, LOADING, FAILED, END }

/** Collects one list page by page. The end is a page that brings no Phim the list does not have yet. */
class MoviePager(private val fetchPage: suspend (page: Int) -> Result<List<MovieCard>>) {

    private var lastPage = 0

    var movies: List<MovieCard> = emptyList()
        private set
    var reachedEnd = false
        private set

    /** Loads the next page. After a failure the same page is asked for again. */
    suspend fun loadNext(): Result<List<MovieCard>> {
        if (reachedEnd) return Result.success(movies)
        return fetchPage(lastPage + 1).map { page ->
            lastPage++
            val merged = (movies + page).distinctBy { it.slug }
            reachedEnd = merged.size == movies.size
            movies = merged
            movies
        }
    }
}
