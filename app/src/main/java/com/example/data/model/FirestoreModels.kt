package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class BookmarkEntity(
    @DocumentId val id: String = "",
    val slug: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val detailUrl: String = "",
    val latestEpisode: String = "",
    val audioType: String = "Vietsub",
    val sourceDomain: String = "",
    val postId: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntity(
    @DocumentId val id: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Keep
@IgnoreExtraProperties
data class DomainMirrorEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val baseUrl: String = "",
    val resolverLink: Boolean = false,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPreferencesEntity(
    @DocumentId val id: String = "",
    val activeDomainUrl: String = Hh3dCatalogDefaults.DEFAULT_DOMAIN,
    val resolverUrl: String = Hh3dCatalogDefaults.AUTO_RESOLVER_SHORTLINK,
    val autoResolveDomain: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val autoNextEpisode: Boolean = true,
    val preferDubbed: Boolean = false,
    val playerMode: String = PlayerMode.AUTO.name,
    val incognitoMode: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
