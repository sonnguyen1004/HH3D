package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.UserDataSource
import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.PlayerMode
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserDataRepository(private val db: FirebaseFirestore) : UserDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập Google để đồng bộ dữ liệu.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    // --- Bookmarks ---
    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            userRoot(uid).collection("bookmarks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        BookmarkEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun toggleBookmark(
        movie: MovieCard,
        sourceDomain: String,
        currentlyBookmarked: Boolean
    ): Result<Boolean> {
        val slug = Hh3dCatalogDefaults.sanitizeId(movie.slug)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/bookmarks/$slug"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("bookmarks").document(slug)
            docPath = ref.path
            if (currentlyBookmarked) {
                ref.delete().await()
                Result.success(false)
            } else {
                db.runTransaction { tx ->
                    val snap = tx.get(ref)
                    if (snap.exists()) {
                        tx.update(
                            ref,
                            mapOf(
                                "title" to movie.title.take(200).ifBlank { "Phim 3D" },
                                "posterUrl" to safeUrl(movie.posterUrl, 1000),
                                "detailUrl" to safeUrl(movie.detailUrl, 1000),
                                "latestEpisode" to movie.latestEpisodeLabel.take(80),
                                "audioType" to movie.audioType.take(40),
                                "sourceDomain" to sourceDomain.take(200),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            ref,
                            mapOf(
                                "slug" to slug,
                                "title" to movie.title.take(200).ifBlank { "Phim 3D" },
                                "posterUrl" to safeUrl(movie.posterUrl, 1000),
                                "detailUrl" to safeUrl(movie.detailUrl, 1000),
                                "latestEpisode" to movie.latestEpisodeLabel.take(80),
                                "audioType" to movie.audioType.take(40),
                                "sourceDomain" to sourceDomain.take(200),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun removeBookmark(slugRaw: String): Result<Unit> {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/bookmarks/$slug"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("bookmarks").document(slug)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Watch History ---
    override fun observeHistory(): Flow<List<WatchHistoryEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/history"
        emitAll(
            userRoot(uid).collection("history")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WatchHistoryEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/history/$slug"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("history").document(slug)
            docPath = ref.path
            val safePos = positionMs.coerceIn(0L, 86400000L)
            val safeDur = durationMs.coerceIn(0L, 86400000L)
            val safeIdx = episodeIndex.coerceIn(0, 10000)
            val safeEpSlug = episodeSlug.take(160).ifBlank { "tap-${safeIdx + 1}" }
            val safeEpLabel = episodeLabel.take(80).ifBlank { "Tập ${safeIdx + 1}" }
            val safeTitle = title.take(200).ifBlank { "Phim 3D" }
            val safePoster = safeUrl(posterUrl, 1000)
            val safeDetail = safeUrl(detailUrl, 1000)
            val safeEpisodeUrl = safeUrl(episodeUrl, 1000)
            val safeServer = serverName.take(80)

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val sameEpisode = snap.getString("episodeSlug") == safeEpSlug
                    val keepOld = preserveExistingProgressIfSameEpisode &&
                        sameEpisode &&
                        safePos == 0L &&
                        safeDur == 0L &&
                        !completed
                    val finalPos = if (keepOld) {
                        ((snap.get("positionMs") as? Number)?.toLong() ?: 0L).coerceIn(0L, 86400000L)
                    } else {
                        safePos
                    }
                    val finalDur = if (keepOld) {
                        ((snap.get("durationMs") as? Number)?.toLong() ?: 0L).coerceIn(0L, 86400000L)
                    } else {
                        safeDur
                    }
                    val finalCompleted = if (keepOld) {
                        snap.getBoolean("completed") ?: false
                    } else {
                        completed
                    }
                    tx.update(
                        ref,
                        mapOf(
                            "title" to safeTitle,
                            "posterUrl" to safePoster,
                            "detailUrl" to safeDetail,
                            "episodeSlug" to safeEpSlug,
                            "episodeLabel" to safeEpLabel,
                            "episodeUrl" to safeEpisodeUrl,
                            "episodeIndex" to safeIdx,
                            "positionMs" to finalPos,
                            "durationMs" to finalDur,
                            "serverName" to safeServer,
                            "completed" to finalCompleted,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "slug" to slug,
                            "title" to safeTitle,
                            "posterUrl" to safePoster,
                            "detailUrl" to safeDetail,
                            "episodeSlug" to safeEpSlug,
                            "episodeLabel" to safeEpLabel,
                            "episodeUrl" to safeEpisodeUrl,
                            "episodeIndex" to safeIdx,
                            "positionMs" to safePos,
                            "durationMs" to safeDur,
                            "serverName" to safeServer,
                            "completed" to completed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun removeHistoryItem(slugRaw: String): Result<Unit> {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/history/$slug"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("history").document(slug)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun clearAllHistory(): Result<Unit> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauth"}/history"
        return try {
            val uid = requireUserId()
            val colRef = userRoot(uid).collection("history")
            colPath = colRef.path
            val snap = colRef.get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    // --- Domains ---
    override fun observeDomains(): Flow<List<DomainMirrorEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/domains"
        emitAll(
            userRoot(uid).collection("domains")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DomainMirrorEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<DomainMirrorEntity> { it.resolverLink }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureDefaultDomains(): Result<Unit> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauth"}/domains"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("domains")
            colPath = col.path
            val defaults = listOf(
                Triple(
                    "bitly_hh3d",
                    "Link tự động (bit.ly/hh3d)",
                    Triple(Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK, true, true)
                )
            )
            for ((docId, name, meta) in defaults) {
                val (url, isResolver, enabled) = meta
                val docRef = col.document(docId)
                if (!docRef.get().await().exists()) {
                    docRef.set(
                        mapOf(
                            "name" to name,
                            "baseUrl" to url,
                            "resolverLink" to isResolver,
                            "enabled" to enabled,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            // Remove deprecated hoathinh3d.ee mirror if it existed previously
            val legacyRef = col.document("hh3d_ee")
            if (legacyRef.get().await().exists()) {
                legacyRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    override suspend fun upsertDomainMirror(
        name: String,
        rawUrl: String,
        resolverLink: Boolean
    ): Result<Unit> {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(rawUrl)
        val fullUrl = if (resolverLink) rawUrl.trim().ifBlank { Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK } else normalized
        val docId = Hh3dCatalogDefaults.sanitizeId(fullUrl.removePrefix("https://").removePrefix("http://"))
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/domains/$docId"
        return try {
            require(fullUrl.startsWith("https://") || fullUrl.startsWith("http://")) {
                "Tên miền phải bắt đầu bằng https:// hoặc http://"
            }
            val uid = requireUserId()
            val ref = userRoot(uid).collection("domains").document(docId)
            docPath = ref.path
            val safeName = name.trim().take(80).ifBlank { fullUrl.removePrefix("https://").removePrefix("http://") }
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    tx.update(
                        ref,
                        mapOf(
                            "name" to safeName,
                            "baseUrl" to fullUrl.take(250),
                            "resolverLink" to resolverLink,
                            "enabled" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "name" to safeName,
                            "baseUrl" to fullUrl.take(250),
                            "resolverLink" to resolverLink,
                            "enabled" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDomainMirror(docIdRaw: String): Result<Unit> {
        val docId = Hh3dCatalogDefaults.sanitizeId(docIdRaw)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/domains/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("domains").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Preferences ---
    override fun observePreferences(): Flow<UserPreferencesEntity> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/preferences"
        emitAll(
            userRoot(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) UserPreferencesEntity()
                    else snap.toObject(
                        UserPreferencesEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserPreferencesEntity()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun savePreferences(prefs: UserPreferencesEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("settings").document("preferences")
            docPath = ref.path
            val safeDomain = Hh3dCatalogDefaults.normalizeOrigin(prefs.activeDomainUrl).take(250)
            val safeResolver = prefs.resolverUrl.trim()
                .takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.take(250)
                ?: Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK
            val safePlayerMode = PlayerMode.fromRaw(prefs.playerMode).name
            val safeSearches = prefs.recentSearches.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(15)

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    tx.update(
                        ref,
                        mapOf(
                            "activeDomainUrl" to safeDomain,
                            "resolverUrl" to safeResolver,
                            "autoResolveDomain" to prefs.autoResolveDomain,
                            "adBlockEnabled" to prefs.adBlockEnabled,
                            "autoNextEpisode" to prefs.autoNextEpisode,
                            "preferDubbed" to prefs.preferDubbed,
                            "playerMode" to safePlayerMode,
                            "recentSearches" to safeSearches,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "activeDomainUrl" to safeDomain,
                            "resolverUrl" to safeResolver,
                            "autoResolveDomain" to prefs.autoResolveDomain,
                            "adBlockEnabled" to prefs.adBlockEnabled,
                            "autoNextEpisode" to prefs.autoNextEpisode,
                            "preferDubbed" to prefs.preferDubbed,
                            "playerMode" to safePlayerMode,
                            "recentSearches" to safeSearches,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateActiveDomain(domainUrl: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("settings").document("preferences")
            docPath = ref.path
            val safeDomain = Hh3dCatalogDefaults.normalizeOrigin(domainUrl).take(250)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    tx.update(
                        ref,
                        mapOf(
                            "activeDomainUrl" to safeDomain,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "activeDomainUrl" to safeDomain,
                            "resolverUrl" to Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK,
                            "autoResolveDomain" to true,
                            "adBlockEnabled" to true,
                            "autoNextEpisode" to true,
                            "preferDubbed" to false,
                            "playerMode" to PlayerMode.AUTO.name,
                            "recentSearches" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun safeUrl(url: String, maxLen: Int): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed.take(maxLen)
        } else {
            ""
        }
    }
}
