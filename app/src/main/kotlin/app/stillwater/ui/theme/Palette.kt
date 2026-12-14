package app.stillwater.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Lull's colour roles. Checked against WCAG AA by ContrastTest.
 *
 * Daylight: warm paper, near-black ink, and ONE chromatic colour (a deep green-teal) that means
 * "the thing to press". Status colours mean status and nothing else. No gradients, glows or glass.
 */
data class Palette(
    val base: Color, val raised: Color, val fill: Color,
    val label: Color, val label2: Color, val label3: Color,
    val separator: Color, val outline: Color,
    val accent: Color, val onAccent: Color, val accentContainer: Color, val onAccentContainer: Color,
    val success: Color, val successContainer: Color, val onSuccessContainer: Color,
    val warning: Color, val warningContainer: Color, val onWarningContainer: Color,
    val danger: Color, val dangerContainer: Color,
    /** The block screen: a full-bleed field of the brand colour, so it cannot be mistaken for the app. */
    val shieldTop: Color, val shieldBottom: Color,
    /** Soft category tints for tiles and illustrations. Never used for actions or status. */
    val sky: Tint, val peach: Tint, val lilac: Tint, val sun: Tint,
) {
    companion object {
        /** The designed appearance: paper and ink. */
        val Light = Palette(
            base = Color(0xFFF5F2EA), raised = Color(0xFFFFFFFF), fill = Color(0xFFECE8DD),
            label = Color(0xFF15130E), label2 = Color(0xFF57524A), label3 = Color(0xFF6B665C),
            separator = Color(0xFFE3DED2), outline = Color(0xFF8C867A),
            accent = Color(0xFF0E5E4F), onAccent = Color(0xFFFFFFFF), accentContainer = Color(0xFFD8EBE2), onAccentContainer = Color(0xFF08382F),
            success = Color(0xFF2E7D32), successContainer = Color(0xFFDCEFDD), onSuccessContainer = Color(0xFF1B4D1F),
            warning = Color(0xFF8A4B00), warningContainer = Color(0xFFFBE8C8), onWarningContainer = Color(0xFF5C3200),
            danger = Color(0xFFB3261E), dangerContainer = Color(0xFFFADBD8),
            shieldTop = Color(0xFF0E5E4F), shieldBottom = Color(0xFF0E5E4F),
            sky = Tint(Color(0xFFDCE9F8), Color(0xFF1B4470)), peach = Tint(Color(0xFFFBE2D2), Color(0xFF7A3412)),
            lilac = Tint(Color(0xFFE9E2F7), Color(0xFF45317C)), sun = Tint(Color(0xFFFAEDC2), Color(0xFF654A00)),
        )
        /** Ink: used only when "Match system appearance" is on and the phone is in dark mode. */
        val Dark = Palette(
            base = Color(0xFF111310), raised = Color(0xFF1B1E1A), fill = Color(0xFF262A24),
            label = Color(0xFFF4F1E8), label2 = Color(0xFFB8B4A8), label3 = Color(0xFF9D998D),
            separator = Color(0xFF2C302A), outline = Color(0xFF77736A),
            accent = Color(0xFF7FD9BE), onAccent = Color(0xFF06241B), accentContainer = Color(0xFF1E3B32), onAccentContainer = Color(0xFFC8F0E1),
            success = Color(0xFF8FD1A6), successContainer = Color(0xFF183223), onSuccessContainer = Color(0xFFCDEBD6),
            warning = Color(0xFFF2B66B), warningContainer = Color(0xFF3A2A10), onWarningContainer = Color(0xFFF9DDB0),
            danger = Color(0xFFF4A19A), dangerContainer = Color(0xFF3C1A18),
            shieldTop = Color(0xFF0E5E4F), shieldBottom = Color(0xFF0E5E4F),
            sky = Tint(Color(0xFF1C2C3D), Color(0xFFBCD7F5)), peach = Tint(Color(0xFF3A2519), Color(0xFFF7C9AE)),
            lilac = Tint(Color(0xFF2A2340), Color(0xFFD5C9F4)), sun = Tint(Color(0xFF352C12), Color(0xFFF3DD8E)),
        )
    }
}

/** A container colour and the ink that sits on it. */
data class Tint(val container: Color, val content: Color)
