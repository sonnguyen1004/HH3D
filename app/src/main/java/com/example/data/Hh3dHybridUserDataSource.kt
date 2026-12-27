package com.example.data

import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dParser
import com.example.data.web.Hh3dWebSessionStore
import com.example.data.web.Hh3dWebSyncClient
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class Hh3dHybridUserDataSource(
    private val baseSource: UserDataSource,
    private val sessionStore: Hh3dWebSessionStore,
    private val webSyncClient: Hh3dWebSyncClient,
    private val prefsStore: LocalPrefsStore
) : UserDataSource {

    private val webBookmarks = MutableStateFlow<List<BookmarkEntity>?>(null)
    private val webHistory = MutableStateFlow<List<WatchHistoryEntity>?>(null)
    private val _webSyncStatusError = MutableStateFlow<String?>(null)
    val webSyncStatusError: StateFlow<String?> = _webSyncStatusError.asStateFlow()

    private val syncMutex = Mutex()
    private var lastSyncedSlugToServerTimeMs = 0L

    suspend fun refreshWebSync(force: Boolean = true): Result<Unit> = syncMutex.withLock {
        val session = sessionStore.getSession()
        if (!session.isConnected) {
            webBookmarks.value = null
            webHistory.value = null
            _webSyncStatusError.value = null
            return Result.success(Unit)
        }
        if (!force && webHistory.value != null && webBookmarks.value != null) {
            return Result.success(Unit)
        }
        webSyncClient.restoreSavedCookiesIfPresent()
        val histResult = webSyncClient.fetchWebHistories()
        val followResult = webSyncClient.fetchWebFollows()

        histResult.onSuccess { items ->
            items.forEach { if (it.postId > 0) webSyncClient.cachePostId(it.slug, it.postId) }
            webHistory.value = items
        }
        followResult.onSuccess { items ->
            items.forEach { if (it.postId > 0) webSyncClient.cachePostId(it.slug, it.postId) }
            webBookmarks.value = items
        }

        val firstErr = histResult.exceptionOrNull() ?: followResult.exceptionOrNull()
        if (firstErr != null) {
            _webSyncStatusError.value = firstErr.localizedMessage
            return Result.failure(firstErr)
        }
        _webSyncStatusError.value = null
        return Result.success(Unit)
    }

    fun resetWebCache() {
        webBookmarks.value = null
        webHistory.value = null
        _webSyncStatusError.value = null
    }

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> =
        sessionStore.sessionFlow.flatMapLatest { session ->
            if (!session.isConnected) {
                baseSource.observeBookmarks()
            } else {
                flow {
                    if (webBookmarks.value == null) {
                        val res = refreshWebSync(force = true)
                        if (res.isFailure && webBookmarks.value == null) {
                            throw res.exceptionOrNull()
                                ?: IllegalStateException("Không tải được danh sách theo dõi từ hoathinh3d.si.")
                        }
                    }
                    emitAll(webBookmarks.filterNotNull())
                }
            }
        }

    override suspend fun toggleBookmark(
        movie: MovieCard,
        sourceDomain: String,
        currentlyBookmarked: Boolean
    ): Result<Boolean> {
        val session = sessionStore.getSession()
        if (!session.isConnected) {
            return baseSource.toggleBookmark(movie, sourceDomain, currentlyBookmarked)
        }
        val slug = Hh3dCatalogDefaults.sanitizeId(movie.slug)
        val existingPostId = movie.postId.takeIf { it > 0 }
            ?: webBookmarks.value?.firstOrNull { it.slug == slug }?.postId
            ?: 0

        val res = webSyncClient.toggleWebFollow(
            movieSlug = slug,
            postIdHint = existingPostId,
            detailUrl = movie.detailUrl,
            follow = !currentlyBookmarked
        )
        return res.onSuccess { added ->
            val current = webBookmarks.value.orEmpty()
            webBookmarks.value = if (added) {
                val now = Timestamp(Date())
                val item = BookmarkEntity(
                    id = slug,
                    slug = slug,
                    title = movie.title,
                    posterUrl = movie.posterUrl,
                    detailUrl = movie.detailUrl,
                    latestEpisode = movie.latestEpisodeLabel,
                    audioType = movie.audioType.ifBlank { "Vietsub" },
                    sourceDomain = sourceDomain,
                    postId = existingPostId,
                    createdAt = now,
                    updatedAt = now
                )
                listOf(item) + current.filterNot { it.slug == slug }
            } else {
                current.filterNot { it.slug == slug }
            }
        }
    }

    override suspend fun removeBookmark(slugRaw: String): Result<Unit> {
        val session = sessionStore.getSession()
        if (!session.isConnected) {
            return baseSource.removeBookmark(slugRaw)
        }
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        val current = webBookmarks.value.orEmpty()
        val match = current.firstOrNull { it.slug == slug || it.id == slug }
        val res = if (match != null && match.postId > 0) {
            webSyncClient.deleteWebFollow(match.postId)
        } else {
            webSyncClient.toggleWebFollow(
                movieSlug = slug,
                postIdHint = match?.postId ?: 0,
                detailUrl = match?.detailUrl.orEmpty(),
                follow = false
            ).map { }
        }
        return res.onSuccess {
            webBookmarks.value = webBookmarks.value.orEmpty().filterNot { it.slug == slug || it.id == slug }
        }
    }

    override fun observeHistory(): Flow<List<WatchHistoryEntity>> =
        combine(sessionStore.sessionFlow, prefsStore.incognitoModeFlow) { session, incognito ->
            session to incognito
        }.flatMapLatest { (session, incognito) ->
            if (incognito || !session.isConnected) {
                baseSource.observeHistory()
            } else {
                flow {
                    if (webHistory.value == null) {
                        val res = refreshWebSync(force = true)
                        if (res.isFailure && webHistory.value == null) {
                            throw res.exceptionOrNull()
                                ?: IllegalStateException("Không tải được lịch sử từ hoathinh3d.si.")
                        }
                    }
                    emitAll(webHistory.filterNotNull())
                }
            }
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
        val session = sessionStore.getSession()
        val isIncognito = prefsStore.isIncognitoModeEnabled()
        if (isIncognito || !session.isConnected) {
            return baseSource.saveWatchProgress(
                slugRaw, title, posterUrl, detailUrl,
                episodeSlug, episodeLabel, episodeUrl, episodeIndex,
                positionMs, durationMs, serverName, completed,
                preserveExistingProgressIfSameEpisode
            )
        }

        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        val currentList = webHistory.value.orEmpty()
        val existing = currentList.firstOrNull { it.slug == slug }
        val safeEpSlug = episodeSlug.take(160).ifBlank { "tap-${episodeIndex.coerceAtLeast(1)}" }
        val keepOld = preserveExistingProgressIfSameEpisode &&
            existing != null &&
            existing.episodeSlug == safeEpSlug &&
            positionMs == 0L &&
            durationMs == 0L &&
            !completed

        val finalPos = if (keepOld) existing!!.positionMs else positionMs.coerceIn(0L, 86400000L)
        val finalDur = if (keepOld) existing!!.durationMs else durationMs.coerceIn(0L, 86400000L)
        val finalCompleted = if (keepOld) existing!!.completed else completed
        val nowTs = Timestamp(Date())

        val updatedItem = WatchHistoryEntity(
            id = slug,
            slug = slug,
            title = title.ifBlank { existing?.title.orEmpty() }.ifBlank { "Phim 3D" },
            posterUrl = posterUrl.ifBlank { existing?.posterUrl.orEmpty() },
            detailUrl = detailUrl.ifBlank { existing?.detailUrl.orEmpty() },
            episodeSlug = safeEpSlug,
            episodeLabel = episodeLabel.ifBlank { "Tập ${episodeIndex.coerceAtLeast(1)}" },
            episodeUrl = episodeUrl.ifBlank { existing?.episodeUrl.orEmpty() },
            episodeIndex = episodeIndex.coerceAtLeast(1),
            positionMs = finalPos,
            durationMs = finalDur,
            serverName = serverName,
            completed = finalCompleted,
            postId = existing?.postId ?: 0,
            webHistoryId = existing?.webHistoryId.orEmpty(),
            createdAt = existing?.createdAt ?: nowTs,
            updatedAt = nowTs
        )
        webHistory.value = listOf(updatedItem) + currentList.filterNot { it.slug == slug }

        val serverIdx = Regex("""(\d+)""").find(serverName)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Hh3dParser.extractServerIndexFromUrl(episodeUrl, 1)

        val now = System.currentTimeMillis()
        val shouldFlush = finalCompleted || (now - lastSyncedSlugToServerTimeMs > 20_000L)
        if (shouldFlush) lastSyncedSlugToServerTimeMs = now

        return try {
            webSyncClient.pushWatchHistory(
                movieSlug = slug,
                postIdHint = existing?.postId ?: 0,
                detailUrl = updatedItem.detailUrl,
                episodeSlug = safeEpSlug,
                positionMs = finalPos,
                durationMs = finalDur,
                serverIndex = serverIdx,
                flush = shouldFlush
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeHistoryItem(slugRaw: String): Result<Unit> {
        val session = sessionStore.getSession()
        val isIncognito = prefsStore.isIncognitoModeEnabled()
        if (isIncognito || !session.isConnected) {
            return baseSource.removeHistoryItem(slugRaw)
        }
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        var target = webHistory.value.orEmpty().firstOrNull { it.slug == slug || it.id == slug }
        if (target?.webHistoryId.isNullOrBlank()) {
            // Refresh once from server to obtain data-history-id
            refreshWebSync(force = true)
            target = webHistory.value.orEmpty().firstOrNull { it.slug == slug || it.id == slug }
        }
        val historyId = target?.webHistoryId.orEmpty()
        if (historyId.isBlank()) {
            webHistory.value = webHistory.value.orEmpty().filterNot { it.slug == slug }
            return Result.success(Unit)
        }
        return webSyncClient.deleteWebHistoryEntry(historyId).onSuccess {
            webHistory.value = webHistory.value.orEmpty().filterNot { it.slug == slug || it.webHistoryId == historyId }
        }
    }

    override suspend fun clearAllHistory(): Result<Unit> {
        val session = sessionStore.getSession()
        val isIncognito = prefsStore.isIncognitoModeEnabled()
        if (isIncognito || !session.isConnected) {
            return baseSource.clearAllHistory()
        }
        return webSyncClient.clearWebHistories().onSuccess {
            webHistory.value = emptyList()
        }
    }

    override fun observeDomains(): Flow<List<DomainMirrorEntity>> = baseSource.observeDomains()

    override suspend fun ensureDefaultDomains(): Result<Unit> = baseSource.ensureDefaultDomains()

    override suspend fun upsertDomainMirror(
        name: String,
        rawUrl: String,
        resolverLink: Boolean
    ): Result<Unit> = baseSource.upsertDomainMirror(name, rawUrl, resolverLink)

    override suspend fun deleteDomainMirror(docIdRaw: String): Result<Unit> =
        baseSource.deleteDomainMirror(docIdRaw)

    override fun observePreferences(): Flow<UserPreferencesEntity> = baseSource.observePreferences()

    override suspend fun savePreferences(prefs: UserPreferencesEntity): Result<Unit> =
        baseSource.savePreferences(prefs)

    override suspend fun updateActiveDomain(domainUrl: String): Result<Unit> =
        baseSource.updateActiveDomain(domainUrl)
}
