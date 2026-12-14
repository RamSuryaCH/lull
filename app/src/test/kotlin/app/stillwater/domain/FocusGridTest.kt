package app.stillwater.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusGridTest {
    private val sunday = LocalDate.of(2025, 12, 14)   // a Sunday

    @Test fun levelsFollowTheThresholds() {
        assertEquals(0, FocusGrid.level(0, false))
        assertEquals(1, FocusGrid.level(1, false))
        assertEquals(1, FocusGrid.level(14, false))
        assertEquals(2, FocusGrid.level(15, false))
        assertEquals(3, FocusGrid.level(30, false))
        assertEquals(3, FocusGrid.level(59, false))
        assertEquals(4, FocusGrid.level(60, false))
    }

    @Test fun aKeptIntentionWithNoMinutesStillShows() = assertEquals(1, FocusGrid.level(0, true))

    @Test fun weeksAreMondayToSundayOldestFirst() {
        val g = FocusGrid.build(sunday, 3, emptyMap(), emptySet(), emptySet())
        assertEquals(3, g.size)
        assertTrue(g.all { it.size == 7 })
        assertEquals(LocalDate.of(2025, 12, 8), g.last().first().date)      // Monday of this week
        assertEquals(sunday, g.last().last().date)
        assertEquals(LocalDate.of(2025, 11, 24), g.first().first().date)
    }

    @Test fun daysAfterTodayAreMarkedFuture() {
        val wednesday = LocalDate.of(2025, 12, 10)
        val last = FocusGrid.build(wednesday, 1, emptyMap(), emptySet(), emptySet()).last()
        assertEquals(listOf(false, false, false, true, true, true, true), last.map { it.future })
    }

    @Test fun minutesRestAndActiveDaysComeThrough() {
        val mon = LocalDate.of(2025, 12, 8); val tue = mon.plusDays(1); val wed = mon.plusDays(2)
        val g = FocusGrid.build(sunday, 1, mapOf(mon to 45), setOf(tue), setOf(wed))
        val w = g.single()
        assertEquals(3, w[0].level); assertEquals(45, w[0].minutes)
        assertEquals(1, w[1].level)
        assertTrue(w[2].rest); assertEquals(0, w[2].level)
        assertEquals(2, FocusGrid.activeDays(g))
        assertFalse(w[3].future)
    }
}
