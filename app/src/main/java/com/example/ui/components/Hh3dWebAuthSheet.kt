package com.example.ui.components

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.os.Message
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.player.AdBlockFilter
import com.example.data.web.GoogleAccountHint
import com.example.data.web.GoogleSignInWatch
import com.example.data.web.WebLoginCookies
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.LoginCardBottom
import com.example.ui.theme.LoginCardTop
import com.example.ui.theme.LoginField
import com.example.ui.theme.LoginGold
import com.example.ui.theme.LoginGoldBright
import com.example.ui.theme.LoginGoldDim
import com.example.ui.theme.LoginMuted
import com.example.ui.theme.LoginOnGold
import com.example.ui.theme.LoginText
import com.example.ui.theme.SurfaceLow
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import kotlinx.coroutines.delay

@Composable
fun Hh3dWebAuthSheet(
    activeDomain: String,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onPasswordLogin: (username: String, password: String, remember: Boolean) -> Unit,
    onWebViewCookiesCaptured: (origin: String, cookieHeader: String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberPassword by remember { mutableStateOf(true) }
    var showPassword by remember { mutableStateOf(false) }
    var showGoogleWebDialog by remember { mutableStateOf(false) }
    var chosenAccount by remember { mutableStateOf<String?>(null) }

    val cleanOrigin = Hh3dCatalogDefaults.normalizeOrigin(activeDomain)
    val hostLabel = cleanOrigin.removePrefix("https://").removePrefix("http://")

    val accountPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode == Activity.RESULT_OK && !email.isNullOrBlank()) {
            WebLoginCookies.expireSourceLogin(cleanOrigin)
            chosenAccount = email
            showGoogleWebDialog = true
        }
    }

    fun chooseGoogleAccount() {
        chosenAccount = null
        val picker = AccountManager.newChooseAccountIntent(
            null, null, arrayOf("com.google"), null, null, null, null
        )
        try {
            accountPicker.launch(picker)
        } catch (_: ActivityNotFoundException) {
            showGoogleWebDialog = true
        }
    }

    val canSubmit = !isLoading && username.isNotBlank() && password.isNotBlank()
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LoginText,
        unfocusedTextColor = LoginText,
        focusedContainerColor = LoginField,
        unfocusedContainerColor = LoginField,
        disabledContainerColor = LoginField,
        cursorColor = LoginGoldBright,
        focusedBorderColor = LoginGold,
        unfocusedBorderColor = LoginGoldDim.copy(alpha = 0.35f),
        focusedLeadingIconColor = LoginGoldBright,
        unfocusedLeadingIconColor = LoginGoldDim,
        focusedTrailingIconColor = LoginGoldDim,
        unfocusedTrailingIconColor = LoginGoldDim,
        focusedPlaceholderColor = LoginMuted,
        unfocusedPlaceholderColor = LoginMuted
    )

    // Laid out like the source's own login form, so signing in looks the same here as on the website.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BgObsidian)
                .background(Brush.linearGradient(listOf(LoginCardTop, LoginCardBottom)))
                .border(1.dp, LoginGold.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(LoginGold.copy(alpha = 0.08f))
                        .border(2.dp, LoginGoldDim.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(Icons.Rounded.HistoryEdu, contentDescription = null, tint = LoginGoldBright)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ĐĂNG NHẬP",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = LoginGoldBright
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Đồng bộ phim với $hostLabel",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = LoginMuted
                )
                Spacer(modifier = Modifier.height(20.dp))

                OutlinedButton(
                    onClick = { chooseGoogleAccount() },
                    enabled = !isLoading,
                    border = BorderStroke(1.dp, LoginGoldDim.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LoginField,
                        contentColor = LoginText
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("web_login_google_oauth_button")
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_google),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Đăng nhập bằng Google", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = LoginGoldDim.copy(alpha = 0.3f))
                    Text(
                        text = "✦",
                        style = MaterialTheme.typography.labelSmall,
                        color = LoginGold,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = LoginGoldDim.copy(alpha = 0.3f))
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = { Text("Tên tài khoản", fontStyle = FontStyle.Italic) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(8.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Tên tài khoản" }
                        .testTag("web_login_username_input")
                )
                Spacer(modifier = Modifier.height(11.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Mật khẩu", fontStyle = FontStyle.Italic) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(8.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (canSubmit) onPasswordLogin(username, password, rememberPassword) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Mật khẩu" }
                        .testTag("web_login_password_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = rememberPassword,
                            enabled = !isLoading,
                            role = Role.Checkbox,
                            onValueChange = { rememberPassword = it }
                        )
                        .padding(vertical = 12.dp)
                        .testTag("web_login_remember_password"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberPassword,
                        onCheckedChange = null,
                        enabled = !isLoading,
                        colors = CheckboxDefaults.colors(
                            checkedColor = LoginGold,
                            uncheckedColor = LoginGoldDim,
                            checkmarkColor = LoginOnGold
                        )
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ghi nhớ mật khẩu trên máy", style = MaterialTheme.typography.bodySmall, color = LoginText)
                        Text(
                            "Được mã hóa, để đăng nhập lại khi đổi nguồn",
                            style = MaterialTheme.typography.bodySmall,
                            color = LoginMuted
                        )
                    }
                }

                Button(
                    onClick = { onPasswordLogin(username, password, rememberPassword) },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = LoginOnGold,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = LoginOnGold
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .alpha(if (canSubmit || isLoading) 1f else 0.45f)
                        .background(
                            Brush.verticalGradient(listOf(LoginGoldBright, LoginGold, LoginGoldDim)),
                            RoundedCornerShape(8.dp)
                        )
                        .testTag("web_login_password_submit_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = LoginOnGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Đang đăng nhập...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Đăng nhập", fontWeight = FontWeight.Bold)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = LoginGoldDim)
            }
        }
    }

    if (showGoogleWebDialog) {
        WebGoogleOAuthDialog(
            activeOrigin = cleanOrigin,
            accountEmail = chosenAccount,
            onDismiss = { showGoogleWebDialog = false },
            onCaptured = { capturedOrigin, cookieHeader ->
                showGoogleWebDialog = false
                onWebViewCookiesCaptured(capturedOrigin, cookieHeader)
            }
        )
    }
}

private const val MAX_BROWSER_RESTARTS = 3

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebGoogleOAuthDialog(
    activeOrigin: String,
    accountEmail: String?,
    onDismiss: () -> Unit,
    onCaptured: (origin: String, cookieHeader: String) -> Unit
) {
    val targetRedirect = remember(activeOrigin) {
        runCatching { URLEncoder.encode("$activeOrigin/lich-su", "UTF-8") }
            .getOrDefault("$activeOrigin/lich-su")
    }
    // Must start in the embedded browser: the source sets a cookie here and checks it when Google returns.
    val startUrl = remember(activeOrigin, targetRedirect) {
        "$activeOrigin/auth/google?redirect=$targetRedirect"
    }
    val startHeaders = mapOf("Referer" to "$activeOrigin/")
    val originHost = remember(activeOrigin) {
        runCatching { java.net.URI(activeOrigin).host?.lowercase().orEmpty() }.getOrDefault("")
    }

    var isLoading by remember { mutableStateOf(true) }
    var blockedRedirects by remember { mutableIntStateOf(0) }
    var currentTitle by remember { mutableStateOf("Đăng nhập Google trên $originHost") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var alreadyCaptured by remember { mutableStateOf(false) }

    // Google may return to its authorization page later in the flow; only the first request gets the account.
    var hintPending by remember { mutableStateOf(accountEmail != null) }

    fun withChosenAccount(url: String): String? {
        if (!hintPending || accountEmail == null) return null
        return GoogleAccountHint.apply(url, accountEmail)?.also { hintPending = false }
    }

    // Once only, so an address the user clears or changes is left alone.
    var emailFilled by remember { mutableStateOf(false) }

    fun fillChosenAccount(view: WebView?, url: String?) {
        if (emailFilled || accountEmail == null) return
        val script = GoogleAccountHint.fillEmailScript(url.orEmpty(), accountEmail) ?: return
        view?.evaluateJavascript(script) { if (it == "true") emailFilled = true }
    }

    // Raised to replace the browser when Android kills it, which happens on phones short of memory
    // while the user approves the sign-in in another app.
    var browserGeneration by remember { mutableIntStateOf(0) }

    fun prepareRestart() {
        hintPending = accountEmail != null
        emailFilled = false
    }

    LaunchedEffect(Unit) {
        val cookies = CookieManager.getInstance()
        fun googleCookies() = cookies.getCookie(GoogleSignInWatch.GOOGLE_ACCOUNTS)
        val watch = GoogleSignInWatch(GoogleSignInWatch.sessionOf(googleCookies()))
        while (!alreadyCaptured) {
            delay(1_000)
            val view = webViewRef ?: continue
            if (watch.isStuck(view.url, googleCookies(), SystemClock.elapsedRealtime())) {
                // Google already knows the user, so starting over passes straight through to the source.
                prepareRestart()
                view.loadUrl(startUrl, startHeaders)
            }
        }
    }

    fun checkCookieAndComplete(loadedUrl: String?) {
        if (alreadyCaptured) return
        val cm = CookieManager.getInstance()
        val candidateUrls = listOfNotNull(loadedUrl, activeOrigin).distinct()
        for (candidate in candidateUrls) {
            val cookieStr = cm.getCookie(candidate).orEmpty()
            if (cookieStr.contains("wordpress_logged_in_", ignoreCase = true)) {
                alreadyCaptured = true
                onCaptured(activeOrigin, cookieStr)
                return
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = BgObsidian,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = SurfaceLow,
                    border = BorderStroke(0.5.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (blockedRedirects > 0) {
                                    "Đã chặn $blockedRedirects chuyển hướng QC/tiếp thị"
                                } else {
                                    "Tự động lưu phiên khi đăng nhập xong"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSub,
                                maxLines = 1
                            )
                        }
                        if (blockedRedirects > 0) {
                            StatusBadge(
                                text = "Chặn $blockedRedirects",
                                containerColor = EmeraldContainer,
                                contentColor = EmeraldSub,
                                icon = Icons.Rounded.Shield
                            )
                        }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Tải lại")
                        }
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        color = AmberPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(BgObsidian)
                ) {
                    key(browserGeneration) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            onRelease = { view ->
                                if (webViewRef === view) webViewRef = null
                                view.stopLoading()
                                view.destroy()
                            },
                            factory = { ctx ->
                                CookieManager.getInstance().setAcceptCookie(true)
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        javaScriptCanOpenWindowsAutomatically = false
                                        setSupportMultipleWindows(true)
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        // Strip WebView '; wv' token so Google OAuth accepts in-app sign-in cleanly
                                        userAgentString = userAgentString.replace("; wv)", ")").replace("; wv;", ";")
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onCreateWindow(
                                            view: WebView?,
                                            isDialog: Boolean,
                                            isUserGesture: Boolean,
                                            resultMsg: Message?
                                        ): Boolean {
                                            blockedRedirects++
                                            return false
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): WebResourceResponse? {
                                            val reqUrl = request?.url?.toString().orEmpty()
                                            if (reqUrl.isNotBlank() && AdBlockFilter.isAdRequest(reqUrl)) {
                                                view?.post { blockedRedirects++ }
                                                return WebResourceResponse(
                                                    "text/plain",
                                                    "UTF-8",
                                                    ByteArrayInputStream(ByteArray(0))
                                                )
                                            }
                                            return super.shouldInterceptRequest(view, request)
                                        }

                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            isLoading = true
                                            val lower = url.orEmpty().lowercase()
                                            if (!lower.contains("accounts.google.com") && !lower.contains("google.com")) {
                                                view?.evaluateJavascript(AdBlockFilter.COSMETIC_AD_BLOCK_JS, null)
                                            }
                                            checkCookieAndComplete(url)
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val target = request?.url?.toString().orEmpty()
                                            if (AdBlockFilter.isBlockedAuthNavigation(target, activeOrigin)) {
                                                blockedRedirects++
                                                return true
                                            }
                                            val hinted = if (request?.isForMainFrame == true) withChosenAccount(target) else null
                                            if (hinted != null) {
                                                view?.loadUrl(hinted)
                                                return true
                                            }
                                            checkCookieAndComplete(target)
                                            return false
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            isLoading = false
                                            view?.title?.takeIf { it.isNotBlank() }?.let { currentTitle = it }
                                            val lower = url.orEmpty().lowercase()
                                            if (!lower.contains("accounts.google.com") && !lower.contains("google.com")) {
                                                view?.evaluateJavascript(AdBlockFilter.COSMETIC_AD_BLOCK_JS, null)
                                            }
                                            fillChosenAccount(view, url)
                                            CookieManager.getInstance().flush()
                                            checkCookieAndComplete(url)
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            webViewRef = null
                                            if (browserGeneration < MAX_BROWSER_RESTARTS) {
                                                prepareRestart()
                                                browserGeneration++
                                            } else {
                                                onDismiss()
                                            }
                                            return true
                                        }
                                    }
                                    loadUrl(startUrl, startHeaders)
                                    webViewRef = this
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
