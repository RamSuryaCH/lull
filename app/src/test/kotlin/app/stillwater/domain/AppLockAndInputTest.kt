package app.stillwater.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {
    private val g = AppLockPolicy.GRACE_MS

    @Test fun offNeverLocks() = assertFalse(AppLockPolicy.shouldLock(false, false, null, 0))
    @Test fun freshStartLocks() = assertTrue(AppLockPolicy.shouldLock(true, everUnlocked = false, backgroundedAt = null, now = 5_000))
    @Test fun stayingInFrontKeepsItOpen() = assertFalse(AppLockPolicy.shouldLock(true, true, null, 10_000_000))
    @Test fun shortTripAwayKeepsItOpen() = assertFalse(AppLockPolicy.shouldLock(true, true, backgroundedAt = 1_000, now = 1_000 + g - 1))
    @Test fun aMinuteAwayLocks() = assertTrue(AppLockPolicy.shouldLock(true, true, backgroundedAt = 1_000, now = 1_000 + g))
    @Test fun clockGoingBackwardsLocks() = assertTrue(AppLockPolicy.shouldLock(true, true, backgroundedAt = 50_000, now = 10_000))
}

/** LULL-SEC-016: user-typed names are cleaned and capped before they are stored. */
class InputLimitsTest {
    @Test fun trimsAndCollapsesWhitespace() = assertEquals("Deep work", InputLimits.name("  Deep \n\t work  ", "x"))
    @Test fun blankFallsBack() = assertEquals("Focus session", InputLimits.name("   \u200B ", "Focus session"))
    @Test fun capsLength() = assertEquals(InputLimits.NAME_MAX, InputLimits.name("a".repeat(500), "x").length)
    @Test fun stripsBidiOverridesAndControls() = assertEquals("evil.apk", InputLimits.name("\u202Eevil\u0007.apk", "x"))
    @Test fun keepsEmojiWhole() {
        val name = InputLimits.name("\uD83C\uDF31".repeat(60), "x")
        assertEquals(InputLimits.NAME_MAX, name.codePointCount(0, name.length))
    }
}
