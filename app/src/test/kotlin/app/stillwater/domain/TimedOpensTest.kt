package app.stillwater.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "No more than 5 opens a day, 10 minutes each": asked before every open, covered when the time is up. */
class TimedOpensTest {
    private val exempt = setOf("home")
    private val start = 1_000_000_000L
    private fun st(opens: Int, openUntil: Long, limit: Int = 5, minutes: Int = 10, enabled: Boolean = true) =
        IntentionStatus("insta", IntentionType.TIMED_OPENS, limit, opens, 0, enabled, 0, minutes, openUntil)
    private fun decide(s: IntentionStatus, now: Long) = BlockPolicy.decide("insta", exempt, emptyList(), s, now)

    @Test fun asksBeforeTheFirstOpen() =
        assertEquals(ShieldType.INTENTION_ASK, (decide(st(0, 0), start) as ShieldDecision.Block).type)

    @Test fun allowedForTheWholeWindowThenCovered() {
        val until = start + 10 * 60_000L
        assertEquals(ShieldDecision.Allow, decide(st(1, until), start))
        assertEquals(ShieldDecision.Allow, decide(st(1, until), until - 1))
        assertEquals(ShieldType.INTENTION_ASK, (decide(st(1, until), until) as ShieldDecision.Block).type)
    }

    @Test fun settingTheClockBackDoesNotStretchAnOpen() {
        val until = start + 10 * 60_000L
        assertFalse(TimedOpens.isOpen(until, 10, start - 1))
        assertTrue(decide(st(1, until), start - 60 * 60_000L) is ShieldDecision.Block)
    }

    @Test fun sessionsStillWinDuringAnOpen() {
        val rule = BlockRule(ShieldType.SESSION, BlockMode.BLOCK_LIST, setOf("insta"), "x", 0)
        val d = BlockPolicy.decide("insta", exempt, listOf(rule), st(1, start + 60_000), start)
        assertEquals(ShieldType.SESSION, (d as ShieldDecision.Block).type)
    }

    @Test fun disabledIsIgnored() = assertEquals(ShieldDecision.Allow, decide(st(0, 0, enabled = false), start))

    @Test fun opensLeftNeverNegative() {
        assertEquals(2, TimedOpens.opensLeft(5, 3)); assertEquals(0, TimedOpens.opensLeft(5, 5)); assertEquals(0, TimedOpens.opensLeft(5, 9))
    }

    @Test fun windowIsClampedToOneToSixtyMinutes() {
        assertEquals(60_000L, TimedOpens.windowMs(0)); assertEquals(10 * 60_000L, TimedOpens.windowMs(10)); assertEquals(60 * 60_000L, TimedOpens.windowMs(500))
    }

    @Test fun timeUpOnlyRightAfterAnOpenEnds() {
        val until = start
        assertFalse(TimedOpens.justEnded(0, start))
        assertFalse(TimedOpens.justEnded(until, until - 1))
        assertTrue(TimedOpens.justEnded(until, until))
        assertFalse(TimedOpens.justEnded(until, until + 10 * 60_000L))
    }

    @Test fun progressLabel() {
        assertEquals("2 of 5 opens · 10 min each", IntentionProgress.label(IntentionType.TIMED_OPENS, 5, 2, 0, 10))
        assertEquals("5 of 5 opens · none left today", IntentionProgress.label(IntentionType.TIMED_OPENS, 5, 5, 0, 10))
    }

    @Test fun moreMinutesPerOpenLoosensFewerTightens() {
        val t = IntentionType.TIMED_OPENS
        assertTrue(Loosening.intention(t, 5, 0, true, t, 5, 0, true, oldMinutesPerOpen = 10, newMinutesPerOpen = 15))
        assertFalse(Loosening.intention(t, 5, 0, true, t, 4, 0, true, oldMinutesPerOpen = 10, newMinutesPerOpen = 5))
    }
}

class TimedOpensTextTest {
    @Test fun minutesArePluralisedCorrectly() {
        assertEquals("1 minute", TimedOpens.minutesText(1)); assertEquals("10 minutes", TimedOpens.minutesText(10))
    }
}
