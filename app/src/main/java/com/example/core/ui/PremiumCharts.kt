package com.example.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FlowlyMotion
import com.example.ui.theme.LocalReduceMotion

/**
 * Smooth area chart used by Net Worth and Cash Flow.
 *
 * * [values] are plotted left to right; a single value is drawn as a flat line.
 * * The curve is a monotone cubic spline, so it never overshoots between points.
 * * Touch (tap or drag) reports the nearest point through [onSelect]; pass `null` to clear.
 * * The line draws in once (instantly when motion is reduced).
 * * Only the real values are drawn: no filler, no invented points.
 */
@Composable
fun PremiumAreaChart(
    values: List<Double>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    selectedIndex: Int? = null,
    onSelect: ((Int?) -> Unit)? = null,
    /** Optional horizontal reference line (for example zero, or today's balance). */
    referenceValue: Double? = null,
    showDots: Boolean = false
) {
    if (values.isEmpty()) return
    val reduce = LocalReduceMotion.current
    val reveal = remember(values) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(values, reduce) {
        if (reduce) reveal.snapTo(1f) else reveal.animateTo(1f, FlowlyMotion.page())
    }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val surface = MaterialTheme.colorScheme.surface


    val interaction = if (onSelect != null) {
        Modifier
            .pointerInput(values) {
                detectTapGestures { offset ->
                    onSelect(nearestIndex(offset.x, size.width.toFloat(), values.size))
                }
            }
            .pointerInput(values) {
                // Horizontal only, so scrolling the page vertically over the chart still works.
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onSelect(nearestIndex(offset.x, size.width.toFloat(), values.size))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSelect(nearestIndex(change.position.x, size.width.toFloat(), values.size))
                    }
                )
            }
    } else Modifier

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(interaction)
    ) {
        val w = size.width
        val h = size.height
        val topPad = 12.dp.toPx()
        val bottomPad = 8.dp.toPx()
        val chartH = h - topPad - bottomPad

        var lo = values.min()
        var hi = values.max()
        if (referenceValue != null) {
            lo = minOf(lo, referenceValue)
            hi = maxOf(hi, referenceValue)
        }
        val span = (hi - lo).takeIf { it > 1e-9 } ?: 1.0

        fun yFor(v: Double): Float = topPad + chartH - (((v - lo) / span).toFloat() * chartH)
        val stepX = if (values.size > 1) w / (values.size - 1) else 0f
        val pts = values.mapIndexed { i, v ->
            Offset(if (values.size > 1) i * stepX else w / 2f, yFor(v))
        }

        // Hairline guides (top, middle, bottom): quiet structure, no labels.
        listOf(0f, 0.5f, 1f).forEach { f ->
            val y = topPad + chartH * f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.5.dp.toPx())
        }
        if (referenceValue != null) {
            val y = yFor(referenceValue)
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            )
        }

        if (pts.size == 1) {
            drawLine(lineColor, Offset(0f, pts[0].y), Offset(w, pts[0].y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        } else {
            val line = monotonePath(pts)
            val area = Path().apply {
                addPath(line)
                lineTo(pts.last().x, topPad + chartH)
                lineTo(pts.first().x, topPad + chartH)
                close()
            }
            clipRect(left = 0f, top = 0f, right = w * reveal.value, bottom = h) {
                drawPath(
                    path = area,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.26f), lineColor.copy(alpha = 0f)),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )
                drawPath(
                    path = line,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            if (showDots && reveal.value >= 1f) {
                pts.forEach { p ->
                    drawCircle(surface, radius = 4.dp.toPx(), center = p)
                    drawCircle(lineColor, radius = 4.dp.toPx(), center = p, style = Stroke(width = 2.dp.toPx()))
                }
            }
        }

        // Selection: a hairline marker and a ringed dot.
        val sel = selectedIndex?.takeIf { it in pts.indices }
        if (sel != null) {
            val p = pts[sel]
            drawLine(
                color = lineColor.copy(alpha = 0.45f),
                start = Offset(p.x, topPad),
                end = Offset(p.x, topPad + chartH),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(lineColor.copy(alpha = 0.18f), radius = 11.dp.toPx(), center = p)
            drawCircle(surface, radius = 6.dp.toPx(), center = p)
            drawCircle(lineColor, radius = 6.dp.toPx(), center = p, style = Stroke(width = 2.5.dp.toPx()))
        }
    }
}

private fun nearestIndex(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val step = width / (count - 1)
    return ((x / step) + 0.5f).toInt().coerceIn(0, count - 1)
}

/**
 * Monotone cubic (Fritsch-Carlson) path through [pts]. Unlike a plain mid-point bezier it never
 * dips below or rises above neighbouring points, so a flat stretch stays flat.
 */
private fun monotonePath(pts: List<Offset>): Path {
    val n = pts.size
    val path = Path()
    path.moveTo(pts[0].x, pts[0].y)
    if (n == 2) {
        path.lineTo(pts[1].x, pts[1].y)
        return path
    }
    val dx = FloatArray(n - 1) { pts[it + 1].x - pts[it].x }
    val slope = FloatArray(n - 1) { if (dx[it] == 0f) 0f else (pts[it + 1].y - pts[it].y) / dx[it] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) {
        tangent[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (slope[i] == 0f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val a = tangent[i] / slope[i]
            val b = tangent[i + 1] / slope[i]
            val s = a * a + b * b
            if (s > 9f) {
                val t = 3f / kotlin.math.sqrt(s)
                tangent[i] = t * a * slope[i]
                tangent[i + 1] = t * b * slope[i]
            }
        }
    }
    for (i in 0 until n - 1) {
        val third = dx[i] / 3f
        path.cubicTo(
            pts[i].x + third, pts[i].y + tangent[i] * third,
            pts[i + 1].x - third, pts[i + 1].y - tangent[i + 1] * third,
            pts[i + 1].x, pts[i + 1].y
        )
    }
    return path
}
