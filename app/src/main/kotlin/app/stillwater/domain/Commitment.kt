package app.stillwater.domain

/**
 * Commitment lock: while active, the user cannot loosen their own rules (raise limits, delete or
 * turn off intentions and schedules). Tightening and adding stays possible. It can only be extended,
 * never shortened, so a rule survives the moment you want to break it.
 */
object CommitmentLock {
    const val DAY_MS = 24 * 3_600_000L

    fun isLocked(lockUntil: Long, now: Long) = lockUntil > now

    /** New lock end after asking for [durationMs] more protection. Never earlier than the current end. */
    fun extend(currentUntil: Long, now: Long, durationMs: Long): Long = maxOf(currentUntil, now + durationMs)

    fun remainingMs(lockUntil: Long, now: Long) = (lockUntil - now).coerceAtLeast(0)
}

/** One emergency exit from a Beast Mode session per rolling week, so a real emergency is never trapped. */
object EmergencyPass {
    const val WEEK_MS = 7 * 24 * 3_600_000L

    fun available(lastUsedAt: Long, now: Long) = lastUsedAt == 0L || now - lastUsedAt >= WEEK_MS
    fun nextAvailableAt(lastUsedAt: Long) = if (lastUsedAt == 0L) 0L else lastUsedAt + WEEK_MS
}

/** Ready-made schedule shapes. */
data class ScheduleTemplate(val name: String, val icon: String, val startMin: Int, val endMin: Int, val weekdays: Int)

object ScheduleTemplates {
    val all = listOf(
        ScheduleTemplate("Wind down", "moon", 21 * 60 + 30, 7 * 60, Weekdays.ALL),
        ScheduleTemplate("Calm morning", "sun", 6 * 60, 8 * 60 + 30, Weekdays.ALL),
        ScheduleTemplate("Work focus", "work", 9 * 60, 17 * 60, Weekdays.WEEKDAYS),
        ScheduleTemplate("Family dinner", "dining", 18 * 60 + 30, 20 * 60, Weekdays.ALL),
        ScheduleTemplate("Movement break", "run", 7 * 60 + 30, 8 * 60 + 30, Weekdays.ALL),
        ScheduleTemplate("Weekend reset", "leaf", 9 * 60, 18 * 60, Weekdays.WEEKEND),
    )
}

object Loosening {
    /** True when the change gives the user an easier rule than before. Switching type counts as easier. */
    fun intention(
        oldType: IntentionType, oldLimit: Int, oldPause: Int, oldEnabled: Boolean,
        newType: IntentionType, newLimit: Int, newPause: Int, newEnabled: Boolean,
        oldMinutesPerOpen: Int = 0, newMinutesPerOpen: Int = 0,
    ): Boolean = (oldEnabled && !newEnabled) || oldType != newType || newLimit > oldLimit || newPause < oldPause ||
        newMinutesPerOpen > oldMinutesPerOpen
}

/**
 * Ending a running session is the one action in the app that undoes a commitment you made to
 * yourself, so it gets real friction instead of a dialog two taps can dismiss: hold the button for
 * [HOLD_MS], then a [REGRET_MS] window still lets you change your mind before it actually ends.
 */
object EndSessionHold {
    const val HOLD_MS = 2_500L
    const val REGRET_MS = 8_000L

    /** 0f at the start of the hold, 1f once it has been held long enough to commit. */
    fun holdProgress(heldMs: Long): Float = (heldMs.toFloat() / HOLD_MS).coerceIn(0f, 1f)

    fun isCommitted(heldMs: Long): Boolean = heldMs >= HOLD_MS

    /** Seconds left to tap "Keep going" before the end takes effect. Never negative. */
    fun regretSecondsLeft(elapsedMs: Long): Int = (((REGRET_MS - elapsedMs).coerceAtLeast(0) + 999) / 1_000).toInt()

    fun regretExpired(elapsedMs: Long): Boolean = elapsedMs >= REGRET_MS
}
