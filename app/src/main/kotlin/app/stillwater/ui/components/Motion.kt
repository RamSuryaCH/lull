package app.stillwater.ui.components

import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/**
 * Springs instead of fixed-duration tweens: they start from the current value and keep the current
 * velocity when interrupted, so anything can be grabbed or reversed mid-flight.
 *
 * Apple describes springs by damping ratio and response (seconds). Compose takes stiffness, and for
 * unit mass stiffness = (2*pi / response)^2. Response 0.32 s is about 385.
 */
object Springs {
    /** Default: critically damped, no overshoot. Graceful and non-distracting. */
    fun <T> smooth(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 385f)

    /** A touch of bounce, only for motion that followed a gesture with momentum. */
    fun <T> momentum(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 385f)

    /** Press feedback: very quick, no overshoot. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 900f)
}

/** True when the user turned system animations off. Motion then becomes a plain fade or nothing. */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * A tap target that answers on touch-down, not on release: it dips to 97% immediately and springs
 * back, and it can be cancelled by dragging away. Exposed to TalkBack as a button.
 */
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val reduce = rememberReduceMotion()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && !reduce) 0.97f else 1f, Springs.press(), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(enabled) {
            if (enabled) detectTapGestures(
                onPress = { pressed = true; try { tryAwaitRelease() } finally { pressed = false } },
                onTap = { onClick() },
            )
        }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (enabled) onClick { onClick(); true }
        }
}

/** Haptics reserved for moments that matter (commit, success, refusal), fired on the causal event. */
class Haptics(private val view: View) {
    fun confirm() { view.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY) }
    fun reject() { view.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS) }
    fun tick() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
