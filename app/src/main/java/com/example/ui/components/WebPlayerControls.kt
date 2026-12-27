package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.findActivity
import com.example.data.player.WebPlayerController
import com.example.data.player.WebVideoState
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.MonoMetricStyle
import kotlinx.coroutines.delay

private const val SKIP_INTRO_MS = 85_000L
private const val STEP_MS = 10_000L
private const val AUTO_HIDE_MS = 3_500L

/** The app's own controls, drawn over the web frame once it has a video. */
@Composable
fun WebPlayerControls(
    state: WebVideoState,
    controller: WebPlayerController,
    visible: Boolean,
    onVisibleChange: (Boolean) -> Unit,
    locked: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val adjuster = remember(context) { ScreenAdjuster(context) }
    val currentVisible by rememberUpdatedState(visible)
    var hud by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(adjuster) { onDispose { adjuster.resetBrightness() } }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(900L)
            hud = null
        }
    }
    LaunchedEffect(visible, state.isPlaying, dragging) {
        if (visible && state.isPlaying && dragging == null) {
            delay(AUTO_HIDE_MS)
            onVisibleChange(false)
        }
    }

    // While locked this layer still swallows touches, so nothing below reacts.
    val gestures = if (locked) {
        Modifier.pointerInput(Unit) { detectTapGestures { } }
    } else {
        Modifier
            .pointerInput(controller) {
                detectTapGestures(
                    onTap = { onVisibleChange(!currentVisible) },
                    onDoubleTap = { offset ->
                        when {
                            offset.x < size.width * 0.35f -> {
                                controller.seekBy(-STEP_MS)
                                hud = "-10 giây"
                            }
                            offset.x > size.width * 0.65f -> {
                                controller.seekBy(STEP_MS)
                                hud = "+10 giây"
                            }
                            else -> controller.togglePlay()
                        }
                    }
                )
            }
            .pointerInput(adjuster) {
                var onLeft = true
                detectVerticalDragGestures(
                    onDragStart = { onLeft = it.x < size.width / 2f; adjuster.start() }
                ) { change, amount ->
                    change.consume()
                    val delta = -amount / size.height
                    hud = if (onLeft) "Độ sáng ${adjuster.changeBrightness(delta)}%" else "Âm lượng ${adjuster.changeVolume(delta)}%"
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(gestures)
            .semantics { contentDescription = "Khung video. Chạm để hiện hoặc ẩn điều khiển" }
    ) {
        if (state.isBuffering) {
            CircularProgressIndicator(
                color = AmberPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.align(Alignment.Center).size(64.dp)
            )
        }

        AnimatedVisibility(
            visible = visible && !locked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.seekBy(-STEP_MS) }, modifier = Modifier.size(48.dp).testTag("web_player_back_10")) {
                        Icon(Icons.Rounded.Replay10, "Lùi 10 giây", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    IconButton(
                        onClick = { controller.togglePlay() },
                        modifier = Modifier
                            .size(60.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .testTag("web_player_play_pause")
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (state.isPlaying) "Tạm dừng" else "Phát",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(onClick = { controller.seekBy(STEP_MS) }, modifier = Modifier.size(48.dp).testTag("web_player_forward_10")) {
                        Icon(Icons.Rounded.Forward10, "Tới 10 giây", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                        .padding(horizontal = 12.dp)
                ) {
                    val shownMs = dragging?.toLong() ?: state.positionMs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${formatTime(shownMs)} / ${formatTime(state.durationMs)}",
                            style = MonoMetricStyle,
                            color = Color.White
                        )
                        TextButton(
                            onClick = {
                                controller.seekBy(SKIP_INTRO_MS)
                                hud = "+85 giây"
                            },
                            modifier = Modifier.testTag("web_player_skip_intro")
                        ) {
                            Text("Bỏ qua +85s", color = AmberPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Slider(
                        value = shownMs.toFloat().coerceIn(0f, state.durationMs.toFloat()),
                        onValueChange = { dragging = it },
                        onValueChangeFinished = {
                            dragging?.let { controller.seekTo(it.toLong()) }
                            dragging = null
                        },
                        valueRange = 0f..state.durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = AmberPrimary,
                            activeTrackColor = AmberPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .semantics { contentDescription = "Vị trí phát" }
                            .testTag("web_player_seek_bar")
                    )
                }
            }
        }

        hud?.let { text ->
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 52.dp)
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    val hours = total / 3600
    val rest = "%02d:%02d".format((total % 3600) / 60, total % 60)
    return if (hours > 0) "$hours:$rest" else rest
}

/** Swipe adjustments for brightness (this window only) and media volume. */
private class ScreenAdjuster(context: Context) {
    private val activity: Activity? = context.findActivity()
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var brightness by mutableFloatStateOf(0.5f)
    private var volume by mutableFloatStateOf(0f)

    fun start() {
        activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.05f..1f }?.let { brightness = it }
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
    }

    private val maxVolume get() = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    fun changeBrightness(delta: Float): Int {
        brightness = (brightness + delta).coerceIn(0.05f, 1f)
        setWindowBrightness(brightness)
        return (brightness * 100).toInt()
    }

    fun changeVolume(delta: Float): Int {
        volume = (volume + delta).coerceIn(0f, 1f)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(volume * maxVolume), 0)
        return (volume * 100).toInt()
    }

    fun resetBrightness() = setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)

    private fun setWindowBrightness(value: Float) {
        activity?.window?.let { window -> window.attributes = window.attributes.apply { screenBrightness = value } }
    }
}
