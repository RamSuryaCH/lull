package app.stillwater.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class IntentionProgressTest {
    private fun opens(limit: Int, n: Int) = IntentionProgress.label(IntentionType.OPENS, limit, n, 0)
    private fun time(limit: Int, usedMin: Long) = IntentionProgress.label(IntentionType.TIME, limit, 0, usedMin * 60_000)

    @Test fun opensCountDown() = assertEquals("3 of 5 opens · 2 left", opens(5, 3))
    @Test fun lastOpenSaysNoneLeft() = assertEquals("5 of 5 opens · none left", opens(5, 5))
    @Test fun overTheLimitSaysByHowMuch() = assertEquals("7 opens · over by 2", opens(5, 7))
    @Test fun noOpensYet() = assertEquals("0 of 3 opens · 3 left", opens(3, 0))
    @Test fun timeCountsDown() = assertEquals("12m used · 18m left", time(30, 12))
    @Test fun timeLimitReached() = assertEquals("30m used · limit reached", time(30, 30))
    @Test fun timeOver() = assertEquals("45m used · limit reached", time(30, 45))
}
