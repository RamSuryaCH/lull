package app.stillwater.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageHistoryRulesTest {
    private val today = LocalDate.of(2025, 12, 13)
    private val h = 3_600_000L

    @Test fun androidReturningNothingNeverOverwritesASavedDay() {
        assertFalse(UsageHistoryRules.shouldStore(storedMs = 5 * h, readMs = 0, readPickups = 0, isToday = false))
        assertFalse(UsageHistoryRules.shouldStore(storedMs = null, readMs = 0, readPickups = 0, isToday = false))
    }

    @Test fun aSmallerLaterReadOfAPastDayIsThePartialOneAndIsIgnored() {
        assertFalse(UsageHistoryRules.shouldStore(storedMs = 5 * h, readMs = 2 * h, readPickups = 10, isToday = false))
    }

    @Test fun aPastDayIsReplacedByAReadThatSawAtLeastAsMuch() {
        assertTrue(UsageHistoryRules.shouldStore(storedMs = 2 * h, readMs = 2 * h, readPickups = 10, isToday = false))
        assertTrue(UsageHistoryRules.shouldStore(storedMs = 2 * h, readMs = 3 * h, readPickups = 10, isToday = false))
    }

    @Test fun aNewPastDayIsStored() = assertTrue(UsageHistoryRules.shouldStore(null, h, 4, false))

    @Test fun todayAlwaysRefreshesWhileItHasData() {
        assertTrue(UsageHistoryRules.shouldStore(storedMs = 5 * h, readMs = 2 * h, readPickups = 3, isToday = true))
        assertFalse(UsageHistoryRules.shouldStore(storedMs = 5 * h, readMs = 0, readPickups = 0, isToday = true))
    }

    @Test fun missingDaysStayUnknownNotZero() {
        val saved = mapOf(today to (h to 5), today.minusDays(2) to (2 * h to 9))
        val days = UsageHistoryRules.layout(today, 4, saved)
        assertEquals(listOf(false, true, false, true), days.map { it.known })
        assertEquals(today.minusDays(3), days.first().date); assertEquals(today, days.last().date)
        assertEquals(0L, days.first().totalMs)
    }

    @Test fun averageUsesOnlyDaysWithData() {
        val saved = mapOf(today to (4 * h to 1), today.minusDays(1) to (2 * h to 1))
        assertEquals(3 * h, UsageHistoryRules.averageMs(UsageHistoryRules.layout(today, 7, saved)))
        assertEquals(0L, UsageHistoryRules.averageMs(UsageHistoryRules.layout(today, 7, emptyMap())))
    }

    @Test fun layoutCoversExactlyTheRequestedRange() = assertEquals(90, UsageHistoryRules.layout(today, 90, emptyMap()).size)
}

class InsightsUnknownDaysTest {
    private val d0 = LocalDate.of(2025, 12, 1)
    private val m = 60_000L
    private fun day(i: Int, minutes: Long, known: Boolean = true) = DayTotal(d0.plusDays(i.toLong()), minutes * m, known)

    @Test fun unknownDaysAreNotCountedAsZeroUse() {
        // Last week has no record at all (Android already purged it): there is nothing to compare against.
        val days = (0..6).map { day(it, 0, known = false) } + (7..13).map { day(it, 100) }
        val r = Insights.compute(days, 0)
        assertNull(r.changePercent)
        assertEquals(7, r.knownDays); assertEquals(100 * m, r.dailyAverageMs)
    }

    @Test fun comparesDailyAveragesNotTotalsWhenWeeksArePartlyRecorded() {
        // Last week: 3 recorded days of 100 min. This week: 7 days of 50 min. Totals differ a lot, averages say -50%.
        val days = listOf(day(0, 0, false), day(1, 0, false), day(2, 0, false), day(3, 0, false), day(4, 100), day(5, 100), day(6, 100)) + (7..13).map { day(it, 50) }
        assertEquals(-50, Insights.compute(days, 0).changePercent)
    }

    @Test fun tooFewRecordedDaysGiveNoComparison() {
        val days = listOf(day(5, 100), day(6, 100)) + (7..13).map { day(it, 50) }
        assertNull(Insights.compute(days, 0).changePercent)
    }

    @Test fun goalDaysCountOnlyRecordedDays() {
        val days = (7..13).map { day(it, if (it < 10) 30 else 0, known = it < 10) }   // 3 recorded days, all under a 60 min goal
        val r = Insights.compute(days, 60 * m)
        assertEquals(3, r.goalDays); assertEquals(3, r.daysUnderGoal)
    }
}
