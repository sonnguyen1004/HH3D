package com.example.data

import com.example.data.model.SourceMovedException
import com.example.data.scraper.Hh3dNetworkClient
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** "localhost" plays the source, "127.0.0.1" plays another website. */
class NetworkClientSecurityTest {

    private val source = MockWebServer()
    private val other = MockWebServer()
    private val client = Hh3dNetworkClient()
    private lateinit var sourceOrigin: String
    private lateinit var otherOrigin: String

    @Before
    fun setUp() {
        source.start()
        other.start()
        sourceOrigin = "http://localhost:${source.port}"
        otherOrigin = "http://127.0.0.1:${other.port}"
    }

    @After
    fun tearDown() {
        source.shutdown()
        other.shutdown()
    }

    @Test
    fun `session cookies go only to the source that issued them`() = runBlocking {
        source.enqueue(MockResponse().setBody("{}"))
        other.enqueue(MockResponse().setBody("{}"))
        client.setSessionCookies(sourceOrigin, "wordpress_logged_in_x=secret")

        client.fetchJson("$sourceOrigin/a")
        client.fetchJson("$otherOrigin/a")

        assertEquals("wordpress_logged_in_x=secret", source.takeRequest().getHeader("Cookie"))
        assertNull(other.takeRequest().getHeader("Cookie"))
        assertEquals("", client.exportCookieHeader(otherOrigin))
    }

    @Test
    fun `a redirect to another website is reported, not followed as the source`() = runBlocking {
        source.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "$otherOrigin/"))

        val error = runCatching { client.fetchHtml("$sourceOrigin/") }.exceptionOrNull()

        assertTrue("got $error", error is SourceMovedException)
        assertEquals(otherOrigin, (error as SourceMovedException).newOrigin)
        assertEquals(0, other.requestCount)
    }

    @Test
    fun `checking an address stops before contacting where it leads`() = runBlocking {
        source.enqueue(MockResponse().setResponseCode(301).setHeader("Location", "$otherOrigin/"))

        val check = client.pingDomain(sourceOrigin)

        assertFalse(check.reachable)
        assertEquals(otherOrigin, check.resolvedUrl)
        assertEquals(0, other.requestCount)
    }

    @Test
    fun `an unrelated website is not mistaken for the source`() = runBlocking {
        source.enqueue(MockResponse().setBody("<html>hello</html>"))
        source.enqueue(MockResponse().setBody("""<div class="halim-item"></div>"""))

        assertFalse(client.pingDomain(sourceOrigin).looksLikeSource)
        assertTrue(client.pingDomain(sourceOrigin).looksLikeSource)
    }

    @Test
    fun `redirects inside the source still work`() = runBlocking {
        source.enqueue(MockResponse().setResponseCode(301).setHeader("Location", "/phim/"))
        source.enqueue(MockResponse().setBody("ok"))

        val page = client.fetchHtml("$sourceOrigin/phim")

        assertEquals("ok", page.html)
        assertEquals("$sourceOrigin/phim/", page.finalUrl)
    }

    @Test
    fun `a password post is never replayed to another website`() = runBlocking {
        source.enqueue(MockResponse().setResponseCode(308).setHeader("Location", "$otherOrigin/login"))

        val error = runCatching { client.postJson("$sourceOrigin/login", """{"password":"p"}""") }.exceptionOrNull()

        assertTrue("got $error", error is SourceMovedException)
        assertEquals(1, source.requestCount)
        assertEquals(0, other.requestCount)
    }
}
