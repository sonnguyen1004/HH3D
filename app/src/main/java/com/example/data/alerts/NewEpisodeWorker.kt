package com.example.data.alerts

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.Hh3dHybridUserDataSource
import com.example.data.local.LocalRoomDataSource
import com.example.data.model.Library
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dNetworkClient
import com.example.data.scraper.Hh3dRepository
import com.example.data.web.Hh3dWebSessionStore
import com.example.data.web.Hh3dWebSyncClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Looks for Tập mới of the Phim in Theo dõi and announces each one once. */
class NewEpisodeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = LocalPrefsStore(applicationContext)
        val notifier = NewEpisodeNotifier(applicationContext)
        // While notifications are blocked nothing is marked as announced, so nothing is lost.
        if (!prefs.newEpisodeAlertsFlow.first() || !notifier.isAllowed()) return Result.success()
        return try {
            check(prefs, notifier)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("NewEpisodes", "Check failed: ${e.message}")
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    private suspend fun check(prefs: LocalPrefsStore, notifier: NewEpisodeNotifier) {
        val network = Hh3dNetworkClient()
        val session = Hh3dWebSessionStore(applicationContext)
        val users = Hh3dHybridUserDataSource(
            LocalRoomDataSource(applicationContext, prefs), session, Hh3dWebSyncClient(network, prefs, session), prefs
        )
        val bookmarks = users.observeBookmarks().first()
        if (bookmarks.isEmpty()) {
            prefs.setAnnouncedEpisodes(emptyMap())
            return
        }
        val published = Hh3dRepository(network, prefs).fetchLatestEpisodeCards().getOrThrow()
        val followed = Library.followed(bookmarks, users.observeHistory().first(), Library.latestEpisodes(published))
        val outcome = NewEpisodeNotices.decide(followed, prefs.getAnnouncedEpisodes())
        // The switch may have been turned off while the lists were loading.
        if (!prefs.newEpisodeAlertsFlow.first()) return
        notifier.show(outcome.notices)
        prefs.setAnnouncedEpisodes(outcome.announced)
    }
}
