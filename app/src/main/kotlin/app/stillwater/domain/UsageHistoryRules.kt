package app.stillwater.domain

import java.time.LocalDate

/** One day on the history chart. [known] is false when neither Android nor Lull has a record of it. */
data class HistoryDay(val date: LocalDate, val totalMs: Long, val known: Boolean, val pickups: Int = 0)

object UsageHistoryRules {
    /** Saved days older than this are dropped (two years is far more than any chart shows). */
    const val KEEP_DAYS = 730
    /** How many of the busiest apps are saved per day. */
    const val APPS_PER_DAY = 30
    /** Android's own usage events reach back about this many days, so older days can no longer be re-read. */
    const val ANDROID_WINDOW_DAYS = 10

    /**
     * Should a day just read from Android replace what is saved?
     * - Nothing read at all means Android has no events for that day (they were purged, or never existed), which is
     *   different from a day of zero use, so the saved record is left alone.
     * - Today is always refreshed while it grows.
     * - A past day is replaced only by a read that saw at least as much: Android drops old events piece by piece,
     *   so a later, smaller read is the partial one.
     */
    fun shouldStore(storedMs: Long?, readMs: Long, readPickups: Int, isToday: Boolean): Boolean = when {
        readMs <= 0L && readPickups <= 0 -> false
        isToday -> true
        storedMs == null -> true
        else -> readMs >= storedMs
    }

    /** Lays out [count] days ending today. A day with no saved record stays unknown rather than becoming 0. */
    fun layout(today: LocalDate, count: Int, saved: Map<LocalDate, Pair<Long, Int>>): List<HistoryDay> =
        (count - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            val s = saved[d]
            if (s == null) HistoryDay(d, 0L, false) else HistoryDay(d, s.first, true, s.second)
        }

    /** Average over the days that have data. */
    fun averageMs(days: List<HistoryDay>): Long = days.filter { it.known }.let { k -> if (k.isEmpty()) 0L else k.sumOf { it.totalMs } / k.size }
}
