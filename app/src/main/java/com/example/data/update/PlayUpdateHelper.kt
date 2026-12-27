package com.example.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface PlayUpdateState {
    data object Idle : PlayUpdateState
    data object Checking : PlayUpdateState
    data class UpToDate(val versionName: String, val versionCode: Int) : PlayUpdateState
    data class Available(
        val availableVersionCode: Int,
        val isFlexibleAllowed: Boolean
    ) : PlayUpdateState
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long) : PlayUpdateState
    data object ReadyToInstall : PlayUpdateState
    data class Unavailable(val reason: String) : PlayUpdateState
}

class PlayUpdateHelper(context: Context) {

    private val appContext = context.applicationContext
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(appContext)
    private var cachedUpdateInfo: AppUpdateInfo? = null

    private val _state = MutableStateFlow<PlayUpdateState>(
        PlayUpdateState.Idle
    )
    val state: StateFlow<PlayUpdateState> = _state.asStateFlow()

    private val installListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                _state.value = PlayUpdateState.Downloading(
                    bytesDownloaded = installState.bytesDownloaded(),
                    totalBytes = installState.totalBytesToDownload()
                )
            }
            InstallStatus.DOWNLOADED -> {
                _state.value = PlayUpdateState.ReadyToInstall
            }
            InstallStatus.INSTALLED -> {
                _state.value = PlayUpdateState.UpToDate(
                    versionName = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE
                )
            }
            InstallStatus.FAILED, InstallStatus.CANCELED -> {
                _state.value = PlayUpdateState.Unavailable(
                    "Cập nhật tạm dừng hoặc chưa hoàn tất trên Google Play."
                )
            }
            else -> Unit
        }
    }

    fun registerListener() {
        runCatching { appUpdateManager.registerListener(installListener) }
    }

    fun unregisterListener() {
        runCatching { appUpdateManager.unregisterListener(installListener) }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (!silent) {
            _state.value = PlayUpdateState.Checking
        }
        runCatching {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    cachedUpdateInfo = info
                    when {
                        info.installStatus() == InstallStatus.DOWNLOADED -> {
                            _state.value = PlayUpdateState.ReadyToInstall
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                            _state.value = PlayUpdateState.Available(
                                availableVersionCode = info.availableVersionCode(),
                                isFlexibleAllowed = true
                            )
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> {
                            _state.value = PlayUpdateState.Available(
                                availableVersionCode = info.availableVersionCode(),
                                isFlexibleAllowed = false
                            )
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE -> {
                            if (!silent) {
                                _state.value = PlayUpdateState.UpToDate(
                                    versionName = BuildConfig.VERSION_NAME,
                                    versionCode = BuildConfig.VERSION_CODE
                                )
                            }
                        }
                        else -> {
                            if (!silent) {
                                _state.value = PlayUpdateState.Unavailable(
                                    "Chưa có bản cập nhật mới từ Google Play."
                                )
                            }
                        }
                    }
                }
                .addOnFailureListener {
                    if (!silent) {
                        _state.value = PlayUpdateState.Unavailable(
                            "Bản cài này chưa kết nối với Google Play Store. Dùng nút bên dưới để mở trang ứng dụng trong Play / Personal Library."
                        )
                    }
                }
        }.onFailure {
            if (!silent) {
                _state.value = PlayUpdateState.Unavailable(
                    "Thiết bị chưa có dịch vụ Google Play Store để kiểm tra cập nhật trực tiếp."
                )
            }
        }
    }

    fun launchUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        val info = cachedUpdateInfo ?: return false
        val updateType = if (info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
            AppUpdateType.FLEXIBLE
        } else {
            AppUpdateType.IMMEDIATE
        }
        return runCatching {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        }.getOrDefault(false)
    }

    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
    }

    fun openPlayStoreListing(context: Context) {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
        }
    }
}
