package com.example.data

import android.webkit.CookieManager
import com.example.data.web.WebLoginCookies
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Expiring a single cookie needs a real browser: see SourceLoginExpiryTest on a device. */
@RunWith(RobolectricTestRunner::class)
class WebLoginCookiesTest {

    @Test
    fun `signing out forgets the source and Google`() {
        val source = "https://hoathinh3d.si"
        val google = "https://accounts.google.com"
        val cookies = CookieManager.getInstance()
        cookies.setCookie(source, "wordpress_logged_in_abc=old; path=/")
        cookies.setCookie(google, "SID=google; path=/")

        WebLoginCookies.clearAll()

        assertTrue(cookies.getCookie(source).isNullOrEmpty())
        assertTrue(cookies.getCookie(google).isNullOrEmpty())
    }
}
