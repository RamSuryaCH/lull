package app.stillwater.domain

import kotlin.math.abs

/**
 * Detects the phone's date or time being changed by hand, so a session, the commitment lock or the
 * emergency-pass cooldown cannot be ended early by moving the clock forward.
 *
 * The wall clock can be set to anything; the elapsed-time clock (time since boot, which keeps counting while
 * the phone sleeps) cannot. If the wall clock moved by more than the elapsed clock did, the difference is a
 * manual change, and every stored deadline is shifted by it so the remaining time stays the same.
 */
object ClockGuard {
    /** Network time corrections are a few seconds. Anything past this is somebody changing the clock. */
    const val TOLERANCE_MS = 120_000L
    /** A forward jump this large skips whole days; those days are not credited. */
    const val DAY_SKIP_MS = 12 * 3_600_000L

    /** How far the wall clock moved beyond real elapsed time. Positive = set forward. */
    fun jumpMs(prevWall: Long, prevElapsed: Long, nowWall: Long, nowElapsed: Long): Long =
        (nowWall - prevWall) - (nowElapsed - prevElapsed)

    fun isManualChange(jumpMs: Long) = abs(jumpMs) > TOLERANCE_MS

    fun skippedDays(jumpMs: Long) = jumpMs > DAY_SKIP_MS

    /** Moves a stored deadline or timestamp by [jumpMs]. A value of 0 means "never set" and stays 0. */
    fun shift(value: Long, jumpMs: Long): Long = if (value == 0L) 0L else value + jumpMs
}
