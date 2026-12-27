package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.data.model.BookmarkEntity
import com.example.data.model.WatchHistoryEntity
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

data class LocalBackupPayload(
    val history: List<WatchHistoryEntity>,
    val bookmarks: List<BookmarkEntity>
)

object LocalBackupManager {

    fun encodeBackupJson(
        history: List<WatchHistoryEntity>,
        bookmarks: List<BookmarkEntity>
    ): String {
        val root = JSONObject()
        root.put("format", "hh3d_local_backup_v1")
        root.put("exportedAtMs", System.currentTimeMillis())

        val historyArray = JSONArray()
        history.forEach { item ->
            historyArray.put(
                JSONObject().apply {
                    put("slug", item.slug)
                    put("title", item.title)
                    put("posterUrl", item.posterUrl)
                    put("detailUrl", item.detailUrl)
                    put("episodeSlug", item.episodeSlug)
                    put("episodeLabel", item.episodeLabel)
                    put("episodeUrl", item.episodeUrl)
                    put("episodeIndex", item.episodeIndex)
                    put("positionMs", item.positionMs)
                    put("durationMs", item.durationMs)
                    put("serverName", item.serverName)
                    put("completed", item.completed)
                    put("createdAtMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        root.put("history", historyArray)

        val bookmarkArray = JSONArray()
        bookmarks.forEach { bm ->
            bookmarkArray.put(
                JSONObject().apply {
                    put("slug", bm.slug)
                    put("title", bm.title)
                    put("posterUrl", bm.posterUrl)
                    put("detailUrl", bm.detailUrl)
                    put("latestEpisode", bm.latestEpisode)
                    put("audioType", bm.audioType)
                    put("sourceDomain", bm.sourceDomain)
                    put("createdAtMs", bm.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", bm.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        root.put("bookmarks", bookmarkArray)
        return root.toString(2)
    }

    fun decodeBackupJson(rawJson: String): Result<LocalBackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val historyArray = root.optJSONArray("history") ?: JSONArray()
        val bookmarkArray = root.optJSONArray("bookmarks") ?: JSONArray()

        val history = buildList {
            for (i in 0 until historyArray.length()) {
                val obj = historyArray.optJSONObject(i) ?: continue
                val slug = obj.optString("slug").trim()
                if (slug.isBlank()) continue
                val updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                val createdAtMs = obj.optLong("createdAtMs", updatedAtMs)
                add(
                    WatchHistoryEntity(
                        id = slug,
                        slug = slug,
                        title = obj.optString("title"),
                        posterUrl = obj.optString("posterUrl"),
                        detailUrl = obj.optString("detailUrl"),
                        episodeSlug = obj.optString("episodeSlug"),
                        episodeLabel = obj.optString("episodeLabel"),
                        episodeUrl = obj.optString("episodeUrl"),
                        episodeIndex = obj.optInt("episodeIndex", 1),
                        positionMs = obj.optLong("positionMs", 0L),
                        durationMs = obj.optLong("durationMs", 0L),
                        serverName = obj.optString("serverName"),
                        completed = obj.optBoolean("completed", false),
                        createdAt = Timestamp(Date(createdAtMs)),
                        updatedAt = Timestamp(Date(updatedAtMs))
                    )
                )
            }
        }

        val bookmarks = buildList {
            for (i in 0 until bookmarkArray.length()) {
                val obj = bookmarkArray.optJSONObject(i) ?: continue
                val slug = obj.optString("slug").trim()
                if (slug.isBlank()) continue
                val updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                val createdAtMs = obj.optLong("createdAtMs", updatedAtMs)
                add(
                    BookmarkEntity(
                        id = slug,
                        slug = slug,
                        title = obj.optString("title"),
                        posterUrl = obj.optString("posterUrl"),
                        detailUrl = obj.optString("detailUrl"),
                        latestEpisode = obj.optString("latestEpisode"),
                        audioType = obj.optString("audioType", "Vietsub"),
                        sourceDomain = obj.optString("sourceDomain"),
                        createdAt = Timestamp(Date(createdAtMs)),
                        updatedAt = Timestamp(Date(updatedAtMs))
                    )
                )
            }
        }

        LocalBackupPayload(history = history, bookmarks = bookmarks)
    }

    suspend fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("Không thể mở file để ghi dữ liệu sao lưu.")
                Unit
            }
        }

    suspend fun readFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Không thể đọc file sao lưu đã chọn.")
            }
        }
}
