package app.stillwater.domain

enum class BlockMode { BLOCK_LIST, ALLOW_LIST }
enum class IntentionType { OPENS, TIME }
enum class SessionState { ACTIVE, COMPLETED, GAVE_UP }
enum class ShieldType { SESSION, SCHEDULE, INTENTION_OPENS, INTENTION_TIME, PAUSE }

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
)

sealed interface ShieldDecision {
    data object Allow : ShieldDecision
    data class Block(val type: ShieldType, val label: String, val endsAt: Long = 0L) : ShieldDecision
}
