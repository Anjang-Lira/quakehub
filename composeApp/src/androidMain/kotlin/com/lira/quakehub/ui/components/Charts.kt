package com.lira.quakehub.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lira.quakehub.analysis.AftershockForecast
import com.lira.quakehub.analysis.Arrival
import com.lira.quakehub.analysis.RegionStats
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private val chartPaint = Paint().apply {
    isAntiAlias = true
    typeface = Typeface.MONOSPACE
}

private fun DrawScope.text(
    s: String,
    x: Float,
    y: Float,
    color: Color,
    sizePx: Float,
    align: Paint.Align = Paint.Align.LEFT
) {
    chartPaint.textSize = sizePx
    chartPaint.color = color.toArgb()
    chartPaint.textAlign = align
    drawContext.canvas.nativeCanvas.drawText(s, x, y, chartPaint)
}

private fun DrawScope.dashedLine(
    from: Offset,
    to: Offset,
    color: Color,
    width: Float = 1f,
    dash: Float = 4f,
    gap: Float = 4f
) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = hypot(dx, dy)
    if (len <= 0f) return
    val ux = dx / len
    val uy = dy / len
    var d = 0f
    while (d < len) {
        val e = min(d + dash, len)
        drawLine(
            color,
            Offset(from.x + ux * d, from.y + uy * d),
            Offset(from.x + ux * e, from.y + uy * e),
            width,
            StrokeCap.Round
        )
        d += dash + gap
    }
}

// ------------------------------------------------------------------ 震级-时间

@Composable
fun MagnitudeTimeChart(
    quakes: List<Quake>,
    nowMs: Long,
    hoursSpan: Double,
    modifier: Modifier = Modifier,
    height: Dp = 168.dp,
    zone: ZoneId = Fmt.LOCAL
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val left = 30.dp.toPx()
        val bottom = 17.dp.toPx()
        val top = 10.dp.toPx()
        val right = 8.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val startMs = nowMs - (hoursSpan * 3600_000.0).toLong()
        val maxMag = max(7.0, (quakes.maxOfOrNull { it.mag } ?: 6.0) + 0.5)

        fun xOf(t: Long) = left + (((t - startMs).toDouble() / (hoursSpan * 3600_000.0)).toFloat() * w)
        fun yOf(m: Double) = top + h - (m / maxMag).toFloat() * h

        // 横向网格
        var m = 0.0
        while (m <= maxMag + 0.01) {
            val y = yOf(m)
            drawLine(p.chartGrid, Offset(left, y), Offset(left + w, y), 1f)
            text("%.0f".format(m), left - 6.dp.toPx(), y + 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            m += 2.0
        }
        // 纵向网格（每 6 小时）
        val stepHours = if (hoursSpan <= 24) 3.0 else 12.0
        var hh = 0.0
        while (hh <= hoursSpan + 0.01) {
            val t = startMs + (hh * 3600_000.0).toLong()
            val x = xOf(t)
            drawLine(p.chartGrid, Offset(x, top), Offset(x, top + h), 1f)
            text(Fmt.timeShort(t, zone), x, size.height - 5.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
            hh += stepHours
        }

        quakes.forEach { q ->
            if (q.timeMs < startMs) return@forEach
            val x = xOf(q.timeMs)
            val y = yOf(q.mag)
            val r = (1.6f + (q.mag.toFloat() * 0.55f)).dp.toPx()
            val c = magColor(q.mag)
            if (q.mag >= 5.0) {
                drawCircle(c.copy(alpha = 0.18f), r * 2.4f, Offset(x, y))
            }
            drawCircle(c, r, Offset(x, y))
        }

        // 现在时刻
        drawLine(p.lineStrong, Offset(left + w, top), Offset(left + w, top + h), 1f)
    }
}

// ------------------------------------------------------------------ 每日频次

@Composable
fun DailyActivityChart(
    days: List<Triple<Long, Int, Double>>,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (days.isEmpty()) return@Canvas
        val left = 28.dp.toPx()
        val bottom = 17.dp.toPx()
        val top = 10.dp.toPx()
        val right = 30.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val maxCount = max(3, days.maxOf { it.second })
        val maxMag = max(4.0, days.maxOf { it.third })
        val barW = w / days.size

        var tick = 0
        while (tick <= maxCount) {
            val y = top + h - (tick.toFloat() / maxCount) * h
            drawLine(p.chartGrid, Offset(left, y), Offset(left + w, y), 1f)
            text("$tick", left - 6.dp.toPx(), y + 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            tick += if (maxCount <= 6) 1 else maxCount / 3
        }

        days.forEachIndexed { i, (dayMs, count, _) ->
            val bh = if (maxCount == 0) 0f else (count.toFloat() / maxCount) * h
            val x = left + i * barW + barW * 0.24f
            val bw = barW * 0.52f
            drawRect(
                p.accent.copy(alpha = 0.55f),
                topLeft = Offset(x, top + h - bh),
                size = Size(bw, bh)
            )
            if (days.size <= 16 || i % 3 == 0) {
                text(Fmt.date(dayMs), left + i * barW + barW / 2, size.height - 5.dp.toPx(), p.textDim, 8.6.dp.toPx(), Paint.Align.CENTER)
            }
        }

        // 最大震级折线
        val path = Path()
        days.forEachIndexed { i, (_, _, mag) ->
            val x = left + i * barW + barW / 2
            val y = top + h - (mag / maxMag).toFloat() * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, p.amber, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        days.forEachIndexed { i, (_, _, mag) ->
            val x = left + i * barW + barW / 2
            val y = top + h - (mag / maxMag).toFloat() * h
            drawCircle(p.amber, 2.dp.toPx(), Offset(x, y))
        }
        // 右轴刻度
        var mi = 0.0
        while (mi <= maxMag + 0.01) {
            val y = top + h - (mi / maxMag).toFloat() * h
            text("%.0f".format(mi), size.width - 4.dp.toPx(), y + 3.dp.toPx(), p.amber.copy(alpha = 0.8f), 9.dp.toPx(), Paint.Align.RIGHT)
            mi += if (maxMag <= 6) 2.0 else 2.0
        }
        drawLine(p.line, Offset(left + w, top), Offset(left + w, top + h), 1f)
    }
}

// ------------------------------------------------------------------ 深度分布

@Composable
fun DepthHistogram(quakes: List<Quake>, modifier: Modifier = Modifier, height: Dp = 140.dp) {
    val p = LocalPalette.current
    val bins = listOf("0-10", "10-30", "30-70", "70-150", "150-300", ">300")
    val counts = IntArray(bins.size)
    quakes.forEach {
        when {
            it.depthKm < 10 -> counts[0]++
            it.depthKm < 30 -> counts[1]++
            it.depthKm < 70 -> counts[2]++
            it.depthKm < 150 -> counts[3]++
            it.depthKm < 300 -> counts[4]++
            else -> counts[5]++
        }
    }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val left = 54.dp.toPx()
        val right = 34.dp.toPx()
        val top = 6.dp.toPx()
        val bottom = 6.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val maxC = max(1, counts.max())
        val rowH = h / bins.size
        counts.forEachIndexed { i, c ->
            val y = top + i * rowH
            val bw = (c.toFloat() / maxC) * w
            text(bins[i], left - 6.dp.toPx(), y + rowH / 2 + 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            drawRect(
                p.accent.copy(alpha = 0.18f),
                topLeft = Offset(left, y + rowH * 0.18f),
                size = Size(w, rowH * 0.64f)
            )
            drawRect(
                p.accent.copy(alpha = 0.75f),
                topLeft = Offset(left, y + rowH * 0.18f),
                size = Size(bw, rowH * 0.64f)
            )
            text("$c", left + w + 6.dp.toPx(), y + rowH / 2 + 3.dp.toPx(), p.textDim, 9.dp.toPx())
        }
    }
}

// ------------------------------------------------------------------ G-R 关系

@Composable
fun GrChart(stats: RegionStats, modifier: Modifier = Modifier, height: Dp = 176.dp) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val left = 34.dp.toPx()
        val right = 12.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 20.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom

        val pts = stats.grCurve
        if (pts.isEmpty()) {
            text("样本不足，无法拟合", left, top + h / 2, p.textDim, 10.dp.toPx())
            return@Canvas
        }
        val mMin = pts.minOf { it.first } - 0.2
        val mMax = pts.maxOf { it.first } + 0.2
        val yMax = max(1.5, pts.maxOf { it.second })
        fun xOf(m: Double) = left + ((m - mMin) / (mMax - mMin)).toFloat() * w
        fun yOf(l: Double) = top + h - (l / yMax).toFloat() * h

        var g = 0.0
        while (g <= yMax + 0.01) {
            val y = yOf(g)
            drawLine(p.chartGrid, Offset(left, y), Offset(left + w, y), 1f)
            text("%.1f".format(g), left - 5.dp.toPx(), y + 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            g += 0.5
        }
        var mm = kotlin.math.ceil(mMin * 2) / 2
        while (mm <= mMax) {
            val x = xOf(mm)
            drawLine(p.chartGrid, Offset(x, top), Offset(x, top + h), 1f)
            text("%.1f".format(mm), x, size.height - 6.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
            mm += 0.5
        }
        text("log₁₀N", left - 4.dp.toPx(), top - 2.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)

        val fit = stats.fit
        if (fit != null) {
            val y1 = yOf(fit.a - fit.b * mMin)
            val y2 = yOf(fit.a - fit.b * mMax)
            drawLine(p.amber.copy(alpha = 0.9f), Offset(xOf(mMin), y1), Offset(xOf(mMax), y2), 1.6.dp.toPx())
        }
        pts.forEach { (m, l) ->
            drawCircle(p.accent, 2.8.dp.toPx(), Offset(xOf(m), yOf(l)))
            drawCircle(p.accent.copy(alpha = 0.2f), 6.dp.toPx(), Offset(xOf(m), yOf(l)))
        }
    }
}

// ------------------------------------------------------------------ 大森定律

@Composable
fun OmoriChart(f: AftershockForecast, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val left = 32.dp.toPx()
        val right = 12.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = 20.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val maxH = max(24.0, f.observed.maxOfOrNull { it.first } ?: 24.0)
        val maxC = max(1, f.observed.maxOfOrNull { it.second } ?: 1)

        fun xOf(hr: Double) = left + (hr / maxH).toFloat() * w
        fun yOf(c: Double) = top + h - (c / maxC).toFloat() * h

        var i = 0
        while (i <= maxC) {
            val y = yOf(i.toDouble())
            drawLine(p.chartGrid, Offset(left, y), Offset(left + w, y), 1f)
            text("$i", left - 5.dp.toPx(), y + 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            i += max(1, maxC / 4)
        }
        val binW = w / f.observed.size
        f.observed.forEachIndexed { idx, (_, c) ->
            val bh = (c.toFloat() / maxC) * h
            drawRect(p.accent.copy(alpha = 0.45f), Offset(left + idx * binW + binW * 0.2f, top + h - bh), Size(binW * 0.6f, bh))
        }
        val path = Path()
        var first = true
        f.predicted.forEach { pt ->
            if (pt.hours > maxH) return@forEach
            val x = xOf(pt.hours)
            val y = yOf(pt.ratePerHour)
            if (first) {
                path.moveTo(x, y); first = false
            } else path.lineTo(x, y)
        }
        drawPath(path, p.amber, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round))
        var hTick = 0
        while (hTick <= maxH) {
            val x = xOf(hTick.toDouble())
            text("${hTick}h", x, size.height - 5.dp.toPx(), p.textDim, 8.6.dp.toPx(), Paint.Align.CENTER)
            hTick += max(6, maxH.toInt() / 4)
        }
    }
}

// ------------------------------------------------------------------ 极坐标分布

@Composable
fun PolarPlot(
    quakes: List<Quake>,
    centerLat: Double?,
    centerLon: Double?,
    maxKm: Double,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val cx = size.width / 2
        val cy = size.height / 2
        val r = min(cx, cy) - 14.dp.toPx()
        drawCircle(p.line, r, Offset(cx, cy), style = Stroke(1f))
        listOf(0.33f, 0.66f).forEach {
            drawCircle(p.chartGrid, r * it, Offset(cx, cy), style = Stroke(1f))
        }
        drawLine(p.chartGrid, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
        drawLine(p.chartGrid, Offset(cx, cy - r), Offset(cx, cy + r), 1f)
        text("N", cx, cy - r - 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
        text("S", cx, cy + r + 10.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
        text("E", cx + r + 5.dp.toPx(), cy + 3.dp.toPx(), p.textDim, 9.dp.toPx())
        text("W", cx - r - 10.dp.toPx(), cy + 3.dp.toPx(), p.textDim, 9.dp.toPx())

        if (centerLat == null || centerLon == null) {
            text("未设置位置", cx, cy + 3.dp.toPx(), p.textDim, 10.dp.toPx(), Paint.Align.CENTER)
            return@Canvas
        }
        text("${maxKm.toInt()} km", cx + 4.dp.toPx(), cy - r + 12.dp.toPx(), p.textDim, 8.6.dp.toPx())
        quakes.forEach { q ->
            val d = Geo.distanceKm(centerLat, centerLon, q.lat, q.lon)
            if (d > maxKm) return@forEach
            val b = Math.toRadians(Geo.bearingDeg(centerLat, centerLon, q.lat, q.lon))
            val rr = (d / maxKm).toFloat() * r
            val x = cx + (sin(b) * rr).toFloat()
            val y = cy - (cos(b) * rr).toFloat()
            val rad = (1.8f + q.mag.toFloat() * 0.75f).dp.toPx()
            drawCircle(magColor(q.mag).copy(alpha = 0.85f), rad, Offset(x, y))
        }
        drawCircle(p.accent, 3.dp.toPx(), Offset(cx, cy))
        drawCircle(p.accent.copy(alpha = 0.2f), 9.dp.toPx(), Offset(cx, cy))
    }
}

// ------------------------------------------------------------------ 合成包络

@Composable
fun SyntheticTrace(
    arrival: Arrival,
    mag: Double,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val mid = size.height / 2
        val left = 8.dp.toPx()
        val right = 8.dp.toPx()
        val w = size.width - left - right
        val totalSec = max(arrival.tSSec * 2.6, 12.0)
        fun xOf(t: Double) = left + (t / totalSec).toFloat() * w

        drawLine(p.chartGrid, Offset(left, mid), Offset(left + w, mid), 1f)

        val path = Path()
        var t = 0.0
        val steps = 700
        var started = false
        repeat(steps) { i ->
            t = totalSec * i / steps
            val a = amplitudeAt(t, arrival, mag)
            val wave = sin(t * 9.7) * 0.55 + sin(t * 17.3 + 1.1) * 0.3 + sin(t * 4.1 + 2.2) * 0.2
            val y = mid - (a * wave).toFloat() * (size.height * 0.42f)
            val x = xOf(t)
            if (!started) {
                path.moveTo(x, y); started = true
            } else path.lineTo(x, y)
        }
        drawPath(path, p.accent.copy(alpha = 0.9f), style = Stroke(1.2.dp.toPx()))

        // P / S 标记
        val xp = xOf(arrival.tPSec)
        val xs = xOf(arrival.tSSec)
        drawLine(p.green.copy(alpha = 0.8f), Offset(xp, 4.dp.toPx()), Offset(xp, size.height - 4.dp.toPx()), 1f)
        drawLine(p.amber.copy(alpha = 0.9f), Offset(xs, 4.dp.toPx()), Offset(xs, size.height - 4.dp.toPx()), 1f)
        text("P", xp + 3.dp.toPx(), 10.dp.toPx(), p.green, 9.dp.toPx())
        text("S", xs + 3.dp.toPx(), 10.dp.toPx(), p.amber, 9.dp.toPx())
    }
}

private fun amplitudeAt(t: Double, arrival: Arrival, mag: Double): Double {
    val amp = 0.10 + (mag - 2.5).coerceIn(0.0, 5.0) * 0.08
    if (t < arrival.tPSec) return 0.012 * amp
    val dp = t - arrival.tPSec
    val ds = (t - arrival.tSSec).coerceAtLeast(0.0)
    val pEnv = amp * 0.35 * (1 - Math.exp(-dp * 2.0)) * Math.exp(-dp / 4.5)
    val sEnv = amp * (1 - Math.exp(-ds * 1.6)) * Math.exp(-ds / 9.0)
    return pEnv + sEnv
}

// ------------------------------------------------------------------ 仪表

@Composable
fun ActivityGauge(value: Double, level: String, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val stroke = 10.dp.toPx()
        val cx = size.width / 2
        val cy = size.height * 0.78f
        val r = min(cx, cy) - stroke
        val startAngle = 160f
        val sweep = 220f
        drawArc(
            color = p.surfaceHigher,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2, r * 2),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = p.accent,
            startAngle = startAngle,
            sweepAngle = sweep * (value / 100.0).toFloat(),
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2, r * 2),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
        text("%.0f".format(value), cx, cy - 4.dp.toPx(), p.text, 30.dp.toPx(), Paint.Align.CENTER)
        text(level, cx, cy + 14.dp.toPx(), p.textDim, 10.dp.toPx(), Paint.Align.CENTER)
        text("0", cx - r, cy + 14.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
        text("100", cx + r, cy + 14.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.CENTER)
    }
}