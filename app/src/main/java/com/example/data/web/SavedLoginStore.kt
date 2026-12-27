package com.example.data.web

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// This file name is excluded from Android backups in res/xml/backup_rules.xml and data_extraction_rules.xml.
private val Context.hh3dSavedLoginPrefs by preferencesDataStore(name = "hh3d_saved_login")

data class SavedLogin(val username: String, val password: String) {
    override fun toString(): String = "SavedLogin(hidden)"
}

interface SecretBox {
    fun seal(plain: String): String
    fun open(sealed: String): String
}

/** Encrypts with a key that lives in Android Keystore and never leaves the device. */
class KeystoreSecretBox(private val alias: String = "hh3d_saved_login") : SecretBox {

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return encode(cipher.iv) + ":" + encode(body)
    }

    override fun open(sealed: String): String {
        val (iv, body) = sealed.split(':', limit = 2).map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        }
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class SavedLoginStore(
    private val context: Context,
    private val box: SecretBox = KeystoreSecretBox()
) {
    private val usernameKey = stringPreferencesKey("username_sealed")
    private val passwordKey = stringPreferencesKey("password_sealed")

    suspend fun save(login: SavedLogin) {
        val username = box.seal(login.username)
        val password = box.seal(login.password)
        context.hh3dSavedLoginPrefs.edit {
            it[usernameKey] = username
            it[passwordKey] = password
        }
    }

    /** Null when nothing is saved, or when the device key is gone and the saved value can't be read. */
    suspend fun load(): SavedLogin? {
        val prefs = context.hh3dSavedLoginPrefs.data.first()
        val username = prefs[usernameKey] ?: return null
        val password = prefs[passwordKey] ?: return null
        return runCatching { SavedLogin(box.open(username), box.open(password)) }.getOrNull()
    }

    suspend fun clear() {
        context.hh3dSavedLoginPrefs.edit { it.clear() }
    }
}
