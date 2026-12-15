package app.stillwater.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.AppIntention
import app.stillwater.data.db.FocusGroup
import app.stillwater.data.db.PresentSession
import app.stillwater.data.repo.FocusGroupRepository
import app.stillwater.data.repo.StartResult
import app.stillwater.domain.BlockMode
import app.stillwater.data.db.XpEvent
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.repo.ProgressRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.IntentionType
import app.stillwater.domain.StreakState
import app.stillwater.system.BlockingCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IntentionRow(val intention: AppIntention, val opens: Int, val usedMs: Long) {
    val fraction: Float get() = when (intention.type) {
        IntentionType.OPENS, IntentionType.TIMED_OPENS -> opens.toFloat() / intention.limitValue
        IntentionType.TIME -> usedMs.toFloat() / (intention.limitValue * 60_000f)
    }
    val exceeded get() = when (intention.type) {
        IntentionType.OPENS -> opens > intention.limitValue
        // Timed opens can't be exceeded (Lull asks before each one); using them all is shown as a full bar.
        IntentionType.TIMED_OPENS -> false
        IntentionType.TIME -> usedMs >= intention.limitValue * 60_000L
    }
}

data class HomeState(
    val loaded: Boolean = false,
    val streak: StreakState = StreakState(),
    val totalXp: Int = 0,
    val weeklyXp: Int = 0,
    val stillDays: Int = 0,
    val lockUntil: Long = 0L,
    val activeSession: PresentSession? = null,
    val intentions: List<IntentionRow> = emptyList(),
    val unseenRewards: List<XpEvent> = emptyList(),
    val screenTimeTodayMs: Long = 0,
    val goalMinutes: Int = 0,
    val groups: List<FocusGroup> = emptyList(),
    val lastGroupId: String = "",
    val lastSessionMinutes: Int = 25,
    /** The three most-used apps today: package, label, milliseconds. */
    val topApps: List<Triple<String, String, Long>> = emptyList(),
    /** Day records for the last 30 days, for the week strip. */
    val days: List<app.stillwater.data.db.DailyStreakRecord> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val intentions: IntentionRepository,
    private val progress: ProgressRepository,
    private val settingsStore: SettingsStore,
    private val sessionRepo: SessionRepository,
    private val focusGroups: FocusGroupRepository,
    private val usage: UsageRepository,
    private val coordinator: BlockingCoordinator,
    private val time: TimeProvider,
) : ViewModel() {

    /** Usage numbers change while the app is open, so poll cheaply. */
    private val usageTick = flow { while (true) { emit(Unit); delay(15_000) } }

    private val usageSnapshot = combine(intentions.intentions, usageTick) { list, _ ->
        val today = time.today()
        val per = HashMap<String, Long>()
        for (i in list.filter { it.type == IntentionType.TIME }) per[i.packageName] = usage.usedMs(i.packageName, today)
        val detail = runCatching { usage.dayDetail(today) }.getOrNull()
        Triple(per, detail?.totalMs ?: 0L, detail?.perApp.orEmpty().take(3).map { Triple(it.pkg, it.label, it.ms) })
    }

    val state: StateFlow<HomeState> = combine(
        combine(intentions.observeToday(), usageSnapshot) { rows, snap ->
            Triple(rows.map { IntentionRow(it.intention, it.opens, snap.first[it.intention.packageName] ?: 0L) }, snap.second, snap.third)
        },
        sessionRepo.active, settingsStore.settings, progress.totalXp, progress.weeklyXp(),
    ) { rowsAndTotal, active, st, total, weekly ->
        HomeState(
            loaded = true, streak = st.streak, totalXp = total, weeklyXp = weekly, activeSession = active,
            intentions = rowsAndTotal.first, screenTimeTodayMs = rowsAndTotal.second, topApps = rowsAndTotal.third, goalMinutes = st.dailyGoalMinutes,
            lastGroupId = st.lastGroupId, lastSessionMinutes = st.lastSessionMinutes, lockUntil = st.lockUntil,
        )
    }.combine(progress.unseenRewards) { s, rewards -> s.copy(unseenRewards = rewards) }
        .combine(focusGroups.groups) { s, g -> s.copy(groups = g) }
        .combine(progress.recentDays) { s, days -> s.copy(stillDays = days.count { it.completed }, days = days) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    /** One-off message for the screen, e.g. why the commitment lock refused a change. */
    val notice = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    fun clearNotice() { notice.value = null }
    private fun lockedNotice() { notice.value = "Your commitment lock is on, so rules can be tightened but not loosened or removed yet." }

    fun addIntention(pkg: String, name: String, type: IntentionType, limit: Int, pauseSeconds: Int, minutesPerOpen: Int = 0) = viewModelScope.launch {
        if (intentions.add(pkg, name, type, limit, pauseSeconds, minutesPerOpen) == null) lockedNotice()
        coordinator.refresh()
    }

    /** One-tap session using the group you used last time. Falls back to setup if there is none. */
    fun quickStart(minutes: Int, groupId: String?, onNeedSetup: () -> Unit, onStarted: () -> Unit) = viewModelScope.launch {
        val id = groupId ?: settingsStore.current().lastGroupId
        val g = focusGroups.get(id)
        if (g == null || g.packages.isEmpty()) { onNeedSetup(); return@launch }
        when (sessionRepo.start(g.name, minutes, false, BlockMode.BLOCK_LIST, g.packages)) {
            is StartResult.Started -> { settingsStore.setLastSession(g.id, minutes); coordinator.refresh(); onStarted() }
            StartResult.AlreadyActive -> onStarted()
            else -> onNeedSetup()
        }
    }
    fun updateIntention(i: AppIntention) = viewModelScope.launch { if (!intentions.update(i)) lockedNotice(); coordinator.refresh() }
    /** Emits the intention that was just removed so the screen can offer Undo. */
    val removed = kotlinx.coroutines.flow.MutableSharedFlow<AppIntention>(extraBufferCapacity = 1)
    fun deleteIntention(i: AppIntention) = viewModelScope.launch {
        if (intentions.delete(i.id)) removed.tryEmit(i) else lockedNotice()
        coordinator.refresh()
    }
    fun undoDelete(i: AppIntention) = viewModelScope.launch { intentions.restore(i); coordinator.refresh() }
    fun dismissRewards() = viewModelScope.launch { progress.markRewardsSeen() }
}
