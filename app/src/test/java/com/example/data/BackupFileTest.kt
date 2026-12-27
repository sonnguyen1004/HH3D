package com.example.data

import com.example.data.local.LocalBackupManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupFileTest {

    /** Written the way version 9.0 exports it. */
    private val oldFile = """{"format":"hh3d_local_backup_v1","exportedAtMs":1700000009000,
        "history":[{"slug":"phim-a","title":"Phim A","episodeSlug":"tap-7","episodeLabel":"Tập 7","episodeIndex":7,
        "positionMs":61000,"durationMs":120000,"completed":false,"createdAtMs":1700000001000,"updatedAtMs":1700000002000}],
        "bookmarks":[{"slug":"phim-a","title":"Phim A","latestEpisode":"Tập 8","createdAtMs":1700000003000,"updatedAtMs":1700000004000}]}"""

    @Test
    fun `a backup from an older version keeps positions and dates, also after exporting again`() {
        val first = LocalBackupManager.decodeBackupJson(oldFile).getOrThrow()
        val again = LocalBackupManager.decodeBackupJson(
            LocalBackupManager.encodeBackupJson(first.history, first.bookmarks)
        ).getOrThrow()

        listOf(first, again).forEach { backup ->
            val watched = backup.history.single()
            assertEquals(61_000L, watched.positionMs)
            assertEquals(1_700_000_001_000L, watched.createdAtMs)
            assertEquals(1_700_000_002_000L, watched.updatedAtMs)
            assertEquals(1_700_000_003_000L, backup.bookmarks.single().createdAtMs)
        }
    }
}
