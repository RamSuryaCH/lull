package app.stillwater.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface IntentionDao {
    @Query("SELECT * FROM app_intentions ORDER BY createdAt")
    fun observeAll(): Flow<List<AppIntention>>

    @Query("SELECT * FROM app_intentions")
    suspend fun getAll(): List<AppIntention>

    @Query("SELECT * FROM app_intentions WHERE packageName = :pkg LIMIT 1")
    suspend fun byPackage(pkg: String): AppIntention?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(i: AppIntention)
    @Update suspend fun update(i: AppIntention)
    @Query("DELETE FROM app_intentions WHERE id = :id") suspend fun delete(id: String)

    @Query("SELECT * FROM intention_days WHERE date = :date")
    fun observeDay(date: String): Flow<List<IntentionDay>>

    @Query("SELECT * FROM intention_days WHERE intentionId = :id AND date = :date")
    suspend fun day(id: String, date: String): IntentionDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertDay(d: IntentionDay)

    @Query("DELETE FROM intention_days WHERE date < :date") suspend fun pruneDaysBefore(date: String)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM present_sessions WHERE state = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<PresentSession?>

    @Query("SELECT * FROM present_sessions WHERE state = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): PresentSession?

    @Query("SELECT * FROM present_sessions WHERE id = :id") suspend fun byId(id: String): PresentSession?

    @Query("SELECT * FROM present_sessions WHERE state != 'ACTIVE' ORDER BY startedAt DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<PresentSession>>

    @Query("SELECT * FROM present_sessions WHERE state = 'COMPLETED' AND endedAt >= :from AND endedAt < :to")
    suspend fun completedBetween(from: Long, to: Long): List<PresentSession>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: PresentSession)
    /** Moves the running session by [d] ms, keeping its remaining time when the phone clock was changed by hand. */
    @Query("UPDATE present_sessions SET startedAt = startedAt + :d, goalAt = goalAt + :d WHERE state = 'ACTIVE'") suspend fun shiftActive(d: Long)
    @Query("UPDATE present_sessions SET blockedCount = blockedCount + 1 WHERE id = :id") suspend fun incrementBlocked(id: String)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM scheduled_sessions ORDER BY startMin")
    fun observeAll(): Flow<List<ScheduledSession>>

    @Query("SELECT * FROM scheduled_sessions") suspend fun getAll(): List<ScheduledSession>
    @Query("SELECT * FROM scheduled_sessions WHERE id = :id") suspend fun byId(id: String): ScheduledSession?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: ScheduledSession)
    @Query("DELETE FROM scheduled_sessions WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM schedule_runs WHERE scheduleId = :id") suspend fun deleteRuns(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertRun(r: ScheduleRun): Long
    @Query("SELECT * FROM schedule_runs WHERE windowEnd >= :from AND windowEnd < :to")
    suspend fun runsBetween(from: Long, to: Long): List<ScheduleRun>
    @Query("SELECT MAX(windowEnd) FROM schedule_runs WHERE scheduleId = :id") suspend fun lastRunEnd(id: String): Long?
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM daily_streak_records ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DailyStreakRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertRecord(r: DailyStreakRecord)

    @Insert suspend fun insertXp(e: XpEvent)

    @Query("SELECT COALESCE(SUM(xp),0) FROM xp_events") fun observeTotalXp(): Flow<Int>
    @Query("SELECT COALESCE(SUM(xp),0) FROM xp_events WHERE createdAt >= :from") fun observeXpSince(from: Long): Flow<Int>
    @Query("SELECT COALESCE(SUM(xp),0) FROM xp_events WHERE createdAt >= :from AND createdAt < :to") suspend fun xpBetween(from: Long, to: Long): Int
    @Query("SELECT * FROM xp_events WHERE createdAt >= :from AND xp > 0") fun observeFocusSince(from: Long): Flow<List<XpEvent>>
    @Query("SELECT * FROM xp_events ORDER BY createdAt DESC LIMIT :limit") fun observeRecentXp(limit: Int): Flow<List<XpEvent>>
    @Query("SELECT * FROM xp_events WHERE seen = 0 ORDER BY createdAt") fun observeUnseen(): Flow<List<XpEvent>>
    @Query("UPDATE xp_events SET seen = 1 WHERE seen = 0") suspend fun markAllSeen()
}

@Dao
interface FocusGroupDao {
    @Query("SELECT * FROM focus_groups ORDER BY createdAt")
    fun observeAll(): Flow<List<FocusGroup>>

    @Query("SELECT * FROM focus_groups WHERE id = :id") suspend fun byId(id: String): FocusGroup?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(g: FocusGroup)
    @Query("DELETE FROM focus_groups WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface UsageHistoryDao {
    @Query("SELECT * FROM usage_days WHERE date >= :from ORDER BY date") suspend fun daysSince(from: String): List<UsageDay>
    @Query("SELECT * FROM usage_days WHERE date = :date") suspend fun day(date: String): UsageDay?
    @Query("SELECT * FROM usage_day_apps WHERE date = :date ORDER BY ms DESC") suspend fun apps(date: String): List<UsageDayApp>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertDay(d: UsageDay)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertApps(a: List<UsageDayApp>)
    @Query("DELETE FROM usage_day_apps WHERE date = :date") suspend fun deleteApps(date: String)
    @Query("DELETE FROM usage_days WHERE date < :date") suspend fun pruneDays(date: String)
    @Query("DELETE FROM usage_day_apps WHERE date < :date") suspend fun pruneApps(date: String)
    @Query("SELECT * FROM usage_days ORDER BY date") suspend fun allDays(): List<UsageDay>
}
