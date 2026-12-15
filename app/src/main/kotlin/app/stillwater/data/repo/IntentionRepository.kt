package app.stillwater.data.repo

import app.stillwater.data.TimeProvider
import app.stillwater.data.db.AppIntention
import app.stillwater.data.db.IntentionDao
import app.stillwater.data.db.IntentionDay
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.domain.CommitmentLock
import app.stillwater.domain.Loosening
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.IntentionStatus
import app.stillwater.domain.IntentionType
import app.stillwater.domain.TimedOpens
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

data class IntentionToday(val intention: AppIntention, val opens: Int, val blocks: Int, val openUntil: Long = 0L)

@Singleton
class IntentionRepository @Inject constructor(
    private val dao: IntentionDao,
    private val usage: UsageRepository,
    private val time: TimeProvider,
    private val settings: SettingsStore,
) {
    private val openLock = Mutex()

    private suspend fun locked() = CommitmentLock.isLocked(settings.current().lockUntil, time.now())

    val intentions: Flow<List<AppIntention>> = dao.observeAll()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<List<IntentionToday>> =
        time.todayFlow().flatMapLatest { day ->
            combine(dao.observeAll(), dao.observeDay(day.toString())) { list, days ->
                val byId = days.associateBy { it.intentionId }
                list.map { IntentionToday(it, byId[it.id]?.opens ?: 0, byId[it.id]?.blocks ?: 0, byId[it.id]?.openUntil ?: 0L) }
            }
        }

    /** Returns null when the commitment lock refuses the change. [minutesPerOpen] is used by TIMED_OPENS only. */
    suspend fun add(pkg: String, name: String, type: IntentionType, limit: Int, pauseSeconds: Int = 0, minutesPerOpen: Int = 0): AppIntention? {
        val existing = dao.byPackage(pkg)
        val minutes = normalMinutes(type, minutesPerOpen)
        if (existing != null && locked() && Loosening.intention(existing.type, existing.limitValue, existing.pauseSeconds, existing.enabled, type, limit, pauseSeconds, true, existing.minutesPerOpen, minutes)) return null
        val i = (existing ?: AppIntention(UUID.randomUUID().toString(), pkg, name, type, limit, createdAt = time.now()))
            .copy(type = type, limitValue = normalLimit(type, limit), enabled = true, appName = name, pauseSeconds = pauseSeconds.coerceIn(0, 30), minutesPerOpen = minutes)
        dao.upsert(i)
        return i
    }

    /** @return false when the commitment lock refuses a loosening change */
    suspend fun update(i: AppIntention): Boolean {
        val old = dao.byPackage(i.packageName)
        val minutes = normalMinutes(i.type, i.minutesPerOpen)
        if (old != null && locked() && Loosening.intention(old.type, old.limitValue, old.pauseSeconds, old.enabled, i.type, i.limitValue, i.pauseSeconds, i.enabled, old.minutesPerOpen, minutes)) return false
        dao.update(i.copy(limitValue = normalLimit(i.type, i.limitValue), pauseSeconds = i.pauseSeconds.coerceIn(0, 30), minutesPerOpen = minutes))
        return true
    }
    /** Puts a deleted intention back exactly as it was (used by Undo). */
    suspend fun restore(i: AppIntention) = dao.upsert(i)
    suspend fun byPackage(pkg: String): AppIntention? = dao.byPackage(pkg)
    suspend fun delete(id: String): Boolean { if (locked()) return false; dao.delete(id); return true }
    suspend fun all(): List<AppIntention> = dao.getAll()

    /**
     * Called when [pkg] genuinely comes to the foreground. Returns the intention if one exists.
     * TIMED_OPENS is not counted here: an open is counted only when the person starts one ([startOpen]).
     */
    suspend fun recordOpen(pkg: String): AppIntention? {
        val i = dao.byPackage(pkg)?.takeIf { it.enabled } ?: return null
        if (i.type == IntentionType.TIMED_OPENS) return i
        val key = time.todayKey()
        val d = dao.day(i.id, key) ?: IntentionDay(i.id, key)
        dao.upsertDay(d.copy(opens = d.opens + 1))
        return i
    }

    suspend fun recordBlock(pkg: String) {
        val i = dao.byPackage(pkg) ?: return
        val key = time.todayKey()
        val d = dao.day(i.id, key) ?: IntentionDay(i.id, key)
        dao.upsertDay(d.copy(blocks = d.blocks + 1))
    }

    /**
     * The person chose to open a TIMED_OPENS app from the shield: count one open and start its window.
     * @return the end of the window, the current end if one is already running (never charged twice),
     * or null when no opens are left today (or [pkg] has no enabled timed intention).
     */
    suspend fun startOpen(pkg: String): Long? = openLock.withLock {
        val i = dao.byPackage(pkg)?.takeIf { it.enabled && it.type == IntentionType.TIMED_OPENS } ?: return null
        val now = time.now()
        val key = time.todayKey()
        val d = dao.day(i.id, key) ?: IntentionDay(i.id, key)
        val running = maxOf(d.openUntil, yesterdayOpenUntil(i.id))
        if (TimedOpens.isOpen(running, i.minutesPerOpen, now)) return running
        if (d.opens >= i.limitValue) return null
        val until = now + TimedOpens.windowMs(i.minutesPerOpen)
        dao.upsertDay(d.copy(opens = d.opens + 1, openUntil = until))
        return until
    }

    suspend fun statusFor(pkg: String): IntentionStatus? {
        val i = dao.byPackage(pkg) ?: return null
        val today = dao.day(i.id, time.todayKey())
        val opens = today?.opens ?: 0
        val used = if (i.type == IntentionType.TIME && i.enabled) usage.usedTodayMs(pkg) else 0L
        // An open started just before midnight keeps running into the new day.
        val openUntil = if (i.type == IntentionType.TIMED_OPENS) maxOf(today?.openUntil ?: 0L, yesterdayOpenUntil(i.id)) else 0L
        return IntentionStatus(pkg, i.type, i.limitValue, opens, used, i.enabled, i.pauseSeconds, i.minutesPerOpen, openUntil)
    }

    private suspend fun yesterdayOpenUntil(id: String): Long = dao.day(id, time.today().minusDays(1).toString())?.openUntil ?: 0L

    private fun normalLimit(type: IntentionType, limit: Int) =
        if (type == IntentionType.TIMED_OPENS) limit.coerceIn(1, TimedOpens.OPENS_MAX) else limit.coerceAtLeast(1)

    private fun normalMinutes(type: IntentionType, minutes: Int) =
        if (type == IntentionType.TIMED_OPENS) minutes.coerceIn(1, TimedOpens.MINUTES_MAX) else 0
}
