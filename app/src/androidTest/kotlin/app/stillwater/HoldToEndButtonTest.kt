package app.stillwater

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.stillwater.domain.EndSessionHold
import app.stillwater.ui.components.HoldToEndButton
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The hold timing itself is covered by [app.stillwater.domain.EndSessionHoldTest] (pure, fast). This
 * test is about the gesture wiring: a short press must not end the session, and only a hold that
 * clears [EndSessionHold.HOLD_MS] followed by the full [EndSessionHold.REGRET_MS] window commits.
 */
class HoldToEndButtonTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aQuickTapDoesNotEndTheSession() {
        var committed = 0
        rule.setContent { HoldToEndButton("Hold to end session") { committed++ } }
        rule.onNodeWithText("Hold to end session").performTouchInput {
            down(Offset(10f, 10f))
            up()
        }
        rule.waitForIdle()
        Thread.sleep(EndSessionHold.HOLD_MS + EndSessionHold.REGRET_MS)
        assertEquals(0, committed)
    }

    @Test fun releasingBeforeTheHoldCompletesCancels() {
        var committed = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { HoldToEndButton("Hold to end session") { committed++ } }
        rule.onNodeWithText("Hold to end session").performTouchInput { down(Offset(10f, 10f)) }
        rule.mainClock.advanceTimeBy(EndSessionHold.HOLD_MS / 2)
        rule.onNodeWithText("Keep holding…").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(EndSessionHold.REGRET_MS + 500)
        rule.onAllNodesWithText("Keep going").assertCountEquals(0)
        assertEquals(0, committed)
    }

    @Test fun holdingLongEnoughEntersTheRegretWindowThenCommits() {
        var committed = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { HoldToEndButton("Hold to end session") { committed++ } }
        rule.onNodeWithText("Hold to end session").performTouchInput { down(Offset(10f, 10f)) }
        rule.mainClock.advanceTimeBy(EndSessionHold.HOLD_MS + 200)
        rule.onNodeWithText("Keep holding…").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(0, committed)
        rule.onNodeWithText("Keep going").assertExists()
        rule.mainClock.advanceTimeBy(EndSessionHold.REGRET_MS + 200)
        assertEquals(1, committed)
    }

    @Test fun tappingKeepGoingDuringTheRegretWindowCancelsTheEnd() {
        var committed = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { HoldToEndButton("Hold to end session") { committed++ } }
        rule.onNodeWithText("Hold to end session").performTouchInput { down(Offset(10f, 10f)) }
        rule.mainClock.advanceTimeBy(EndSessionHold.HOLD_MS + 200)
        rule.onNodeWithText("Keep holding…").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithText("Keep going").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(EndSessionHold.REGRET_MS + 500)
        assertEquals(0, committed)
        rule.onNodeWithText("Hold to end session").assertExists()
    }
}
