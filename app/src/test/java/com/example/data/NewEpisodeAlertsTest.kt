package com.example.data

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.alerts.NewEpisodeNotices
import com.example.data.alerts.NewEpisodeNotifier
import com.example.data.alerts.NewEpisodeWorker
import com.example.data.local.LocalRoomDataSource
import com.example.data.model.BookmarkEntity
import com.example.data.model.FollowedMovie
import com.example.data.model.MovieCard
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewEpisodeAlertsTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = LocalPrefsStore(app)
    private val source = MockWebServer()
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    @After
    fun tearDown() = source.shutdown()

    private fun movie(saved: String, latest: String, watched: String? = null) = FollowedMovie(
        bookmark = BookmarkEntity(slug = "a", latestEpisode = saved),
        latestEpisode = latest,
        newEpisodes = 0,
        lastWatched = watched?.let { WatchHistoryEntity(slug = "a", episodeLabel = it) }
    )

    private fun counts(movie: FollowedMovie, announced: Map<String, Int>?) =
        NewEpisodeNotices.decide(listOf(movie), announced).notices.map { it.count }

    @Test
    fun `only episodes released after the last check are announced`() {
        assertEquals(emptyList<Int>(), counts(movie("Tập 1", "Tập 9"), null))
        assertEquals(listOf(2), counts(movie("Tập 1", "Tập 9"), mapOf("a" to 7)))
        assertEquals(emptyList<Int>(), counts(movie("Tập 1", "Tập 9"), mapOf("a" to 9)))
        assertEquals(emptyList<Int>(), counts(movie("Tập 1", "Tập 9", watched = "Tập 9"), mapOf("a" to 8)))
    }

    @Test
    fun `a Phim followed since the last check counts from that moment`() {
        assertEquals(listOf(1), counts(movie("Tập 8", "Tập 9"), emptyMap()))
        assertEquals(emptyList<Int>(), counts(movie("", "Tập 9"), emptyMap()))
    }

    @Test
    fun `a list that goes backwards does not announce the same episode again`() {
        val outcome = NewEpisodeNotices.decide(listOf(movie("Tập 5", "Tập 8")), mapOf("a" to 9))
        assertEquals(mapOf("a" to 9), outcome.announced)
    }

    private fun check(): ListenableWorker.Result =
        runBlocking { TestListenableWorkerBuilder<NewEpisodeWorker>(app).build().doWork() }

    @Test
    fun `the check stays quiet at first, announces a release once and survives a dead source`() {
        var episode = 5
        var online = true
        source.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                !online -> MockResponse().setResponseCode(500)
                "daily" in request.path.orEmpty() -> MockResponse().setBody(
                    """{"regular_movies":[{"title":"Phim","permalink":"https://source.test/phim-a","latest_episode":"Tập $episode"}]}"""
                )
                else -> MockResponse().setResponseCode(404)
            }
        }
        source.start()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        runBlocking {
            prefs.setActiveDomain("http://localhost:${source.port}")
            LocalRoomDataSource(app, prefs).toggleBookmark(
                MovieCard(slug = "phim-a", title = "Phim A", detailUrl = "https://source.test/phim-a", latestEpisodeLabel = "Tập 3"),
                "", false
            )
        }

        episode = 6
        check()
        assertEquals("switched off", 0, notifications.size)

        runBlocking { prefs.setNewEpisodeAlerts(true) }
        check()
        assertEquals("first check", 0, notifications.size)

        episode = 7
        online = false
        assertEquals(ListenableWorker.Result.retry(), check())
        online = true
        check()
        assertEquals("Đã có Tập 7", notifications.single().extras.getString("android.text"))
        val tapped = shadowOf(notifications.single().contentIntent).savedIntent
        assertEquals("https://source.test/phim-a", NewEpisodeNotifier.movieUrlOf(tapped))

        app.getSystemService(NotificationManager::class.java).cancelAll()
        check()
        assertTrue("announced twice", notifications.isEmpty())
    }
}
