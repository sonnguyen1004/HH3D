package com.example.data

import com.example.data.player.AdBlockFilter
import com.example.data.web.GoogleSignInWatch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleSignInFlowTest {

    private val source = "https://hoathinh3d.si"

    private fun blocked(url: String) = AdBlockFilter.isBlockedAuthNavigation(url, source)

    @Test
    fun `Google may set its session on its country addresses`() {
        listOf(
            "https://accounts.youtube.com/accounts/SetSID?ssdc=1",
            "https://accounts.google.com.vn/accounts/SetSID?ssdc=1",
            "https://accounts.google.co.jp/accounts/SetSID?ssdc=1",
            "https://accounts.google.fr/accounts/SetSID?ssdc=1"
        ).forEach { assertFalse(it, blocked(it)) }
    }

    @Test
    fun `lookalikes of Google stay blocked`() {
        listOf(
            "https://accounts.google.com.vn.example.com/accounts/SetSID",
            "https://accounts-google.com.vn/accounts/SetSID",
            "https://accounts.google.evil.vn/accounts/SetSID",
            "https://xaccounts.google.com.vn/accounts/SetSID",
            "http://accounts.google.com.vn/accounts/SetSID"
        ).forEach { assertTrue(it, blocked(it)) }
    }

    private val verify = "https://accounts.google.com/v3/signin/challenge/dp?TL=x"

    @Test
    fun `a verification page that outlives the sign-in is reported once`() {
        val watch = GoogleSignInWatch(startSession = null, patienceMs = 6_000)
        assertFalse(watch.isStuck(verify, "NID=1", 0))
        assertFalse(watch.isStuck(verify, "NID=1", 60_000))
        assertFalse(watch.isStuck(verify, "NID=1; SID=new", 61_000))
        assertFalse(watch.isStuck(verify, "NID=1; SID=new", 66_000))
        assertTrue(watch.isStuck(verify, "NID=1; SID=new", 67_000))
        assertFalse(watch.isStuck(verify, "NID=1; SID=new", 90_000))
    }

    @Test
    fun `an earlier Google session does not count as this sign-in`() {
        val watch = GoogleSignInWatch(startSession = "old", patienceMs = 0)
        assertFalse(watch.isStuck(verify, "SID=old", 0))
        assertTrue(watch.isStuck(verify, "SID=new", 1))
    }

    @Test
    fun `pages the user may be reading are left alone`() {
        val watch = GoogleSignInWatch(startSession = null, patienceMs = 0)
        assertFalse(watch.isStuck("https://accounts.google.com/signin/oauth/consent?x=1", "SID=new", 0))
        assertFalse(watch.isStuck("https://hoathinh3d.si/signin/challenge/x", "SID=new", 0))
        assertFalse(watch.isStuck(null, "SID=new", 0))
    }
}
