package app.stillwater.domain

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.DayOfWeek
import org.junit.Assert.*
import org.junit.Test

class BlockPolicyTest {
    private val exempt = setOf("home", "app.stillwater")
    private fun rule(mode: BlockMode, vararg p: String, type: ShieldType = ShieldType.SESSION) =
        BlockRule(type, mode, p.toSet(), "x", 0)

    @Test fun exemptAlwaysAllowed() {
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("home", exempt, listOf(rule(BlockMode.ALLOW_LIST)), null))
    }
    @Test fun blockListBlocksOnlyListed() {
        val r = listOf(rule(BlockMode.BLOCK_LIST, "insta"))
        assertTrue(BlockPolicy.decide("insta", exempt, r, null) is ShieldDecision.Block)
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("maps", exempt, r, null))
    }
    @Test fun allowListBlocksEverythingElse() {
        val r = listOf(rule(BlockMode.ALLOW_LIST, "maps"))
        assertTrue(BlockPolicy.decide("insta", exempt, r, null) is ShieldDecision.Block)
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("maps", exempt, r, null))
    }
    @Test fun opensLimitBlocksOnlyAfterLimitExceeded() {
        fun st(opens: Int) = IntentionStatus("insta", IntentionType.OPENS, 3, opens, 0, true)
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("insta", exempt, emptyList(), st(3)))
        assertEquals(ShieldType.INTENTION_OPENS, (BlockPolicy.decide("insta", exempt, emptyList(), st(4)) as ShieldDecision.Block).type)
    }
    @Test fun timeLimitBlocksAtLimit() {
        fun st(ms: Long) = IntentionStatus("insta", IntentionType.TIME, 10, 0, ms, true)
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("insta", exempt, emptyList(), st(599_999)))
        assertTrue(BlockPolicy.decide("insta", exempt, emptyList(), st(600_000)) is ShieldDecision.Block)
    }
    @Test fun disabledIntentionIgnored() {
        val st = IntentionStatus("insta", IntentionType.TIME, 1, 0, 10_000_000, false)
        assertEquals(ShieldDecision.Allow, BlockPolicy.decide("insta", exempt, emptyList(), st))
    }
    @Test fun sessionWinsOverSchedule() {
        val r = listOf(rule(BlockMode.BLOCK_LIST, "insta", type = ShieldType.SCHEDULE), rule(BlockMode.BLOCK_LIST, "insta"))
        assertEquals(ShieldType.SESSION, (BlockPolicy.decide("insta", exempt, r, null) as ShieldDecision.Block).type)
    }
}

class UsageAggregatorTest {
    private fun ev(p: String, t: Int, time: Long, c: String = "A") = UsageEv(p, c, t, time)

    @Test fun simpleSpan() {
        val r = UsageAggregator.foregroundMs(listOf(ev("a", 1, 1000), ev("a", 2, 4000)), 0, 10_000)
        assertEquals(3000L, r["a"])
    }
    @Test fun openAtEndClampedToWindow() {
        assertEquals(5000L, UsageAggregator.foregroundMs(listOf(ev("a", 1, 5000)), 0, 10_000)["a"])
    }
    @Test fun pausedWithoutResumeCountsFromWindowStart() {
        assertEquals(2000L, UsageAggregator.foregroundMs(listOf(ev("a", 2, 2000), ev("a", 23, 2000)), 0, 10_000)["a"])
    }
    @Test fun overlappingActivitiesNotDoubleCounted() {
        val e = listOf(ev("a", 1, 0, "A1"), ev("a", 1, 1000, "A2"), ev("a", 2, 1001, "A1"), ev("a", 2, 3000, "A2"))
        assertEquals(3000L, UsageAggregator.foregroundMs(e, 0, 10_000)["a"])
    }
    @Test fun screenOffClosesSpans() {
        val e = listOf(ev("a", 1, 0), ev("x", 16, 2000))
        assertEquals(2000L, UsageAggregator.foregroundMs(e, 0, 10_000)["a"])
    }
    @Test fun excludedPackagesDropped() {
        val e = listOf(ev("home", 1, 0), ev("home", 2, 1000))
        assertTrue(UsageAggregator.foregroundMs(e, 0, 10_000, setOf("home")).isEmpty())
    }
    @Test fun pickupsCounted() {
        val e = listOf(ev("x", 15, 1), ev("x", 15, 2), ev("a", 1, 3))
        assertEquals(2, UsageAggregator.pickups(e, 0, 10))
    }
    @Test fun hourlySplitsAcrossHours() {
        val h = 3_600_000L
        val e = listOf(ev("a", 1, h - 1000), ev("a", 2, h + 2000))
        val r = UsageAggregator.hourly(e, 0, 24 * h)
        assertEquals(1000L, r[0]); assertEquals(2000L, r[1])
    }
}

class ForegroundTrackerTest {
    private fun ev(p: String, t: Int, time: Long, c: String = "A") = UsageEv(p, c, t, time)

    @Test fun reportsOpenOnceAcrossInAppNavigation() {
        val t = ForegroundTracker()
        val r = t.consume(listOf(ev("a", 1, 0, "A1"), ev("a", 1, 100, "A2"), ev("a", 2, 101, "A1")))
        assertEquals(listOf("a"), r.opened); assertEquals("a", r.current)
    }
    @Test fun switchingAppsReportsEach() {
        val t = ForegroundTracker()
        val r = t.consume(listOf(ev("a", 1, 0), ev("a", 2, 1000), ev("b", 1, 1001), ev("b", 2, 60_000), ev("a", 1, 60_001)))
        assertEquals(listOf("a", "b", "a"), r.opened)
    }
    @Test fun quickBounceIsNotANewOpen() {
        val t = ForegroundTracker()
        t.consume(listOf(ev("a", 1, 0), ev("a", 2, 1000), ev("perm", 1, 1001), ev("perm", 2, 3000)))
        val r = t.consume(listOf(ev("a", 1, 3001)))
        assertTrue(r.opened.isEmpty())
    }
    @Test fun screenOffClearsCurrent() {
        val t = ForegroundTracker()
        assertNull(t.consume(listOf(ev("a", 1, 0), ev("x", 16, 10))).current)
    }
}

class StreakEngineTest {
    @Test fun completedExtendsAndTracksBest() {
        val (s, o) = StreakEngine.applyDay(StreakState(2, 5, 0), true)
        assertEquals(3, s.current); assertEquals(5, s.best); assertEquals(DayOutcome.COMPLETED, o)
    }
    @Test fun freezeEarnedEverySevenDaysCappedAtTwo() {
        var s = StreakState()
        repeat(21) { s = StreakEngine.applyDay(s, true).first }
        assertEquals(StreakEngine.MAX_FREEZES, s.freezes)
        assertEquals(21, s.current)
    }
    @Test fun missedDayConsumesFreeze() {
        val (s, o) = StreakEngine.applyDay(StreakState(10, 10, 1), false)
        assertEquals(10, s.current); assertEquals(0, s.freezes); assertEquals(DayOutcome.FROZEN, o)
    }
    @Test fun missedDayWithoutFreezeBreaks() {
        val (s, o) = StreakEngine.applyDay(StreakState(4, 9, 0), false)
        assertEquals(0, s.current); assertEquals(9, s.best); assertEquals(DayOutcome.BROKEN, o)
    }
    @Test fun missedDayWithNoStreakIsEmpty() {
        assertEquals(DayOutcome.EMPTY, StreakEngine.applyDay(StreakState(), false).second)
    }
}

class XpTest {
    @Test fun focusedMinutesAreNeverInflated() { assertEquals(25, Xp.sessionXp(25)); assertEquals(1, Xp.sessionXp(0)); assertEquals(60, Xp.scheduleXp(60)) }
}

class ScheduleWindowTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()
    private val mondayToFriday = Weekdays.WEEKDAYS
    // 2025-06-02 is a Monday
    @Test fun activeInsideWindowOnly() {
        val s = ScheduleSpec(9 * 60, 17 * 60, mondayToFriday)
        assertNotNull(ScheduleWindow.active(s, ms(2025, 6, 2, 10, 0), zone))
        assertNull(ScheduleWindow.active(s, ms(2025, 6, 2, 17, 0), zone))
        assertNull(ScheduleWindow.active(s, ms(2025, 6, 7, 10, 0), zone)) // Saturday
    }
    @Test fun overnightWindowSpansMidnightAndUsesStartDay() {
        val s = ScheduleSpec(22 * 60, 6 * 60, Weekdays.toggle(0, DayOfWeek.FRIDAY))
        assertNotNull(ScheduleWindow.active(s, ms(2025, 6, 7, 2, 0), zone))   // Sat 02:00 belongs to Friday's window
        assertNull(ScheduleWindow.active(s, ms(2025, 6, 6, 2, 0), zone))     // Fri 02:00 does not
        assertEquals(8 * 60, s.durationMin)
    }
    @Test fun nextSkipsDisabledDays() {
        val s = ScheduleSpec(9 * 60, 10 * 60, Weekdays.toggle(0, DayOfWeek.WEDNESDAY))
        assertEquals(ms(2025, 6, 4, 9, 0), ScheduleWindow.next(s, ms(2025, 6, 2, 12, 0), zone)!!.start)
    }
    @Test fun noDaysMeansNoNext() { assertNull(ScheduleWindow.next(ScheduleSpec(0, 60, 0), 0, zone)) }
    @Test fun endedBetweenFindsFinishedWindows() {
        val s = ScheduleSpec(9 * 60, 10 * 60, Weekdays.ALL)
        val w = ScheduleWindow.endedBetween(s, ms(2025, 6, 2, 0, 0), ms(2025, 6, 4, 9, 30), zone)
        assertEquals(2, w.size) // Mon and Tue ended; Wed still running
    }
}

class WeekdaysTest {
    @Test fun weekendIsExactlySaturdayAndSunday() {
        assertTrue(Weekdays.has(Weekdays.WEEKEND, DayOfWeek.SATURDAY))
        assertTrue(Weekdays.has(Weekdays.WEEKEND, DayOfWeek.SUNDAY))
        DayOfWeek.entries.filter { it != DayOfWeek.SATURDAY && it != DayOfWeek.SUNDAY }.forEach {
            assertFalse(it.name, Weekdays.has(Weekdays.WEEKEND, it))
        }
    }
    @Test fun weekdaysAndWeekendPartitionAllDays() {
        assertEquals(Weekdays.ALL, Weekdays.WEEKDAYS or Weekdays.WEEKEND)
        assertEquals(0, Weekdays.WEEKDAYS and Weekdays.WEEKEND)
    }
}
