package com.example.data.alerts

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R

class NewEpisodeNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /** False when the app or just this kind of notification is blocked in the phone's settings. */
    fun isAllowed(): Boolean {
        createChannel()
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission") // The caller checks isAllowed() first.
    fun show(notices: List<NewEpisodeNotice>) {
        if (notices.isEmpty()) return
        createChannel()
        notices.forEach { notice ->
            val bookmark = notice.movie.bookmark
            val text = if (notice.count == 1) "Đã có Tập ${notice.newest}" else "${notice.count} tập mới, đến Tập ${notice.newest}"
            manager.notify(bookmark.slug, MOVIE_ID, builder().setContentTitle(bookmark.title).setContentText(text)
                .setContentIntent(open(bookmark.detailUrl)).build())
        }
        if (notices.size > 1) {
            manager.notify(SUMMARY_ID, builder().setGroupSummary(true)
                .setContentTitle("${notices.size} phim có tập mới").setContentIntent(open(null)).build())
        }
    }

    private fun builder() = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_new_episode)
        .setAutoCancel(true)
        .setGroup(CHANNEL)

    /** The address is also the intent's data, which keeps the intents of different Phim apart. */
    private fun open(detailUrl: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (detailUrl != null) intent.setAction(ACTION_OPEN_MOVIE).setData(detailUrl.toUri())
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createChannel() = manager.createNotificationChannel(
        NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName("Tập mới")
            .setDescription("Báo khi phim đang theo dõi có tập mới")
            .build()
    )

    companion object {
        const val ACTION_OPEN_MOVIE = "com.example.OPEN_MOVIE"
        private const val CHANNEL = "new_episodes"
        private const val MOVIE_ID = 1
        private const val SUMMARY_ID = 2

        /** The Phim page a tapped notification asks for, if [intent] came from one. */
        fun movieUrlOf(intent: Intent?): String? =
            intent?.takeIf { it.action == ACTION_OPEN_MOVIE && it.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }
                ?.dataString
    }
}
