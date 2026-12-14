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
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

data class IntentionToday(val intention: AppIntention, val opens: Int, val blocks: Int)

@Singleton
class IntentionRepository @Inject constructor(
    private val dao: IntentionDao,
    private val usage: UsageRepository,
    private val time: TimeProvider,
    private val settings: SettingsStore,
) {
    private suspend fun locked() = CommitmentLock.isLocked(settings.current().lockUntil, time.now())

    val intentions: Flow<List<AppIntention>> = dao.observeAll()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<List<IntentionToday>> =
        time.todayFlow().flatMapLatest { day ->
            combine(dao.observeAll(), dao.observeDay(day.toString())) { list, days ->
                val byId = days.associateBy { it.intentionId }
                list.map { IntentionToday(it, byId[it.id]?.opens ?: 0, byId[it.id]?.blocks ?: 0) }
            }
        }

    /** Returns null when the commitment lock refuses the change. */
    suspend fun add(pkg: String, name: String, type: IntentionType, limit: Int, pauseSeconds: Int = 0): AppIntention? {
        val existing = dao.byPackage(pkg)
        if (existing != null && locked() && Loosening.intention(existing.type, existing.limitValue, existing.pauseSeconds, existing.enabled, type, limit, pauseSeconds, true)) return null
        val i = (existing ?: AppIntention(UUID.randomUUID().toString(), pkg, name, type, limit, createdAt = time.now()))
            .copy(type = type, limitValue = limit.coerceAtLeast(1), enabled = true, appName = name, pauseSeconds = pauseSeconds.coerceIn(0, 30))
        dao.upsert(i)
        return i
    }

    /** @return false when the commitment lock refuses a loosening change */
    suspend fun update(i: AppIntention): Boolean {
        val old = dao.byPackage(i.packageName)
        if (old != null && locked() && Loosening.intention(old.type, old.limitValue, old.pauseSeconds, old.enabled, i.type, i.limitValue, i.pauseSeconds, i.enabled)) return false
        dao.update(i.copy(limitValue = i.limitValue.coerceAtLeast(1), pauseSeconds = i.pauseSeconds.coerceIn(0, 30)))
        return true
    }
    /** Puts a deleted intention back exactly as it was (used by Undo). */
    suspend fun restore(i: AppIntention) = dao.upsert(i)
    suspend fun byPackage(pkg: String): AppIntention? = dao.byPackage(pkg)
    suspend fun delete(id: String): Boolean { if (locked()) return false; dao.delete(id); return true }
    suspend fun all(): List<AppIntention> = dao.getAll()

    /** Called when [pkg] genuinely comes to the foreground. Returns the intention if one exists. */
    suspend fun recordOpen(pkg: String): AppIntention? {
        val i = dao.byPackage(pkg)?.takeIf { it.enabled } ?: return null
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

    suspend fun statusFor(pkg: String): IntentionStatus? {
        val i = dao.byPackage(pkg) ?: return null
        val opens = dao.day(i.id, time.todayKey())?.opens ?: 0
        val used = if (i.type == IntentionType.TIME && i.enabled) usage.usedTodayMs(pkg) else 0L
        return IntentionStatus(pkg, i.type, i.limitValue, opens, used, i.enabled, i.pauseSeconds)
    }
}
