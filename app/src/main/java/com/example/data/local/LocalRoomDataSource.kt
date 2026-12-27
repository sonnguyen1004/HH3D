package com.example.data.local

import android.content.Context
import com.example.data.UserDataSource
import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Date

class LocalRoomDataSource(
    private val db: Hh3dLocalDatabase,
    private val prefsStore: LocalPrefsStore
) : UserDataSource {

    constructor(context: Context, prefsStore: LocalPrefsStore) : this(
        Hh3dLocalDatabase.getInstance(context),
        prefsStore
    )

    private val bookmarkDao = db.bookmarkDao()
    private val historyDao = db.historyDao()
    private val domainDao = db.domainDao()

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> =
        bookmarkDao.observeAll().map { rows ->
            rows.map { it.toEntity() }
        }

    override suspend fun toggleBookmark(
        movie: MovieCard,
        sourceDomain: String,
        currentlyBookmarked: Boolean
    ): Result<Boolean> {
        val slug = Hh3dCatalogDefaults.sanitizeId(movie.slug)
        return try {
            if (currentlyBookmarked) {
                bookmarkDao.deleteBySlug(slug)
                Result.success(false)
            } else {
                val now = System.currentTimeMillis()
                val existing = bookmarkDao.getBySlug(slug)
                bookmarkDao.upsert(
                    LocalBookmarkRow(
                        slug = slug,
                        title = movie.title.take(200).ifBlank { "Phim 3D" },
                        posterUrl = safeUrl(movie.posterUrl, 1000),
                        detailUrl = safeUrl(movie.detailUrl, 1000),
                        latestEpisode = movie.latestEpisodeLabel.take(80),
                        audioType = movie.audioType.take(40),
                        sourceDomain = sourceDomain.take(200),
                        createdAtMs = existing?.createdAtMs ?: now,
                        updatedAtMs = now
                    )
                )
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeBookmark(slugRaw: String): Result<Unit> {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        return try {
            bookmarkDao.deleteBySlug(slug)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeHistory(): Flow<List<WatchHistoryEntity>> =
        historyDao.observeAll().map { rows ->
            rows.map { it.toEntity() }
        }

    override suspend fun saveWatchProgress(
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
        preserveExistingProgressIfSameEpisode: Boolean
    ): Result<Unit> {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        return try {
            val now = System.currentTimeMillis()
            val existing = historyDao.getBySlug(slug)
            val safeIdx = episodeIndex.coerceIn(0, 10000)
            val safeEpSlug = episodeSlug.take(160).ifBlank { "tap-${safeIdx + 1}" }
            val safePos = positionMs.coerceIn(0L, 86400000L)
            val safeDur = durationMs.coerceIn(0L, 86400000L)
            val keepOld = preserveExistingProgressIfSameEpisode &&
                existing != null &&
                existing.episodeSlug == safeEpSlug &&
                safePos == 0L &&
                safeDur == 0L &&
                !completed
            historyDao.upsert(
                LocalHistoryRow(
                    slug = slug,
                    title = title.take(200).ifBlank { "Phim 3D" },
                    posterUrl = safeUrl(posterUrl, 1000),
                    detailUrl = safeUrl(detailUrl, 1000),
                    episodeSlug = safeEpSlug,
                    episodeLabel = episodeLabel.take(80).ifBlank { "Tập ${safeIdx + 1}" },
                    episodeUrl = safeUrl(episodeUrl, 1000),
                    episodeIndex = safeIdx,
                    positionMs = if (keepOld) existing!!.positionMs else safePos,
                    durationMs = if (keepOld) existing!!.durationMs else safeDur,
                    serverName = serverName.take(80),
                    completed = if (keepOld) existing!!.completed else completed,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeHistoryItem(slugRaw: String): Result<Unit> {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        return try {
            historyDao.deleteBySlug(slug)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearAllHistory(): Result<Unit> {
        return try {
            historyDao.clearAll()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeDomains(): Flow<List<DomainMirrorEntity>> =
        domainDao.observeAll().map { rows ->
            rows.map { it.toEntity() }.sortedWith(
                compareByDescending<DomainMirrorEntity> { it.resolverLink }
                    .thenBy { it.name.lowercase() }
            )
        }

    override suspend fun ensureDefaultDomains(): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                LocalDomainRow(
                    id = "bitly_hh3d",
                    name = "Link tự động (bit.ly/hh3d)",
                    baseUrl = Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK,
                    resolverLink = true,
                    enabled = true,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            for (row in defaults) {
                if (domainDao.getById(row.id) == null) {
                    domainDao.upsert(row)
                }
            }
            // Remove deprecated hoathinh3d.ee mirror if it existed previously
            domainDao.deleteById("hh3d_ee")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun upsertDomainMirror(
        name: String,
        rawUrl: String,
        resolverLink: Boolean
    ): Result<Unit> {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(rawUrl)
        val fullUrl = if (resolverLink) {
            rawUrl.trim().ifBlank { Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK }
        } else {
            normalized
        }
        val docId = Hh3dCatalogDefaults.sanitizeId(
            fullUrl.removePrefix("https://").removePrefix("http://")
        )
        return try {
            require(fullUrl.startsWith("https://") || fullUrl.startsWith("http://")) {
                "Tên miền phải bắt đầu bằng https:// hoặc http://"
            }
            val now = System.currentTimeMillis()
            val existing = domainDao.getById(docId)
            val safeName = name.trim().take(80).ifBlank {
                fullUrl.removePrefix("https://").removePrefix("http://")
            }
            domainDao.upsert(
                LocalDomainRow(
                    id = docId,
                    name = safeName,
                    baseUrl = fullUrl.take(250),
                    resolverLink = resolverLink,
                    enabled = true,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteDomainMirror(docIdRaw: String): Result<Unit> {
        val docId = Hh3dCatalogDefaults.sanitizeId(docIdRaw)
        return try {
            domainDao.deleteById(docId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observePreferences(): Flow<UserPreferencesEntity> =
        prefsStore.preferencesFlow

    override suspend fun savePreferences(prefs: UserPreferencesEntity): Result<Unit> {
        return try {
            prefsStore.savePreferencesEntity(prefs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateActiveDomain(domainUrl: String): Result<Unit> {
        return try {
            prefsStore.setActiveDomain(domainUrl)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readAllBookmarksOnce(): List<BookmarkEntity> =
        bookmarkDao.observeAll().first().map { it.toEntity() }

    suspend fun readAllHistoryOnce(): List<WatchHistoryEntity> =
        historyDao.observeAll().first().map { it.toEntity() }

    suspend fun importBackupData(
        historyItems: List<WatchHistoryEntity>,
        bookmarkItems: List<BookmarkEntity>
    ): Result<Pair<Int, Int>> = try {
        var importedHistory = 0
        var importedBookmarks = 0

        historyItems.forEach { item ->
            val slug = Hh3dCatalogDefaults.sanitizeId(item.slug)
            if (slug.isNotBlank()) {
                val existing = historyDao.getBySlug(slug)
                val incomingUpdatedMs = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                val incomingCreatedMs = item.createdAt?.toDate()?.time ?: incomingUpdatedMs
                val shouldWrite = existing == null ||
                    incomingUpdatedMs > existing.updatedAtMs ||
                    (item.episodeSlug == existing.episodeSlug && item.positionMs > existing.positionMs)
                if (shouldWrite) {
                    val safeIdx = item.episodeIndex.coerceIn(0, 10000)
                    historyDao.upsert(
                        LocalHistoryRow(
                            slug = slug,
                            title = item.title.take(200).ifBlank { "Phim 3D" },
                            posterUrl = safeUrl(item.posterUrl, 1000),
                            detailUrl = safeUrl(item.detailUrl, 1000),
                            episodeSlug = item.episodeSlug.take(160).ifBlank { "tap-${safeIdx + 1}" },
                            episodeLabel = item.episodeLabel.take(80).ifBlank { "Tập ${safeIdx + 1}" },
                            episodeUrl = safeUrl(item.episodeUrl, 1000),
                            episodeIndex = safeIdx,
                            positionMs = item.positionMs.coerceIn(0L, 86400000L),
                            durationMs = item.durationMs.coerceIn(0L, 86400000L),
                            serverName = item.serverName.take(80),
                            completed = item.completed,
                            createdAtMs = existing?.createdAtMs ?: incomingCreatedMs,
                            updatedAtMs = incomingUpdatedMs
                        )
                    )
                    importedHistory++
                }
            }
        }

        bookmarkItems.forEach { bm ->
            val slug = Hh3dCatalogDefaults.sanitizeId(bm.slug)
            if (slug.isNotBlank()) {
                val existing = bookmarkDao.getBySlug(slug)
                val incomingUpdatedMs = bm.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                val incomingCreatedMs = bm.createdAt?.toDate()?.time ?: incomingUpdatedMs
                if (existing == null || incomingUpdatedMs >= existing.updatedAtMs) {
                    bookmarkDao.upsert(
                        LocalBookmarkRow(
                            slug = slug,
                            title = bm.title.take(200).ifBlank { "Phim 3D" },
                            posterUrl = safeUrl(bm.posterUrl, 1000),
                            detailUrl = safeUrl(bm.detailUrl, 1000),
                            latestEpisode = bm.latestEpisode.take(80),
                            audioType = bm.audioType.take(40),
                            sourceDomain = bm.sourceDomain.take(200),
                            createdAtMs = existing?.createdAtMs ?: incomingCreatedMs,
                            updatedAtMs = incomingUpdatedMs
                        )
                    )
                    importedBookmarks++
                }
            }
        }

        Result.success(importedHistory to importedBookmarks)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun LocalBookmarkRow.toEntity(): BookmarkEntity = BookmarkEntity(
        id = slug,
        slug = slug,
        title = title,
        posterUrl = posterUrl,
        detailUrl = detailUrl,
        latestEpisode = latestEpisode,
        audioType = audioType,
        sourceDomain = sourceDomain,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    private fun LocalHistoryRow.toEntity(): WatchHistoryEntity = WatchHistoryEntity(
        id = slug,
        slug = slug,
        title = title,
        posterUrl = posterUrl,
        detailUrl = detailUrl,
        episodeSlug = episodeSlug,
        episodeLabel = episodeLabel,
        episodeUrl = episodeUrl,
        episodeIndex = episodeIndex,
        positionMs = positionMs,
        durationMs = durationMs,
        serverName = serverName,
        completed = completed,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    private fun LocalDomainRow.toEntity(): DomainMirrorEntity = DomainMirrorEntity(
        id = id,
        name = name,
        baseUrl = baseUrl,
        resolverLink = resolverLink,
        enabled = enabled,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    private fun safeUrl(url: String, maxLen: Int): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed.take(maxLen)
        } else {
            ""
        }
    }
}
