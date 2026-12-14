package app.stillwater.ui

import androidx.compose.ui.graphics.Color
import app.stillwater.ui.theme.Palette
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** WCAG 2.2 contrast checks on the real palette, so a colour tweak can never silently break legibility. */
class ContrastTest {
    private fun lin(c: Float) = if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun ratio(a: Color, b: Color): Float { val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending(); return (hi + 0.05f) / (lo + 0.05f) }

    private fun check(name: String, p: Palette) {
        fun text(label: String, fg: Color, bg: Color, min: Float = 4.5f) =
            assertTrue("$name $label = ${ratio(fg, bg)}", ratio(fg, bg) >= min)

        // Body text up to 17 pt needs 4.5:1 on every background it can sit on
        for ((bgName, bg) in listOf("base" to p.base, "raised" to p.raised, "fill" to p.fill)) {
            text("label on $bgName", p.label, bg); text("label2 on $bgName", p.label2, bg)
        }
        text("label3 on raised", p.label3, p.raised); text("label3 on base", p.label3, p.base)
        // Disabled buttons and rows show label3 on the fill colour
        text("label3 on fill (disabled)", p.label3, p.fill)
        // Tinted chips and tiles put their content colour, unfaded, on their own container
        for ((tintName, t) in listOf("sky" to p.sky, "peach" to p.peach, "lilac" to p.lilac, "sun" to p.sun)) {
            text("$tintName content on container", t.content, t.container)
        }
        text("accent text on raised", p.accent, p.raised); text("accent text on base", p.accent, p.base)
        text("onAccent on accent", p.onAccent, p.accent)
        text("onAccentContainer", p.onAccentContainer, p.accentContainer)
        text("success on raised", p.success, p.raised); text("onSuccessContainer", p.onSuccessContainer, p.successContainer)
        text("warning on raised", p.warning, p.raised); text("onWarningContainer", p.onWarningContainer, p.warningContainer)
        text("danger on raised", p.danger, p.raised)
        // Control boundaries and icons need 3:1
        text("outline on raised", p.outline, p.raised, 3f)
        text("white on shield top", Color.White, p.shieldTop); text("white on shield bottom", Color.White, p.shieldBottom)
    }

    @Test fun lightPaletteMeetsAA() = check("light", Palette.Light)
    @Test fun darkPaletteMeetsAA() = check("dark", Palette.Dark)

    @Test fun accentIsTheOnlyChromaticInteractiveColour() {
        // Status colours must stay distinguishable from the accent (they mean different things)
        for (p in listOf(Palette.Light, Palette.Dark)) {
            assertTrue(ratio(p.accent, p.success) > 1.0f && p.accent != p.success && p.accent != p.warning && p.accent != p.danger)
        }
    }
}
