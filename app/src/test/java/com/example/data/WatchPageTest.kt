package com.example.data

import com.example.data.model.ResolvedStream
import com.example.data.player.AdBlockFilter
import com.example.data.scraper.Hh3dParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WatchPageTest {

    @Test
    fun `the player endpoint in the page settings is not taken for the video`() {
        val url = "https://hoathinh3d.si/xem-phim-muc-than-ky/tap-115-sv1.html"
        val html = """<script>var halim_cfg = {"act":"watch","player_url":"https:\/\/hoathinh3d.si\/wp-content\/themes\/halimmovies\/player.php"}</script>
            <div id="halim-player-wrapper"></div>"""

        val stream = Hh3dParser.parseWatchPage(html, url).first

        assertEquals(url, (stream as ResolvedStream.EmbedWebView).embedUrl)
    }

    @Test
    fun `random ids in video links are not mistaken for ads`() {
        assertFalse(AdBlockFilter.isAdRequest("https://cdn.example.net/p/fe6ab52d-m88-w88/seg-1.ts?token=advertsb52"))
        assertFalse(AdBlockFilter.isAdRequest("https://scontent.ibytedance.net/p/1/embed?d=popup/popunder"))
    }

    @Test
    fun `real ads are still blocked`() {
        listOf(
            "https://www.b52.club/", "https://s.shopee.vn/abc", "https://x.doubleclick.net/a",
            "https://yandex.ru/ads/system/context.js", "https://cdn.site.com/popunder.js", "intent://scan/#Intent;end"
        ).forEach { assertTrue(it, AdBlockFilter.isAdRequest(it)) }
    }
}
