package com.lira.quakehub.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

/**
 * 24 小时活动带。地图下缘的一条时间轴：每场地震是一根竖柱，高度按震级、颜色按配色方案，
 * 横向就是时间。左侧给出这 24 小时的「能量当量震级」——把逐场释放能量加总后换成一个等效 M，
 * 比单纯数次数更能说明这天地壳到底放了多少能量。相邻时空密集的事件会被标成震群。
 */
@Composable
fun ActivityRibbon(
    quakes: List<Quake>,
    nowMs: Long,
    selectedUid: String?,
    onPick: (Quake) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val spanMs = 24L * 3600_000L
    val start = nowMs - spanMs

    // 每 30 s 才重算一次统计，避免每秒重组时白算
    val stat = remember(quakes, nowMs / 30_000L) {
        val win = quakes.filter { it.timeMs in start..nowMs }.sortedByDescending { it.timeMs }
        var total = 0.0
        var peak = 0.0
        win.forEach {
            total += 10.0.pow(1.5 * it.mag)
            if (it.mag > peak) peak = it.mag
        }
        val eq = if (total > 0.0) log10(total) / 1.5 else 0.0
        val cluster = clusterSize(win.take(300))
        Triple(win, eq, peak) to cluster
    }
    val win = stat.first.first
    val eqMag = stat.first.second
    val peak = stat.first.third
    val cluster = stat.second

    Row(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(p.surface)
    ) {
        // 左侧摘要
        Column(
            Modifier
                .width(172.dp)
                .padding(start = 12.dp, end = 8.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                if (eqMag > 0.0) "24H 能量 ≈ M${Fmt.num(eqMag, 1)}" else "24H 能量 —",
                style = QType.monoLabel,
                fontSize = 11.sp,
                color = p.amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                buildString {
                    append(win.size).append(" 次")
                    if (peak > 0.0) append(" · 峰值 ").append(Fmt.num(peak, 1))
                    if (cluster > 0) append(" · 震群 ").append(cluster)
                },
                style = QType.monoLabel,
                fontSize = 11.sp,
                color = if (cluster > 0) p.accent else p.textDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(Modifier.weight(1f).padding(end = 12.dp, top = 3.dp)) {
            // 时间刻度
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("−24h", "−18", "−12", "−6", "现在").forEach {
                    Text(it, style = QType.monoLabel, fontSize = 11.sp, color = p.textDim.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(1.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(win, nowMs) {
                        detectTapGestures { off ->
                            if (win.isEmpty() || size.width <= 0) return@detectTapGestures
                            val t = start + (off.x / size.width).coerceIn(0f, 1f) * spanMs
                            win.minByOrNull { abs(it.timeMs - t) }?.let(onPick)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val barW = 2.dp.toPx()
                // 6 小时网格
                for (i in 0..4) {
                    val x = w * (i / 4f)
                    drawRect(
                        p.chartGrid.copy(alpha = 0.5f),
                        topLeft = Offset(x.coerceAtMost(w - 1f), 0f),
                        size = Size(1f, h)
                    )
                }
                // 基线
                drawRect(p.line, topLeft = Offset(0f, h - 1f), size = Size(w, 1f))
                // 柱体：高度按震级线性映射，M1 也有可见根
                val maxX = (w - barW).coerceAtLeast(0f)
                for (q in win) {
                    val x = ((q.timeMs - start).toDouble() / spanMs * w).toFloat()
                        .coerceIn(0f, maxX)
                    val f = ((q.mag - 1.0) / 6.5).coerceIn(0.14, 1.0).toFloat()
                    val sel = q.uid == selectedUid
                    val bw = if (sel) barW * 1.8f else barW
                    drawRect(
                        magColor(q.mag).copy(alpha = if (sel) 1f else 0.82f),
                        topLeft = Offset(x, h - h * f),
                        size = Size(bw, h * f)
                    )
                    if (sel) {
                        drawRect(
                            p.text.copy(alpha = 0.85f),
                            topLeft = Offset(x, 0f),
                            size = Size(bw, 1.5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

/** 200 km / 6 h 内的最大聚簇规模，够 6 次才算震群 */
private fun clusterSize(list: List<Quake>): Int {
    if (list.size < 6) return 0
    var best = 0
    for (a in list) {
        var n = 0
        for (b in list) {
            if (abs(b.timeMs - a.timeMs) <= 6L * 3600_000L &&
                Geo.distanceKm(a.lat, a.lon, b.lat, b.lon) <= 200.0
            ) n++
        }
        if (n > best) best = n
    }
    return if (best >= 6) best else 0
}