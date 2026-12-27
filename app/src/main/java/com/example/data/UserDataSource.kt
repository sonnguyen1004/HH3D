package com.example.data

import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.MovieCard
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

interface UserDataSource {
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    suspend fun toggleBookmark(
        movie: MovieCard,
        sourceDomain: String,
        currentlyBookmarked: Boolean
    ): Result<Boolean>

    suspend fun removeBookmark(slugRaw: String): Result<Unit>

    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    suspend fun saveWatchProgress(
        slugRaw: String,
        title: String,
        posterUrl: String,
        detailUrl: String,
        episodeSlug: String,
        episodeLabel: String,
        episodeUrl: String,
        episodeIndex: Int,
        positionMs: Long,
        durationMs: Long,
        serverName: String,
        completed: Boolean,
        preserveExistingProgressIfSameEpisode: Boolean = false
    ): Result<Unit>

    suspend fun removeHistoryItem(slugRaw: String): Result<Unit>

    suspend fun clearAllHistory(): Result<Unit>

    fun observeDomains(): Flow<List<DomainMirrorEntity>>

    suspend fun ensureDefaultDomains(): Result<Unit>

    suspend fun upsertDomainMirror(
        name: String,
        rawUrl: String,
        resolverLink: Boolean = false
    ): Result<Unit>

    suspend fun deleteDomainMirror(docIdRaw: String): Result<Unit>

    fun observePreferences(): Flow<UserPreferencesEntity>

    suspend fun savePreferences(prefs: UserPreferencesEntity): Result<Unit>

    suspend fun updateActiveDomain(domainUrl: String): Result<Unit>
}
