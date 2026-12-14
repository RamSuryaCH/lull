package app.stillwater.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * A rounded rectangle with "continuous" corners: instead of a circular arc that suddenly meets the
 * straight edge, the curvature eases in and out, which is the smooth squircle-like corner Apple uses
 * on its icons and containers. [smoothing] 0 is an ordinary rounded rectangle, 0.6 is the usual look.
 */
class ContinuousShape(
    topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize,
    private val smoothing: Float = 0.6f,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp, smoothing: Float = 0.6f) : this(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius), smoothing)

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize): CornerBasedShape =
        ContinuousShape(topStart, topEnd, bottomEnd, bottomStart, smoothing)

    // One radius for all four corners is what Apple's containers use.
    override fun createOutline(size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline =
        Outline.Generic(continuousRoundRect(size.width, size.height, maxOf(topStart, topEnd, bottomEnd, bottomStart), smoothing))
}

internal fun continuousRoundRect(w: Float, h: Float, radiusPx: Float, smoothing: Float): Path {
    val maxR = min(w, h) / 2f
    val r = min(radiusPx, maxR).coerceAtLeast(0f)
    val path = Path()
    if (r <= 0f) { path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h)); return path }

    // The curve needs (1 + smoothing) * r along each edge; limit it to what fits.
    var s = smoothing.coerceIn(0f, 1f)
    val p = min((1 + s) * r, maxR)
    s = (p / r - 1f).coerceIn(0f, 1f)

    val arcMeasure = Math.toRadians((90.0 * (1 - s)))               // angle covered by the circular part
    val len = (sin(arcMeasure / 2) * r * sqrt(2.0)).toFloat()      // chord of that arc
    val alpha = (Math.PI / 2 - arcMeasure) / 2
    val p3p4 = r * tan(alpha / 2)
    val beta = Math.toRadians(45.0 * s)
    val c = (p3p4 * cos(beta)).toFloat()
    val d = (c * tan(beta)).toFloat()
    val b = (p - len - c - d) / 3f
    val a = 2f * b
    val k = (4.0 / 3.0 * tan(arcMeasure / 4) * r).toFloat()        // cubic approximation of the arc
    val bx = beta.toFloat()
    val th = arcMeasure.toFloat()

    // Draws one corner. (hx,hy) = direction of travel along the edge, (nx,ny) = direction we turn toward.
    fun corner(hx: Float, hy: Float, nx: Float, ny: Float) {
        fun v(u: Float, w2: Float) = (hx * u + nx * w2) to (hy * u + ny * w2)
        val (c1x, c1y) = v(a, 0f); val (c2x, c2y) = v(a + b, 0f); val (e1x, e1y) = v(a + b + c, d)
        path.relativeCubicTo(c1x, c1y, c2x, c2y, e1x, e1y)
        val t0 = v(cos(bx), sin(bx)); val t1 = v(cos(bx + th), sin(bx + th)); val e = v(len, len)
        path.relativeCubicTo(k * t0.first, k * t0.second, e.first - k * t1.first, e.second - k * t1.second, e.first, e.second)
        val (f1x, f1y) = v(d, c); val (f2x, f2y) = v(d, b + c); val (e3x, e3y) = v(d, a + b + c)
        path.relativeCubicTo(f1x, f1y, f2x, f2y, e3x, e3y)
    }

    path.moveTo(p, 0f)
    path.lineTo(w - p, 0f); corner(1f, 0f, 0f, 1f)          // top-right
    path.lineTo(w, h - p); corner(0f, 1f, -1f, 0f)          // bottom-right
    path.lineTo(p, h); corner(-1f, 0f, 0f, -1f)             // bottom-left
    path.lineTo(0f, p); corner(0f, -1f, 1f, 0f)             // top-left
    path.close()
    return path
}
