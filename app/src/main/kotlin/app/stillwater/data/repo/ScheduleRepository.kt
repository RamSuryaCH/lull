package app.stillwater.data.repo

import app.stillwater.data.TimeProvider
import app.stillwater.data.db.ProgressDao
import app.stillwater.data.db.ScheduleDao
import app.stillwater.data.db.ScheduleRun
import app.stillwater.data.db.ScheduledSession
import app.stillwater.data.db.XpEvent
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.domain.BlockMode
import app.stillwater.domain.CommitmentLock
import app.stillwater.domain.ScheduleSpec
import app.stillwater.domain.ScheduleWindow
import app.stillwater.domain.Xp
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

fun ScheduledSession.spec() = ScheduleSpec(startMin, endMin, weekdays)

data class CompletedRun(val schedule: ScheduledSession, val xp: Int)

@Singleton
class ScheduleRepository @Inject constructor(
    private val dao: ScheduleDao,
    private val progress: ProgressDao,
    private val time: TimeProvider,
    private val settings: SettingsStore,
) {
    private suspend fun locked() = CommitmentLock.isLocked(settings.current().lockUntil, time.now())

    val schedules: Flow<List<ScheduledSession>> = dao.observeAll()
    suspend fun all(): List<ScheduledSession> = dao.getAll()
    suspend fun get(id: String): ScheduledSession? = dao.byId(id)

    suspend fun save(
        id: String?, name: String, emoji: String, startMin: Int, endMin: Int, weekdays: Int,
        mode: BlockMode, packages: List<String>, enabled: Boolean = true,
    ): ScheduledSession? {
        val existing = id?.let { dao.byId(it) }
        if (existing != null && locked()) return null
        val s = ScheduledSession(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = app.stillwater.domain.InputLimits.name(name, "Scheduled session"), emoji = emoji.ifBlank { "phone" },
            startMin = startMin, endMin = endMin, weekdays = weekdays, mode = mode,
            packages = packages.distinct(), enabled = enabled, createdAt = existing?.createdAt ?: time.now(),
        )
        dao.upsert(s)
        return s
    }

    /** @return false when the lock refuses to switch a schedule off */
    suspend fun setEnabled(id: String, enabled: Boolean): Boolean {
        val s = dao.byId(id) ?: return true
        if (!enabled && s.enabled && locked()) return false
        dao.upsert(s.copy(enabled = enabled)); return true
    }
    suspend fun delete(id: String): Boolean { if (locked()) return false; dao.deleteRuns(id); dao.delete(id); return true }

    /** Records finished windows and awards XP once per window (unique index guards duplicates). */
    suspend fun settleDue(): List<CompletedRun> {
        val now = time.now()
        val done = ArrayList<CompletedRun>()
        for (s in dao.getAll().filter { it.enabled }) {
            val after = maxOf(dao.lastRunEnd(s.id) ?: 0L, s.createdAt)
            for (w in ScheduleWindow.endedBetween(s.spec(), after, now, time.zone)) {
                val xp = Xp.scheduleXp(s.spec().durationMin)
                if (dao.insertRun(ScheduleRun(UUID.randomUUID().toString(), s.id, w.start, w.end, xp)) != -1L) {
                    progress.insertXp(XpEvent(xp = xp, reason = "Schedule: ${s.name}", createdAt = w.end))
                    done += CompletedRun(s, xp)
                }
            }
        }
        return done
    }
}
