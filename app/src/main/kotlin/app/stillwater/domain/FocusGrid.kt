package app.stillwater.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One square of the progress grid. [level] is 0 (quiet) to 4 (long day). */
data class GridDay(val date: LocalDate, val minutes: Int, val level: Int, val rest: Boolean, val future: Boolean)

/**
 * Lays out days as weeks, oldest first, Monday to Sunday. Pure so the layout and the shading rules can be tested.
 * A quiet day is an empty square and nothing more; it is never counted against anyone.
 */
object FocusGrid {
    /** 0 none, 1 under 15 min, 2 under 30, 3 under 60, 4 an hour or more. A completed day with no minutes (an intention kept) still shows level 1. */
    fun level(minutes: Int, completed: Boolean): Int = when {
        minutes >= 60 -> 4
        minutes >= 30 -> 3
        minutes >= 15 -> 2
        minutes > 0 || completed -> 1
        else -> 0
    }

    fun build(
        today: LocalDate, weeks: Int,
        minutesByDay: Map<LocalDate, Int>, completed: Set<LocalDate>, rest: Set<LocalDate>,
    ): List<List<GridDay>> {
        require(weeks > 0)
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (weeks - 1 downTo 0).map { back ->
            val monday = thisMonday.minusWeeks(back.toLong())
            (0..6).map { i ->
                val d = monday.plusDays(i.toLong())
                val m = minutesByDay[d] ?: 0
                GridDay(d, m, level(m, d in completed), d in rest, d.isAfter(today))
            }
        }
    }

    fun activeDays(grid: List<List<GridDay>>): Int = grid.sumOf { w -> w.count { !it.future && it.level > 0 } }
}
