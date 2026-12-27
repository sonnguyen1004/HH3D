package com.example.data.web

import android.webkit.CookieManager
import java.net.URI

/** Sign-in state kept by the embedded browser, separate from the app's own session. */
object WebLoginCookies {

    private const val LOGIN_COOKIE_PREFIX = "wordpress_logged_in_"

    /** Forgets every site the embedded browser is signed in to, including Google. */
    fun clearAll() {
        // A phone whose WebView is missing or updating has nothing to clear.
        val cookies = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        cookies.removeAllCookies(null)
        cookies.flush()
    }

    /** Drops the previous login of [origin] so it is not mistaken for the account just chosen. */
    fun expireSourceLogin(origin: String) {
        val cookies = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        val host = runCatching { URI(origin).host }.getOrNull() ?: return
        cookies.getCookie(origin).orEmpty()
            .split(';')
            .map { it.substringBefore('=').trim() }
            .filter { it.startsWith(LOGIN_COOKIE_PREFIX, ignoreCase = true) }
            .forEach { name ->
                // A cookie is only replaced by one with the same domain, so cover both ways a site can set it.
                val expired = "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/"
                cookies.setCookie(origin, expired)
                cookies.setCookie(origin, "$expired; Domain=$host")
            }
        cookies.flush()
    }
}
