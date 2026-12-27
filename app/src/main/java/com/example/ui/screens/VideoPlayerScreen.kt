package com.example.ui.screens

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.firebase.findActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.player.PlaybackServer
import com.example.data.player.WebPlayerController
import com.example.data.player.WebVideoState
import com.example.ui.components.WebPlayerControls
import com.example.ui.components.rememberPictureInPicture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.data.model.EpisodeItem
import com.example.data.model.EpisodeOrderHelper
import com.example.data.model.EpisodeLabels
import com.example.data.model.EpisodeServer
import com.example.data.model.MovieDetail
import com.example.data.model.ResolvedStream
import com.example.data.model.UiState
import com.example.ui.components.AdBlockingWebViewPlayer
import com.example.ui.components.Hh3dExoPlayerView
import com.example.ui.components.StatusBadge
import com.example.ui.components.VideoScaleMode
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.BgVideoBlack
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MonoMetricStyle

@Composable
fun VideoPlayerScreen(
    movie: MovieDetail,
    currentEpisode: EpisodeItem,
    servers: List<EpisodeServer>,
    selectedServerIndex: Int,
    streamState: UiState<ResolvedStream>,
    adBlockEnabled: Boolean,
    autoNextEpisode: Boolean,
    blockedAdsCount: Int,
    initialSeekMs: Long,
    incognitoMode: Boolean = false,
    onToggleIncognito: () -> Unit = {},
    onBack: () -> Unit,
    onSelectEpisode: (EpisodeItem) -> Unit,
    onSelectServer: (Int) -> Unit,
    onForceWebView: () -> Unit,
    onAdBlocked: () -> Unit,
    onProgressTick: (episode: EpisodeItem, positionMs: Long, durationMs: Long, completed: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isFullscreen by remember { mutableStateOf(false) }
    var isTheaterMode by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var scaleMode by remember { mutableStateOf(VideoScaleMode.FIT) }
    var skipIntroTrigger by remember { mutableIntStateOf(0) }
    var webReloadTrigger by remember { mutableIntStateOf(0) }
    var sortDescending by remember { mutableStateOf(true) }

    val currentServer = servers.getOrNull(selectedServerIndex) ?: servers.firstOrNull()
    val rawEpisodes = currentServer?.episodes.orEmpty()
    val chronologicalEpisodes = remember(rawEpisodes) { EpisodeOrderHelper.chronological(rawEpisodes) }
    val newestFirstEpisodes = remember(rawEpisodes) { EpisodeOrderHelper.newestFirst(rawEpisodes) }
    val episodeList = remember(chronologicalEpisodes, newestFirstEpisodes, sortDescending) {
        if (sortDescending) newestFirstEpisodes else chronologicalEpisodes
    }
    val currentEpIdx = chronologicalEpisodes.indexOfFirst {
        it.watchUrl == currentEpisode.watchUrl || it.slug == currentEpisode.slug
    }
    val prevEp = if (currentEpIdx > 0) chronologicalEpisodes.getOrNull(currentEpIdx - 1) else null
    val nextEp = if (currentEpIdx >= 0) chronologicalEpisodes.getOrNull(currentEpIdx + 1) else null
    val stream = (streamState as? UiState.Success)?.data
    val isDirectVideo = stream is ResolvedStream.DirectVideo

    val latestOnEnded by rememberUpdatedState { if (autoNextEpisode && nextEp != null) onSelectEpisode(nextEp) }
    val latestOnProgress by rememberUpdatedState(onProgressTick)
    // Bound to the episode it was made for, so a late report never lands on the next one.
    val webController = remember(stream) {
        (stream as? ResolvedStream.EmbedWebView)?.let {
            WebPlayerController(
                startAtMs = initialSeekMs,
                onProgress = { pos, dur -> latestOnProgress(currentEpisode, pos, dur, pos >= dur - 15_000L) },
                onEnded = { latestOnEnded() }
            )
        }
    }
    DisposableEffect(webController) { onDispose { webController?.release() } }
    LaunchedEffect(webController, playbackSpeed) { webController?.setSpeed(playbackSpeed) }
    LaunchedEffect(webController) {
        while (webController != null) {
            delay(2_000L)
            webController.checkAlive()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { webController?.pause() }

    val noVideo = remember { MutableStateFlow<WebVideoState?>(null) }
    val noServers = remember { MutableStateFlow<List<PlaybackServer>>(emptyList()) }
    val noSelection = remember { MutableStateFlow<String?>(null) }
    val webVideo by (webController?.state ?: noVideo).collectAsStateWithLifecycle()
    val playbackServers by (webController?.servers ?: noServers).collectAsStateWithLifecycle()
    val selectedPlaybackServer by (webController?.selectedServerId ?: noSelection).collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    val inSmallWindow = rememberPictureInPicture(active = isDirectVideo || webVideo?.isPlaying == true)

    // Cinema mode animated ambient lighting
    val pageBackground by animateColorAsState(
        targetValue = if (isFullscreen || isTheaterMode) BgVideoBlack else BgObsidian,
        animationSpec = tween(durationMillis = 320),
        label = "cinemaBg"
    )
    val contentDimAlpha by animateFloatAsState(
        targetValue = if (isTheaterMode) 0.34f else 1f,
        animationSpec = tween(durationMillis = 320),
        label = "cinemaDim"
    )

    fun setImmersive(enabled: Boolean) {
        val act = activity ?: return
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        if (enabled) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler {
        when {
            isLocked -> isLocked = false
            isFullscreen -> {
                isFullscreen = false
                setImmersive(false)
            }
            isTheaterMode -> isTheaterMode = false
            else -> onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            setImmersive(false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        // Cinema / Standard / Fullscreen Pure-Black OLED Player Frame
        val frameModifier = when {
            isFullscreen || inSmallWindow -> Modifier
                .fillMaxSize()
                .background(BgVideoBlack)
            isTheaterMode -> Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .aspectRatio(16f / 10f)
                .background(BgVideoBlack)
                .border(
                    width = 1.dp,
                    color = AmberPrimary.copy(alpha = 0.28f)
                )
            else -> Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(BgVideoBlack)
        }

        Box(modifier = frameModifier) {
            when (streamState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = AmberPrimary, strokeWidth = 2.5.dp)
                        Text(
                            text = "Đang tách luồng video...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = streamState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        OutlinedButton(onClick = onForceWebView) {
                            Text("Mở bằng WebView dự phòng", color = AmberPrimary)
                        }
                    }
                }

                is UiState.Success -> {
                    when (val stream = streamState.data) {
                        is ResolvedStream.DirectVideo -> {
                            Hh3dExoPlayerView(
                                streamUrl = stream.url,
                                headers = stream.headers,
                                mimeType = stream.mimeType,
                                playbackSpeed = playbackSpeed,
                                seekToInitialMs = initialSeekMs,
                                scaleMode = scaleMode,
                                gesturesEnabled = !isLocked && !inSmallWindow,
                                skipTriggerCount = skipIntroTrigger,
                                onProgressTick = { pos, dur ->
                                    val done = dur > 0L && pos >= dur - 15_000L
                                    onProgressTick(currentEpisode, pos, dur, done)
                                },
                                onEnded = {
                                    if (autoNextEpisode && nextEp != null) {
                                        onSelectEpisode(nextEp)
                                    }
                                },
                                onErrorFallback = onForceWebView
                            )
                        }

                        is ResolvedStream.EmbedWebView -> {
                            webController?.let { controller ->
                                key(controller) {
                                    AdBlockingWebViewPlayer(
                                        url = stream.embedUrl,
                                        referer = stream.referer,
                                        allowedHosts = stream.allowedHosts,
                                        adBlockEnabled = adBlockEnabled,
                                        controller = controller,
                                        reloadTrigger = webReloadTrigger,
                                        onFullscreenChanged = { enterFs ->
                                            isFullscreen = enterFs
                                            setImmersive(enterFs)
                                        },
                                        onAdBlocked = onAdBlocked
                                    )
                                }
                                val video = webVideo
                                if (video != null && !inSmallWindow) {
                                    WebPlayerControls(
                                        state = video,
                                        controller = controller,
                                        visible = controlsVisible,
                                        onVisibleChange = { controlsVisible = it },
                                        locked = isLocked
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top bar: follows the app's controls when they are on screen, always shown otherwise
            if (inSmallWindow) {
                // Only the video fits here
            } else if (!isLocked) {
                if (webVideo == null || controlsVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) {
                                    isFullscreen = false
                                    setImmersive(false)
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = Color.White
                            )
                        }
                        if (isFullscreen || isTheaterMode) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(EpisodeLabels.display(currentEpisode.label))
                                        if (isTheaterMode) append(" • Rạp phim")
                                        if (incognitoMode) append(" • Ẩn danh")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (adBlockEnabled && blockedAdsCount > 0) {
                            StatusBadge(
                                text = "Đã chặn $blockedAdsCount",
                                containerColor = EmeraldContainer.copy(alpha = 0.88f),
                                contentColor = EmeraldSub,
                                icon = Icons.Rounded.Shield
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        IconButton(
                            onClick = onToggleIncognito,
                            modifier = Modifier.testTag("player_overlay_incognito_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = if (incognitoMode) "Tắt ẩn danh" else "Bật xem ẩn danh",
                                tint = if (incognitoMode) AmberPrimary else Color.White
                            )
                        }

                        if (!isFullscreen) {
                            IconButton(
                                onClick = { isTheaterMode = !isTheaterMode },
                                modifier = Modifier.testTag("player_overlay_theater_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Theaters,
                                    contentDescription = if (isTheaterMode) "Bật đèn" else "Chế độ rạp phim",
                                    tint = if (isTheaterMode) AmberPrimary else Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                isFullscreen = !isFullscreen
                                setImmersive(isFullscreen)
                            },
                            modifier = Modifier.testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) "Thu nhỏ" else "Toàn màn hình",
                                tint = Color.White
                            )
                        }
                    }
                }
                }
            } else {
                // Touch-locked shield pill
                Surface(
                    onClick = { isLocked = false },
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(14.dp)
                        .testTag("player_unlock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = "Mở khóa màn hình",
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Mở khóa",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (!isFullscreen && !inSmallWindow) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentDimAlpha },
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Cinema mode subtle status indicator pill
                if (isTheaterMode) {
                    item {
                        Surface(
                            onClick = { isTheaterMode = false },
                            shape = RoundedCornerShape(12.dp),
                            color = AmberPrimary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_exit_theater_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Theaters, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Đang bật chế độ Rạp phim (Tắt đèn)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AmberPrimary
                                    )
                                }
                                Text(
                                    text = "Bật đèn",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Title & active episode info
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(
                                text = EpisodeLabels.display(currentEpisode.label),
                                containerColor = AmberPrimary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                            val modeLabel = when ((streamState as? UiState.Success)?.data) {
                                is ResolvedStream.DirectVideo -> "ExoPlayer HD"
                                is ResolvedStream.EmbedWebView -> if (adBlockEnabled) "Khung Video Sạch" else "Khung Video Web"
                                else -> "Đang tải..."
                            }
                            StatusBadge(
                                text = modeLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                            if (currentServer != null) {
                                StatusBadge(
                                    text = currentServer.serverName,
                                    containerColor = EmeraldContainer,
                                    contentColor = EmeraldSub
                                )
                            }
                        }
                    }
                }

                // Primary prev/next/speed controls
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { prevEp?.let(onSelectEpisode) },
                            enabled = prevEp != null,
                            border = BorderStroke(1.dp, GlassBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("player_prev_ep")
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Trước", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { nextEp?.let(onSelectEpisode) },
                            enabled = nextEp != null,
                            border = BorderStroke(1.dp, GlassBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("player_next_ep")
                        ) {
                            Text("Tiếp", maxLines = 1)
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        }

                        Box {
                            OutlinedButton(
                                onClick = { speedMenuOpen = true },
                                border = BorderStroke(1.dp, GlassBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("player_speed_button")
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${playbackSpeed}x", style = MonoMetricStyle)
                            }
                            DropdownMenu(
                                expanded = speedMenuOpen,
                                onDismissRequest = { speedMenuOpen = false }
                            ) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                    DropdownMenuItem(
                                        text = { Text("${spd}x") },
                                        onClick = {
                                            playbackSpeed = spd
                                            speedMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Pro Controls Strip: Rạp phim, Tua mở đầu (+85s), Tỷ lệ, Khóa, WebView / Tải lại
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            PlayerToolChip(
                                label = if (isTheaterMode) "Bật đèn" else "Rạp phim",
                                icon = Icons.Rounded.Theaters,
                                highlighted = isTheaterMode,
                                onClick = { isTheaterMode = !isTheaterMode },
                                testTag = "player_theater_button"
                            )
                        }
                        item {
                            PlayerToolChip(
                                label = if (incognitoMode) "Đang ẩn danh" else "Ẩn danh",
                                icon = Icons.Rounded.VisibilityOff,
                                highlighted = incognitoMode,
                                onClick = onToggleIncognito,
                                testTag = "player_incognito_button"
                            )
                        }
                        if (isDirectVideo) {
                            item {
                                PlayerToolChip(
                                    label = "Mở đầu +85s",
                                    icon = Icons.Rounded.FastForward,
                                    highlighted = false,
                                    onClick = { skipIntroTrigger++ },
                                    testTag = "player_skip_intro_button"
                                )
                            }
                            item {
                                PlayerToolChip(
                                    label = scaleMode.label,
                                    icon = Icons.Rounded.AspectRatio,
                                    highlighted = scaleMode != VideoScaleMode.FIT,
                                    onClick = { scaleMode = scaleMode.next() },
                                    testTag = "player_scale_button"
                                )
                            }
                        } else {
                            item {
                                PlayerToolChip(
                                    label = "Tải lại",
                                    icon = Icons.Rounded.Refresh,
                                    highlighted = false,
                                    onClick = { webReloadTrigger++ },
                                    testTag = "player_reload_webview"
                                )
                            }
                        }
                        item {
                            PlayerToolChip(
                                label = "Khóa chạm",
                                icon = Icons.Rounded.Lock,
                                highlighted = isLocked,
                                onClick = { isLocked = true },
                                testTag = "player_lock_button"
                            )
                        }
                        if (isDirectVideo) {
                            item {
                                PlayerToolChip(
                                    label = "Đổi WebView",
                                    icon = Icons.Rounded.SwapHoriz,
                                    highlighted = false,
                                    onClick = onForceWebView,
                                    testTag = "player_switch_webview"
                                )
                            }
                        }
                    }
                }

                // Gesture hint
                if (isDirectVideo || webVideo != null) {
                    item {
                        Text(
                            text = "Mẹo: Chạm đúp trái hoặc phải để tua 10 giây. Vuốt dọc bên trái để chỉnh sáng, bên phải để chỉnh âm lượng.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Playback servers offered by the page itself
                if (playbackServers.size > 1) {
                    item {
                        Text(
                            text = "Máy chủ phát",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(playbackServers) { idx, server ->
                                FilterChip(
                                    selected = server.id == selectedPlaybackServer,
                                    onClick = { webController?.selectServer(server.id) },
                                    label = { Text(server.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("player_playback_server_$idx")
                                )
                            }
                        }
                    }
                }

                // Server Switcher
                if (servers.size > 1) {
                    item {
                        Text(
                            text = "Bản phim",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(servers) { idx, server ->
                                val selected = idx == selectedServerIndex
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectServer(idx) },
                                    label = { Text(server.serverName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("player_server_$idx")
                                )
                            }
                        }
                    }
                }

                // Episode list grid with Sort toggle
                if (episodeList.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Danh sách tập (${episodeList.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { sortDescending = !sortDescending },
                                modifier = Modifier.testTag("player_sort_episodes")
                            ) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberPrimary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (sortDescending) "Mới → Cũ" else "Cũ → Mới",
                                    color = AmberPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    val rows = episodeList.chunked(4)
                    items(rows.size) { rowIdx ->
                        val row = rows[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { ep ->
                                val isCurrent = ep.watchUrl == currentEpisode.watchUrl
                                Surface(
                                    onClick = { onSelectEpisode(ep) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isCurrent) AmberPrimary else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCurrent) AmberPrimary else GlassBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = ep.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                            repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerToolChip(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) AmberPrimary else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, if (highlighted) AmberPrimary else GlassBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else AmberPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
