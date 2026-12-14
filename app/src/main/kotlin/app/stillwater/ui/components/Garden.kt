package app.stillwater.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.stillwater.domain.GridDay
import app.stillwater.ui.theme.LocalExtras
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin

/** The colours a bloom takes at each focus level (1 to 4). Size grows with level too, so colour is never alone. */
@Composable
fun bloomColors(): List<Color> {
    val p = LocalExtras.current.palette
    return listOf(p.sun.content.copy(alpha = 0.75f), p.peach.content.copy(alpha = 0.8f), p.lilac.content.copy(alpha = 0.85f), MaterialTheme.colorScheme.primary)
}

/**
 * The focus garden: one row of soil per week, one plant per day, oldest week at the top.
 * Quiet day: a seed. Rest day: a two-leaf sprout. Focused day: a stem and a flower that grow with the time.
 * The tapped day gets a soft halo. Future days are bare soil.
 */
@Composable
fun FocusGarden(weeks: List<List<GridDay>>, picked: LocalDate?, onPick: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    val soil = LocalExtras.current.palette.sun.container
    val seed = MaterialTheme.colorScheme.outline
    val stem = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    val leaf = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val halo = MaterialTheme.colorScheme.primaryContainer
    val today = MaterialTheme.colorScheme.onSurface
    val blooms = bloomColors()
    val now = LocalDate.now()
    val rowH = 72.dp
    val focused = weeks.sumOf { w -> w.count { !it.future && it.minutes > 0 } }
    // Plants grow in, oldest first, the first time the garden appears. Off with reduced motion.
    val reduce = rememberReduceMotion()
    val grow = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) grow.animateTo(1f, androidx.compose.animation.core.tween(1300, easing = androidx.compose.animation.core.LinearEasing)) }
    val total = (weeks.size * 7).coerceAtLeast(1)
    Canvas(
        modifier.fillMaxWidth().height(rowH * weeks.size)
            .semantics { contentDescription = "Focus garden, last ${weeks.size} weeks. $focused days with focused time. Tap a plant to see its day." }
            .pointerInput(weeks) {
                detectTapGestures { pos ->
                    val r = (pos.y / (size.height / weeks.size)).toInt().coerceIn(0, weeks.lastIndex)
                    val c = (pos.x / (size.width / 7f)).toInt().coerceIn(0, 6)
                    val d = weeks[r][c]
                    if (!d.future) onPick(if (d.date == picked) null else d.date)
                }
            },
    ) {
        val cw = size.width / 7f
        val rh = size.height / weeks.size
        weeks.forEachIndexed { r, week ->
            val groundY = rh * (r + 1) - rh * 0.12f
            // A soft mound of soil under the week.
            drawRoundRect(soil, Offset(0f, groundY - 3.dp.toPx()), Size(size.width, 8.dp.toPx()), CornerRadius(8.dp.toPx()))
            week.forEachIndexed { c, d ->
                val x = cw * (c + 0.5f)
                if (d.date == picked) drawCircle(halo, radius = cw * 0.48f, center = Offset(x, groundY - rh * 0.4f))
                val local = ((grow.value - 0.6f * (r * 7 + c) / total) / 0.4f).coerceIn(0f, 1f)
                when {
                    d.future -> {}
                    d.level > 0 -> plant(x, groundY, rh, cw, d.level, stem, leaf, blooms[d.level - 1], local)
                    d.rest -> sprout(x, groundY, rh, leaf)
                    else -> drawCircle(seed, radius = 2.5.dp.toPx(), center = Offset(x, groundY - 3.dp.toPx()))
                }
                if (d.date == now) drawCircle(today, radius = 2.dp.toPx(), center = Offset(x, groundY + 9.dp.toPx()))
            }
        }
    }
}

/** Back-out easing: overshoots a little, then settles. Gives each bloom a small pop. */
private fun backOut(x: Float): Float { val c1 = 1.70158f; val c3 = c1 + 1f; val t = x - 1f; return 1f + c3 * t * t * t + c1 * t * t }

private fun DrawScope.plant(x: Float, ground: Float, rh: Float, cw: Float, level: Int, stem: Color, leaf: Color, bloom: Color, progress: Float = 1f) {
    if (progress <= 0f) return
    val stemT = (progress / 0.65f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }
    val bloomT = if (progress < 0.55f) 0f else backOut(((progress - 0.55f) / 0.45f).coerceIn(0f, 1f))
    val h = rh * (0.24f + 0.1f * level) * stemT
    val top = Offset(x, ground - h)
    val sw = 2.2.dp.toPx()
    val path = Path().apply { moveTo(x, ground); quadraticTo(x + cw * 0.06f, ground - h * 0.5f, top.x, top.y) }
    drawPath(path, stem, style = Stroke(sw, cap = StrokeCap.Round))
    if (level >= 2) leafAt(Offset(x + 1f, ground - h * 0.38f), cw * 0.16f, -35f, leaf)
    if (level >= 3) leafAt(Offset(x, ground - h * 0.6f), cw * 0.14f, 215f, leaf)
    val r = (cw * (0.09f + 0.03f * level)).coerceAtMost(rh * 0.15f) * bloomT
    if (r <= 0f) return
    val petals = 5
    for (i in 0 until petals) {
        val a = Math.toRadians((i * 360.0 / petals) - 90.0)
        drawCircle(bloom, radius = r * 0.62f, center = Offset(top.x + (cos(a) * r * 0.7f).toFloat(), top.y + (sin(a) * r * 0.7f).toFloat()))
    }
    drawCircle(Color.White.copy(alpha = 0.9f), radius = r * 0.34f, center = top)
}

private fun DrawScope.sprout(x: Float, ground: Float, rh: Float, leaf: Color) {
    val h = rh * 0.16f
    drawLine(leaf, Offset(x, ground), Offset(x, ground - h), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    leafAt(Offset(x, ground - h), h * 0.7f, -40f, leaf)
    leafAt(Offset(x, ground - h), h * 0.7f, 220f, leaf)
}

private fun DrawScope.leafAt(base: Offset, len: Float, angle: Float, color: Color) {
    rotate(angle, base) {
        val p = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + len * 0.5f, base.y - len * 0.45f, base.x + len, base.y)
            quadraticTo(base.x + len * 0.5f, base.y + len * 0.45f, base.x, base.y)
            close()
        }
        drawPath(p, color)
    }
}

/** Legend: the four bloom sizes and what they mean. */
@Composable
fun GardenLegend(modifier: Modifier = Modifier) {
    val blooms = bloomColors()
    val labels = listOf("Under 15m", "15m+", "30m+", "1h+")
    Row(modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEachIndexed { i, l ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(28.dp)) {
                    val r = size.minDimension * (0.18f + 0.06f * (i + 1))
                    for (k in 0 until 5) {
                        val a = Math.toRadians(k * 72.0 - 90.0)
                        drawCircle(blooms[i], radius = r * 0.62f, center = Offset(center.x + (cos(a) * r * 0.7f).toFloat(), center.y + (sin(a) * r * 0.7f).toFloat()))
                    }
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = r * 0.34f, center = center)
                }
                Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
