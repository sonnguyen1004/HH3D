package com.example.data.web

import com.example.data.model.BookmarkEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.SourceAddress
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dNetworkClient
import com.example.data.scraper.Hh3dParser
import com.example.data.scraper.Hh3dWebPageMeta
import com.example.data.scraper.WebApiHttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.util.concurrent.ConcurrentHashMap

class Hh3dWebSyncClient(
    private val network: Hh3dNetworkClient,
    private val prefsStore: LocalPrefsStore,
    private val sessionStore: Hh3dWebSessionStore
) {
    private val postIdCache = ConcurrentHashMap<String, Int>()
    private val nonceRefreshMutex = Mutex()

    suspend fun restoreSavedCookiesIfPresent() {
        val saved = sessionStore.getSession()
        if (saved.isConnected && saved.cookieHeader.isNotBlank()) {
            network.setSessionCookies(saved.cookieOrigin, saved.cookieHeader)
        }
    }

    /** [origin] is the address the user saw when they agreed to sign in; nothing is sent if it changed since. */
    suspend fun loginWithPassword(origin: String, username: String, password: String): Result<WebAccountSession> =
        withContext(Dispatchers.IO) {
            try {
                check(origin == Hh3dCatalogDefaults.normalizeOrigin(prefsStore.getActiveDomain())) {
                    "Nguồn vừa thay đổi. Hãy đăng nhập lại."
                }
                val cleanUser = username.trim()
                val cleanPass = password
                require(cleanUser.isNotBlank() && cleanPass.isNotBlank()) {
                    "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu."
                }

                // 1. Fetch short-lived login token
                val tokenResp = network.fetchJson(
                    url = "$origin/wp-json/hh3d/v1/dang-nhap-token",
                    referer = "$origin/"
                )
                val tokenObj = parseJsonObjectSafe(tokenResp.html)
                val loginToken = tokenObj?.optString("token").orEmpty()
                if (loginToken.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Không lấy được mã phiên đăng nhập từ máy chủ.")
                    )
                }

                // 2. Submit login JSON
                val payload = JSONObject().apply {
                    put("username", cleanUser)
                    put("password", cleanPass)
                    put("remember", 1)
                    put("website", "")
                    put("login_token", loginToken)
                }.toString()

                val loginResp = try {
                    network.postJson(
                        url = "$origin/wp-json/hh3d/v1/dang-nhap",
                        jsonBody = payload,
                        referer = "$origin/"
                    )
                } catch (e: WebApiHttpException) {
                    val errMsg = parseJsonObjectSafe(e.body)?.optString("message")?.ifBlank { null }
                        ?: "Sai tài khoản hoặc mật khẩu."
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }

                val loginJson = parseJsonObjectSafe(loginResp.html)
                if (loginJson == null || !loginJson.optBoolean("success", false)) {
                    val msg = loginJson?.optString("message")?.ifBlank { null } ?: "Đăng nhập thất bại."
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                // 3. Verify & persist WordPress cookie + nonce + profile
                val cookieHeader = network.exportCookieHeader(origin)
                if (cookieHeader.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Máy chủ không trả về cookie phiên đăng nhập.")
                    )
                }

                val verified = verifyAndPersistSession(
                    origin = origin,
                    cookieHeader = cookieHeader,
                    fallbackUsername = cleanUser
                )
                Result.success(verified)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun completeWebViewLogin(originUrl: String, rawCookieHeader: String): Result<WebAccountSession> =
        withContext(Dispatchers.IO) {
            try {
                val origin = Hh3dCatalogDefaults.normalizeOrigin(originUrl.ifBlank { prefsStore.getActiveDomain() })
                if (rawCookieHeader.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Không tìm thấy cookie phiên đăng nhập trên trình duyệt.")
                    )
                }
                network.setSessionCookies(origin, rawCookieHeader)
                val mergedCookies = network.exportCookieHeader(origin).ifBlank { rawCookieHeader }
                val verified = verifyAndPersistSession(
                    origin = origin,
                    cookieHeader = mergedCookies,
                    fallbackUsername = "Thành viên HH3D"
                )
                Result.success(verified)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun verifyAndPersistSession(
        origin: String? = null,
        cookieHeader: String? = null,
        fallbackUsername: String = ""
    ): WebAccountSession {
        val activeOrigin = Hh3dCatalogDefaults.normalizeOrigin(origin ?: prefsStore.getActiveDomain())
        val existing = sessionStore.getSession().takeIf { it.cookieOrigin == activeOrigin } ?: WebAccountSession()
        val effectiveCookies = cookieHeader?.takeIf { it.isNotBlank() } ?: existing.cookieHeader
        if (effectiveCookies.isNotBlank()) {
            network.setSessionCookies(activeOrigin, effectiveCookies)
        }

        val histPage = network.fetchHtml("$activeOrigin/lich-su", referer = "$activeOrigin/")
        var meta = Hh3dParser.extractHh3dPageMeta(histPage.html, histPage.finalOrigin)

        if (!meta.loggedIn) {
            val homePage = network.fetchHtml("$activeOrigin/", referer = activeOrigin)
            meta = Hh3dParser.extractHh3dPageMeta(homePage.html, homePage.finalOrigin)
        }

        if (!meta.loggedIn || meta.restNonce.isBlank()) {
            throw IllegalStateException("Phiên đăng nhập hoathinh3d.si không hợp lệ hoặc đã hết hạn.")
        }

        var username = meta.username
        var avatar = meta.avatarUrl
        if (username.isBlank()) {
            runCatching {
                val profilePage = network.fetchHtml("$activeOrigin/profile", referer = "$activeOrigin/")
                val pMeta = Hh3dParser.extractHh3dPageMeta(profilePage.html, profilePage.finalOrigin)
                if (pMeta.username.isNotBlank()) username = pMeta.username
                if (pMeta.avatarUrl.isNotBlank() && avatar.isBlank()) avatar = pMeta.avatarUrl
            }
        }

        val resolvedName = username.ifBlank { existing.username }.ifBlank { fallbackUsername }.ifBlank { "Thành viên HH3D" }
        val updatedCookies = network.exportCookieHeader(activeOrigin).ifBlank { effectiveCookies }

        val session = WebAccountSession(
            isConnected = true,
            username = resolvedName,
            avatarUrl = avatar.ifBlank { existing.avatarUrl },
            cookieHeader = updatedCookies,
            cookieOrigin = activeOrigin,
            restNonce = meta.restNonce,
            lastSyncedAtMs = System.currentTimeMillis()
        )
        sessionStore.saveSession(session)
        return session
    }

    suspend fun logout() {
        network.clearSessionCookies()
        sessionStore.clearSession()
        postIdCache.clear()
    }

    suspend fun fetchWebHistories(maxPages: Int = 5): Result<List<WatchHistoryEntity>> =
        withContext(Dispatchers.IO) {
            try {
                val items = mutableListOf<WatchHistoryEntity>()
                for (page in 1..maxPages) {
                    val resp = executeAuthorized { origin, nonce ->
                        network.fetchJson(
                            url = "$origin/wp-json/halim/v1/histories?page=$page",
                            referer = "$origin/lich-su",
                            extraHeaders = mapOf("X-WP-Nonce" to nonce)
                        )
                    }
                    val root = parseJsonObjectSafe(resp.html)
                        ?: throw IllegalStateException("Phản hồi lịch sử web không hợp lệ.")
                    if (!root.optBoolean("success", false)) {
                        val msg = root.optString("message").ifBlank { "Không thể tải lịch sử từ hoathinh3d.si." }
                        throw IllegalStateException(msg)
                    }
                    val data = root.optJSONObject("data")
                    val html = data?.optString("html").orEmpty()
                    if (html.isBlank()) break
                    val parsed = Hh3dParser.parseWebHistoriesHtml(html, resp.finalOrigin)
                    items.addAll(parsed)
                    val endOfData = data?.optBoolean("end_of_data", false) ?: true
                    if (endOfData || parsed.isEmpty()) break
                }
                sessionStore.updateNonceAndProfile(lastSyncedAtMs = System.currentTimeMillis())
                Result.success(items.distinctBy { it.slug })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun pushWatchHistory(
        movieSlug: String,
        postIdHint: Int,
        detailUrl: String,
        episodeSlug: String,
        positionMs: Long,
        durationMs: Long,
        serverIndex: Int,
        flush: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val postId = resolvePostId(movieSlug, postIdHint, detailUrl)
            if (postId <= 0) {
                return@withContext Result.failure(
                    IllegalStateException("Không tìm thấy post_id của phim để đồng bộ lên web.")
                )
            }
            val cleanEpSlug = episodeSlug
                .replace(Regex("""-sv\d+$""", RegexOption.IGNORE_CASE), "")
                .ifBlank { "tap-1" }
            val resumeSec = (positionMs / 1000L).coerceAtLeast(0L)
            val durationSec = (durationMs / 1000L).coerceAtLeast(0L)
            val body = JSONObject().apply {
                put("post_id", postId)
                put("episode_slug", cleanEpSlug)
                put("resume_time", resumeSec)
                put("duration", durationSec)
                put("server", serverIndex.coerceAtLeast(1))
                put("flush", flush)
            }.toString()

            val resp = executeAuthorized { origin, nonce ->
                network.postJson(
                    url = "$origin/wp-json/halim/v1/watch-history",
                    jsonBody = body,
                    extraHeaders = mapOf("X-WP-Nonce" to nonce),
                    referer = detailUrl.ifBlank { "$origin/" }
                )
            }
            val json = parseJsonObjectSafe(resp.html)
            if (json != null && json.has("success") && !json.optBoolean("success", true)) {
                return@withContext Result.failure(
                    IllegalStateException(json.optString("message").ifBlank { "Không lưu được lịch sử lên web." })
                )
            }
            sessionStore.updateNonceAndProfile(lastSyncedAtMs = System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteWebHistoryEntry(historyId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(historyId.isNotBlank()) { "Thiếu history_id để xóa trên web." }
            val resp = executeAuthorized { origin, nonce ->
                network.postForm(
                    url = "$origin/wp-json/halim/v1/delete-history-entry",
                    formFields = mapOf("history_id" to historyId),
                    extraHeaders = mapOf("X-WP-Nonce" to nonce),
                    referer = "$origin/lich-su"
                )
            }
            val json = parseJsonObjectSafe(resp.html)
            if (json != null && !json.optBoolean("success", false)) {
                return@withContext Result.failure(
                    IllegalStateException(json.optString("message").ifBlank { "Xóa lịch sử trên web thất bại." })
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearWebHistories(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val resp = executeAuthorized { origin, nonce ->
                network.postForm(
                    url = "$origin/wp-json/halim/v1/delete-history",
                    formFields = emptyMap(),
                    extraHeaders = mapOf("X-WP-Nonce" to nonce),
                    referer = "$origin/lich-su"
                )
            }
            val json = parseJsonObjectSafe(resp.html)
            if (json != null && !json.optBoolean("success", false)) {
                return@withContext Result.failure(
                    IllegalStateException(json.optString("message").ifBlank { "Không thể xóa toàn bộ lịch sử web." })
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchWebFollows(maxPages: Int = 5): Result<List<BookmarkEntity>> =
        withContext(Dispatchers.IO) {
            try {
                val items = mutableListOf<BookmarkEntity>()
                for (page in 1..maxPages) {
                    val resp = executeAuthorized { origin, nonce ->
                        network.postForm(
                            url = "$origin/wp-json/halim/v1/follows",
                            formFields = mapOf(
                                "action" to "get_follow",
                                "page" to page.toString(),
                                "per_page" to "20",
                                "sort_by" to "modified",
                                "search" to ""
                            ),
                            extraHeaders = mapOf("X-WP-Nonce" to nonce),
                            referer = "$origin/follow"
                        )
                    }
                    val root = parseDoubleEncodedJsonObject(resp.html)
                        ?: throw IllegalStateException("Phản hồi danh sách theo dõi không hợp lệ.")
                    if (!root.optBoolean("success", false)) {
                        val msg = root.optString("message").ifBlank { "Không tải được danh sách theo dõi từ web." }
                        throw IllegalStateException(msg)
                    }
                    val html = root.optString("html")
                    if (html.isBlank()) break
                    val parsed = Hh3dParser.parseWebFollowsHtml(html, resp.finalOrigin)
                    items.addAll(parsed)
                    val totalPages = root.optInt("total_pages", 1).coerceAtLeast(1)
                    if (page >= totalPages || parsed.isEmpty()) break
                }
                Result.success(items.distinctBy { it.slug })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun toggleWebFollow(
        movieSlug: String,
        postIdHint: Int,
        detailUrl: String,
        follow: Boolean
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val postId = resolvePostId(movieSlug, postIdHint, detailUrl)
            if (postId <= 0) {
                return@withContext Result.failure(
                    IllegalStateException("Không tìm thấy mã phim (post_id) để đồng bộ theo dõi.")
                )
            }
            executeAuthorized { origin, nonce ->
                network.postForm(
                    url = "$origin/wp-json/halim/v1/follow-post",
                    formFields = mapOf(
                        "post_id" to postId.toString(),
                        "action" to if (follow) "follow" else "unfollow"
                    ),
                    extraHeaders = mapOf("X-WP-Nonce" to nonce),
                    referer = detailUrl.ifBlank { "$origin/" }
                )
            }
            Result.success(follow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteWebFollow(postId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(postId > 0) { "Thiếu post_id để bỏ theo dõi trên web." }
            executeAuthorized { origin, nonce ->
                network.postForm(
                    url = "$origin/wp-json/halim/v1/follows",
                    formFields = mapOf(
                        "action" to "delete_follow",
                        "post_id" to postId.toString()
                    ),
                    extraHeaders = mapOf("X-WP-Nonce" to nonce),
                    referer = "$origin/follow"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun cachePostId(slugRaw: String, postId: Int) {
        if (postId > 0) {
            postIdCache[Hh3dCatalogDefaults.sanitizeId(slugRaw)] = postId
        }
    }

    private suspend fun resolvePostId(slugRaw: String, postIdHint: Int, detailUrl: String): Int {
        val slug = Hh3dCatalogDefaults.sanitizeId(slugRaw)
        if (postIdHint > 0) {
            postIdCache[slug] = postIdHint
            return postIdHint
        }
        postIdCache[slug]?.let { if (it > 0) return it }
        if (detailUrl.isBlank()) return 0
        return runCatching {
            val origin = Hh3dCatalogDefaults.normalizeOrigin(prefsStore.getActiveDomain())
            val res = network.fetchHtml(SourceAddress.rebase(detailUrl, origin), referer = "$origin/")
            val extracted = Hh3dParser.extractPostId(Jsoup.parse(res.html, res.finalUrl), res.html)
            if (extracted > 0) postIdCache[slug] = extracted
            extracted
        }.getOrDefault(0)
    }

    private suspend fun executeAuthorized(
        call: suspend (origin: String, nonce: String) -> Hh3dNetworkClient.HtmlFetchResponse
    ): Hh3dNetworkClient.HtmlFetchResponse {
        val session = sessionStore.getSession()
        if (!session.isConnected || session.cookieHeader.isBlank()) {
            throw IllegalStateException("Chưa đăng nhập tài khoản hoathinh3d.si.")
        }
        val origin = Hh3dCatalogDefaults.normalizeOrigin(prefsStore.getActiveDomain())
        if (session.cookieOrigin != origin) {
            throw IllegalStateException("Hãy đăng nhập lại trên nguồn mới.")
        }
        network.setSessionCookies(origin, session.cookieHeader)

        var nonce = session.restNonce
        if (nonce.isBlank()) {
            nonce = refreshNonce(origin, session.cookieHeader).restNonce
        }

        return try {
            val resp = call(origin, nonce)
            if (looksUnauthenticatedJson(resp.html)) {
                val refreshed = refreshNonce(origin, session.cookieHeader)
                call(origin, refreshed.restNonce)
            } else {
                resp
            }
        } catch (e: WebApiHttpException) {
            if (e.statusCode == 401 || e.statusCode == 403 || e.body.contains("rest_cookie_invalid_nonce", true)) {
                val refreshed = refreshNonce(origin, session.cookieHeader)
                call(origin, refreshed.restNonce)
            } else {
                throw e
            }
        }
    }

    private suspend fun refreshNonce(origin: String, cookieHeader: String): WebAccountSession =
        nonceRefreshMutex.withLock {
            val latest = sessionStore.getSession()
            verifyAndPersistSession(
                origin = origin,
                cookieHeader = latest.cookieHeader.ifBlank { cookieHeader },
                fallbackUsername = latest.username
            )
        }

    private fun looksUnauthenticatedJson(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return false
        val obj = parseJsonObjectSafe(trimmed) ?: return false
        val code = obj.optString("code")
        val msg = obj.optString("message").lowercase()
        return code.contains("invalid_nonce", true) ||
            code.contains("not_logged_in", true) ||
            msg.contains("không đăng nhập", true)
    }

    private fun parseJsonObjectSafe(raw: String): JSONObject? =
        runCatching { JSONObject(raw.trim()) }.getOrNull()

    private fun parseDoubleEncodedJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim()
        parseJsonObjectSafe(trimmed)?.let { return it }
        if (trimmed.startsWith("\"")) {
            val unwrapped = runCatching { JSONObject("{\"v\":$trimmed}").optString("v") }.getOrNull()
            if (!unwrapped.isNullOrBlank()) {
                return parseJsonObjectSafe(unwrapped)
            }
        }
        return null
    }
}
