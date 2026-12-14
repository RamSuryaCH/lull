package app.stillwater.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stillwater.R

/** Roles that are not part of the Material scheme. Colour always carries one meaning only. */
data class Extras(
    val palette: Palette,
    val label2: Color, val label3: Color, val separator: Color,
    val success: Color, val successContainer: Color, val onSuccessContainer: Color,
    val warning: Color, val warningContainer: Color, val onWarningContainer: Color,
    val shieldTop: Color, val shieldBottom: Color,
)

val LocalExtras = staticCompositionLocalOf { extrasOf(Palette.Light) }

private fun extrasOf(p: Palette) = Extras(
    p, p.label2, p.label3, p.separator,
    p.success, p.successContainer, p.onSuccessContainer,
    p.warning, p.warningContainer, p.onWarningContainer,
    p.shieldTop, p.shieldBottom,
)

private fun scheme(p: Palette, dark: Boolean, contrast: Boolean): ColorScheme {
    // Increase Contrast: secondary text and boundaries move toward the primary label colour.
    val secondary = if (contrast) p.label else p.label2
    val outline = if (contrast) p.label2 else p.outline
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentContainer, onPrimaryContainer = p.onAccentContainer,
        secondary = secondary, onSecondary = p.base, secondaryContainer = p.fill, onSecondaryContainer = p.label,
        tertiary = p.success, onTertiary = p.base, tertiaryContainer = p.successContainer, onTertiaryContainer = p.onSuccessContainer,
        error = p.danger, onError = p.base, errorContainer = p.dangerContainer, onErrorContainer = p.label,
        background = p.base, onBackground = p.label,
        surface = p.raised, onSurface = p.label, surfaceVariant = p.fill, onSurfaceVariant = secondary,
        surfaceContainerLowest = p.raised, surfaceContainerLow = p.raised, surfaceContainer = p.raised,
        surfaceContainerHigh = p.fill, surfaceContainerHighest = p.fill,
        outline = outline, outlineVariant = p.separator, surfaceTint = Color.Transparent,
        scrim = Color.Black,
    )
}

/**
 * Two typefaces, both SIL OFL (see docs/licenses). Bricolage Grotesque carries titles and figures: it has
 * character at large sizes. Inter carries running text and controls, where it should disappear.
 */
@OptIn(ExperimentalTextApi::class)
private fun inter(opticalSize: Float) = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("opsz", opticalSize)))
    },
)

@OptIn(ExperimentalTextApi::class)
private fun bricolage(opticalSize: Float) = FontFamily(
    listOf(500, 600, 700, 800).map { w ->
        Font(R.font.bricolage, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("opsz", opticalSize), FontVariation.Setting("wdth", 100f)))
    },
)

private val Text = inter(14f)
private val Display = bricolage(48f)
private val Title = bricolage(24f)

/** A short, bold scale: figures and titles are big, everything else is quiet. Body is 16, the smallest text 12. */
private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 66.sp, letterSpacing = (-2).sp, fontFeatureSettings = "tnum"),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Title, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = Title, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontFamily = Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
    bodyLarge = TextStyle(fontFamily = Text, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    bodyMedium = TextStyle(fontFamily = Text, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    bodySmall = TextStyle(fontFamily = Text, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelLarge = TextStyle(fontFamily = Text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontFamily = Text, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.1.sp),
    labelSmall = TextStyle(fontFamily = Text, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 0.2.sp),
)

private val AppShapes = Shapes(
    extraSmall = ContinuousShape(10.dp), small = ContinuousShape(14.dp), medium = ContinuousShape(22.dp),
    large = ContinuousShape(28.dp), extraLarge = ContinuousShape(36.dp),
)

/** Designed light (paper). [followSystem] opts into the dark variant (ink) when the system is dark. */
@Composable
fun StillwaterTheme(followSystem: Boolean = false, forceDark: Boolean = false, content: @Composable () -> Unit) {
    val dark = forceDark || (followSystem && isSystemInDarkTheme())
    val contrast = rememberIncreasedContrast()
    val palette = if (dark) Palette.Dark else Palette.Light
    CompositionLocalProvider(LocalExtras provides extrasOf(palette)) {
        MaterialTheme(colorScheme = scheme(palette, dark, contrast), typography = AppTypography, shapes = AppShapes, content = content)
    }
}
