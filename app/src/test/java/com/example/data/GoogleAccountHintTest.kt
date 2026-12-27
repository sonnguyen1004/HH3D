package com.example.data

import com.example.data.web.GoogleAccountHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleAccountHintTest {

    private val auth = "https://accounts.google.com/o/oauth2/v2/auth?client_id=abc&redirect_uri=https%3A%2F%2Fsite.test%2Fcb&state=x%2By"

    @Test
    fun `adds the chosen account and keeps the rest of the request`() {
        assertEquals("$auth&login_hint=a%2Bb%40gmail.com", GoogleAccountHint.apply(auth, "a+b@gmail.com"))
        val old = "https://accounts.google.com/o/oauth2/auth?client_id=abc"
        assertEquals("$old&login_hint=a%40b.com", GoogleAccountHint.apply(old, "a@b.com"))
    }

    @Test
    fun `drops only the account chooser prompt`() {
        assertEquals("$auth&login_hint=a%40b.com", GoogleAccountHint.apply("$auth&prompt=select_account", "a@b.com"))
        assertEquals(
            "$auth&prompt=consent&login_hint=a%40b.com",
            GoogleAccountHint.apply("$auth&prompt=select_account%20consent", "a@b.com")
        )
    }

    @Test
    fun `never sends the account anywhere else`() {
        listOf(
            "https://accounts.google.com.evil.com/o/oauth2/v2/auth?client_id=abc",
            "http://accounts.google.com/o/oauth2/v2/auth?client_id=abc",
            "https://hoathinh3d.si/auth/google?redirect=https%3A%2F%2Faccounts.google.com%2Fo%2Foauth2%2Fv2%2Fauth",
            "https://accounts.google.com@evil.com/o/oauth2/v2/auth?client_id=abc",
            "https://accounts.google.com/v3/signin/identifier?client_id=abc",
            "https://accounts.google.com/o/oauth2/v2/auth",
            "$auth&login_hint=c%40d.com",
            "not a url", ""
        ).forEach { assertNull("should leave <$it>", GoogleAccountHint.apply(it, "a@b.com")) }
        assertNull(GoogleAccountHint.apply(auth, " "))
    }
}
