package app.stillwater.domain

import java.time.LocalDate

/** [known] is false for a day with no record at all, which must not count as a day of zero use. */
data class DayTotal(val date: LocalDate, val ms: Long, val known: Boolean = true)

data class WeekInsights(
    val thisWeekMs: Long,
    val lastWeekMs: Long,
    /** Percent change of this week against last week; null when there is no last-week data. */
    val changePercent: Int?,
    val bestDay: DayTotal?,
    val busiestDay: DayTotal?,
    val dailyAverageMs: Long,
    val daysUnderGoal: Int,
    val goalDays: Int,
    /** How many of this week's days had data. */
    val knownDays: Int = 0,
)

object Insights {
    /**
     * @param days the last 14 days oldest to newest (fewer is fine)
     * @param goalMs daily goal in ms, 0 when unset
     */
    fun compute(days: List<DayTotal>, goalMs: Long): WeekInsights {
        val sorted = days.sortedBy { it.date }
        val thisWeek = sorted.takeLast(7).filter { it.known }
        val lastWeek = sorted.dropLast(sorted.takeLast(7).size).takeLast(7).filter { it.known }
        val thisMs = thisWeek.sumOf { it.ms }
        val lastMs = lastWeek.sumOf { it.ms }
        val thisAvg = if (thisWeek.isEmpty()) 0L else thisMs / thisWeek.size
        val lastAvg = if (lastWeek.isEmpty()) 0L else lastMs / lastWeek.size
        // Compare daily averages, and only when both weeks have enough days to mean something.
        val comparable = thisWeek.size >= MIN_DAYS && lastWeek.size >= MIN_DAYS && lastAvg > 0
        val observed = thisWeek.filter { it.ms > 0 }
        return WeekInsights(
            thisWeekMs = thisMs,
            lastWeekMs = lastMs,
            changePercent = if (comparable) Math.round((thisAvg - lastAvg) * 100.0 / lastAvg).toInt() else null,
            bestDay = observed.minByOrNull { it.ms },
            busiestDay = observed.maxByOrNull { it.ms },
            dailyAverageMs = thisAvg,
            daysUnderGoal = if (goalMs > 0) thisWeek.count { it.ms <= goalMs } else 0,
            goalDays = if (goalMs > 0) thisWeek.size else 0,
            knownDays = thisWeek.size,
        )
    }

    private const val MIN_DAYS = 3
}
