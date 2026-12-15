package com.lira.quakehub.map

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.Shindo
import com.lira.quakehub.ui.magColor
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** 缩放上下限：1× 为整幅世界刚好铺满，8× 为最深（再放大就只剩色块没有地物） */
object MapZoom {
    const val MIN = 1f
    const val MAX = 8f
}

class MapCamera(zoom: Float = 1f, cx: Float = 0.78f, cy: Float = 0.47f) {
    var zoom by mutableFloatStateOf(zoom)
    var cx by mutableFloatStateOf(cx)
    var cy by mutableFloatStateOf(cy)

    /** 最近一次绘制/手势时的视口（dp→px 后的像素尺寸），用于把镜头锁在世界内 */
    var vpW: Float = 0f
    var vpH: Float = 0f

    /**
     * 把镜头中心夹进「世界始终铺满视口」的范围内。
     * 1× 时如果世界宽度刚好等于视口宽度，横轴就完全钉死——不会出现无限卷轴。
     */
    fun clamp() {
        if (vpW <= 1f || vpH <= 1f) return
        val s = max(vpW / WorldMapLoader.WORLD_W, vpH / WorldMapLoader.WORLD_H) * zoom
        val halfH = (vpH / 2f) / (WorldMapLoader.WORLD_H * s)
        // 横向不设边界：经度方向是无缝环绕的，可以一直往东/往西拖
        cy = cy.coerceIn(halfH.coerceAtMost(0.5f), (1f - halfH).coerceAtLeast(0.5f))
        cx -= floor(cx)
    }

    /** 平滑移镜：最短经度路径 + smoothstep，避免跨 180° 时横穿全球 */
    suspend fun animateTo(lat: Double, lon: Double, z: Float, durationMs: Long = 620L) {
        val startCx = cx
        val startCy = cy
        val startZ = zoom
        var targetCx = (((lon + 180.0) / 360.0)).toFloat()
        // 环绕世界里只走最短经度差
        while (targetCx - startCx > 0.5f) targetCx -= 1f
        while (startCx - targetCx > 0.5f) targetCx += 1f
        val targetCy = (((90.0 - lat) / 180.0)).toFloat()
        val tz = z.coerceIn(MapZoom.MIN, MapZoom.MAX)
        val steps = 20
        repeat(steps) { i ->
            delay(durationMs / steps)
            val t = (i + 1).toFloat() / steps
            val e = t * t * (3f - 2f * t)
            cx = startCx + (targetCx - startCx) * e
            cy = (startCy + (targetCy - startCy) * e).coerceIn(0f, 1f)
            zoom = startZ + (tz - startZ) * e
            clamp()
        }
    }

    fun centerOn(lat: Double, lon: Double, z: Float) {
        cx = (((lon + 180.0) / 360.0)).toFloat().coerceIn(0f, 1f)
        cy = (((90.0 - lat) / 180.0)).toFloat().coerceIn(0f, 1f)
        zoom = z.coerceIn(MapZoom.MIN, MapZoom.MAX)
        clamp()
    }
}

private val mapPaint = Paint().apply {
    isAntiAlias = true
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
}

private fun DrawScope.mapText(
    s: String,
    x: Float,
    y: Float,
    color: Color,
    sizePx: Float,
    align: Paint.Align = Paint.Align.LEFT
) {
    mapPaint.textSize = sizePx
    mapPaint.color = color.toArgb()
    mapPaint.textAlign = align
    drawContext.canvas.nativeCanvas.drawText(s, x, y, mapPaint)
}

@Composable
fun WorldMap(
    data: WorldMapData,
    quakes: List<Quake>,
    selectedUid: String?,
    homeLat: Double?,
    homeLon: Double?,
    showBorders: Boolean,
    showGrid: Boolean,
    showCities: Boolean,
    camera: MapCamera,
    modifier: Modifier = Modifier,
    insetRightPx: Float = 0f,
    insetLeftPx: Float = 0f,
    insetBottomPx: Float = 0f,
    fadeNowMs: Long = 0L,
    fadeWindowMs: Long = 0L,
    intensityCells: List<ICell> = emptyList(),
    cellDeg: Double = IntensityField.CELL_DEG,
    pulseUid: String? = null,
    waveQuake: Quake? = null,
    nowMs: Long = 0L,
    onUserPan: () -> Unit = {},
    onTapEvent: (Quake?) -> Unit
) {
    val p = LocalPalette.current

    Canvas(
        modifier
            .fillMaxSize()
            .pointerInput(quakes, insetRightPx, insetLeftPx, insetBottomPx) {
                detectTapGestures { tap ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    camera.vpW = w
                    camera.vpH = h
                    val s = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * camera.zoom
                    val cxw = camera.cx * WorldMapLoader.WORLD_W
                    val cyw = camera.cy * WorldMapLoader.WORLD_H
                    val sh = mapShift(w, h, s, insetRightPx, insetBottomPx, insetLeftPx)
                    var best: Quake? = null
                    var bestDist = 34f
                    quakes.forEach { q ->
                        val (wx, wy) = WorldMapLoader.project(q.lat, q.lon)
                        val baseX = (wx - cxw) * s + w / 2f + sh.x
                        val sy = (wy - cyw) * s + h / 2f + sh.y
                        listOf(
                            baseX - WorldMapLoader.WORLD_W * s,
                            baseX,
                            baseX + WorldMapLoader.WORLD_W * s
                        ).forEach { sx ->
                            val d = kotlin.math.hypot(sx - tap.x, sy - tap.y)
                            if (d < bestDist) {
                                bestDist = d
                                best = q
                            }
                        }
                    }
                    onTapEvent(best)
                }
            }
            .pointerInput(insetRightPx, insetLeftPx, insetBottomPx) {
                detectTransformGestures { centroid, pan, zoomChange, _ ->
                    if (pan != Offset.Zero || zoomChange != 1f) onUserPan()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    camera.vpW = w
                    camera.vpH = h
                    val sOld = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * camera.zoom
                    val cxwOld = camera.cx * WorldMapLoader.WORLD_W
                    val cywOld = camera.cy * WorldMapLoader.WORLD_H
                    val shOld = mapShift(w, h, sOld, insetRightPx, insetBottomPx, insetLeftPx)
                    val wxUnder = cxwOld + (centroid.x - w / 2f - shOld.x) / sOld
                    val wyUnder = cywOld + (centroid.y - h / 2f - shOld.y) / sOld
                    val newZoom = (camera.zoom * zoomChange).coerceIn(MapZoom.MIN, MapZoom.MAX)
                    val sNew = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * newZoom
                    camera.zoom = newZoom
                    val shNew = mapShift(w, h, sNew, insetRightPx, insetBottomPx, insetLeftPx)
                    camera.cx = (wxUnder - (centroid.x - w / 2f - shNew.x) / sNew - pan.x / sNew) / WorldMapLoader.WORLD_W
                    camera.cy = ((wyUnder - (centroid.y - h / 2f - shNew.y) / sNew - pan.y / sNew) / WorldMapLoader.WORLD_H)
                        .coerceIn(0f, 1f)
                    camera.clamp()
                }
            }
            // 鼠标滚轮缩放（ChromeOS / 桌面窗口里的触控板与滚轮都走 Scroll 事件）
            .pointerInput(insetRightPx, insetLeftPx, insetBottomPx) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val change = event.changes.firstOrNull() ?: continue
                        val dy = change.scrollDelta.y
                        if (dy == 0f) continue
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        camera.vpW = w
                        camera.vpH = h
                        val sOld = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * camera.zoom
                        val cxwOld = camera.cx * WorldMapLoader.WORLD_W
                        val cywOld = camera.cy * WorldMapLoader.WORLD_H
                        val shOld = mapShift(w, h, sOld, insetRightPx, insetBottomPx, insetLeftPx)
                        val wxUnder = cxwOld + (change.position.x - w / 2f - shOld.x) / sOld
                        val wyUnder = cywOld + (change.position.y - h / 2f - shOld.y) / sOld
                        val factor = if (dy > 0f) 0.84f else 1.19f
                        camera.zoom = (camera.zoom * factor).coerceIn(MapZoom.MIN, MapZoom.MAX)
                        val sNew = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * camera.zoom
                        val shNew = mapShift(w, h, sNew, insetRightPx, insetBottomPx, insetLeftPx)
                        camera.cx = (wxUnder - (change.position.x - w / 2f - shNew.x) / sNew) / WorldMapLoader.WORLD_W
                        camera.cy = ((wyUnder - (change.position.y - h / 2f - shNew.y) / sNew) / WorldMapLoader.WORLD_H)
                            .coerceIn(0f, 1f)
                        camera.clamp()
                        onUserPan()
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        camera.vpW = w
        camera.vpH = h
        val s = max(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H) * camera.zoom
        val cxw = camera.cx * WorldMapLoader.WORLD_W
        val cyw = camera.cy * WorldMapLoader.WORLD_H
        val sh = mapShift(w, h, s, insetRightPx, insetBottomPx, insetLeftPx)
        fun sx(wx: Float) = (wx - cxw) * s + w / 2f + sh.x
        fun sy(wy: Float) = (wy - cyw) * s + h / 2f + sh.y

        drawRect(p.mapOcean)

        clipRect(0f, 0f, w, h) {
            // 经度环绕：同一份底图横向复制三份，拖到哪儿都接得上
            for (k in -1..1) {
                val left = w / 2f - cxw * s + sh.x + k * WorldMapLoader.WORLD_W * s
                if (left > w || left + WorldMapLoader.WORLD_W * s < 0f) continue
                withTransform({
                    translate(left, h / 2f - cyw * s + sh.y)
                    scale(s, s, pivot = Offset.Zero)
                }) {
                    drawPath(data.landPath, p.mapLand)
                    // 受灾地区矢量着色：只在陆地上铺色（clipPath 到陆地轮廓），
                    // 分级取 JMA 震度色阶的实色，低震度先画、高震度压在上面，形成等震线色块
                    if (intensityCells.isNotEmpty()) {
                        clipPath(data.landPath) {
                            intensityCells.forEach { c ->
                                val (wx, wy) = WorldMapLoader.project(c.lat, c.lon)
                                val dLon = cellDeg / cos(Math.toRadians(c.lat)).coerceAtLeast(0.18)
                                val cw = (dLon / 360.0 * WorldMapLoader.WORLD_W).toFloat()
                                val chh = (cellDeg / 180.0 * WorldMapLoader.WORLD_H).toFloat()
                                drawRect(
                                    Shindo.colorFor(c.shindo).copy(alpha = if (c.shindo < 2.5) 0.42f else 0.68f),
                                    topLeft = Offset(wx - cw / 2f, wy - chh / 2f),
                                    size = Size(cw * 1.06f, chh * 1.06f)
                                )
                            }
                        }
                    }
                    drawPath(data.coastPath, p.mapCoast, style = Stroke(1.1f / s, cap = StrokeCap.Round))
                    if (showBorders) {
                        drawPath(data.borderPath, p.mapBorder, style = Stroke(0.8f / s))
                    }
                }
            }
        }

        // 经纬网
        if (showGrid) {
            val labelStep = if (camera.zoom >= 3f) 15 else 30
            var lon = -180
            while (lon <= 180) {
                val baseX = sx(((lon + 180) / 360f) * WorldMapLoader.WORLD_W)
                for (k in -1..1) {
                val x = baseX + k * WorldMapLoader.WORLD_W * s
                if (x in 0f..w) {
                    drawLine(
                        if (lon == 0) p.lineStrong.copy(alpha = 0.45f) else p.mapGrid,
                        Offset(x, 0f),
                        Offset(x, h),
                        1f
                    )
                    if (lon % 60 == 0) {
                        val label = if (lon == 0) "0°" else if (lon > 0) "${lon}°E" else "${-lon}°W"
                        mapText(label, x + 3f, h - 6f, p.textDim.copy(alpha = 0.7f), 9.dp.toPx())
                    }
                }
                }
                lon += labelStep
            }
            var lat = -60
            while (lat <= 75) {
                val y = sy(((90 - lat) / 180f) * WorldMapLoader.WORLD_H)
                if (y in 0f..h) {
                    drawLine(
                        if (lat == 0) p.lineStrong.copy(alpha = 0.45f) else p.mapGrid,
                        Offset(0f, y),
                        Offset(w, y),
                        1f
                    )
                    val label = if (lat == 0) "0°" else if (lat > 0) "${lat}°N" else "${-lat}°S"
                    mapText(label, 4f, y - 3f, p.textDim.copy(alpha = 0.7f), 9.dp.toPx())
                }
                lat += labelStep
            }
        }

        // 参考城市
        if (showCities && camera.zoom >= 1.6f) {
            REF_CITIES.forEach { c ->
                val (wx, wy) = WorldMapLoader.project(c.lat, c.lon)
                val baseX = sx(wx)
                val x = listOf(baseX, baseX - WorldMapLoader.WORLD_W * s, baseX + WorldMapLoader.WORLD_W * s)
                    .firstOrNull { it > -40 && it < w + 40 } ?: return@forEach
                val y = sy(wy)
                if (y < -20 || y > h + 20) return@forEach
                drawCircle(p.textDim.copy(alpha = 0.55f), 1.6.dp.toPx(), Offset(x, y))
                mapText(c.name, x + 4.dp.toPx(), y - 3.dp.toPx(), p.textDim.copy(alpha = 0.8f), 9.dp.toPx())
            }
        }

        // P 波 / S 波面：以震中为圆心随走时扩张的两道圆（半径 = 走时 × 波速）
        if (waveQuake != null) {
            val elapsed = (nowMs - waveQuake.timeMs) / 1000.0
            if (elapsed > 0.0) {
                val (wx0, wy0) = WorldMapLoader.project(waveQuake.lat, waveQuake.lon)
                val baseX0 = sx(wx0)
                val y0 = sy(wy0)
                val x0 = listOf(baseX0, baseX0 - WorldMapLoader.WORLD_W * s, baseX0 + WorldMapLoader.WORLD_W * s)
                    .firstOrNull { it > -4000f && it < w + 4000f } ?: baseX0
                fun ring(vp: Double, color: Color, tag: String) {
                    val rKm = elapsed * vp
                    // 波面只活一段：越远越淡，超过 6000 km 或 15 分钟就自己消失
                    if (rKm < 6.0 || rKm > 6000.0) return
                    val byRadius = (1.0 - rKm / 6000.0).coerceIn(0.0, 1.0)
                    val byAge = (1.0 - elapsed / 900.0).coerceIn(0.0, 1.0)
                    val a = (byRadius * byAge * 0.62).toFloat()
                    if (a < 0.02f) return
                    // 屏幕正圆：按震中所在纬度的 km/像素换算（波面在 EEW 图里就是同心圆）
                    val r = (rKm / 111.32 / 180.0 * WorldMapLoader.WORLD_H * s).toFloat()
                    drawCircle(color.copy(alpha = a * 0.06f), r, Offset(x0, y0))
                    drawCircle(
                        color.copy(alpha = a),
                        r,
                        Offset(x0, y0),
                        style = Stroke((1.8f * (0.45f + a)).dp.toPx())
                    )
                    if (a > 0.10f) {
                        // 波面标签挂在 45° 方向的圆上，避免和震中标签打架
                        val lx = (x0 + r * 0.707f).coerceIn(8.dp.toPx(), w - 24.dp.toPx())
                        val ly = (y0 - r * 0.707f).coerceIn(14.dp.toPx(), h - 8.dp.toPx())
                        mapText(tag, lx, ly, color.copy(alpha = (a + 0.25f).coerceAtMost(0.95f)), 10.dp.toPx())
                    }
                }
                ring(TravelTime.VP, Shindo.C2, "P")
                ring(TravelTime.VS, Shindo.C5U, "S")
            }
        }

        // 震中（经度环绕：同一震点可能同时出现在左右两份底图上）
        for (q in quakes) {
            val (wx, wy) = WorldMapLoader.project(q.lat, q.lon)
            val baseX = sx(wx)
            val y = sy(wy)
            if (y < -30f || y > h + 30f) continue
            val xCandidates = listOf(
                baseX - WorldMapLoader.WORLD_W * s,
                baseX,
                baseX + WorldMapLoader.WORLD_W * s
            ).filter { it > -30f && it < w + 30f }
            if (xCandidates.isEmpty()) continue
            for (x in xCandidates) {
            // 回放：越靠近时间游标的越亮，扫过的痕迹渐隐
            val fade = if (fadeWindowMs > 0L) {
                val age = (fadeNowMs - q.timeMs).coerceAtLeast(0L).toFloat()
                (1f - age / fadeWindowMs.toFloat() * 0.6f).coerceIn(0.4f, 1f)
            } else 1f
            val c = magColor(q.mag)
            val r = (2.0f + q.mag.toFloat() * 0.95f).dp.toPx().coerceIn(2.4f, 15.dp.toPx())
            // 震源符号：地震台网惯例的「叉」（✕），不是圆点
            val arm = (r * 1.15f).coerceAtLeast(4.2.dp.toPx())
            val stroke = (1.1f + q.mag.toFloat() * 0.16f).dp.toPx().coerceIn(1.1.dp.toPx(), 3.0.dp.toPx())
            if (q.mag >= 5.0) {
                drawCircle(c.copy(alpha = 0.10f * fade), arm * 2.3f, Offset(x, y))
            }
            drawLine(
                c.copy(alpha = fade), Offset(x - arm, y - arm), Offset(x + arm, y + arm),
                stroke, cap = StrokeCap.Round
            )
            drawLine(
                c.copy(alpha = fade), Offset(x - arm, y + arm), Offset(x + arm, y - arm),
                stroke, cap = StrokeCap.Round
            )
            drawCircle(c.copy(alpha = fade), 1.1.dp.toPx(), Offset(x, y))
            // 新到达事件：扩散脉冲环，提示「这里刚刚动了」
            if (pulseUid != null && q.uid == pulseUid) {
                val age = (nowMs - q.timeMs).coerceIn(0L, 12_000L).toFloat()
                val t = age / 12_000f
                if (t < 1f) {
                    drawCircle(
                        c.copy(alpha = (1f - t) * 0.45f),
                        arm + t * 30.dp.toPx(),
                        Offset(x, y),
                        style = Stroke(1.6.dp.toPx())
                    )
                    drawCircle(
                        c.copy(alpha = (1f - t) * 0.30f),
                        arm + ((t + 0.28f) % 1f) * 30.dp.toPx(),
                        Offset(x, y),
                        style = Stroke(1.2.dp.toPx())
                    )
                }
            }
            if (q.uid == selectedUid) {
                drawCircle(c, arm + 7.dp.toPx(), Offset(x, y), style = Stroke(1.4.dp.toPx()))
                val tick = 5.dp.toPx()
                listOf(
                    Offset(x - arm - 10.dp.toPx(), y), Offset(x + arm + 10.dp.toPx(), y),
                    Offset(x, y - arm - 10.dp.toPx()), Offset(x, y + arm + 10.dp.toPx())
                ).forEach { t ->
                    drawLine(c.copy(alpha = 0.7f), Offset(x, y), t, 1f)
                }
                val label = "M%.1f  %s".format(q.mag, q.place.take(16))
                mapPaint.textSize = 10.dp.toPx()
                val tw = mapPaint.measureText(label)
                val bx = (x + arm + 8.dp.toPx()).coerceAtMost(w - tw - 8.dp.toPx())
                val by = (y - 18.dp.toPx()).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    p.surface.copy(alpha = 0.92f),
                    topLeft = Offset(bx, by),
                    size = Size(tw + 10.dp.toPx(), 16.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                drawRect(p.line, topLeft = Offset(bx, by), size = Size(tw + 10.dp.toPx(), 16.dp.toPx()), style = Stroke(1f))
                mapText(label, bx + 5.dp.toPx(), by + 12.dp.toPx(), p.text, 10.dp.toPx())
            } else {
                // 有实测震度/烈度的区域（日本 JMA、中国 CENC）直接在震中旁标数字
                intensityText(q)?.let { txt ->
                    if (camera.zoom >= 1.7f || q.mag >= 6.0) {
                        val fs = 9.5.dp.toPx()
                        mapPaint.textSize = fs
                        val tw = mapPaint.measureText(txt)
                        val px = x + arm + 3.dp.toPx()
                        val py = y - arm - 14.dp.toPx()
                        drawRoundRect(
                            p.surface.copy(alpha = 0.88f * fade),
                            topLeft = Offset(px, py),
                            size = Size(tw + 8.dp.toPx(), 14.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx())
                        )
                        drawRoundRect(
                            p.amber.copy(alpha = 0.55f * fade),
                            topLeft = Offset(px, py),
                            size = Size(tw + 8.dp.toPx(), 14.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx()),
                            style = Stroke(1f)
                        )
                        mapText(txt, px + 4.dp.toPx(), py + 10.5.dp.toPx(), p.amber.copy(alpha = fade), fs)
                    }
                }
            }
            }
        }

        // 我的位置
        if (homeLat != null && homeLon != null) {
            val (wx, wy) = WorldMapLoader.project(homeLat, homeLon)
            val baseHx = sx(wx)
            val y = sy(wy)
            val x = listOf(baseHx, baseHx - WorldMapLoader.WORLD_W * s, baseHx + WorldMapLoader.WORLD_W * s)
                .firstOrNull { it > -20f && it < w + 20f }
            if (x != null && y in -20f..h + 20f) {
                drawCircle(p.accent, 4.dp.toPx(), Offset(x, y), style = Stroke(1.6.dp.toPx()))
                drawCircle(p.accent, 1.6.dp.toPx(), Offset(x, y))
                val d = 9.dp.toPx()
                drawLine(p.accent, Offset(x - d, y), Offset(x + d, y), 1f)
                drawLine(p.accent, Offset(x, y - d), Offset(x, y + d), 1f)
                mapText("我", x + 7.dp.toPx(), y - 6.dp.toPx(), p.accent, 9.dp.toPx())
            }
        }

        // 比例尺
        val pxPerUnit = s
        val centerLat = WorldMapLoader.latOf(cyw)
        val kmPerUnit = (20.0375 * cos(Math.toRadians(centerLat))).toFloat().coerceAtLeast(0.08f)
        val targetKm = niceDistance(kmPerUnit * pxPerUnit * 90f)
        val barPx = (targetKm / (kmPerUnit * pxPerUnit)).coerceIn(30f, 160f)
        val bx = w - insetRightPx - 12.dp.toPx() - barPx
        val by = h - insetBottomPx - 14.dp.toPx()
        drawLine(p.textDim, Offset(bx, by), Offset(bx + barPx, by), 1.4.dp.toPx())
        drawLine(p.textDim, Offset(bx, by - 4), Offset(bx, by + 4), 1.2.dp.toPx())
        drawLine(p.textDim, Offset(bx + barPx, by - 4), Offset(bx + barPx, by + 4), 1.2.dp.toPx())
        mapText("${targetKm.toInt()} km", bx - 6.dp.toPx(), by + 1.dp.toPx(), p.textDim, 9.dp.toPx(), Paint.Align.RIGHT)
    }
}

/** 面板遮挡时把地图内容中心挪到剩余可视区域的中间，且不露出世界边界之外。 */
/** 震度/烈度标签：JMA 用「震度5+」，CENC 用「烈6」 */
private fun intensityText(q: Quake): String? {
    q.shindo?.let { return "震度$it" }
    q.intensity?.let { return "烈${it.toInt()}" }
    return null
}

fun mapShift(
    w: Float,
    h: Float,
    s: Float,
    insetRightPx: Float,
    insetBottomPx: Float,
    insetLeftPx: Float = 0f
): Offset {
    // 经度环绕：横向永远有内容可挪，不受世界宽度限制；纵向仍要夹住，别把两极拖出屏
    val maxY = ((WorldMapLoader.WORLD_H * s - h) / 2f).coerceAtLeast(0f)
    return Offset(
        (insetLeftPx - insetRightPx) / 2f,
        (-insetBottomPx / 2f).coerceIn(-maxY, maxY)
    )
}

private fun niceDistance(raw: Float): Float {
    val candidates = floatArrayOf(10f, 20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f)
    var best = candidates[0]
    candidates.forEach { if (abs(it - raw) < abs(best - raw)) best = it }
    return best
}
