package com.example.data.web

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Prefills Google's sign-in page with the account the user picked on the device. */
object GoogleAccountHint {

    private val authorizationPaths = setOf("/o/oauth2/auth", "/o/oauth2/v2/auth")

    /** Returns null when [url] is not a fresh Google authorization request, so the account goes nowhere else. */
    fun apply(url: String, email: String): String? {
        if (email.isBlank()) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val isGoogle = uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("accounts.google.com", ignoreCase = true)
        if (!isGoogle || uri.path !in authorizationPaths) return null

        val params = uri.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() }
        val names = params.map { it.substringBefore('=') }
        if ("client_id" !in names || "login_hint" in names) return null

        // The user has just chosen the account, so Google does not need to ask again.
        val kept = params.mapNotNull { if (it.startsWith("prompt=")) withoutAccountChooser(it) else it }
        val query = (kept + "login_hint=${encode(email.trim())}").joinToString("&")
        return "https://accounts.google.com${uri.rawPath}?$query"
    }

    private fun withoutAccountChooser(prompt: String): String? {
        val values = URLDecoder.decode(prompt.substringAfter('='), "UTF-8")
            .split(' ')
            .filter { it.isNotBlank() && it != "select_account" }
        return if (values.isEmpty()) null else "prompt=${encode(values.joinToString(" "))}"
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}
