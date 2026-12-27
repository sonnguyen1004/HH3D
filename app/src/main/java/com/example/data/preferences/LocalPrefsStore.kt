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

private val Context.hh3dPrefs by preferencesDataStore(name = "hh3d_local_prefs")

class LocalPrefsStore(private val context: Context) {

    private object Keys {
        val ACTIVE_DOMAIN = stringPreferencesKey("active_domain_url")
        val RESOLVER_URL = stringPreferencesKey("resolver_url")
        val AUTO_RESOLVE = booleanPreferencesKey("auto_resolve_domain")
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val AUTO_NEXT = booleanPreferencesKey("auto_next_episode")
        val PREFER_DUBBED = booleanPreferencesKey("prefer_dubbed")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val RECENT_SEARCHES_JSON = stringPreferencesKey("recent_searches_json")
    }

    val activeDomainFlow: Flow<String> = context.hh3dPrefs.data.map {
        it[Keys.ACTIVE_DOMAIN] ?: Hh3dCatalogDefaults.DEFAULT_DOMAIN
    }

    val resolverUrlFlow: Flow<String> = context.hh3dPrefs.data.map {
        it[Keys.RESOLVER_URL] ?: Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK
    }

    val adBlockEnabledFlow: Flow<Boolean> = context.hh3dPrefs.data.map {
        it[Keys.AD_BLOCK] ?: true
    }

    val autoResolveDomainFlow: Flow<Boolean> = context.hh3dPrefs.data.map {
        it[Keys.AUTO_RESOLVE] ?: true
    }

    val incognitoModeFlow: Flow<Boolean> = context.hh3dPrefs.data.map {
        it[Keys.INCOGNITO_MODE] ?: false
    }

    val preferencesFlow: Flow<UserPreferencesEntity> = context.hh3dPrefs.data.map { prefs ->
        UserPreferencesEntity(
            id = "local_preferences",
            activeDomainUrl = prefs[Keys.ACTIVE_DOMAIN] ?: Hh3dCatalogDefaults.DEFAULT_DOMAIN,
            resolverUrl = prefs[Keys.RESOLVER_URL] ?: Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK,
            autoResolveDomain = prefs[Keys.AUTO_RESOLVE] ?: true,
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

    suspend fun getResolverUrl(): String =
        resolverUrlFlow.first().ifBlank { Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK }

    suspend fun isAutoResolveEnabled(): Boolean = autoResolveDomainFlow.first()

    suspend fun isIncognitoModeEnabled(): Boolean = incognitoModeFlow.first()

    suspend fun setIncognitoMode(enabled: Boolean) {
        context.hh3dPrefs.edit { it[Keys.INCOGNITO_MODE] = enabled }
    }

    suspend fun setActiveDomain(domainUrl: String) {
        val normalized = Hh3dCatalogDefaults.normalizeOrigin(domainUrl)
        context.hh3dPrefs.edit { it[Keys.ACTIVE_DOMAIN] = normalized }
    }

    suspend fun setResolverUrl(url: String) {
        val trimmed = url.trim().ifBlank { Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK }
        context.hh3dPrefs.edit { it[Keys.RESOLVER_URL] = trimmed }
    }

    suspend fun updateSettings(
        activeDomainUrl: String,
        resolverUrl: String,
        autoResolveDomain: Boolean,
        adBlockEnabled: Boolean,
        autoNextEpisode: Boolean,
        preferDubbed: Boolean,
        playerMode: PlayerMode,
        incognitoMode: Boolean? = null,
        recentSearches: List<String>? = null
    ) {
        context.hh3dPrefs.edit { prefs ->
            prefs[Keys.ACTIVE_DOMAIN] = Hh3dCatalogDefaults.normalizeOrigin(activeDomainUrl)
            prefs[Keys.RESOLVER_URL] = resolverUrl.trim().ifBlank { Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK }
            prefs[Keys.AUTO_RESOLVE] = autoResolveDomain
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
        val safeDomain = Hh3dCatalogDefaults.normalizeOrigin(entity.activeDomainUrl).take(250)
        val safeResolver = entity.resolverUrl.trim()
            .takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?.take(250)
            ?: Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK
        updateSettings(
            activeDomainUrl = safeDomain,
            resolverUrl = safeResolver,
            autoResolveDomain = entity.autoResolveDomain,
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
