package app.stillwater.domain

data class StreakState(val current: Int = 0, val best: Int = 0, val freezes: Int = 0)
enum class DayOutcome { COMPLETED, FROZEN, BROKEN, EMPTY }

object StreakEngine {
    const val MAX_FREEZES = 2
    const val FREEZE_EVERY_DAYS = 7

    /** Applies the result of one finished day. A freeze is spent instead of breaking a live streak. */
    fun applyDay(s: StreakState, completed: Boolean): Pair<StreakState, DayOutcome> = when {
        completed -> {
            val cur = s.current + 1
            val earned = if (cur % FREEZE_EVERY_DAYS == 0) 1 else 0
            StreakState(cur, maxOf(s.best, cur), minOf(MAX_FREEZES, s.freezes + earned)) to DayOutcome.COMPLETED
        }
        s.current > 0 && s.freezes > 0 -> s.copy(freezes = s.freezes - 1) to DayOutcome.FROZEN
        s.current > 0 -> s.copy(current = 0) to DayOutcome.BROKEN
        else -> s to DayOutcome.EMPTY
    }
}
