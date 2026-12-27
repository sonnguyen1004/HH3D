package com.example.data.alerts

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.preferences.LocalPrefsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** The on/off switch for Tập mới notifications. */
class NewEpisodeAlerts(private val context: Context, private val prefsStore: LocalPrefsStore) {

    val enabledFlow: Flow<Boolean> = prefsStore.newEpisodeAlertsFlow

    suspend fun setEnabled(enabled: Boolean) {
        prefsStore.setNewEpisodeAlerts(enabled)
        if (enabled) schedule(ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
        else WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** The setting can outlive the schedule, for example when it is restored on a new phone. */
    suspend fun ensureScheduled() {
        if (enabledFlow.first()) schedule(ExistingPeriodicWorkPolicy.KEEP)
    }

    private fun schedule(policy: ExistingPeriodicWorkPolicy) {
        val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    private companion object {
        const val WORK_NAME = "new_episodes"
    }
}
