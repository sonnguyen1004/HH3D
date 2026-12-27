package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_bookmarks")
data class LocalBookmarkRow(
    @PrimaryKey val slug: String,
    val title: String,
    val posterUrl: String,
    val detailUrl: String,
    val latestEpisode: String,
    val audioType: String,
    val sourceDomain: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "local_history")
data class LocalHistoryRow(
    @PrimaryKey val slug: String,
    val title: String,
    val posterUrl: String,
    val detailUrl: String,
    val episodeSlug: String,
    val episodeLabel: String,
    val episodeUrl: String,
    val episodeIndex: Int,
    val positionMs: Long,
    val durationMs: Long,
    val serverName: String,
    val completed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "local_domains")
data class LocalDomainRow(
    @PrimaryKey val id: String,
    val name: String,
    val baseUrl: String,
    val resolverLink: Boolean,
    val enabled: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)
