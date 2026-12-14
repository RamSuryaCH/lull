package app.stillwater.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stillwater.ui.theme.Tint
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** A compact counter pill for the header: icon, number, soft tint. */
@Composable
fun StatChip(icon: ImageVector, value: String, tint: Tint, description: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(tint.container).heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = tint.content, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = tint.content)
    }
}

enum class DayMark { DONE, REST, MISSED, TODAY, FUTURE }

/**
 * This week, Monday to Sunday. Today is a raised white pill; a kept day gets a filled check, a rest day a
 * soft dot. Quiet past days are an empty ring, never a cross.
 */
@Composable
fun WeekStrip(today: LocalDate, markOf: (LocalDate) -> DayMark, modifier: Modifier = Modifier) {
    val monday = today.with(DayOfWeek.MONDAY)
    val accent = MaterialTheme.colorScheme.primary
    val days = (0..6).map { monday.plusDays(it.toLong()) }
    val kept = days.count { markOf(it) == DayMark.DONE }
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "This week: $kept of 7 days kept" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEach { d ->
            val isToday = d == today
            val mark = markOf(d)
            Column(
                Modifier.weight(1f).clip(CircleShape).background(if (isToday) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3), style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (mark == DayMark.FUTURE) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                    when (mark) {
                        DayMark.DONE -> Box(Modifier.size(26.dp).popIn(days.indexOf(d)).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        }
                        DayMark.REST -> Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                        }
                        DayMark.TODAY -> Box(Modifier.size(26.dp).border(2.dp, accent, CircleShape))
                        DayMark.MISSED -> Box(Modifier.size(26.dp).border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        DayMark.FUTURE -> Box(Modifier.size(26.dp).border(1.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape))
                    }
                }
            }
        }
    }
}

/** Up to [max] app icons overlapping like a hand of cards, with a "+n" when there are more. */
@Composable
fun AppStack(packages: List<String>, modifier: Modifier = Modifier, size: Dp = 30.dp, max: Int = 4, ring: Color = MaterialTheme.colorScheme.surface) {
    Row(modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
        packages.take(max).forEachIndexed { i, p ->
            Box(Modifier.offset(x = -(size * 0.3f) * i).clip(CircleShape).background(ring).padding(2.dp)) { AppIcon(p, size) }
        }
        if (packages.size > max) {
            Box(
                Modifier.offset(x = -(size * 0.3f) * max).size(size + 4.dp).clip(CircleShape).background(ring),
                contentAlignment = Alignment.Center,
            ) { Text("+${packages.size - max}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

/** A square shortcut tile: tinted circle icon, title, one-line hint. */
@Composable
fun ShortcutTile(icon: ImageVector, title: String, hint: String, tint: Tint, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium).background(tint.container).pressable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tint.content.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint.content, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = tint.content, maxLines = 1)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = tint.content.copy(alpha = 0.8f), maxLines = 2)
    }
}

/** Flat decoration for the focus card: a low sun over two soft hills. Purely decorative. */
@Composable
fun FocusArt(color: Color, modifier: Modifier = Modifier, rise: Boolean = false) {
    // With rise = true the sun comes up from behind the hills once, the way the app icon reads.
    val reduce = rememberReduceMotion()
    val up = remember { androidx.compose.animation.core.Animatable(if (rise && !reduce) 0f else 1f) }
    LaunchedEffect(Unit) { if (rise && !reduce) up.animateTo(1f, androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width; val h = size.height
        val sun = Offset(w * 0.86f, h * 0.2f + (1f - up.value) * h * 0.55f)
        drawCircle(color.copy(alpha = 0.07f * up.value), radius = w * 0.24f, center = sun)
        drawCircle(color.copy(alpha = 0.14f), radius = w * 0.13f, center = sun)
        val back = Path().apply {
            moveTo(0f, h * 0.84f); cubicTo(w * 0.3f, h * 0.7f, w * 0.6f, h * 0.76f, w, h * 0.62f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(back, color.copy(alpha = 0.06f))
        val front = Path().apply {
            moveTo(0f, h * 0.94f); cubicTo(w * 0.35f, h * 0.82f, w * 0.7f, h * 0.98f, w, h * 0.86f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(front, color.copy(alpha = 0.08f))
    }
}

/** Top apps today: icon over a short bar, the time under it. */
@Composable
fun TopApps(apps: List<Triple<String, String, Long>>, maxMs: Long, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        apps.forEach { (pkg, label, ms) ->
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "$label ${formatDuration(ms)}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppIcon(pkg, 44.dp)
                BarMeter(if (maxMs > 0) ms.toFloat() / maxMs else 0f, height = 6.dp)
                Text(formatDuration(ms), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
            }
        }
        repeat((3 - apps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * A pill-shaped choice row: a soft track with the chosen option as a raised white pill that slides
 * to the new choice. Replaces Material's outlined segmented buttons everywhere.
 */
@Composable
fun PillSegments(count: Int, isSelected: (Int) -> Boolean, onSelect: (Int) -> Unit, label: (Int) -> String, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val selected = (0 until count).firstOrNull(isSelected) ?: -1
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
    ) {
        val gap = 4.dp
        val segment = (maxWidth - gap * (count - 1)) / count
        val x by androidx.compose.animation.core.animateDpAsState(
            (segment + gap) * selected.coerceAtLeast(0),
            if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 520f),
            label = "pill",
        )
        if (selected >= 0) Box(Modifier.offset(x = x).width(segment).height(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (i in 0 until count) {
                val sel = i == selected
                val ink by androidx.compose.animation.animateColorAsState(
                    if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, label = "ink",
                )
                Box(
                    Modifier.weight(1f).heightIn(min = 42.dp).clip(CircleShape)
                        .selectable(sel, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label(i), style = MaterialTheme.typography.titleSmall, maxLines = 1, color = ink, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
    }
}

/** A small flower that blooms open: petals grow and turn into place. Celebrates a finished session. */
@Composable
fun BloomBadge(color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val reduce = rememberReduceMotion()
    val t = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) t.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 180f)) }
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val p = t.value
        val r = this.size.minDimension * 0.22f * p.coerceAtLeast(0f)
        val turn = (1f - p) * 72f
        for (k in 0 until 5) {
            val a = Math.toRadians(k * 72.0 - 90.0 + turn)
            drawCircle(color, radius = r * 0.62f, center = Offset(center.x + (kotlin.math.cos(a) * r * 0.75f).toFloat(), center.y + (kotlin.math.sin(a) * r * 0.75f).toFloat()))
        }
        drawCircle(Color.White, radius = r * 0.36f, center = center)
    }
}

/** Scales an element in with a little overshoot the first time it appears, staggered by [index]. */
@Composable
private fun Modifier.popIn(index: Int): Modifier {
    val reduce = rememberReduceMotion()
    val s = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) { kotlinx.coroutines.delay(120L + index * 60L); s.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 420f)) }
    }
    return this.graphicsLayer { scaleX = s.value; scaleY = s.value }
}
