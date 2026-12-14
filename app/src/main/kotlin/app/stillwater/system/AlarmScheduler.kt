package app.stillwater.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** One alarm: the next instant the set of active blocking rules may change. */
@Singleton
class AlarmScheduler @Inject constructor(@ApplicationContext private val context: Context, private val permissions: Permissions) {
    private val am get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 100, Intent(context, BoundaryReceiver::class.java).setAction(BoundaryReceiver.ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun scheduleAt(whenMs: Long?) {
        val pi = pending()
        if (whenMs == null) { am.cancel(pi); return }
        // Add a second so the boundary has definitely passed when the receiver runs.
        val t = whenMs + 1_000L
        if (permissions.canExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
    }
}
