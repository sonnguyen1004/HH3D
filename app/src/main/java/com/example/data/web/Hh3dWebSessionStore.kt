package com.example.data.web

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.Hh3dCatalogDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.hh3dWebSessionPrefs by preferencesDataStore(name = "hh3d_web_session")

data class WebAccountSession(
    val isConnected: Boolean = false,
    val username: String = "",
    val avatarUrl: String = "",
    val cookieHeader: String = "",
    val cookieOrigin: String = Hh3dCatalogDefaults.DEFAULT_DOMAIN,
    val restNonce: String = "",
    val lastSyncedAtMs: Long = 0L
)

class Hh3dWebSessionStore(private val context: Context) {

    private object Keys {
        val IS_CONNECTED = booleanPreferencesKey("web_is_connected")
        val USERNAME = stringPreferencesKey("web_username")
        val AVATAR_URL = stringPreferencesKey("web_avatar_url")
        val COOKIE_HEADER = stringPreferencesKey("web_cookie_header")
        val COOKIE_ORIGIN = stringPreferencesKey("web_cookie_origin")
        val REST_NONCE = stringPreferencesKey("web_rest_nonce")
        val LAST_SYNCED_MS = longPreferencesKey("web_last_synced_ms")
    }

    val sessionFlow: Flow<WebAccountSession> = context.hh3dWebSessionPrefs.data.map { prefs ->
        val cookieHeader = prefs[Keys.COOKIE_HEADER].orEmpty()
        val connected = (prefs[Keys.IS_CONNECTED] ?: false) && cookieHeader.isNotBlank()
        WebAccountSession(
            isConnected = connected,
            username = prefs[Keys.USERNAME].orEmpty(),
            avatarUrl = prefs[Keys.AVATAR_URL].orEmpty(),
            cookieHeader = cookieHeader,
            cookieOrigin = prefs[Keys.COOKIE_ORIGIN] ?: Hh3dCatalogDefaults.DEFAULT_DOMAIN,
            restNonce = prefs[Keys.REST_NONCE].orEmpty(),
            lastSyncedAtMs = prefs[Keys.LAST_SYNCED_MS] ?: 0L
        )
    }

    suspend fun getSession(): WebAccountSession = sessionFlow.first()

    suspend fun saveSession(session: WebAccountSession) {
        context.hh3dWebSessionPrefs.edit { prefs ->
            prefs[Keys.IS_CONNECTED] = session.isConnected && session.cookieHeader.isNotBlank()
            prefs[Keys.USERNAME] = session.username.trim().take(120)
            prefs[Keys.AVATAR_URL] = session.avatarUrl.trim().take(500)
            prefs[Keys.COOKIE_HEADER] = session.cookieHeader.trim()
            prefs[Keys.COOKIE_ORIGIN] = Hh3dCatalogDefaults.normalizeOrigin(session.cookieOrigin)
            prefs[Keys.REST_NONCE] = session.restNonce.trim().take(120)
            prefs[Keys.LAST_SYNCED_MS] = session.lastSyncedAtMs
        }
    }

    suspend fun updateNonceAndProfile(
        restNonce: String? = null,
        username: String? = null,
        avatarUrl: String? = null,
        cookieHeader: String? = null,
        lastSyncedAtMs: Long? = null
    ) {
        context.hh3dWebSessionPrefs.edit { prefs ->
            if (!restNonce.isNullOrBlank()) prefs[Keys.REST_NONCE] = restNonce.trim().take(120)
            if (!username.isNullOrBlank()) prefs[Keys.USERNAME] = username.trim().take(120)
            if (!avatarUrl.isNullOrBlank()) prefs[Keys.AVATAR_URL] = avatarUrl.trim().take(500)
            if (!cookieHeader.isNullOrBlank()) prefs[Keys.COOKIE_HEADER] = cookieHeader.trim()
            if (lastSyncedAtMs != null) prefs[Keys.LAST_SYNCED_MS] = lastSyncedAtMs
        }
    }

    suspend fun clearSession() {
        context.hh3dWebSessionPrefs.edit { it.clear() }
    }
}
