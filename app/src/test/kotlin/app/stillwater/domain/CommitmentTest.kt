package app.stillwater.domain

import org.junit.Assert.*
import org.junit.Test

class CommitmentLockTest {
    private val day = CommitmentLock.DAY_MS

    @Test fun lockedOnlyUntilItsEnd() {
        assertTrue(CommitmentLock.isLocked(1_000, 999)); assertFalse(CommitmentLock.isLocked(1_000, 1_000)); assertFalse(CommitmentLock.isLocked(0, 5))
    }
    @Test fun extendNeverShortens() {
        assertEquals(7 * day, CommitmentLock.extend(7 * day, 0, day))      // asking for less keeps the longer lock
        assertEquals(10 * day, CommitmentLock.extend(0, 9 * day, day))     // fresh lock starts now
        assertEquals(3 * day, CommitmentLock.extend(day, 0, 3 * day))
    }
    @Test fun remainingNeverNegative() = assertEquals(0L, CommitmentLock.remainingMs(5, 10))
}

class EmergencyPassTest {
    @Test fun availableWhenNeverUsed() = assertTrue(EmergencyPass.available(0, 123))
    @Test fun blockedForAWeekThenAvailable() {
        val used = 1_000L
        assertFalse(EmergencyPass.available(used, used + EmergencyPass.WEEK_MS - 1))
        assertTrue(EmergencyPass.available(used, used + EmergencyPass.WEEK_MS))
        assertEquals(used + EmergencyPass.WEEK_MS, EmergencyPass.nextAvailableAt(used))
    }
}

class LooseningTest {
    private fun l(oldLimit: Int, newLimit: Int, oldPause: Int = 0, newPause: Int = 0, oldOn: Boolean = true, newOn: Boolean = true,
                  oldT: IntentionType = IntentionType.TIME, newT: IntentionType = IntentionType.TIME) =
        Loosening.intention(oldT, oldLimit, oldPause, oldOn, newT, newLimit, newPause, newOn)

    @Test fun raisingTheLimitLoosens() = assertTrue(l(30, 31))
    @Test fun loweringTheLimitTightens() = assertFalse(l(30, 15))
    @Test fun sameRuleIsNotLoosening() = assertFalse(l(30, 30))
    @Test fun removingThePauseLoosensAddingTightens() { assertTrue(l(30, 30, oldPause = 10, newPause = 0)); assertFalse(l(30, 30, oldPause = 0, newPause = 10)) }
    @Test fun switchingOffLoosens() = assertTrue(l(30, 30, newOn = false))
    @Test fun changingTypeCountsAsLoosening() = assertTrue(l(5, 5, oldT = IntentionType.OPENS, newT = IntentionType.TIME))
}

class ScheduleTemplatesTest {
    @Test fun templatesAreValid() {
        assertTrue(ScheduleTemplates.all.isNotEmpty())
        ScheduleTemplates.all.forEach {
            assertTrue(it.name, it.startMin in 0 until 24 * 60 && it.endMin in 0 until 24 * 60)
            assertNotEquals(it.name, it.startMin, it.endMin)
            assertTrue(it.name, it.weekdays != 0)
        }
    }
    @Test fun windDownCrossesMidnight() {
        val t = ScheduleTemplates.all.first { it.name == "Wind down" }
        assertTrue(ScheduleSpec(t.startMin, t.endMin, t.weekdays).crossesMidnight)
    }
    @Test fun namesAreUnique() {
        val names = ScheduleTemplates.all.map { it.name }
        assertEquals(names.size, names.toSet().size)
    }
}

class EndSessionHoldTest {
    @Test fun progressRisesFromZeroToOneOverTheHold() {
        assertEquals(0f, EndSessionHold.holdProgress(0), 0.001f)
        assertEquals(0.5f, EndSessionHold.holdProgress(EndSessionHold.HOLD_MS / 2), 0.001f)
        assertEquals(1f, EndSessionHold.holdProgress(EndSessionHold.HOLD_MS), 0.001f)
    }
    @Test fun progressNeverExceedsOneOrGoesNegative() {
        assertEquals(1f, EndSessionHold.holdProgress(EndSessionHold.HOLD_MS * 5), 0.001f)
        assertEquals(0f, EndSessionHold.holdProgress(-100), 0.001f)
    }
    @Test fun committedOnlyAtOrPastTheHoldDuration() {
        assertFalse(EndSessionHold.isCommitted(EndSessionHold.HOLD_MS - 1))
        assertTrue(EndSessionHold.isCommitted(EndSessionHold.HOLD_MS))
    }
    @Test fun regretCountdownRoundsUpAndNeverGoesNegative() {
        assertEquals(8, EndSessionHold.regretSecondsLeft(0))
        assertEquals(1, EndSessionHold.regretSecondsLeft(EndSessionHold.REGRET_MS - 1))
        assertEquals(0, EndSessionHold.regretSecondsLeft(EndSessionHold.REGRET_MS))
        assertEquals(0, EndSessionHold.regretSecondsLeft(EndSessionHold.REGRET_MS + 10_000))
    }
    @Test fun regretExpiresExactlyAtItsWindow() {
        assertFalse(EndSessionHold.regretExpired(EndSessionHold.REGRET_MS - 1))
        assertTrue(EndSessionHold.regretExpired(EndSessionHold.REGRET_MS))
    }
}
