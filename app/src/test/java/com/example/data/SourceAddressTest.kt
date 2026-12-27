package com.example.data

import com.example.data.model.SourceAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceAddressTest {

    @Test
    fun `accepts a bare host and drops path and case`() {
        assertEquals("https://hoathinh3d.si", SourceAddress.parse(" HoatHinh3D.si/lich-chieu?x=1 ").getOrThrow())
        assertEquals("https://new-site.xyz", SourceAddress.parse("https://new-site.xyz/").getOrThrow())
    }

    @Test
    fun `rejects unsafe or malformed addresses`() {
        listOf(
            "", "https://", "http://hoathinh3d.si", "https://hoathinh3d.si@evil.com", "localhost",
            "192.168.1.1", "ftp://hoathinh3d.si", "hoathinh3d.si:8443", "hoạthình3d.si", "a b.com", "javascript:alert(1)"
        ).forEach { assertTrue("should reject <$it>", SourceAddress.parse(it).isFailure) }
    }

    @Test
    fun `same site ignores www but not lookalikes`() {
        assertTrue(SourceAddress.isSameSite("https://www.hoathinh3d.si/a", "https://hoathinh3d.si"))
        assertFalse(SourceAddress.isSameSite("https://hoathinh3d.si", "https://hoathinh3d.si.evil.com"))
        assertFalse(SourceAddress.isSameSite("", ""))
    }

    @Test
    fun `saved pages open on the current source`() {
        val now = "https://phim-moi.xyz"
        assertEquals("$now/muc-than-ky", SourceAddress.rebase("https://hoathinh3d.si/muc-than-ky", now))
        assertEquals("$now/xem/tap-1.html?a=1", SourceAddress.rebase("https://old.example/xem/tap-1.html?a=1", now))
        assertEquals("$now/muc-than-ky", SourceAddress.rebase("muc-than-ky", now))
        assertEquals(now, SourceAddress.rebase("https://hoathinh3d.si", now))
    }
}
