package app.stillwater.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.stillwater.MainActivity
import app.stillwater.R
import app.stillwater.data.prefs.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsStore,
) {
    companion object {
        const val CH_MONITOR = "monitoring"
        const val CH_SESSIONS = "sessions"
        const val CH_ALERTS = "alerts"
        const val ID_MONITOR = 1
        private const val ID_SESSION = 2
        private const val ID_SCHEDULE = 3
        private const val ID_BLOCKED = 4
        private const val ID_PAUSED = 5

        fun createChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CH_MONITOR, "Blocking status", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Required while Lull watches for blocked apps"; setShowBadge(false)
            })
            nm.createNotificationChannel(NotificationChannel(CH_SESSIONS, "Sessions and schedules", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Session goals reached, schedule start and finish"
            })
            nm.createNotificationChannel(NotificationChannel(CH_ALERTS, "Blocked app alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown if a shield cannot be displayed"
            })
        }
    }

    private fun open(): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun monitoring(text: String): Notification = NotificationCompat.Builder(context, CH_MONITOR)
        .setSmallIcon(R.drawable.ic_stat_lull)
        .setContentTitle("Lull is protecting your focus")
        .setContentText(text)
        .setOngoing(true).setSilent(true).setContentIntent(open())
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .build()

    private suspend fun post(id: Int, channel: String, title: String, text: String) {
        if (!settings.current().notificationsEnabled) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_lull).setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setContentIntent(open())
            // Names of sessions, schedules and apps are not shown on a locked screen; a neutral line is.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_stat_lull)
                    .setContentTitle("Lull").setContentText("Unlock to see details").build(),
            )
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    suspend fun sessionComplete(name: String, xp: Int) =
        post(ID_SESSION, CH_SESSIONS, "Session complete", "$name is done after $xp min. Your apps are unblocked.")
    suspend fun scheduleStarted(name: String) =
        post(ID_SCHEDULE, CH_SESSIONS, "$name started", "Scheduled blocking is now on.")
    suspend fun scheduleCompleted(name: String, xp: Int) =
        post(ID_SCHEDULE, CH_SESSIONS, "$name finished", "Focused for $xp min. Scheduled blocking is off.")
    suspend fun monitoringPaused() =
        post(ID_PAUSED, CH_ALERTS, "Blocking is paused", "Android stopped Lull from starting in the background. Open Lull to turn blocking back on.")
    suspend fun shieldFallback(appName: String) =
        post(ID_BLOCKED, CH_ALERTS, "$appName is blocked", "Allow display over other apps so Lull can show the shield.")
}
