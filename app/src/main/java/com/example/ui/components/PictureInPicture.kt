package com.example.ui.components

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import com.example.data.firebase.findActivity

/** Keeps the video in a small window when the user leaves the app while [active]. Returns true inside it. */
@Composable
fun rememberPictureInPicture(active: Boolean): Boolean {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() as? ComponentActivity }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity == null) return false
    val supported = remember(activity) {
        activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    if (!supported) return false

    val currentActive by rememberUpdatedState(active)
    var inWindow by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }

    DisposableEffect(activity) {
        val onModeChanged = Consumer<PictureInPictureModeChangedInfo> { inWindow = it.isInPictureInPictureMode }
        // Android 12+ enters by itself through setAutoEnterEnabled.
        val onLeave = Runnable {
            if (currentActive && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                runCatching { activity.enterPictureInPictureMode(videoWindow(autoEnter = false)) }
            }
        }
        activity.addOnPictureInPictureModeChangedListener(onModeChanged)
        activity.addOnUserLeaveHintListener(onLeave)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(onModeChanged)
            activity.removeOnUserLeaveHintListener(onLeave)
            runCatching { activity.setPictureInPictureParams(videoWindow(autoEnter = false)) }
        }
    }
    LaunchedEffect(activity, active) {
        runCatching { activity.setPictureInPictureParams(videoWindow(autoEnter = active)) }
    }
    return inWindow
}

@RequiresApi(Build.VERSION_CODES.O)
private fun videoWindow(autoEnter: Boolean): PictureInPictureParams =
    PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter) }
        .build()
