package com.example.ui.components

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.os.Build
import android.os.Message
import android.view.View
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
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.player.AdBlockFilter
import com.example.data.web.GoogleAccountHint
import com.example.data.web.WebLoginCookies
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SurfaceLow
import java.io.ByteArrayInputStream
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Hh3dWebAuthSheet(
    activeDomain: String,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onPasswordLogin: (username: String, password: String, remember: Boolean) -> Unit,
    onWebViewCookiesCaptured: (origin: String, cookieHeader: String) -> Unit,
    onResolveGoogleOAuthUrl: suspend (origin: String) -> String? = { null }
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Đăng nhập $hostLabel",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Đăng nhập bằng Google (dùng chung với $hostLabel) hoặc tài khoản web để đồng bộ 2 chiều lịch sử xem và phim theo dõi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Single Unified Google OAuth method
            Button(
                onClick = { chooseGoogleAccount() },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("web_login_google_oauth_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đăng nhập bằng Google", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = GlassBorder)
                Text(
                    text = "hoặc tài khoản & mật khẩu web",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = GlassBorder)
            }

            // Method 2: Username & password
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Tên đăng nhập hoặc Email") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web_login_username_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Mật khẩu web") },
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (!isLoading && username.isNotBlank() && password.isNotBlank()) {
                            onPasswordLogin(username, password, rememberPassword)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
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
                    .testTag("web_login_remember_password"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = rememberPassword, onCheckedChange = null, enabled = !isLoading)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lưu mật khẩu trên máy này", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Được mã hóa. Dùng để đăng nhập lại khi bạn đổi nguồn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = { onPasswordLogin(username, password, rememberPassword) },
                enabled = !isLoading && username.isNotBlank() && password.isNotBlank(),
                border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("web_login_password_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = AmberPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đang kết nối & tải lịch sử...")
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Đăng nhập bằng tài khoản web",
                        color = AmberPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showGoogleWebDialog) {
        WebGoogleOAuthDialog(
            activeOrigin = cleanOrigin,
            accountEmail = chosenAccount,
            onResolveGoogleOAuthUrl = onResolveGoogleOAuthUrl,
            onDismiss = { showGoogleWebDialog = false },
            onCaptured = { capturedOrigin, cookieHeader ->
                showGoogleWebDialog = false
                onWebViewCookiesCaptured(capturedOrigin, cookieHeader)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebGoogleOAuthDialog(
    activeOrigin: String,
    accountEmail: String?,
    onResolveGoogleOAuthUrl: suspend (origin: String) -> String?,
    onDismiss: () -> Unit,
    onCaptured: (origin: String, cookieHeader: String) -> Unit
) {
    val targetRedirect = remember(activeOrigin) {
        runCatching { URLEncoder.encode("$activeOrigin/lich-su", "UTF-8") }
            .getOrDefault("$activeOrigin/lich-su")
    }
    val fallbackStartUrl = remember(activeOrigin, targetRedirect) {
        "$activeOrigin/auth/google?redirect=$targetRedirect"
    }
    val originHost = remember(activeOrigin) {
        runCatching { java.net.URI(activeOrigin).host?.lowercase().orEmpty() }.getOrDefault("")
    }

    var resolvedStartUrl by remember(activeOrigin) { mutableStateOf<String?>(null) }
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

    LaunchedEffect(activeOrigin) {
        val startUrl = onResolveGoogleOAuthUrl(activeOrigin) ?: fallbackStartUrl
        resolvedStartUrl = withChosenAccount(startUrl) ?: startUrl
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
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

                if (isLoading || resolvedStartUrl == null) {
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
                    val launchUrl = resolvedStartUrl
                    if (launchUrl == null) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = AmberPrimary)
                            Text(
                                text = "Đang chuyển thẳng tới Google...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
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
                                            CookieManager.getInstance().flush()
                                            checkCookieAndComplete(url)
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                isLoading = false
                                                view?.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                                return true
                                            }
                                            return super.onRenderProcessGone(view, detail)
                                        }
                                    }
                                    val headers = if (launchUrl.startsWith(activeOrigin)) {
                                        mapOf("Referer" to "$activeOrigin/")
                                    } else {
                                        emptyMap()
                                    }
                                    loadUrl(launchUrl, headers)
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
