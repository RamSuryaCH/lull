package app.stillwater.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Weekday bitmask: Monday = bit 0 ... Sunday = bit 6. */
object Weekdays {
    const val ALL = 0b1111111
    const val WEEKDAYS = 0b0011111
    const val WEEKEND = 0b1100000
    fun has(mask: Int, day: DayOfWeek) = mask and (1 shl (day.value - 1)) != 0
    fun toggle(mask: Int, day: DayOfWeek) = mask xor (1 shl (day.value - 1))
}

data class ScheduleSpec(val startMin: Int, val endMin: Int, val weekdays: Int) {
    val crossesMidnight get() = endMin <= startMin
    val durationMin get() = if (crossesMidnight) 24 * 60 - startMin + endMin else endMin - startMin
}

data class Window(val start: Long, val end: Long)

object ScheduleWindow {
    private fun windowFor(spec: ScheduleSpec, day: LocalDate, zone: ZoneId): Window? {
        if (!Weekdays.has(spec.weekdays, day.dayOfWeek)) return null
        val start = LocalDateTime.of(day, java.time.LocalTime.of(spec.startMin / 60, spec.startMin % 60))
        val end = start.plusMinutes(spec.durationMin.toLong())
        return Window(start.atZone(zone).toInstant().toEpochMilli(), end.atZone(zone).toInstant().toEpochMilli())
    }

    /** Window containing [now], if any. */
    fun active(spec: ScheduleSpec, now: Long, zone: ZoneId = ZoneId.systemDefault()): Window? {
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return listOf(today.minusDays(1), today)
            .mapNotNull { windowFor(spec, it, zone) }
            .firstOrNull { now >= it.start && now < it.end }
    }

    /** First window that starts after [now]. */
    fun next(spec: ScheduleSpec, now: Long, zone: ZoneId = ZoneId.systemDefault()): Window? {
        if (spec.weekdays == 0) return null
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        for (i in 0..7) windowFor(spec, today.plusDays(i.toLong()), zone)?.let { if (it.start > now) return it }
        return null
    }

    /** Windows that fully ended within (after, until], oldest first. Looks back at most 8 days. */
    fun endedBetween(spec: ScheduleSpec, after: Long, until: Long, zone: ZoneId = ZoneId.systemDefault()): List<Window> {
        val today = java.time.Instant.ofEpochMilli(until).atZone(zone).toLocalDate()
        return (8 downTo 0).mapNotNull { windowFor(spec, today.minusDays(it.toLong()), zone) }
            .filter { it.end > after && it.end <= until }
    }
}
