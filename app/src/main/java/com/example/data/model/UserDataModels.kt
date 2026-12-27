package com.example.data.model

data class BookmarkEntity(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val detailUrl: String = "",
    val latestEpisode: String = "",
    val audioType: String = "Vietsub",
    val sourceDomain: String = "",
    val postId: Int = 0,
    val createdAtMs: Long? = null,
    val updatedAtMs: Long? = null
)

data class WatchHistoryEntity(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val detailUrl: String = "",
    val episodeSlug: String = "",
    val episodeLabel: String = "",
    val episodeUrl: String = "",
    val episodeIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val serverName: String = "",
    val completed: Boolean = false,
    val postId: Int = 0,
    val webHistoryId: String = "",
    val createdAtMs: Long? = null,
    val updatedAtMs: Long? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class DomainMirrorEntity(
    val id: String = "",
    val name: String = "",
    val baseUrl: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long? = null,
    val updatedAtMs: Long? = null
)

data class UserPreferencesEntity(
    val id: String = "",
    val activeDomainUrl: String = Hh3dCatalogDefaults.DEFAULT_DOMAIN,
    val adBlockEnabled: Boolean = true,
    val autoNextEpisode: Boolean = true,
    val preferDubbed: Boolean = false,
    val playerMode: String = PlayerMode.AUTO.name,
    val incognitoMode: Boolean = false,
    val recentSearches: List<String> = emptyList()
)
