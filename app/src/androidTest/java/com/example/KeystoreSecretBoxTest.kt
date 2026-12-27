package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.web.KeystoreSecretBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a device: Android Keystore does not exist in local unit tests. */
@RunWith(AndroidJUnit4::class)
class KeystoreSecretBoxTest {

    @Test
    fun sealsAndOpensWithTheDeviceKey() {
        val secret = "mật khẩu: 123"
        val first = KeystoreSecretBox("test_key").seal(secret)
        val second = KeystoreSecretBox("test_key").seal(secret)

        assertFalse(first.contains(secret))
        assertNotEquals(first, second)
        assertEquals(secret, KeystoreSecretBox("test_key").open(first))
    }
}
