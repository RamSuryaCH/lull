package app.stillwater.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PauseGateTest {
    @Test fun noPauseWhenDisabled() = assertFalse(PauseGate().needsPause("a", 0, 0))

    @Test fun pausesUntilAllowedThenForGraceWindowOnly() {
        val g = PauseGate(graceMs = 60_000)
        assertTrue(g.needsPause("a", 5, 1_000))
        g.allow("a", 1_000)
        assertFalse(g.needsPause("a", 5, 30_000))
        assertTrue(g.needsPause("a", 5, 61_001))       // grace expired
        assertTrue(g.needsPause("b", 5, 30_000))       // other apps unaffected
    }

    @Test fun clearForgetsAllowances() {
        val g = PauseGate(); g.allow("a", 0); g.clear()
        assertTrue(g.needsPause("a", 5, 1))
    }
}

class InsightsTest {
    private val d0 = LocalDate.of(2025, 6, 1)
    private fun days(vararg minutes: Long) = minutes.mapIndexed { i, m -> DayTotal(d0.plusDays(i.toLong()), m * 60_000) }

    @Test fun comparesWeeks() {
        // 7 days at 100 min, then 7 days at 50 min
        val r = Insights.compute(days(*LongArray(7) { 100 }, *LongArray(7) { 50 }), 0)
        assertEquals(350L * 60_000, r.thisWeekMs); assertEquals(700L * 60_000, r.lastWeekMs)
        assertEquals(-50, r.changePercent)
    }

    @Test fun noPreviousWeekMeansNoPercentage() {
        assertNull(Insights.compute(days(10, 20, 30), 0).changePercent)
    }

    @Test fun bestAndBusiestIgnoreEmptyDays() {
        val r = Insights.compute(days(0, 40, 90, 10), 0)
        assertEquals(10L * 60_000, r.bestDay!!.ms); assertEquals(90L * 60_000, r.busiestDay!!.ms)
    }

    @Test fun countsDaysUnderGoal() {
        val r = Insights.compute(days(30, 60, 120, 200), 90L * 60_000)
        assertEquals(2, r.daysUnderGoal); assertEquals(4, r.goalDays)
    }

    @Test fun emptyInputIsSafe() {
        val r = Insights.compute(emptyList(), 0)
        assertEquals(0L, r.thisWeekMs); assertNull(r.bestDay); assertEquals(0L, r.dailyAverageMs)
    }
}
