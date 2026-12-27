package com.example.data.model

import java.io.IOException
import java.net.URI

/** Rules for the source website address, which the user always enters by hand (see docs/adr/0002). */
object SourceAddress {

    private val HOST = Regex("""^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$""")

    /** Returns the clean https origin for what the user typed, or a failure whose message can be shown to them. */
    fun parse(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotBlank() && !trimmed.equals("https://", ignoreCase = true)) {
            "Hãy nhập tên miền, ví dụ hoathinh3d.si"
        }
        require(!trimmed.startsWith("http://", ignoreCase = true)) {
            "Chỉ dùng được địa chỉ https:// để bảo vệ tài khoản của bạn."
        }
        val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val uri = runCatching { URI(withScheme) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        val valid = uri != null &&
            uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            HOST.matches(host) &&
            host.substringAfterLast('.').any { it.isLetter() }
        require(valid) { "Tên miền không hợp lệ. Ví dụ đúng: hoathinh3d.si" }
        "https://$host"
    }

    fun hostOf(url: String): String =
        runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")

    /** Same website, ignoring a leading "www.". */
    fun isSameSite(a: String, b: String): Boolean {
        val hostA = hostOf(a).removePrefix("www.")
        return hostA.isNotBlank() && hostA == hostOf(b).removePrefix("www.")
    }

    /**
     * Points a saved page address at [origin], keeping its path. Saved Phim outlive the address they
     * were saved from, so pages are always opened on the current source.
     */
    fun rebase(url: String, origin: String): String {
        val base = origin.trimEnd('/')
        val trimmed = url.trim()
        if (trimmed.isBlank()) return base
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return base + "/" + trimmed.trimStart('/')
        }
        val afterHost = trimmed.substringAfter("://").let { rest ->
            val cut = rest.indexOfAny(charArrayOf('/', '?', '#'))
            if (cut < 0) "" else rest.substring(cut)
        }
        return when {
            afterHost.isEmpty() -> base
            afterHost.startsWith("/") -> base + afterHost
            else -> "$base/$afterHost"
        }
    }
}

/** The source answered by sending us to a different website. The app never follows on its own. */
class SourceMovedException(val newOrigin: String) : IOException(
    "Nguồn đang chuyển hướng sang ${SourceAddress.hostOf(newOrigin)}. " +
        "Nếu bạn tin tưởng địa chỉ này, hãy tự nhập nó trong mục Đổi nguồn."
)
