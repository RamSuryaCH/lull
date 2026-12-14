package app.stillwater.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockGuardTest {
    private val hour = 3_600_000L

    @Test fun noChangeMeansNoJump() = assertEquals(0L, ClockGuard.jumpMs(1_000, 500, 61_000, 60_500))

    @Test fun sleepingPhoneIsNotAJump() {
        // Both clocks advance 8 hours while the phone sleeps.
        assertFalse(ClockGuard.isManualChange(ClockGuard.jumpMs(0, 0, 8 * hour, 8 * hour)))
    }

    @Test fun settingTheClockForwardAnHourIsDetected() {
        val j = ClockGuard.jumpMs(prevWall = 0, prevElapsed = 0, nowWall = 61 * 60_000L, nowElapsed = 60_000L)
        assertEquals(hour, j); assertTrue(ClockGuard.isManualChange(j))
    }

    @Test fun settingTheClockBackIsDetectedAsNegative() {
        val j = ClockGuard.jumpMs(10 * hour, 0, 9 * hour + 60_000L, 60_000L)
        assertEquals(-hour, j); assertTrue(ClockGuard.isManualChange(j))
    }

    @Test fun smallNetworkCorrectionsAreIgnored() {
        assertFalse(ClockGuard.isManualChange(45_000L)); assertFalse(ClockGuard.isManualChange(-45_000L))
    }

    @Test fun shiftingAKeepsRemainingTimeTheSame() {
        val goalAt = 1_000_000L; val before = 400_000L
        val jump = 5 * hour
        // The clock moved forward by 5 hours, so the deadline moves forward by the same amount.
        assertEquals(goalAt - before, ClockGuard.shift(goalAt, jump) - (before + jump))
    }

    @Test fun unsetValuesStayUnset() = assertEquals(0L, ClockGuard.shift(0L, hour))

    @Test fun onlyLargeForwardJumpsSkipDays() {
        assertTrue(ClockGuard.skippedDays(24 * hour)); assertFalse(ClockGuard.skippedDays(2 * hour)); assertFalse(ClockGuard.skippedDays(-30 * hour))
    }
}
