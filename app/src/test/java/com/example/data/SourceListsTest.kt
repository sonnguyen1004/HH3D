package com.example.data

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ScheduleDay
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dNetworkClient
import com.example.data.scraper.Hh3dRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SourceListsTest {

    private val source = MockWebServer()

    @After
    fun tearDown() = source.shutdown()

    private fun repository(answer: (path: String) -> MockResponse): Hh3dRepository {
        source.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = answer(request.path.orEmpty())
        }
        source.start()
        val prefs = LocalPrefsStore(ApplicationProvider.getApplicationContext())
        return Hh3dRepository(Hh3dNetworkClient(), prefs).also { repo ->
            runBlocking { repo.switchDomain("http://localhost:${source.port}") }
        }
    }

    @Test
    fun `a day that fails is tried again and never passes for an empty one`() = runBlocking {
        val asked = ConcurrentHashMap<String, Int>()
        val repo = repository { path ->
            val day = path.substringAfter("day=")
            val times = asked.merge(day, 1, Int::plus)!!
            when {
                day == "thu-nam" -> MockResponse().setResponseCode(500)
                day == "thu-ba" && times == 1 -> MockResponse().setResponseCode(500)
                day == "thu-sau" -> MockResponse().setBody("""{"early_movies":[],"regular_movies":[]}""")
                else -> MockResponse().setBody(
                    """{"regular_movies":[{"title":"Phim","permalink":"https://source.test/phim-$day","latest_episode":"Tập 5"}]}"""
                )
            }
        }

        val week = repo.fetchSchedule().getOrThrow()

        assertEquals(1, week[ScheduleDay.TUESDAY]?.size)
        assertEquals(0, week[ScheduleDay.FRIDAY]?.size)
        assertFalse(ScheduleDay.THURSDAY in week)
    }

    @Test
    fun `past its last page a genre ends instead of showing other movies`() = runBlocking {
        val home = """<article class="thumb"><a class="halim-thumb" href="/phim-la" title="Phim lạ"></a></article>"""
        val repo = repository { path ->
            if (path.startsWith("/tien-hiep")) MockResponse().setResponseCode(404) else MockResponse().setBody(home)
        }

        assertTrue(repo.fetchByCategory("all", "tien-hiep", page = 9).getOrThrow().isEmpty())
        assertTrue(repo.fetchByCategory("all", "tien-hiep", page = 1).isFailure)
    }

    @Test
    fun `single films come from their own list`() = runBlocking {
        val repo = repository { path ->
            if (path.startsWith("/wp-json/halim/v1/movies?")) {
                MockResponse().setBody("""{"items":[{"title":"Phim lẻ","permalink":"https://source.test/phim-le","latest_episode":"Full"}]}""")
            } else {
                MockResponse().setBody("<main></main>")
            }
        }

        assertEquals(listOf("phim-le"), repo.fetchByCategory("phim-hoat-hinh-3d-le", null).getOrThrow().map { it.slug })
    }
}
