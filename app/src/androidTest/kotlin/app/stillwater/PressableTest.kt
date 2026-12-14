package app.stillwater

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.stillwater.ui.components.pressable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PressableTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tapFiresOnceAndIsExposedAsAButton() {
        var taps = 0
        rule.setContent { Text("Card", Modifier.size(120.dp).pressable { taps++ }) }
        rule.onNodeWithText("Card").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        rule.onNodeWithText("Card").performClick()
        assertEquals(1, taps)
    }

    @Test fun disabledDoesNotFire() {
        var taps = 0
        rule.setContent { Text("Card", Modifier.size(120.dp).pressable(enabled = false) { taps++ }) }
        rule.onNodeWithText("Card").performClick()
        assertEquals(0, taps)
    }
}
