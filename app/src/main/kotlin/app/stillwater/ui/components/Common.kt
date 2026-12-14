package app.stillwater.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stillwater.data.usage.InstalledApps
import app.stillwater.domain.EndSessionHold
import app.stillwater.ui.theme.ContinuousShape
import app.stillwater.ui.theme.LocalExtras
import androidx.compose.runtime.withFrameMillis

val LocalInstalledApps = compositionLocalOf<InstalledApps> { error("InstalledApps not provided") }

/** Height of the floating tab bar, so scrolling screens can leave room for it and still pass beneath it. */
val LocalBarInset = compositionLocalOf { Dp.Hairline }

/** App icons use the same continuous corner as everything else (radius is 22.5% of the size, as on iOS). */
@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp) {
    val apps = LocalInstalledApps.current
    val bmp by produceState<android.graphics.Bitmap?>(null, pkg) { value = apps.icon(pkg) }
    val shape = ContinuousShape(size * 0.225f)
    val b = bmp
    if (b != null) Image(b.asImageBitmap(), null, Modifier.size(size).clip(shape))
    else Box(Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant))
}

// ---------- Headers ----------

/** Large title with an optional small caption above it, like the top of Apple's Fitness or Notes. */
@Composable
fun LargeTitle(title: String, modifier: Modifier = Modifier, caption: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}

@Composable
fun SectionFooter(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---------- Containers ----------

/** An inset grouped container: a raised surface holding rows separated by hairlines. */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(container), content = content)
}

/** A single raised card (a grouped container with free-form content). */
@Composable
fun SoftCard(modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surface, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(modifier.clip(MaterialTheme.shapes.medium).background(container), content = content)
}

@Composable
fun RowDivider(startInset: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = startInset), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * A standard list row: at least 52 dp tall (a comfortable 44 pt target), leading icon, title and subtitle,
 * then trailing content or a disclosure chevron. Tapping gives the platform's native highlight.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val tap = if (onClick != null && enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier.fillMaxWidth().then(tap).heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.bodyLarge,
                color = when { destructive -> MaterialTheme.colorScheme.error; !enabled -> LocalExtras.current.label3; else -> MaterialTheme.colorScheme.onSurface },
            )
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
        if (chevron) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = LocalExtras.current.label3, modifier = Modifier.padding(start = 4.dp))
    }
}

/** A flat tinted circle behind an icon: the standard leading element for rows. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onPrimaryContainer, container: Color = MaterialTheme.colorScheme.primaryContainer) {
    Box(modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

// ---------- Buttons ----------

/** A flat pill. It shrinks slightly while pressed; with animations off it just changes state. */
@Composable
private fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, face: Color, content: Color, height: Dp = 58.dp) {
    val reduce = rememberReduceMotion()
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed && enabled && !reduce) 0.97f else 1f, Springs.press(), label = "press")
    val shown = if (enabled) face else MaterialTheme.colorScheme.surfaceVariant
    Button(
        onClick = onClick, enabled = enabled, interactionSource = source,
        modifier = modifier.fillMaxWidth().height(height).graphicsLayer { scaleX = scale; scaleY = scale },
        shape = CircleShape, elevation = null,
        colors = ButtonDefaults.buttonColors(containerColor = shown, contentColor = content, disabledContainerColor = shown, disabledContentColor = LocalExtras.current.label3),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** The prominent style, for the one most likely action on a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, destructive: Boolean = false) {
    PillButton(
        text, onClick, modifier, enabled,
        face = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        content = if (destructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
    )
}

/** Same size, quieter style: style, not size, tells people which choice is preferred. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    PillButton(text, onClick, modifier, enabled, face = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer)
}

/**
 * Ending a running session is the one irreversible, regretted-in-hindsight action in the app, so it
 * asks for a deliberate hold instead of a dialog two taps can dismiss, then gives a few seconds to
 * change your mind before the end actually happens. [onCommitted] is called once the regret window
 * runs out; call [cancel] from the caller if the session ends or becomes un-endable for another reason.
 */
@Composable
fun HoldToEndButton(label: String, modifier: Modifier = Modifier, onCommitted: () -> Unit) {
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    var heldMs by remember { mutableLongStateOf(0L) }
    var holding by remember { mutableStateOf(false) }
    var regretting by remember { mutableStateOf(false) }
    var regretElapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(holding) {
        if (!holding) return@LaunchedEffect
        var start = -1L
        while (holding) {
            withFrameMillis { now ->
                if (start < 0) start = now
                heldMs = now - start
            }
        }
    }
    LaunchedEffect(regretting) {
        if (!regretting) return@LaunchedEffect
        var start = -1L
        while (regretting) {
            withFrameMillis { now ->
                if (start < 0) start = now
                regretElapsedMs = now - start
            }
            if (EndSessionHold.regretExpired(regretElapsedMs)) { regretting = false; onCommitted(); return@LaunchedEffect }
        }
    }

    if (regretting) {
        val secondsLeft = EndSessionHold.regretSecondsLeft(regretElapsedMs)
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Ending in ${secondsLeft}s", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Keep going", { regretting = false; heldMs = 0L; haptics.tick() })
        }
    } else {
        val progress by androidx.compose.animation.core.animateFloatAsState(EndSessionHold.holdProgress(heldMs), if (holding) Springs.smooth() else Springs.press(), label = "hold")
        val shape = CircleShape
        val track = MaterialTheme.colorScheme.errorContainer
        val fill = MaterialTheme.colorScheme.error
        Box(
            modifier.fillMaxWidth().height(58.dp).clip(shape).background(track)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            holding = true
                            var releasedInTime = false
                            try { releasedInTime = tryAwaitRelease() } finally { holding = false }
                            // Only a release at or past the threshold commits; releasing early, or the gesture
                            // being cancelled by a scroll, is always safe and never starts the regret window.
                            if (releasedInTime && EndSessionHold.isCommitted(heldMs)) {
                                regretting = true; regretElapsedMs = 0L; haptics.confirm()
                            }
                            heldMs = 0L
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (progress > 0f) Box(Modifier.fillMaxWidth(if (reduce) 1f else progress).fillMaxHeight().background(fill))
            Text(
                if (holding) "Keep holding…" else label,
                style = MaterialTheme.typography.labelLarge,
                color = if (progress > 0.45f) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Header for sheets and forms: Cancel on the left, title in the middle, the confirming action on the right. */
@Composable
fun SheetHeader(title: String, onCancel: () -> Unit, actionLabel: String?, onAction: () -> Unit = {}, actionEnabled: Boolean = true, cancelLabel: String = "Cancel") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onCancel) { Text(cancelLabel, style = MaterialTheme.typography.bodyLarge) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1)
        if (actionLabel != null) TextButton(
            onClick = onAction, enabled = actionEnabled,
            colors = ButtonDefaults.textButtonColors(disabledContentColor = LocalExtras.current.label3),
        ) {
            Text(actionLabel, style = MaterialTheme.typography.titleMedium)
        } else Spacer(Modifier.width(64.dp))
    }
}

// ---------- Content ----------

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(44.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(8.dp)); action() }
    }
}

/** A slim determinate bar. [color] defaults to the accent; status colours are passed in explicitly. */
/**
 * Animates a 0..1 value toward [target]: on first show it grows from zero, later changes glide.
 * With system animations off it jumps straight to the value.
 */
@Composable
fun animatedFraction(target: Float, initial: Float = 0f): Float {
    val reduce = rememberReduceMotion()
    val clamped = target.coerceIn(0f, 1f)
    val anim = remember { androidx.compose.animation.core.Animatable(if (reduce) clamped else initial) }
    LaunchedEffect(clamped, reduce) {
        if (reduce) anim.snapTo(clamped)
        else anim.animateTo(clamped, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 90f))
    }
    return anim.value
}

/** A slim determinate bar. [color] defaults to the accent; status colours are passed in explicitly. */
@Composable
fun BarMeter(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, height: Dp = 6.dp) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val shown = animatedFraction(fraction)
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawRoundRect(track, size = size, cornerRadius = CornerRadius(size.height / 2))
        val w = size.width * shown
        if (w > 0.5f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}

@Composable
fun RingMeter(fraction: Float, modifier: Modifier = Modifier, stroke: Dp = 12.dp, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.surfaceVariant, content: @Composable () -> Unit = {}) {
    val shown = animatedFraction(fraction)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx(); val inset = s / 2
            val arc = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(s))
            if (shown > 0f) drawArc(color, -90f, 360f * shown, false, Offset(inset, inset), arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/**
 * A duration that counts up to its value when it first appears and glides between later values, so a
 * new total reads as a change rather than a swap. Tabular figures keep the width steady while it runs.
 */
@Composable
fun AnimatedDuration(ms: Long, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val reduce = rememberReduceMotion()
    val anim = remember { androidx.compose.animation.core.Animatable(if (reduce) ms.toFloat() else 0f) }
    LaunchedEffect(ms, reduce) {
        if (reduce) anim.snapTo(ms.toFloat())
        else anim.animateTo(ms.toFloat(), androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Text(formatDuration(anim.value.toLong()), modifier, style = style.copy(fontFeatureSettings = "tnum"), color = color)
}

@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = content, style = MaterialTheme.typography.labelMedium,
        modifier = modifier.clip(CircleShape).background(container).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Placeholder block shown while content loads, so the screen is never blank. */
@Composable
fun Skeleton(modifier: Modifier = Modifier) {
    Box(modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant))
}

// ---------- Formatting ----------

fun formatDuration(ms: Long): String {
    val totalMin = ms / 60_000
    val h = totalMin / 60; val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        totalMin > 0 -> "${m}m"
        ms >= 1000 -> "${ms / 1000}s"
        else -> "0m"
    }
}

fun formatMinutes(minutes: Int): String = formatDuration(minutes * 60_000L)

fun formatClock(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

fun minutesToClockLabel(min: Int): String {
    val h24 = (min / 60) % 24; val m = min % 60
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    return "%d:%02d %s".format(h12, m, if (h24 < 12) "AM" else "PM")
}
