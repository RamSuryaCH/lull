package app.stillwater.data.repo

import app.stillwater.data.TimeProvider
import app.stillwater.data.db.PresentSession
import app.stillwater.data.db.ProgressDao
import app.stillwater.data.db.SessionDao
import app.stillwater.data.db.XpEvent
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.domain.EmergencyPass
import app.stillwater.domain.BlockMode
import app.stillwater.domain.SessionState
import app.stillwater.domain.Xp
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface StartResult {
    data class Started(val session: PresentSession) : StartResult
    data object AlreadyActive : StartResult
    data object InvalidDuration : StartResult
    data object NothingSelected : StartResult
}

@Singleton
class SessionRepository @Inject constructor(
    private val dao: SessionDao,
    private val progress: ProgressDao,
    private val time: TimeProvider,
    private val settings: SettingsStore,
) {
    private val lock = Mutex()
    val active: Flow<PresentSession?> = dao.observeActive()
    fun history(limit: Int = 20): Flow<List<PresentSession>> = dao.observeHistory(limit)

    suspend fun start(
        name: String, minutes: Int, beast: Boolean, mode: BlockMode, packages: List<String>,
    ): StartResult = lock.withLock {
        if (minutes !in 1..24 * 60) return StartResult.InvalidDuration
        if (mode == BlockMode.BLOCK_LIST && packages.isEmpty()) return StartResult.NothingSelected
        if (dao.active() != null) return StartResult.AlreadyActive
        val now = time.now()
        val s = PresentSession(
            id = UUID.randomUUID().toString(),
            name = app.stillwater.domain.InputLimits.name(name, "Focus session"),
            durationMin = minutes, beastMode = beast, mode = mode, packages = packages.distinct(),
            startedAt = now, goalAt = now + minutes * 60_000L,
        )
        dao.upsert(s)
        StartResult.Started(s)
    }

    /** Ends the active session early. Refused in Beast Mode. */
    suspend fun giveUp(): Boolean = lock.withLock {
        val s = dao.active() ?: return false
        if (s.beastMode) return false
        dao.upsert(s.copy(state = SessionState.GAVE_UP, endedAt = time.now()))
        true
    }

    /**
     * Ends even a Beast Mode session, once per rolling week, so a real emergency is never trapped.
     * @return false if the pass was already used this week or nothing is running
     */
    suspend fun emergencyExit(): Boolean = lock.withLock {
        val s = dao.active() ?: return false
        val now = time.now()
        if (!EmergencyPass.available(settings.current().lastEmergencyAt, now)) return false
        settings.markEmergency(now)
        dao.upsert(s.copy(state = SessionState.GAVE_UP, endedAt = now))
        true
    }

    /** Adds time to the running session (allowed in Beast Mode too: it only makes the session harder). Max 24h total. */
    suspend fun extend(extraMinutes: Int): Boolean = lock.withLock {
        val s = dao.active() ?: return false
        if (extraMinutes <= 0 || time.now() >= s.goalAt) return false
        val newDuration = s.durationMin + extraMinutes
        if (newDuration > 24 * 60) return false
        dao.upsert(s.copy(durationMin = newDuration, goalAt = s.goalAt + extraMinutes * 60_000L))
        true
    }

    /** Completes the active session if its goal time has passed. Idempotent. */
    suspend fun settleDue(): PresentSession? = lock.withLock {
        val s = dao.active() ?: return null
        val now = time.now()
        if (now < s.goalAt) return null
        val xp = Xp.sessionXp(s.durationMin)
        val done = s.copy(state = SessionState.COMPLETED, endedAt = s.goalAt, xpAwarded = xp)
        dao.upsert(done)
        progress.insertXp(XpEvent(xp = xp, reason = "Session: ${s.name}", createdAt = s.goalAt))
        done
    }

    suspend fun noteBlocked() { dao.active()?.let { dao.incrementBlocked(it.id) } }
    suspend fun activeNow(): PresentSession? = dao.active()
}
