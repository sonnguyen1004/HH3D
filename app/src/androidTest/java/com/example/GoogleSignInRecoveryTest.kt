package com.example

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ui.components.Hh3dWebAuthSheet
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a network. Uses example.com as the source and a made-up account, so no real sign-in is involved. */
@RunWith(AndroidJUnit4::class)
class GoogleSignInRecoveryTest {

    @get:Rule
    val compose = createComposeRule()

    private val google = "https://accounts.google.com/"

    // Stands in for the system account picker.
    private val picker = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                val data = Intent().putExtra(AccountManager.KEY_ACCOUNT_NAME, "someone@example.com")
                dispatchResult(requestCode, Activity.RESULT_OK, data)
            }
        }
    }

    @Before
    fun openGooglePage() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                Hh3dWebAuthSheet("https://example.com", false, null, {}, { _, _, _ -> }, { _, _ -> })
            }
        }
        compose.onNodeWithTag("web_login_google_oauth_button").performClick()
        waitForStartPage()
    }

    @After
    fun forgetFakeSession() {
        CookieManager.getInstance().setCookie(google, "SID=; Max-Age=0; Path=/")
    }

    @Test
    fun followsGoogleToItsCountryAddress() {
        onBrowser { it.evaluateJavascript("location.href='https://accounts.google.com.vn/accounts/SetSID'", null) }
        waitUntil { url().startsWith("https://accounts.google.com.vn/") }
    }

    @Test
    fun startsOverWhenTheVerificationPageKeepsSpinning() {
        val page = "${google}v3/signin/challenge/dp"
        onBrowser { it.loadDataWithBaseURL(page, "spinning", "text/html", "UTF-8", page) }
        waitUntil { url() == page }
        CookieManager.getInstance().setCookie(google, "SID=made-up; Path=/; Secure")
        waitForStartPage()
    }

    @Test
    fun opensAgainAfterAndroidKillsThePage() {
        val first = browser()
        onBrowser { it.loadUrl("chrome://crash") }
        waitUntil { browser().let { it != null && it !== first } }
        waitForStartPage()
    }

    private fun waitForStartPage() = waitUntil { url().startsWith("https://example.com/auth/google") }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000) { condition() }

    private fun url(): String = compose.runOnUiThread { browser()?.url }.orEmpty()

    private fun onBrowser(action: (WebView) -> Unit) = compose.runOnUiThread { action(checkNotNull(browser())) }

    private fun browser(): WebView? = WindowInspector.getGlobalWindowViews().firstNotNullOfOrNull(::find)

    private fun find(view: View): WebView? = when (view) {
        is WebView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
        else -> null
    }
}
