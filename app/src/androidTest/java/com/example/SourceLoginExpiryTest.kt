package com.example

import android.webkit.CookieManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.web.WebLoginCookies
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Uses made-up hosts only, so a real sign-in on the device is left alone. */
@RunWith(AndroidJUnit4::class)
class SourceLoginExpiryTest {

    @Test
    fun dropsOnlyTheOldLoginOfTheSource() {
        val source = "https://source-check.test"
        val other = "https://other-check.test"
        set(source, "wordpress_logged_in_a=old; Path=/; Secure; HttpOnly")
        set(source, "wordpress_logged_in_b=old; Path=/; Domain=source-check.test; Secure; HttpOnly")
        set(source, "cf_clearance=ok; Path=/; Secure")
        set(other, "wordpress_logged_in_a=other; Path=/")
        assertTrue(read(source).contains("wordpress_logged_in_a=old"))
        assertTrue(read(source).contains("wordpress_logged_in_b=old"))

        InstrumentationRegistry.getInstrumentation().runOnMainSync { WebLoginCookies.expireSourceLogin(source) }

        val left = read(source)
        assertFalse(left, left.contains("wordpress_logged_in_"))
        assertTrue(left, left.contains("cf_clearance=ok"))
        assertTrue(read(other).contains("wordpress_logged_in_a=other"))

        set(source, "cf_clearance=; Max-Age=0; Path=/")
        set(other, "wordpress_logged_in_a=; Max-Age=0; Path=/")
    }

    private fun read(url: String) = CookieManager.getInstance().getCookie(url).orEmpty()

    private fun set(url: String, cookie: String) {
        val done = CountDownLatch(1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            CookieManager.getInstance().setCookie(url, cookie) { done.countDown() }
        }
        assertTrue(done.await(5, TimeUnit.SECONDS))
    }
}
