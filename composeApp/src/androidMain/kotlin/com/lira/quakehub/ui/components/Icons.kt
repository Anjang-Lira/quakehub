package com.lira.quakehub.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class QI { Pulse, Clock, Analytics, Sliders, Refresh, Search, Close, Pin, Download, Back, Chevron, Warning, Dot, Scan, Export, Trash, Check, Globe, Plus, Minus, Target }

@Composable
fun QIcon(
    icon: QI,
    color: Color,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = size.toPx() / 24f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        val sw = 1.9f * s
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        when (icon) {
            QI.Pulse -> {
                val path = Path().apply {
                    moveTo(2f * s, 12 * s)
                    lineTo(6f * s, 12 * s)
                    lineTo(8f * s, 7 * s)
                    lineTo(11f * s, 17 * s)
                    lineTo(14f * s, 4.5f * s)
                    lineTo(17f * s, 19 * s)
                    lineTo(19f * s, 12 * s)
                    lineTo(22f * s, 12 * s)
                }
                drawPath(path, color, style = stroke)
            }
            QI.Clock -> {
                drawCircle(color, radius = 8.4f * s, center = p(12f, 12f), style = Stroke(sw))
                drawLine(color, p(12f, 7f), p(12f, 12.4f), sw, StrokeCap.Round)
                drawLine(color, p(12f, 12.4f), p(15.8f, 14.2f), sw, StrokeCap.Round)
            }
            QI.Analytics -> {
                drawLine(color, p(5f, 19f), p(5f, 13f), 2.4f * s, StrokeCap.Round)
                drawLine(color, p(11f, 19f), p(11f, 9f), 2.4f * s, StrokeCap.Round)
                drawLine(color, p(17f, 19f), p(17f, 5f), 2.4f * s, StrokeCap.Round)
                drawLine(color, p(3f, 21f), p(21f, 21f), 1.2f * s, StrokeCap.Round)
            }
            QI.Sliders -> {
                drawLine(color, p(3f, 8f), p(21f, 8f), 1.7f * s, StrokeCap.Round)
                drawLine(color, p(3f, 16f), p(21f, 16f), 1.7f * s, StrokeCap.Round)
                drawCircle(color, radius = 2.6f * s, center = p(9f, 8f))
                drawCircle(color, radius = 2.6f * s, center = p(15f, 16f))
            }
            QI.Refresh -> {
                drawArc(
                    color = color,
                    startAngle = -60f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = p(4f, 4f),
                    size = Size(16 * s, 16 * s),
                    style = Stroke(sw, cap = StrokeCap.Round)
                )
                val head = Path().apply {
                    moveTo(17.4f * s, 3.4f * s)
                    lineTo(19.6f * s, 7.4f * s)
                    lineTo(15.2f * s, 7.6f * s)
                }
                drawPath(head, color)
            }
            QI.Search -> {
                drawCircle(color, radius = 6f * s, center = p(10.5f, 10.5f), style = Stroke(sw))
                drawLine(color, p(15.2f, 15.2f), p(20.5f, 20.5f), sw, StrokeCap.Round)
            }
            QI.Close -> {
                drawLine(color, p(6f, 6f), p(18f, 18f), sw, StrokeCap.Round)
                drawLine(color, p(18f, 6f), p(6f, 18f), sw, StrokeCap.Round)
            }
            QI.Pin -> {
                drawCircle(color, radius = 4.2f * s, center = p(12f, 9f), style = Stroke(sw))
                val path = Path().apply {
                    moveTo(8.4f * s, 11.4f * s)
                    lineTo(12f * s, 21f * s)
                    lineTo(15.6f * s, 11.4f * s)
                }
                drawPath(path, color, style = stroke)
            }
            QI.Download -> {
                drawLine(color, p(12f, 3.5f), p(12f, 15f), sw, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(7.6f * s, 10.8f * s)
                    lineTo(12f * s, 15.4f * s)
                    lineTo(16.4f * s, 10.8f * s)
                }
                drawPath(head, color, style = stroke)
                drawLine(color, p(4.5f, 19.5f), p(19.5f, 19.5f), sw, StrokeCap.Round)
            }
            QI.Back -> {
                drawLine(color, p(15f, 5f), p(8f, 12f), sw, StrokeCap.Round)
                drawLine(color, p(8f, 12f), p(15f, 19f), sw, StrokeCap.Round)
            }
            QI.Chevron -> {
                drawLine(color, p(9.5f, 6f), p(15f, 12f), sw, StrokeCap.Round)
                drawLine(color, p(15f, 12f), p(9.5f, 18f), sw, StrokeCap.Round)
            }
            QI.Warning -> {
                val path = Path().apply {
                    moveTo(12f * s, 3.6f * s)
                    lineTo(21.4f * s, 20.2f * s)
                    lineTo(2.6f * s, 20.2f * s)
                    close()
                }
                drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round))
                drawLine(color, p(12f, 9.6f), p(12f, 14.4f), 1.8f * s, StrokeCap.Round)
                drawCircle(color, radius = 1.1f * s, center = p(12f, 17.4f))
            }
            QI.Dot -> drawCircle(color, radius = 3.6f * s, center = p(12f, 12f))
            QI.Scan -> {
                drawCircle(color, radius = 3f * s, center = p(12f, 12f), style = Stroke(sw))
                drawCircle(color, radius = 7.6f * s, center = p(12f, 12f), style = Stroke(sw * 0.7f))
                drawLine(color, p(12f, 1.6f), p(12f, 5.4f), sw, StrokeCap.Round)
                drawLine(color, p(12f, 18.6f), p(12f, 22.4f), sw, StrokeCap.Round)
                drawLine(color, p(1.6f, 12f), p(5.4f, 12f), sw, StrokeCap.Round)
                drawLine(color, p(18.6f, 12f), p(22.4f, 12f), sw, StrokeCap.Round)
            }
            QI.Export -> {
                drawLine(color, p(12f, 15f), p(12f, 3.6f), sw, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(7.8f * s, 8f * s)
                    lineTo(12f * s, 3.6f * s)
                    lineTo(16.2f * s, 8f * s)
                }
                drawPath(head, color, style = stroke)
                drawLine(color, p(4.5f, 20f), p(19.5f, 20f), sw, StrokeCap.Round)
            }
            QI.Trash -> {
                drawLine(color, p(4.5f, 6.5f), p(19.5f, 6.5f), sw, StrokeCap.Round)
                drawRect(color, topLeft = p(6.5f, 6.5f), size = Size(11 * s, 14 * s), style = Stroke(sw))
                drawLine(color, p(9.5f, 3.6f), p(14.5f, 3.6f), sw, StrokeCap.Round)
                drawLine(color, p(10f, 10f), p(10f, 17f), 1.4f * s, StrokeCap.Round)
                drawLine(color, p(14f, 10f), p(14f, 17f), 1.4f * s, StrokeCap.Round)
            }
            QI.Globe -> {
                drawCircle(color, radius = 8.6f * s, center = p(12f, 12f), style = Stroke(sw))
                drawLine(color, p(3.4f, 12f), p(20.6f, 12f), 1.5f * s, StrokeCap.Round)
                drawOval(
                    color,
                    topLeft = p(7.4f, 3.4f),
                    size = Size(9.2f * s, 17.2f * s),
                    style = Stroke(1.5f * s)
                )
                drawLine(color, p(5.2f, 6.6f), p(18.8f, 6.6f), 1.2f * s, StrokeCap.Round)
                drawLine(color, p(5.2f, 17.4f), p(18.8f, 17.4f), 1.2f * s, StrokeCap.Round)
            }
            QI.Plus -> {
                drawLine(color, p(12f, 5f), p(12f, 19f), sw, StrokeCap.Round)
                drawLine(color, p(5f, 12f), p(19f, 12f), sw, StrokeCap.Round)
            }
            QI.Minus -> drawLine(color, p(5f, 12f), p(19f, 12f), sw, StrokeCap.Round)
            QI.Target -> {
                drawCircle(color, radius = 7.4f * s, center = p(12f, 12f), style = Stroke(sw))
                drawCircle(color, radius = 2.4f * s, center = p(12f, 12f))
                drawLine(color, p(12f, 2.2f), p(12f, 6.4f), 1.5f * s, StrokeCap.Round)
                drawLine(color, p(12f, 17.6f), p(12f, 21.8f), 1.5f * s, StrokeCap.Round)
                drawLine(color, p(2.2f, 12f), p(6.4f, 12f), 1.5f * s, StrokeCap.Round)
                drawLine(color, p(17.6f, 12f), p(21.8f, 12f), 1.5f * s, StrokeCap.Round)
            }
            QI.Check -> {
                drawLine(color, p(5f, 12.5f), p(10f, 17.5f), sw, StrokeCap.Round)
                drawLine(color, p(10f, 17.5f), p(19f, 6.5f), sw, StrokeCap.Round)
            }
        }
    }
}
