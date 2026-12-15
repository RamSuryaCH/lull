package app.stillwater.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ServiceCompat
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.PresentSession
import app.stillwater.data.db.ScheduledSession
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.repo.RuleBuilder
import app.stillwater.data.repo.ScheduleRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.data.usage.InstalledApps
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.BlockPolicy
import app.stillwater.domain.ForegroundTracker
import app.stillwater.domain.IntentionStatus
import app.stillwater.domain.IntentionType
import app.stillwater.domain.ShieldDecision
import app.stillwater.domain.ShieldType
import app.stillwater.domain.UsageEv
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service. Polls [android.app.usage.UsageStatsManager] events about once a second while the
 * screen is on, keeps track of the foreground app and puts a shield in front of anything the
 * current rules block.
 */
@AndroidEntryPoint
class MonitoringService : Service() {
    @Inject lateinit var usage: UsageRepository
    @Inject lateinit var settingsStore: app.stillwater.data.prefs.SettingsStore
    @Inject lateinit var clockWatch: ClockWatch
    @Inject lateinit var intentions: IntentionRepository
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var schedules: ScheduleRepository
    @Inject lateinit var coordinator: BlockingCoordinator
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var installed: InstalledApps
    @Inject lateinit var time: TimeProvider
    @Inject lateinit var gate: app.stillwater.domain.PauseGate

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    @Volatile private var activeSession: PresentSession? = null
    @Volatile private var scheduleList: List<ScheduledSession> = emptyList()

    private val tracker = ForegroundTracker()
    private var lastQuery = 0L
    private var lastShieldPkg: String? = null
    private var lastShieldAt = 0L
    private var lastBoundaryCheck = 0L
    private var exempt: Set<String> = emptySet()
    private var cameraPkgs: Set<String> = emptySet()
    private var exemptLoadedAt = 0L

    // Cache of time-limit status so we do not re-scan events every second.
    private var statusPkg: String? = null
    private var statusAt = 0L
    private var statusValue: IntentionStatus? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, Notifier.ID_MONITOR, notifier.monitoring("Watching for apps you chose to limit"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (loop == null) {
            sessions.active.onEach { activeSession = it }.launchIn(scope)
            schedules.schedules.onEach { scheduleList = it }.launchIn(scope)
            loop = scope.launch { run() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun run() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        lastQuery = time.now() - 2_000
        while (scope.isActive) {
            try { tick(pm) } catch (t: Throwable) { if (t is kotlinx.coroutines.CancellationException) throw t }
            delay(if (pm.isInteractive) 1_000 else 5_000)
        }
    }

    private suspend fun tick(pm: PowerManager) {
        clockWatch.reconcile()
        val now = time.now()
        if (now - exemptLoadedAt > 5 * 60_000L || exempt.isEmpty()) { exempt = usage.blockExemptions(); cameraPkgs = usage.cameraPackages(); exemptLoadedAt = now }
        val exemptNow = if (settingsStore.current().allowCamera) exempt + cameraPkgs else exempt

        // Re-read a little before the last poll so events stamped on the boundary are not lost.
        val events: List<UsageEv> = usage.events(lastQuery - 1_000, now).filter { it.time >= lastQuery }
        lastQuery = now

        val result = tracker.consume(events)
        for (pkg in result.opened) intentions.recordOpen(pkg)

        if (now - lastBoundaryCheck > 30_000) {
            lastBoundaryCheck = now
            coordinator.refresh()
        }

        val current = result.current ?: tracker.current ?: return
        if (current in exemptNow) return

        val rules = RuleBuilder.rulesAt(now, activeSession, scheduleList, time.zone)
        var status = statusFor(current, now, forceFresh = current in result.opened)
        var decision = BlockPolicy.decide(current, exemptNow, rules, status, now)
        if (decision is ShieldDecision.Block && decision.type == ShieldType.INTENTION_ASK && statusPkg == current && statusAt != now) {
            // The person may have just started an open from the shield; never cover the app on a stale cache.
            status = statusFor(current, now, forceFresh = true)
            decision = BlockPolicy.decide(current, exemptNow, rules, status, now)
        }
        if (decision is ShieldDecision.Block) showShield(current, decision, status, now)
        else if (status != null && status.enabled && status.type != IntentionType.TIMED_OPENS && gate.needsPause(current, status.pauseSeconds, now)) {
            // Shown on every visit until the user has chosen to continue (then allowed for a few minutes).
            if (!(current == lastShieldPkg && now - lastShieldAt < 2_500)) {
                lastShieldPkg = current; lastShieldAt = now
                launchShield(current, ShieldType.PAUSE, "", 0L, status, status.pauseSeconds)
            }
        }
    }

    private suspend fun statusFor(pkg: String, now: Long, forceFresh: Boolean): IntentionStatus? {
        val cached = statusValue
        val needFresh = forceFresh || pkg != statusPkg || now - statusAt > 3_000
        if (!needFresh) return cached
        val fresh = intentions.statusFor(pkg)
        statusPkg = pkg; statusAt = now; statusValue = fresh
        return fresh
    }

    private suspend fun showShield(pkg: String, d: ShieldDecision.Block, status: IntentionStatus?, now: Long) {
        // Do not stack shields on top of each other while the previous one is still being brought up.
        if (pkg == lastShieldPkg && now - lastShieldAt < 2_500) return
        lastShieldPkg = pkg; lastShieldAt = now

        when (d.type) {
            ShieldType.SESSION -> sessions.noteBlocked()
            ShieldType.INTENTION_OPENS, ShieldType.INTENTION_TIME, ShieldType.INTENTION_ASK -> intentions.recordBlock(pkg)
            ShieldType.SCHEDULE, ShieldType.PAUSE -> Unit
        }
        statusValue = null // opens/blocks changed

        // Timed opens show their own pause (the "Open" button counts down) instead of a separate screen.
        launchShield(pkg, d.type, d.label, d.endsAt, status, if (d.type == ShieldType.INTENTION_ASK) status?.pauseSeconds ?: 0 else 0)
    }

    private suspend fun launchShield(pkg: String, type: ShieldType, label: String, endsAt: Long, status: IntentionStatus?, pauseSeconds: Int) {
        if (!Settings.canDrawOverlays(this)) {
            notifier.shieldFallback(installed.label(pkg))
            return
        }
        val i = Intent(this, ShieldActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(ShieldActivity.EXTRA_PKG, pkg)
            .putExtra(ShieldActivity.EXTRA_TYPE, type.name)
            .putExtra(ShieldActivity.EXTRA_LABEL, label)
            .putExtra(ShieldActivity.EXTRA_ENDS_AT, endsAt)
            .putExtra(ShieldActivity.EXTRA_OPENS, status?.opensToday ?: 0)
            .putExtra(ShieldActivity.EXTRA_LIMIT, status?.limit ?: 0)
            .putExtra(ShieldActivity.EXTRA_PAUSE, pauseSeconds)
            .putExtra(ShieldActivity.EXTRA_MINUTES, status?.minutesPerOpen ?: 0)
            .putExtra(ShieldActivity.EXTRA_TIME_UP, status != null && app.stillwater.domain.TimedOpens.justEnded(status.openUntil, time.now()))
        runCatching { startActivity(i) }.onFailure { notifier.shieldFallback(installed.label(pkg)) }
    }
}
