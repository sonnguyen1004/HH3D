package com.example.data

import com.example.data.player.PlaybackServer
import com.example.data.player.WebPlayerController
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WebPlayerControllerTest {

    private var now = 100_000L
    private val sent = mutableListOf<String>()
    private val saved = mutableListOf<Pair<Long, Long>>()
    private var ended = 0

    private fun controller(startAtMs: Long = 0L) = WebPlayerController(
        startAtMs = startAtMs,
        onProgress = { position, duration -> saved += position to duration },
        onEnded = { ended++ },
        nowMs = { now }
    )

    private fun WebPlayerController.video(
        seconds: Double, duration: Double = 1400.0, frame: String = "a",
        paused: Boolean = false, isEnded: Boolean = false, afterMs: Long = 500L
    ) {
        now += afterMs
        val json = JSONObject().put("type", "video").put("frame", frame).put("position", seconds)
            .put("duration", duration).put("paused", paused).put("ended", isEnded)
        onMessage(json.toString()) { raw ->
            val message = JSONObject(raw)
            sent += message.getString("cmd") + if (message.has("value")) " " + message.get("value") else ""
        }
    }

    @Test
    fun `takes over and starts the video when it appears`() {
        val player = controller()
        assertNull(player.state.value)
        player.setSpeed(1.5f)

        player.video(0.0, paused = true)

        assertEquals(listOf("takeover", "rate 1.5", "play"), sent)
        assertEquals(1_400_000L, player.state.value?.durationMs)
    }

    @Test
    fun `resume wins over the page's own jump and nothing is saved meanwhile`() {
        val player = controller(startAtMs = 600_000L)
        player.video(0.0)
        assertTrue(sent.contains("seek 600"))
        player.video(600.0)
        player.video(191.0, afterMs = 1_200L) // the page skips its intro
        assertEquals(2, sent.count { it == "seek 600" })
        assertTrue(saved.isEmpty())

        repeat(10) { player.video(600.0 + it) }
        player.pause()

        assertEquals(609_000L to 1_400_000L, saved.last())
        assertTrue(saved.all { it.first >= 600_000L })
        player.video(191.0) // later the user is free to move anywhere
        assertEquals(2, sent.count { it == "seek 600" })
    }

    @Test
    fun `reports the end once and marks the episode finished`() {
        val player = controller()
        player.video(1399.0)
        player.video(1400.0, isEnded = true, paused = true)
        player.video(1400.0, isEnded = true, paused = true)

        assertEquals(1, ended)
        assertEquals(1_400_000L to 1_400_000L, saved.last())
        player.release()
        assertEquals(1_400_000L to 1_400_000L, saved.last())
    }

    @Test
    fun `a short ad in another frame does not replace the episode`() {
        val player = controller()
        player.video(10.0)
        player.video(1.0, duration = 15.0, frame = "ad")
        assertEquals(1_400_000L, player.state.value?.durationMs)

        player.video(0.0, duration = 1300.0, frame = "b", afterMs = 5_000L) // the old frame is gone
        assertEquals(1_300_000L, player.state.value?.durationMs)
    }

    @Test
    fun `changing server keeps the position`() {
        val player = controller()
        val toPage = mutableListOf<String>()
        player.onMessage(
            """{"type":"servers","items":[{"id":"server-item-1","label":" VIP 1 "},{"id":"server-item-2","label":"VIP 2"},{"id":"","label":"x"}]}"""
        ) { toPage += it }
        assertEquals(listOf(PlaybackServer("server-item-1", "VIP 1"), PlaybackServer("server-item-2", "VIP 2")), player.servers.value)
        assertEquals("server-item-1", player.selectedServerId.value)
        player.video(300.0)

        player.selectServer("server-item-2")
        assertEquals("server-item-2", JSONObject(toPage.single()).getString("value"))
        assertNull(player.state.value)
        player.video(0.0, frame = "b")

        assertTrue(sent.contains("seek 300"))
    }

    @Test
    fun `takes over again when the page swaps the video in the same frame`() {
        val player = controller()
        player.setSpeed(1.5f)
        player.video(300.0)
        sent.clear()

        now += 500L
        player.onMessage("""{"type":"video","frame":"a","fresh":true,"rate":1,"position":300,"duration":1400}""") { sent += JSONObject(it).getString("cmd") }
        now += 500L
        player.onMessage("""{"type":"video","frame":"a","rate":1,"position":301,"duration":1400}""") { sent += JSONObject(it).getString("cmd") }

        assertEquals(listOf("takeover", "rate", "play", "rate"), sent)
    }

    @Test
    fun `steps aside when the video disappears and continues when it returns`() {
        val player = controller()
        player.video(300.0)
        now += 3_000L
        player.checkAlive()
        assertEquals(300_000L, player.state.value?.positionMs)

        now += 6_000L
        player.checkAlive()
        assertNull(player.state.value)
        assertEquals(300_000L to 1_400_000L, saved.last())

        player.video(0.0, frame = "b")
        assertTrue(sent.contains("seek 300"))
    }

    @Test
    fun `seeking stays inside the video and ignores broken messages`() {
        val player = controller()
        player.onMessage("not json") {}
        player.onMessage("""{"type":"video","frame":"a","duration":"NaN"}""") {}
        assertNull(player.state.value)

        player.video(5.0)
        player.seekBy(-10_000L)
        player.seekBy(9_000_000L)
        assertEquals(listOf("seek 0", "seek 1399.5"), sent.takeLast(2))
    }
}
