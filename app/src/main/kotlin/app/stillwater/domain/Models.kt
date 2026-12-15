package app.stillwater.domain

enum class BlockMode { BLOCK_LIST, ALLOW_LIST }
/**
 * OPENS: opens per day. TIME: minutes per day. TIMED_OPENS: a number of opens per day, each lasting a set
 * number of minutes; Lull asks before every open and covers the app when the minutes run out.
 */
enum class IntentionType { OPENS, TIME, TIMED_OPENS }
enum class SessionState { ACTIVE, COMPLETED, GAVE_UP }
enum class ShieldType { SESSION, SCHEDULE, INTENTION_OPENS, INTENTION_TIME, PAUSE, INTENTION_ASK }

/** A raw usage event, decoupled from android.app.usage so logic is unit-testable. */
data class UsageEv(val pkg: String, val cls: String?, val type: Int, val time: Long) {
    companion object {
        const val RESUMED = 1
        const val PAUSED = 2
        const val SCREEN_INTERACTIVE = 15
        const val SCREEN_NON_INTERACTIVE = 16
        const val STOPPED = 23
    }
}

/** A rule contributed by an active session or an active schedule window. */
data class BlockRule(val type: ShieldType, val mode: BlockMode, val packages: Set<String>, val label: String, val endsAt: Long)

data class IntentionStatus(
    val pkg: String,
    val type: IntentionType,
    val limit: Int,
    val opensToday: Int,
    val usedMsToday: Long,
    val enabled: Boolean,
    val pauseSeconds: Int = 0,
    /** TIMED_OPENS only: how long each open lasts. */
    val minutesPerOpen: Int = 0,
    /** TIMED_OPENS only: when the current open ends (0 = none started). */
    val openUntil: Long = 0L,
)

sealed interface ShieldDecision {
    data object Allow : ShieldDecision
    data class Block(val type: ShieldType, val label: String, val endsAt: Long = 0L) : ShieldDecision
}
