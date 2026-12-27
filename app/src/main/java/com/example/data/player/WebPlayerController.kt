package com.example.data.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class WebVideoState(
    val positionMs: Long,
    val durationMs: Long,
    val isPlaying: Boolean,
    val isBuffering: Boolean
)

/** A Máy chủ phát offered by the watch page for the current Tập. */
data class PlaybackServer(val id: String, val label: String)

/**
 * Drives the video element inside the web frame. [WebPlayerScript] runs in every frame of the page and
 * reports here; commands go back to the frame that holds the video. Main thread only.
 */
class WebPlayerController(
    startAtMs: Long,
    private val onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    private val onEnded: () -> Unit,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private class Frame(val id: String, var send: (String) -> Unit, var durationMs: Long, var seenAtMs: Long)

    private val _state = MutableStateFlow<WebVideoState?>(null)
    /** Null until a video is found; the page's own controls stay usable until then. */
    val state: StateFlow<WebVideoState?> = _state.asStateFlow()

    private val _servers = MutableStateFlow<List<PlaybackServer>>(emptyList())
    val servers: StateFlow<List<PlaybackServer>> = _servers.asStateFlow()

    private val _selectedServerId = MutableStateFlow<String?>(null)
    val selectedServerId: StateFlow<String?> = _selectedServerId.asStateFlow()

    private var frame: Frame? = null
    private var serverFrame: ((String) -> Unit)? = null
    private var speed = 1f
    private var endedReported = false
    private var lastProgressAtMs = 0L

    // The page may jump on its own at the start (it skips the intro), so a resume is held for a moment.
    private var resumeAtMs: Long? = startAtMs.takeIf { it > MIN_RESUME_MS }
    private var resumeHitAtMs: Long? = null
    private var resumeSentAtMs = 0L
    private var resumeTries = 0

    fun onMessage(raw: String, reply: (String) -> Unit) {
        val message = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (message.optString("type")) {
            "video" -> onVideo(message, reply)
            "servers" -> onServers(message.optJSONArray("items") ?: JSONArray(), reply)
        }
    }

    private fun onVideo(message: JSONObject, reply: (String) -> Unit) {
        val duration = secondsToMs(message.optDouble("duration"))
        val position = secondsToMs(message.optDouble("position"))
        if (duration <= 0L) return
        val now = nowMs()
        val id = message.optString("frame")
        val current = frame
        if (current == null || current.id != id) {
            // Ads are short videos in other frames: keep the longest one that is still alive.
            val currentIsAlive = current != null && now - current.seenAtMs < FRAME_TIMEOUT_MS
            if (currentIsAlive && duration <= current!!.durationMs) return
            frame = Frame(id, reply, duration, now)
            takeOver()
        } else {
            current.send = reply
            current.durationMs = duration
            current.seenAtMs = now
            when {
                message.optBoolean("fresh", false) -> takeOver()
                // Players reset the speed when they load another stream.
                abs(message.optDouble("rate", speed.toDouble()) - speed) > 0.01 -> send("rate", speed.toDouble())
            }
        }

        _state.value = WebVideoState(
            positionMs = position.coerceAtMost(duration),
            durationMs = duration,
            isPlaying = !message.optBoolean("paused", true),
            isBuffering = message.optBoolean("buffering", false)
        )
        if (holdResume(position, duration, now)) return

        val ended = message.optBoolean("ended", false)
        if (ended && !endedReported) {
            endedReported = true
            onProgress(duration, duration)
            onEnded()
        } else if (!ended) {
            endedReported = false
            if (now - lastProgressAtMs >= PROGRESS_INTERVAL_MS) reportProgress()
        }
    }

    private fun takeOver() {
        endedReported = false
        resumeHitAtMs = null
        send("takeover")
        send("rate", speed.toDouble())
        send("play")
    }

    /** True while the saved position is still being restored; nothing is saved meanwhile. */
    private fun holdResume(position: Long, duration: Long, now: Long): Boolean {
        val target = resumeAtMs ?: return false
        if (target > duration - MIN_RESUME_MS || resumeTries > MAX_RESUME_TRIES) {
            resumeAtMs = null
            return false
        }
        if (abs(position - target) < RESUME_TOLERANCE_MS) {
            val hitAt = resumeHitAtMs ?: now.also { resumeHitAtMs = it }
            if (now - hitAt >= RESUME_HOLD_MS) resumeAtMs = null
        } else if (now - resumeSentAtMs >= RESUME_RETRY_MS) {
            resumeHitAtMs = null
            resumeSentAtMs = now
            resumeTries++
            send("seek", target / 1000.0)
        }
        return resumeAtMs != null
    }

    private fun onServers(items: JSONArray, reply: (String) -> Unit) {
        serverFrame = reply
        val parsed = (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val label = item.optString("label").trim().take(40)
            if (id.isBlank() || label.isBlank()) null else PlaybackServer(id, label)
        }.distinctBy { it.id }
        _servers.value = parsed
        if (parsed.none { it.id == _selectedServerId.value }) {
            _selectedServerId.value = parsed.firstOrNull()?.id
        }
    }

    fun togglePlay() {
        val playing = _state.value?.isPlaying ?: return
        if (playing) pause() else send("play")
    }

    fun pause() {
        send("pause")
        reportProgress()
    }

    fun seekTo(positionMs: Long) {
        val current = _state.value ?: return
        val target = positionMs.coerceIn(0L, (current.durationMs - 500L).coerceAtLeast(0L))
        resumeAtMs = null
        _state.value = current.copy(positionMs = target)
        send("seek", target / 1000.0)
    }

    fun seekBy(deltaMs: Long) {
        _state.value?.let { seekTo(it.positionMs + deltaMs) }
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.5f, 2.5f)
        send("rate", speed.toDouble())
    }

    /** The page reloads its video for the new server; playback continues from the same position. */
    fun selectServer(id: String) {
        if (id == _selectedServerId.value || _servers.value.none { it.id == id }) return
        restartAt(_state.value?.positionMs ?: resumeAtMs ?: 0L)
        _selectedServerId.value = id
        serverFrame?.invoke(JSONObject().put("cmd", "server").put("value", id).toString())
    }

    /**
     * The script reports twice a second, even while paused. Silence means the page dropped its video, so
     * the app's controls step aside and playback continues from here if a video comes back.
     */
    fun checkAlive() {
        val current = frame ?: return
        if (nowMs() - current.seenAtMs < SILENCE_MS) return
        reportProgress()
        restartAt(_state.value?.positionMs ?: resumeAtMs ?: 0L)
    }

    /** Call when the page is reloaded on purpose. */
    fun onReload() {
        restartAt(_state.value?.positionMs ?: resumeAtMs ?: 0L)
        _servers.value = emptyList()
        _selectedServerId.value = null
    }

    fun release() {
        reportProgress()
        frame = null
        serverFrame = null
    }

    private fun restartAt(positionMs: Long) {
        frame = null
        _state.value = null
        resumeAtMs = positionMs.takeIf { it > MIN_RESUME_MS }
        resumeHitAtMs = null
        resumeSentAtMs = 0L
        resumeTries = 0
    }

    private fun reportProgress() {
        val current = _state.value ?: return
        if (resumeAtMs != null || endedReported) return
        lastProgressAtMs = nowMs()
        onProgress(current.positionMs, current.durationMs)
    }

    private fun send(command: String, value: Double? = null) {
        val message = JSONObject().put("cmd", command)
        if (value != null) message.put("value", value)
        frame?.send?.invoke(message.toString())
    }

    private fun secondsToMs(seconds: Double): Long =
        if (seconds.isFinite() && seconds > 0.0) (seconds * 1000).toLong() else 0L

    private companion object {
        const val MIN_RESUME_MS = 5_000L
        const val RESUME_TOLERANCE_MS = 15_000L
        const val RESUME_HOLD_MS = 4_000L
        const val RESUME_RETRY_MS = 1_000L
        const val MAX_RESUME_TRIES = 10
        const val FRAME_TIMEOUT_MS = 4_000L
        const val SILENCE_MS = 8_000L
        const val PROGRESS_INTERVAL_MS = 10_000L
    }
}
