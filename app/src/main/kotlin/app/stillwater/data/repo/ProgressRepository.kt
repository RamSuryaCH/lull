package app.stillwater.data.repo

import app.stillwater.data.TimeProvider
import app.stillwater.data.db.DailyStreakRecord
import app.stillwater.data.db.IntentionDao
import app.stillwater.data.db.ProgressDao
import app.stillwater.data.db.ScheduleDao
import app.stillwater.data.db.SessionDao
import app.stillwater.data.db.XpEvent
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.DayOutcome
import app.stillwater.domain.IntentionType
import app.stillwater.domain.StreakEngine
import app.stillwater.domain.Xp
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class ProgressRepository @Inject constructor(
    private val progress: ProgressDao,
    private val intentions: IntentionDao,
    private val sessions: SessionDao,
    private val schedules: ScheduleDao,
    private val settings: SettingsStore,
    private val usage: UsageRepository,
    private val time: TimeProvider,
) {
    private val lock = Mutex()

    val totalXp: Flow<Int> = progress.observeTotalXp()
    val recentXp: Flow<List<XpEvent>> = progress.observeRecentXp(30)
    val unseenRewards: Flow<List<XpEvent>> = progress.observeUnseen()
    val recentDays: Flow<List<DailyStreakRecord>> = progress.observeRecent(30)
    /** Day records for the progress grid (about 15 weeks). */
    val gridDays: Flow<List<DailyStreakRecord>> = progress.observeRecent(120)
    /** Focused-time events from the start of [from], for per-day totals. */
    fun focusEventsSince(from: LocalDate): Flow<List<XpEvent>> = progress.observeFocusSince(time.startOfDay(from))

    @OptIn(ExperimentalCoroutinesApi::class)
    fun weeklyXp(): Flow<Int> = time.todayFlow().flatMapLatest { d ->
        progress.observeXpSince(time.startOfDay(Xp.weekStart(d)))
    }

    suspend fun markRewardsSeen() = progress.markAllSeen()

    /** Last [weeks] weekly focused-minute totals, oldest first. */
    suspend fun weeklyHistory(weeks: Int = 8): List<Pair<LocalDate, Int>> {
        val thisWeek = Xp.weekStart(time.today())
        return (weeks - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            start to progress.xpBetween(time.startOfDay(start), time.startOfDay(start.plusWeeks(1)))
        }
    }

    /**
     * Settles every finished day since the last run: streak, freeze, per-intention streaks, XP.
     * Safe to call any number of times and from any entry point (worker, app start, boot).
     */
    suspend fun closePastDays() = lock.withLock {
        val st = settings.current()
        val today = time.today()
        val yesterday = today.minusDays(1)
        val last = st.lastClosedDate.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
        if (last == null) { settings.setLastClosed(yesterday.toString()); return }
        var day = maxOf(last.plusDays(1), today.minusDays(14))
        var state = st.streak
        while (!day.isAfter(yesterday)) {
            val completed = evaluateDay(day)
            val (next, outcome) = StreakEngine.applyDay(state, completed)
            state = next
            progress.upsertRecord(DailyStreakRecord(day.toString(), completed, outcome == DayOutcome.FROZEN))
            day = day.plusDays(1)
        }
        settings.setStreak(state, yesterday.toString())
        intentions.pruneDaysBefore(today.minusDays(35).toString())
    }

    private suspend fun evaluateDay(day: LocalDate): Boolean {
        val from = time.startOfDay(day); val to = time.startOfDay(day.plusDays(1))
        val sessionDone = sessions.completedBetween(from, to).isNotEmpty()
        val scheduleDone = schedules.runsBetween(from, to).isNotEmpty()
        val existing = intentions.getAll().filter { it.enabled && it.createdAt < to }
        var successes = 0
        for (i in existing) {
            val ok = when (i.type) {
                IntentionType.OPENS, IntentionType.TIMED_OPENS -> (intentions.day(i.id, day.toString())?.opens ?: 0) <= i.limitValue
                IntentionType.TIME -> usage.usedMs(i.packageName, day) <= i.limitValue * 60_000L
            }
            val streak = if (ok) i.streak + 1 else 0
            intentions.update(i.copy(streak = streak, bestStreak = maxOf(i.bestStreak, streak)))
            if (ok) {
                successes++
                progress.insertXp(XpEvent(xp = 0, reason = "Kept ${i.appName} limit", createdAt = to - 1))
            }
        }
        val intentionsOk = existing.isNotEmpty() && successes == existing.size
        return sessionDone || scheduleDone || intentionsOk
    }
}
