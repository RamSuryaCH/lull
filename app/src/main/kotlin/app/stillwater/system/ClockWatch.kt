package app.stillwater.system

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.SessionDao
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.domain.ClockGuard
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Notices the phone's date or time being changed by hand and keeps every deadline honest:
 * a running session, the commitment lock and the emergency-pass cooldown keep the same time remaining.
 * If the clock was set forward by days, the skipped days are not credited to the streak.
 *
 * Called on the time-changed broadcast, on every monitoring tick (throttled) and before each refresh,
 * so it works even if the broadcast is delayed. Safe to call as often as needed.
 */
@Singleton
class ClockWatch @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsStore,
    private val sessions: SessionDao,
    private val time: TimeProvider,
) {
    private val lock = Mutex()
    // Kept in memory so the comparison costs nothing and can run before every settlement; saved to disk only now and then.
    private var mem: SettingsStore.ClockAnchor? = null
    private var lastSaved = 0L
    private val boot: Int by lazy {
        runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0) }.getOrDefault(0)
    }

    /**
     * Compares the wall clock with the time-since-boot clock and, if the date was changed by hand since the last
     * call, moves every deadline by the same amount. Cheap, and must run before anything reads "now" to settle a
     * session or a lock. @return how far the clock was moved by hand, or 0
     */
    suspend fun reconcile(force: Boolean = false): Long = lock.withLock {
        val elapsed = SystemClock.elapsedRealtime()
        val wall = time.now()
        // After a reboot the elapsed clock restarts, so the two readings can't be compared; just re-anchor.
        val prev = (mem ?: settings.clockAnchor())?.takeIf { it.boot == boot }
        var jump = 0L
        if (prev != null) {
            val j = ClockGuard.jumpMs(prev.wall, prev.elapsed, wall, elapsed)
            if (ClockGuard.isManualChange(j)) {
                jump = j
                sessions.shiftActive(j)
                settings.shiftTimes(j)
                // Days that were skipped over never happened: don't settle them into streaks.
                if (ClockGuard.skippedDays(j)) settings.setLastClosed(time.today().minusDays(1).toString())
            }
        }
        val anchor = SettingsStore.ClockAnchor(wall, elapsed, boot)
        mem = anchor
        if (force || jump != 0L || prev == null || elapsed - lastSaved > 30_000L) {
            settings.setClockAnchor(anchor); lastSaved = elapsed
        }
        jump
    }
}
