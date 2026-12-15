package app.stillwater.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.stillwater.domain.BlockMode
import app.stillwater.domain.IntentionType
import app.stillwater.domain.SessionState

@Entity(tableName = "app_intentions", indices = [Index(value = ["packageName"], unique = true)])
data class AppIntention(
    @PrimaryKey val id: String,
    val packageName: String,
    val appName: String,
    val type: IntentionType,
    /** Opens per day (OPENS, TIMED_OPENS) or minutes per day (TIME). */
    val limitValue: Int,
    val enabled: Boolean = true,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val createdAt: Long,
    /** Seconds of mindful pause shown before the app opens. 0 = off. */
    val pauseSeconds: Int = 0,
    /** TIMED_OPENS: minutes each open lasts. 0 for the other types. */
    @ColumnInfo(defaultValue = "0") val minutesPerOpen: Int = 0,
)

/** A named, reusable set of apps ("Social", "Work distractions") used by sessions and schedules. */
@Entity(tableName = "focus_groups")
data class FocusGroup(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val packages: List<String>,
    val createdAt: Long,
)

/** Per-day counters for an intention. [date] is ISO yyyy-MM-dd in local time. */
@Entity(tableName = "intention_days", primaryKeys = ["intentionId", "date"])
data class IntentionDay(
    val intentionId: String,
    val date: String,
    val opens: Int = 0,
    val blocks: Int = 0,
    /** TIMED_OPENS: end of the open the person last started today, epoch ms. 0 = none. */
    @ColumnInfo(defaultValue = "0") val openUntil: Long = 0,
)

@Entity(tableName = "present_sessions", indices = [Index("state")])
data class PresentSession(
    @PrimaryKey val id: String,
    val name: String,
    val durationMin: Int,
    val beastMode: Boolean,
    val mode: BlockMode,
    val packages: List<String>,
    val startedAt: Long,
    val goalAt: Long,
    val endedAt: Long? = null,
    val state: SessionState = SessionState.ACTIVE,
    val xpAwarded: Int = 0,
    val blockedCount: Int = 0,
)

@Entity(tableName = "scheduled_sessions")
data class ScheduledSession(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val startMin: Int,
    val endMin: Int,
    val weekdays: Int,
    val mode: BlockMode,
    val packages: List<String>,
    val enabled: Boolean = true,
    val createdAt: Long,
)

@Entity(tableName = "schedule_runs", indices = [Index(value = ["scheduleId", "windowStart"], unique = true)])
data class ScheduleRun(
    @PrimaryKey val id: String,
    val scheduleId: String,
    val windowStart: Long,
    val windowEnd: Long,
    val xp: Int,
)

@Entity(tableName = "daily_streak_records")
data class DailyStreakRecord(
    @PrimaryKey val date: String,
    val completed: Boolean,
    val freezeUsed: Boolean,
)

@Entity(tableName = "xp_events")
data class XpEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val xp: Int,
    val reason: String,
    val createdAt: Long,
    /** False until the user has seen the reward card on Home. */
    val seen: Boolean = false,
)

/**
 * One day of screen time, saved by Lull itself. Android keeps usage events for only about a week,
 * so this is what lets history reach back further than that.
 */
@Entity(tableName = "usage_days")
data class UsageDay(@PrimaryKey val date: String, val totalMs: Long, val pickups: Int, val capturedAt: Long)

/** Foreground time per app for a saved day (the busiest apps only). */
@Entity(tableName = "usage_day_apps", primaryKeys = ["date", "pkg"])
data class UsageDayApp(val date: String, val pkg: String, val ms: Long)
