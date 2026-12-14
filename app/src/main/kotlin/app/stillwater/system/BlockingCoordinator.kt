package app.stillwater.system

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.stillwater.data.TimeProvider
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.repo.ProgressRepository
import app.stillwater.data.repo.RuleBuilder
import app.stillwater.data.repo.ScheduleRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.di.ApplicationScope
import app.stillwater.domain.ScheduleWindow
import app.stillwater.data.repo.spec
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Single place that reconciles "what should be blocked / running now" with the OS:
 * settles finished sessions and schedules, posts notifications, re-arms the boundary
 * alarm and starts or stops the monitoring service.
 */
@Singleton
class BlockingCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val sessions: SessionRepository,
    private val schedules: ScheduleRepository,
    private val intentions: IntentionRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsStore,
    private val alarms: AlarmScheduler,
    private val notifier: Notifier,
    private val permissions: Permissions,
    private val time: TimeProvider,
    private val clockWatch: ClockWatch,
    private val history: app.stillwater.data.usage.UsageHistoryRepository,
) {
    private val lock = Mutex()

    fun requestRefresh(): Job = scope.launch { refresh() }

    suspend fun refresh() = lock.withLock {
        // 0. If the date was changed by hand, move the deadlines first so nothing is settled early.
        clockWatch.reconcile()
        // 1. Settle anything whose time has passed.
        sessions.settleDue()?.let { notifier.sessionComplete(it.name, it.xpAwarded) }
        schedules.settleDue().forEach { notifier.scheduleCompleted(it.schedule.name, it.xp) }
        progress.closePastDays()

        // 2. Re-arm the boundary alarm.
        val now = time.now()
        val active = sessions.activeNow()
        val allSchedules = schedules.all()
        alarms.scheduleAt(RuleBuilder.nextBoundary(now, active, allSchedules, time.zone))

        // 3. Monitoring service on only when something can block.
        val s = settings.current()
        val needed = s.onboardingDone && permissions.hasUsageAccess() &&
            (active != null || allSchedules.any { it.enabled } || intentions.all().any { it.enabled })
        if (needed) {
            // Android 12+ refuses foreground-service starts from the background unless the app is exempt
            // (Android 15 no longer exempts overlay-permission holders without a visible window). That used
            // to crash here from the midnight worker or an inexact alarm (LULL-SEC-013). Ask the user to
            // open Lull instead; refresh() runs again on resume and starts the service from the foreground.
            val started = try {
                ContextCompat.startForegroundService(context, Intent(context, MonitoringService::class.java)); true
            } catch (e: IllegalStateException) { false } catch (e: SecurityException) { false }
            if (!started) notifier.monitoringPaused()
        } else {
            context.stopService(Intent(context, MonitoringService::class.java))
        }

        // 4. Save the day's screen time so history outlives Android's own (about a week of) records.
        scope.launch { runCatching { history.capture() } }
    }

    /** A schedule window that began in the last couple of minutes → tell the user. */
    suspend fun announceScheduleStarts() {
        val now = time.now()
        for (s in schedules.all().filter { it.enabled }) {
            val w = ScheduleWindow.active(s.spec(), now, time.zone) ?: continue
            if (now - w.start in 0..120_000) notifier.scheduleStarted(s.name)
        }
    }
}
