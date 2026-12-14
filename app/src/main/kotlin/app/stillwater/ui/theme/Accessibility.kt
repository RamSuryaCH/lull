package app.stillwater.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Android's "High contrast text" switch is the closest match to Apple's Increase Contrast. */
@Composable
fun rememberIncreasedContrast(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Secure.getInt(resolver, "high_text_contrast_enabled", 0) == 1 }
}
