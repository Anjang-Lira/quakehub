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
import com.lira.quakehub.analysis.Arrival
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.Shindo
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val wavePaint = Paint().apply {
    isAntiAlias = true
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
}

private fun DrawScope.waveText(
    s: String,
    x: Float,
    y: Float,
    color: Color,
    sizePx: Float,
    align: Paint.Align = Paint.Align.LEFT
) {
    wavePaint.textSize = sizePx
    wavePaint.color = color.toArgb()
    wavePaint.textAlign = align
    drawContext.canvas.nativeCanvas.drawText(s, x, y, wavePaint)
}

/** 归一化包络：P 波弱、S 波强、coda 衰减；峰值取 S 波段 1.0 */
private fun envelope(t: Double, tp: Double, ts: Double): Double {
    var a = 0.0
    if (t >= tp) {
        val d = t - tp
        a += 0.22 * (1 - exp(-d * 2.6)) * exp(-d / 4.0)
    }
    if (t >= ts) {
        val d = t - ts
        a += (1 - exp(-d * 1.8)) * exp(-d / 13.0)
    }
    return a
}

private fun niceStep(raw: Double): Double {
    val c = doubleArrayOf(5.0, 10.0, 15.0, 20.0, 30.0, 60.0, 120.0, 180.0, 300.0, 600.0, 1200.0)
    var best = c[0]
    c.forEach { if (abs(it - raw) < abs(best - raw)) best = it }
    return best
}

private fun fmtDur(sec: Double): String = when {
    sec < 1.0 -> "0s"
    sec < 90.0 -> "${String.format(java.util.Locale.US, "%.0f", sec)}s"
    sec < 3600.0 -> "${String.format(java.util.Locale.US, "%.1f", sec / 60.0)}分"
    else -> "${String.format(java.util.Locale.US, "%.1f", sec / 3600.0)}时"
}

/**
 * 站台式实时波形窗：固定 90 秒时间窗，窗口右侧是「未来」。
 * - 发震瞬间：整窗都是未来，曲线是一条静线，右上角显示 P / S 还有多少秒到；
 * - 波到之后：P 标记、S 标记依次落入窗口，曲线随真实时间滚动；
 * - 振幅按你所在位置的推定 PGA 缩放，所以「波有多大」是看得出的。
 * 曲线本身为模型合成，不是台站实测数据。
 */
@Composable
fun Seismogram(
    originMs: Long,
    arrival: Arrival?,
    mag: Double,
    nowMs: Long,
    modifier: Modifier = Modifier,
    height: Dp = 66.dp,
    pgaGal: Double? = null,
    showAxis: Boolean = true
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val left = 6.dp.toPx()
        val right = 6.dp.toPx()
        val top = if (showAxis) 13.dp.toPx() else 5.dp.toPx()
        val bottom = if (showAxis) 13.dp.toPx() else 5.dp.toPx()
        val w = (size.width - left - right).coerceAtLeast(1f)
        val h = (size.height - top - bottom).coerceAtLeast(1f)
        val mid = top + h / 2f

        if (arrival == null) {
            drawRect(p.surfaceHigher.copy(alpha = 0.3f), Offset(left, top), Size(w, h))
            waveText("未设置位置 · 无法推算波到时", left + w / 2f, mid + 3.dp.toPx(), p.textDim, 10.dp.toPx(), Paint.Align.CENTER)
            return@Canvas
        }

        // 时间窗：近场看细节，远场压缩，但 P / S 两个标记始终留在窗口内
        val tp = arrival.tPSec
        val ts = arrival.tSSec
        val span = when {
            ts <= 90.0 -> max(ts * 1.9, 40.0)
            ts <= 300.0 -> ts * 1.45
            else -> ts * 1.28
        }
        val elapsed = ((nowMs - originMs) / 1000.0).coerceAtLeast(0.0)
        val play = elapsed.coerceAtMost(span)
        fun xOf(t: Double) = left + (t / span).toFloat().coerceIn(0f, 1f) * w

        drawRect(p.surfaceHigher.copy(alpha = 0.32f), Offset(left, top), Size(w, h))
        var g = 1
        while (g < 3) {
            val gy = top + h * g / 3f
            drawLine(p.chartGrid.copy(alpha = 0.30f), Offset(left, gy), Offset(left + w, gy), 1f)
            g++
        }
        drawLine(p.chartGrid, Offset(left, mid), Offset(left + w, mid), 1f)

        // 已走过的区域淡淡压暗，突出「正在发生」
        val playX = xOf(play)
        drawRect(p.surface.copy(alpha = 0.26f), Offset(playX, top), Size(left + w - playX, h))

        // 振幅：按推定 PGA 缩放（10 gal≈0.25，1000 gal≈0.95）
        val amp = pgaGal?.let { (0.22 + 0.16 * log10(it.coerceAtLeast(1.0))).coerceIn(0.20, 1.0) } ?: 0.55

        var maxPt = 1e-6
        val steps = 640
        for (i in 0..steps) {
            val t = span * i / steps
            maxPt = max(maxPt, envelope(t, tp, ts))
        }
        val path = Path()
        for (i in 0..steps) {
            val t = span * i / steps
            val env = (envelope(t, tp, ts) / maxPt).coerceAtMost(1.0)
            val carrier = sin(t * 8.9) * 0.58 + sin(t * 14.7 + 1.1) * 0.26 +
                sin(t * 23.3 + 2.4) * 0.10 + sin(t * 3.7) * 0.12
            val y = mid - (env * carrier * amp * h * 0.46).toFloat()
            val x = xOf(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, p.accent.copy(alpha = 0.95f), style = Stroke(1.1.dp.toPx(), cap = StrokeCap.Round))

        fun marker(sec: Double, color: Color, tag: String) {
            if (sec < 0.0 || sec > span) return
            val x = xOf(sec)
            drawLine(color, Offset(x, top), Offset(x, top + h), 1.2.dp.toPx())
            waveText(tag, x + 2.dp.toPx(), top - 3.dp.toPx(), color, 9.dp.toPx())
        }
        marker(tp, Shindo.C2, "P")
        marker(ts, Shindo.C5U, "S")

        drawLine(p.text.copy(alpha = 0.6f), Offset(playX, top), Offset(playX, top + h), 1f)
        drawCircle(p.text, 2.dp.toPx(), Offset(playX, top + h))

        if (showAxis) {
            waveText("推定波形 · 非实测台站", left + 2.dp.toPx(), top - 3.dp.toPx(), p.textDim.copy(alpha = 0.85f), 9.dp.toPx())
            val tag = when {
                elapsed < tp -> "P ${fmtDur(tp - elapsed)} 后 · S ${fmtDur(ts - elapsed)} 后"
                elapsed < ts -> "P 已到 · S ${fmtDur(ts - elapsed)} 后"
                else -> "S 已到 ${fmtDur(elapsed - ts)}"
            }
            waveText(tag, left + w - 2.dp.toPx(), top - 3.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
            val stepSec = niceStep(span / 4.0)
            var tk = stepSec
            while (tk < span - stepSec * 0.25) {
                val x = xOf(tk)
                val lab = if (tk >= 60 && tk % 60.0 < 1e-6) "${(tk / 60).toInt()}m" else "${tk.toInt()}s"
                waveText(lab, x, top + h + 10.dp.toPx(), p.textDim.copy(alpha = 0.55f), 8.dp.toPx(), Paint.Align.CENTER)
                drawLine(p.textDim.copy(alpha = 0.3f), Offset(x, top + h), Offset(x, top + h + 3.dp.toPx()), 1f)
                tk += stepSec
            }
        }
    }
}

/** 极窄的 P/S 进度条，用于侧栏卡片 */
@Composable
fun WaveMiniBar(
    arrival: Arrival?,
    originMs: Long,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        if (arrival == null) return@Canvas
        val span = max(arrival.tSSec * 1.35, 20.0)
        val elapsed = ((nowMs - originMs) / 1000.0).coerceIn(0.0, span)
        drawRect(p.surfaceHigher, Offset(0f, 0f), Size(size.width, size.height))
        val xp = (min(arrival.tPSec, span) / span).toFloat() * size.width
        val xs = (min(arrival.tSSec, span) / span).toFloat() * size.width
        drawRect(Shindo.C2.copy(alpha = 0.55f), Offset(0f, 0f), Size(xp, size.height))
        drawRect(Shindo.C5U.copy(alpha = 0.60f), Offset(xp, 0f), Size(xs - xp, size.height))
        drawRect(p.text.copy(alpha = 0.45f), Offset(xs, 0f), Size(size.width - xs, size.height))
        val px = (elapsed / span).toFloat() * size.width
        drawLine(p.text, Offset(px, 0f), Offset(px, size.height), 1.6.dp.toPx())
    }
}