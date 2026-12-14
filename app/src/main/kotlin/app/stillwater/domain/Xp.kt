package app.stillwater.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Progress is measured in real focused minutes. The "xp" columns in storage hold those minutes: a
 * finished session or schedule window adds its length, nothing is multiplied, and keeping an intention
 * is recorded as an event worth zero minutes.
 */
object Xp {
    fun sessionXp(durationMin: Int): Int = durationMin.coerceAtLeast(1)
    fun scheduleXp(durationMin: Int): Int = durationMin.coerceAtLeast(1)

    /** Weeks start on Monday (local time). */
    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
