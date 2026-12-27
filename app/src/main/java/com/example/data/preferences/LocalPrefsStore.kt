package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.PlayerMode
import com.example.data.model.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.hh3dPrefs by preferencesDataStore(name = "hh3d_local_prefs")

class LocalPrefsStore(private val context: Context) {

    private object Keys {
        val ACTIVE_DOMAIN = stringPreferencesKey("active_domain_url")
        val SOURCE_IS_MANUAL = booleanPreferencesKey("source_is_manual")
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val AUTO_NEXT = booleanPreferencesKey("auto_next_episode")
        val PREFER_DUBBED = booleanPreferencesKey("prefer_dubbed")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val NEW_EPISODE_ALERTS = booleanPreferencesKey("new_episode_alerts")
        val ANNOUNCED_EPISODES_JSON = stringPreferencesKey("announced_episodes_json")
        val RECENT_SEARCHES_JSON = stringPreferencesKey("recent_searches_json")
    }

    val activeDomainFlow: Flow<String> = context.hh3dPrefs.data.map {
        it[Keys.ACTIVE_DOMAIN] ?: Hh3dCatalogDefaults.DEFAULT_DOMAIN
    }

    val adBlockEnabledFlow: Flow<Boolean> = context.hh3dPrefs.data.map {
        it[Keys.AD_BLOCK] ?: true
    }

    val incognitoModeFlow: Flow<Boolean> = context.hh3dPrefs.data.map {
        it[Keys.INCOGNITO_MODE] ?: false
    }

    val preferencesFlow: Flow<UserPreferencesEntity> = context.hh3dPrefs.data.map { prefs ->
        UserPreferencesEntity(
            id = "local_preferences",
            activeDomainUrl = prefs[Keys.ACTIVE_DOMAIN] ?: Hh3dCatalogDefaults.DEFAULT_DOMAIN,
            adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
            autoNextEpisode = prefs[Keys.AUTO_NEXT] ?: true,
            preferDubbed = prefs[Keys.PREFER_DUBBED] ?: false,
            playerMode = PlayerMode.fromRaw(prefs[Keys.PLAYER_MODE] ?: PlayerMode.AUTO.name).name,
            incognitoMode = prefs[Keys.INCOGNITO_MODE] ?: false,
            recentSearches = decodeStringList(prefs[Keys.RECENT_SEARCHES_JSON])
        )
    }

    suspend fun getActiveDomain(): String =
        activeDomainFlow.first().ifBlank { Hh3dCatalogDefaults.DEFAULT_DOMAIN }

    suspend fun isIncognitoModeEnabled(): Boolean = incognitoModeFlow.first()

    suspend fun setIncognitoMode(enabled: Boolean) {
        context.hh3dPrefs.edit { it[Keys.INCOGNITO_MODE] = enabled }
    }

    val newEpisodeAlertsFlow: Flow<Boolean> = context.hh3dPrefs.data.map { it[Keys.NEW_EPISODE_ALERTS] ?: false }

    /** Switching on starts afresh: see [getAnnouncedEpisodes]. */
    suspend fun setNewEpisodeAlerts(enabled: Boolean) {
        context.hh3dPrefs.edit {
            it[Keys.NEW_EPISODE_ALERTS] = enabled
            it.remove(Keys.ANNOUNCED_EPISODES_JSON)
        }
    }

    /** The newest Tập already announced per Phim, or null when nothing was checked since switching on. */
    suspend fun getAnnouncedEpisodes(): Map<String, Int>? {
        val raw = context.hh3dPrefs.data.first()[Keys.ANNOUNCED_EPISODES_JSON] ?: return null
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { json.getInt(it) }
        }.getOrNull()
    }

    suspend fun setAnnouncedEpisodes(announced: Map<String, Int>) {
        context.hh3dPrefs.edit { it[Keys.ANNOUNCED_EPISODES_JSON] = JSONObject(announced).toString() }
    }

    suspend fun setActiveDomain(domainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(domainUrl)
        context.hh3dPrefs.edit { it[Keys.ACTIVE_DOMAIN] = normalized }
    }

    /**
     * Older versions let a short link choose the source, so the stored address can't be trusted.
     * Runs once: returns to the default source and leaves later choices to the user.
     */
    suspend fun dropAutoDetectedSource() {
        context.hh3dPrefs.edit { prefs ->
            if (prefs[Keys.SOURCE_IS_MANUAL] != true) {
                prefs[Keys.ACTIVE_DOMAIN] = Hh3dCatalogDefaults.DEFAULT_DOMAIN
                prefs[Keys.SOURCE_IS_MANUAL] = true
            }
        }
    }

    /** Never writes the source address: only [setActiveDomain] may change it. */
    suspend fun updateSettings(
        adBlockEnabled: Boolean,
        autoNextEpisode: Boolean,
        preferDubbed: Boolean,
        playerMode: PlayerMode,
        incognitoMode: Boolean? = null,
        recentSearches: List<String>? = null
    ) {
        context.hh3dPrefs.edit { prefs ->
            prefs[Keys.AD_BLOCK] = adBlockEnabled
            prefs[Keys.AUTO_NEXT] = autoNextEpisode
            prefs[Keys.PREFER_DUBBED] = preferDubbed
            prefs[Keys.PLAYER_MODE] = playerMode.name
            if (incognitoMode != null) {
                prefs[Keys.INCOGNITO_MODE] = incognitoMode
            }
            if (recentSearches != null) {
                val safeSearches = recentSearches
                    .map { it.trim().take(60) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(15)
                prefs[Keys.RECENT_SEARCHES_JSON] = encodeStringList(safeSearches)
            }
        }
    }

    suspend fun savePreferencesEntity(entity: UserPreferencesEntity) {
        updateSettings(
            adBlockEnabled = entity.adBlockEnabled,
            autoNextEpisode = entity.autoNextEpisode,
            preferDubbed = entity.preferDubbed,
            playerMode = PlayerMode.fromRaw(entity.playerMode),
            incognitoMode = entity.incognitoMode,
            recentSearches = entity.recentSearches
        )
    }

    private fun encodeStringList(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }
}
