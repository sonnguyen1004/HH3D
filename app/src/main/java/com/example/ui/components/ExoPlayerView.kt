package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.firebase.findActivity
import com.example.data.scraper.Hh3dNetworkClient
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.MonoMetricStyle
import kotlinx.coroutines.delay

enum class VideoScaleMode(val label: String) {
    FIT("Vừa khung"),
    ZOOM("Phóng đầy"),
    FILL("Giãn full");

    fun next(): VideoScaleMode = entries[(ordinal + 1) % entries.size]
}

@OptIn(UnstableApi::class)
private fun VideoScaleMode.toResizeMode(): Int = when (this) {
    VideoScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoScaleMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    VideoScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
}

@OptIn(UnstableApi::class)
@Composable
fun Hh3dExoPlayerView(
    streamUrl: String,
    headers: Map<String, String>,
    mimeType: String?,
    playbackSpeed: Float,
    seekToInitialMs: Long,
    scaleMode: VideoScaleMode = VideoScaleMode.FIT,
    gesturesEnabled: Boolean = true,
    skipTriggerCount: Int = 0,
    onProgressTick: (positionMs: Long, durationMs: Long) -> Unit,
    onEnded: () -> Unit,
    onErrorFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var isBuffering by remember { mutableStateOf(true) }
    var seekHudText by remember { mutableStateOf<String?>(null) }
    var seekHudIsForward by remember { mutableStateOf(true) }
    var adjustHudLabel by remember { mutableStateOf<String?>(null) }
    var adjustHudIsBrightness by remember { mutableStateOf(true) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.05f..1f } ?: 0.6f
        )
    }

    val exoPlayer = remember(streamUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(Hh3dNetworkClient.PRIMARY_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build().apply {
                val mediaBuilder = MediaItem.Builder().setUri(streamUrl)
                when {
                    mimeType?.contains("mpegURL", true) == true || streamUrl.contains(".m3u8", true) ->
                        mediaBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                    mimeType?.contains("mp4", true) == true || streamUrl.contains(".mp4", true) ->
                        mediaBuilder.setMimeType(MimeTypes.VIDEO_MP4)
                }
                setMediaItem(mediaBuilder.build())
                if (seekToInitialMs > 5_000L) seekTo(seekToInitialMs)
                playWhenReady = true
                prepare()
            }
    }

    LaunchedEffect(playbackSpeed, exoPlayer) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    // Trigger Skip Intro (+85s) whenever button is pressed
    LaunchedEffect(skipTriggerCount) {
        if (skipTriggerCount > 0) {
            val dur = exoPlayer.duration
            val target = (exoPlayer.currentPosition + 85_000L).let {
                if (dur > 0L) it.coerceAtMost(dur - 1_000L) else it
            }
            exoPlayer.seekTo(target.coerceAtLeast(0L))
            seekHudIsForward = true
            seekHudText = "+85s"
        }
    }

    // Auto-hide HUD badges
    LaunchedEffect(seekHudText) {
        if (seekHudText != null) {
            delay(850L)
            seekHudText = null
        }
    }
    LaunchedEffect(adjustHudLabel) {
        if (adjustHudLabel != null) {
            delay(950L)
            adjustHudLabel = null
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(10_000L)
            if (exoPlayer.isPlaying && exoPlayer.duration > 0L) {
                onProgressTick(exoPlayer.currentPosition, exoPlayer.duration)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                onErrorFallback()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    onProgressTick(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                    onEnded()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            // Reset screen brightness override when leaving player
            activity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = attrs
            }
            if (exoPlayer.duration > 0L) {
                onProgressTick(exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                    player = exoPlayer
                    useController = gesturesEnabled
                    resizeMode = scaleMode.toResizeMode()
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setShowFastForwardButton(true)
                    setShowRewindButton(true)
                    setControllerShowTimeoutMs(3200)
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = scaleMode.toResizeMode()
                view.useController = gesturesEnabled
            }
        )

        // Invisible left/right edge gesture strips for double-tap seek & vertical brightness/volume
        if (gesturesEnabled) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left zone: double-tap -10s, drag brightness
                Box(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxSize()
                        .padding(vertical = 48.dp)
                        .pointerInput(exoPlayer) {
                            detectTapGestures(
                                onDoubleTap = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                    seekHudIsForward = false
                                    seekHudText = "-10s"
                                }
                            )
                        }
                        .pointerInput(activity) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val act = activity ?: return@detectVerticalDragGestures
                                val next = (currentBrightness - dragAmount / 520f).coerceIn(0.05f, 1f)
                                currentBrightness = next
                                val lp = act.window.attributes
                                lp.screenBrightness = next
                                act.window.attributes = lp
                                adjustHudIsBrightness = true
                                adjustHudLabel = "Sáng ${(next * 100).toInt()}%"
                            }
                        }
                )
                Box(modifier = Modifier.weight(0.36f).fillMaxSize())
                // Right zone: double-tap +10s, drag volume
                Box(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxSize()
                        .padding(vertical = 48.dp)
                        .pointerInput(exoPlayer) {
                            detectTapGestures(
                                onDoubleTap = {
                                    val dur = exoPlayer.duration
                                    val target = exoPlayer.currentPosition + 10_000L
                                    exoPlayer.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                                    seekHudIsForward = true
                                    seekHudText = "+10s"
                                }
                            )
                        }
                        .pointerInput(audioManager) {
                            var accum = 0f
                            detectVerticalDragGestures(
                                onDragEnd = { accum = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    accum += -dragAmount
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    if (kotlin.math.abs(accum) >= 34f) {
                                        val delta = if (accum > 0f) 1 else -1
                                        accum = 0f
                                        val nextVol = (curVol + delta).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        val pct = (nextVol * 100f / maxVol).toInt()
                                        adjustHudIsBrightness = false
                                        adjustHudLabel = "Âm lượng $pct%"
                                    }
                                }
                            )
                        }
                )
            }
        }

        // Amber buffering loader
        if (isBuffering) {
            CircularProgressIndicator(
                color = AmberPrimary,
                strokeWidth = 2.8.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp)
            )
        }

        // Seek feedback HUD pill
        AnimatedVisibility(
            visible = seekHudText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (seekHudIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (seekHudIsForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = seekHudText.orEmpty(),
                        style = MonoMetricStyle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Brightness / Volume HUD pill
        AnimatedVisibility(
            visible = adjustHudLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (adjustHudIsBrightness) Icons.Rounded.Brightness6 else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = adjustHudLabel.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
