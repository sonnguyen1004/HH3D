package com.example.data.scraper

import com.example.data.model.DomainCheckResult
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.SourceAddress
import com.example.data.model.SourceMovedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class WebApiHttpException(
    val statusCode: Int,
    val body: String,
    message: String
) : IOException(message)

class Hh3dNetworkClient {

    companion object {
        // Cloudflare WAF on hoathinh3d.si rejects spoofed Chrome UA headers lacking real browser
        // TLS/Client Hints with HTTP 403, while honest app/OkHttp User-Agents pass cleanly (HTTP 200).
        const val PRIMARY_USER_AGENT = "HH3D-Android/1.0"
        const val FALLBACK_USER_AGENT = "okhttp/4.10.0"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    // Cookies are kept per host, so a session never reaches any site but the one that issued it.
    private val inMemoryCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { incoming ->
                    list.removeAll { it.name == incoming.name && it.path == incoming.path }
                    list.add(incoming)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            val list = cookieStore.getOrPut(url.host) { mutableListOf() }
            val result = mutableListOf<Cookie>()
            synchronized(list) {
                list.removeAll { it.expiresAt < now }
                result.addAll(list)
            }
            return result
        }
    }

    fun setSessionCookies(origin: String, rawCookieHeader: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(origin)
        val host = runCatching { java.net.URI(normalized).host.orEmpty() }.getOrDefault("")
        val parsed = parseCookieHeader(rawCookieHeader)
        if (parsed.isEmpty()) return

        if (host.isNotBlank()) {
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                parsed.forEach { (name, value) ->
                    list.removeAll { it.name == name }
                    list.add(
                        Cookie.Builder()
                            .hostOnlyDomain(host)
                            .path("/")
                            .name(name)
                            .value(value)
                            .apply { if (normalized.startsWith("https")) secure() }
                            .build()
                    )
                }
            }
        }
    }

    fun exportCookieHeader(origin: String): String {
        val host = runCatching { java.net.URI(Hh3dCatalogDefaults.normalizeOrigin(origin)).host.orEmpty() }.getOrDefault("")
        val merged = linkedMapOf<String, String>()
        val hostCookies = cookieStore[host].orEmpty()
        synchronized(hostCookies) {
            val now = System.currentTimeMillis()
            hostCookies.filter { it.expiresAt >= now && it.value.isNotBlank() }.forEach {
                merged[it.name] = it.value
            }
        }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun clearSessionCookies() {
        cookieStore.clear()
    }

    private fun parseCookieHeader(raw: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            val eqIdx = trimmed.indexOf('=')
            if (eqIdx > 0) {
                val name = trimmed.substring(0, eqIdx).trim()
                val value = trimmed.substring(eqIdx + 1).trim()
                if (name.isNotBlank() && value.isNotBlank()) {
                    result[name] = value
                }
            }
        }
        return result
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(inMemoryCookieJar)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val original = chain.request()
            val ua = original.header("User-Agent") ?: PRIMARY_USER_AGENT
            val req = original.newBuilder()
                .header("User-Agent", ua)
                .header("Accept", original.header("Accept") ?: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
            chain.proceed(req)
        }
        .build()

    private val noRedirectClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Never follows redirects by itself. Reads go through [getWithinSite]; sends stop at any redirect,
     * because a 307/308 would replay the body, password included, elsewhere.
     */
    private val sourceClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    data class HtmlFetchResponse(
        val html: String,
        val finalUrl: String,
        val finalOrigin: String,
        val statusCode: Int
    )

    suspend fun fetchHtml(url: String, referer: String? = null, extraHeaders: Map<String, String> = emptyMap()): HtmlFetchResponse =
        fetchWithUaFallback(
            url = url,
            referer = referer,
            accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            extraHeaders = extraHeaders
        )

    suspend fun fetchJson(url: String, referer: String? = null, extraHeaders: Map<String, String> = emptyMap()): HtmlFetchResponse =
        fetchWithUaFallback(
            url = url,
            referer = referer,
            accept = "application/json,text/plain;q=0.9,*/*;q=0.8",
            extraHeaders = extraHeaders
        )

    suspend fun postJson(
        url: String,
        jsonBody: String,
        extraHeaders: Map<String, String> = emptyMap(),
        referer: String? = null
    ): HtmlFetchResponse = executePostWithUaFallback(
        url = url,
        referer = referer,
        extraHeaders = extraHeaders,
        bodyFactory = { jsonBody.toRequestBody(JSON_MEDIA_TYPE) }
    )

    suspend fun postForm(
        url: String,
        formFields: Map<String, String>,
        extraHeaders: Map<String, String> = emptyMap(),
        referer: String? = null
    ): HtmlFetchResponse = executePostWithUaFallback(
        url = url,
        referer = referer,
        extraHeaders = extraHeaders,
        bodyFactory = {
            FormBody.Builder().apply {
                formFields.forEach { (k, v) -> add(k, v) }
            }.build()
        }
    )

    private suspend fun executePostWithUaFallback(
        url: String,
        referer: String?,
        extraHeaders: Map<String, String>,
        bodyFactory: () -> okhttp3.RequestBody
    ): HtmlFetchResponse = withContext(Dispatchers.IO) {
        val agents = listOf(PRIMARY_USER_AGENT, FALLBACK_USER_AGENT)
        var lastError: IOException? = null
        for (ua in agents) {
            val reqBuilder = Request.Builder()
                .url(url)
                .post(bodyFactory())
                .header("User-Agent", ua)
                .header("Accept", "application/json,text/plain;q=0.9,*/*;q=0.8")
            if (!referer.isNullOrBlank()) {
                reqBuilder.header("Referer", referer)
            }
            extraHeaders.forEach { (k, v) ->
                if (v.isNotBlank()) reqBuilder.header(k, v)
            }
            try {
                sourceClient.newCall(reqBuilder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    val finalUrl = response.request.url.toString()
                    val finalOrigin = Hh3dCatalogDefaults.normalizeOrigin(finalUrl)
                    if (response.isRedirect) {
                        val target = response.header("Location")?.let { response.request.url.resolve(it) }
                        if (target != null) {
                            throw SourceMovedException(Hh3dCatalogDefaults.normalizeOrigin(target.toString()))
                        }
                    }
                    if (looksLikeChallengePage(body) || (response.code == 403 && !body.trimStart().startsWith("{"))) {
                        lastError = WebApiHttpException(
                            response.code,
                            body,
                            "HTTP ${response.code} (Cloudflare/WAF) khi gửi tới $url"
                        )
                    } else if (!response.isSuccessful) {
                        throw WebApiHttpException(
                            response.code,
                            body,
                            "HTTP ${response.code} khi gửi tới $url"
                        )
                    } else {
                        return@withContext HtmlFetchResponse(
                            html = body,
                            finalUrl = finalUrl,
                            finalOrigin = finalOrigin,
                            statusCode = response.code
                        )
                    }
                }
            } catch (e: WebApiHttpException) {
                throw e
            } catch (e: SourceMovedException) {
                throw e
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Không thể kết nối tới $url")
    }

    /** Follows redirects inside the same website; a hop to another one is reported without contacting it. */
    private fun getWithinSite(request: Request): Response {
        var current = request
        repeat(8) {
            val response = sourceClient.newCall(current).execute()
            val next = response.takeIf { it.isRedirect }?.header("Location")?.let { response.request.url.resolve(it) }
                ?: return response
            response.close()
            if (!SourceAddress.isSameSite(request.url.toString(), next.toString())) {
                throw SourceMovedException(Hh3dCatalogDefaults.normalizeOrigin(next.toString()))
            }
            current = current.newBuilder().url(next).build()
        }
        throw IOException("Nguồn chuyển hướng quá nhiều lần.")
    }

    private suspend fun fetchWithUaFallback(
        url: String,
        referer: String?,
        accept: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): HtmlFetchResponse = withContext(Dispatchers.IO) {
        val agents = listOf(PRIMARY_USER_AGENT, FALLBACK_USER_AGENT)
        var lastError: IOException? = null
        for (ua in agents) {
            val reqBuilder = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", ua)
                .header("Accept", accept)
            if (!referer.isNullOrBlank()) {
                reqBuilder.header("Referer", referer)
            }
            extraHeaders.forEach { (k, v) ->
                if (v.isNotBlank()) reqBuilder.header(k, v)
            }
            try {
                getWithinSite(reqBuilder.build()).use { response ->
                    val body = response.body?.string().orEmpty()
                    val finalUrl = response.request.url.toString()
                    val finalOrigin = Hh3dCatalogDefaults.normalizeOrigin(finalUrl)
                    val isJsonError = body.trimStart().startsWith("{")
                    if (looksLikeChallengePage(body) || ((response.code == 403 || response.code == 503) && !isJsonError)) {
                        lastError = WebApiHttpException(
                            response.code,
                            body,
                            "HTTP ${response.code} (Cloudflare/WAF) khi tải $url"
                        )
                    } else if (!response.isSuccessful) {
                        throw WebApiHttpException(response.code, body, "HTTP ${response.code} khi tải $url")
                    } else {
                        return@withContext HtmlFetchResponse(
                            html = body,
                            finalUrl = finalUrl,
                            finalOrigin = finalOrigin,
                            statusCode = response.code
                        )
                    }
                }
            } catch (e: SourceMovedException) {
                throw e
            } catch (e: WebApiHttpException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                if (e.message?.contains("HTTP 404") == true) throw e
            }
        }
        throw lastError ?: IOException("Không thể kết nối tới $url")
    }

    suspend fun resolveGoogleOAuthUrl(activeOrigin: String): String? = withContext(Dispatchers.IO) {
        val cleanOrigin = Hh3dCatalogDefaults.normalizeOrigin(activeOrigin)
        val redirectParam = runCatching {
            java.net.URLEncoder.encode("$cleanOrigin/lich-su", "UTF-8")
        }.getOrDefault("$cleanOrigin/lich-su")
        val authUrl = "$cleanOrigin/auth/google?redirect=$redirectParam"
        runCatching {
            val req = Request.Builder()
                .url(authUrl)
                .get()
                .header("User-Agent", PRIMARY_USER_AGENT)
                .header("Referer", "$cleanOrigin/")
                .build()
            noRedirectClient.newCall(req).execute().use { res ->
                if (res.code in 300..399) {
                    val loc = res.header("Location").orEmpty()
                    if (loc.contains("accounts.google.com", ignoreCase = true)) loc else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    suspend fun pingDomain(url: String): DomainCheckResult = withContext(Dispatchers.IO) {
        val target = Hh3dCatalogDefaults.normalizeOrigin(url)
        val startMs = System.currentTimeMillis()
        try {
            val req = Request.Builder()
                .url(target)
                .get()
                .header("User-Agent", PRIMARY_USER_AGENT)
                .build()
            getWithinSite(req).use { res ->
                val latency = System.currentTimeMillis() - startMs
                val finalOrigin = Hh3dCatalogDefaults.normalizeOrigin(res.request.url.toString())
                val reachable = res.code in 200..399
                DomainCheckResult(
                    url = target,
                    reachable = reachable,
                    latencyMs = latency,
                    statusCode = res.code,
                    resolvedUrl = if (finalOrigin != target) finalOrigin else null,
                    looksLikeSource = reachable && res.body?.string().orEmpty().contains("halim", ignoreCase = true),
                    message = when {
                        reachable && finalOrigin != target -> "Chuyển hướng → $finalOrigin (${latency}ms)"
                        reachable -> "Hoạt động tốt • HTTP ${res.code} (${latency}ms)"
                        res.code == 403 || res.code == 503 -> "Bị chặn Cloudflare (HTTP ${res.code})"
                        else -> "Lỗi HTTP ${res.code} (${latency}ms)"
                    }
                )
            }
        } catch (e: SourceMovedException) {
            DomainCheckResult(
                url = target,
                reachable = false,
                latencyMs = System.currentTimeMillis() - startMs,
                resolvedUrl = e.newOrigin,
                message = e.message.orEmpty()
            )
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startMs
            DomainCheckResult(
                url = target,
                reachable = false,
                latencyMs = latency,
                statusCode = 0,
                message = "Bị chặn hoặc mất mạng: ${e.localizedMessage ?: "Timeout"}"
            )
        }
    }

    private fun looksLikeChallengePage(html: String): Boolean {
        val lower = html.lowercase()
        return (lower.contains("cf-browser-verification") ||
            lower.contains("<title>just a moment...</title>") ||
            lower.contains("window._cf_chl_opt") ||
            lower.contains("attention required! | cloudflare")) &&
            !lower.contains("halim")
    }
}
