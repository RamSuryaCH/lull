package app.stillwater.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.stillwater.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Fires at the next session goal / schedule boundary. */
@AndroidEntryPoint
class BoundaryReceiver : BroadcastReceiver() {
    @Inject lateinit var coordinator: BlockingCoordinator
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                coordinator.refresh()
                coordinator.announceScheduleStarts()
            } finally { pending.finish() }
        }
    }

    companion object { const val ACTION = "app.stillwater.BOUNDARY" }
}

/** Reboot, app update, clock or time-zone change: rebuild alarms, workers and the service. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var coordinator: BlockingCoordinator
    @Inject lateinit var clockWatch: ClockWatch
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        // Only the system sends these. The receiver is not exported, and the action is checked anyway.
        if (intent.action !in HANDLED) return
        val pending = goAsync()
        scope.launch {
            try {
                clockWatch.reconcile(force = true)
                DailyResetWorker.enqueue(context)
                coordinator.refresh()
            } finally { pending.finish() }
        }
    }

    private companion object {
        val HANDLED = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
    }
}
