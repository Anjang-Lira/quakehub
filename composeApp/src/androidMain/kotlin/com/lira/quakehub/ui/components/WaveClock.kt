package com.lira.quakehub.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlin.math.ceil

/**
 * 波面到达秒表。
 *
 * 强震监视器（J-Quake、SREV）最抓人的一刻，其实是震后十几秒里那串倒数：
 * P 波先到、S 波随后，留给人的时间正好是两者走时差。这里把同一件事做成常驻浮层——
 * 用震中距和震源深度推走时，倒着数到 S 波抵达，倒数进 10 s 内转红。
 * 走时用均匀速度近似（Vp 6.1 / Vs 3.5 km/s），近场够用，也免得引入三维速度模型。
 */
@Composable
fun WaveClock(
    q: Quake,
    homeLat: Double,
    homeLon: Double,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val dist = remember(q.uid, homeLat, homeLon) {
        Geo.distanceKm(homeLat, homeLon, q.lat, q.lon)
    }
    val arr = remember(q.uid, dist, q.depthKm) { TravelTime.compute(q.depthKm, dist) }
    val pAt = q.timeMs + (arr.tPSec * 1000.0).toLong()
    val sAt = q.timeMs + (arr.tSSec * 1000.0).toLong()
    val sLeft = (sAt - nowMs) / 1000.0
    val pLeft = (pAt - nowMs) / 1000.0

    // S 波过去 90 s 之后就没什么可数的了，卡片自己退场
    if (sLeft < -90.0) return

    val tone: Color = when {
        sLeft <= 0.0 -> p.red
        sLeft <= 10.0 -> p.red
        sLeft <= 30.0 -> p.amber
        else -> p.accent
    }
    val pga = remember(q.uid, dist) { Shaking.pgaGal(q.mag, arr.hypocentralKm) }
    val csis = remember(pga) { Shaking.csisIntensity(pga) }

    val span = (sAt - q.timeMs).coerceAtLeast(1L)
    val frac = ((nowMs - q.timeMs).toDouble() / span).coerceIn(0.0, 1.0)
    val pFrac = (arr.tPSec / arr.tSSec.coerceAtLeast(0.001)).coerceIn(0.0, 1.0)

    Box(
        modifier
            .width(238.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(p.surface.copy(alpha = 0.94f))
            .border(1.dp, p.line, RoundedCornerShape(6.dp))
            .clickable { onClick() }
    ) {
        // 左侧竖条：颜色只表达紧迫程度，不做渐变
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .height(84.dp)
                .background(tone)
        )
        Column(Modifier.padding(start = 12.dp, end = 11.dp, top = 8.dp, bottom = 9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "波面到达",
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    color = p.textDim
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "M${Fmt.num(q.mag, 1)}",
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (sLeft > 0) "%.0f".format(ceil(sLeft)) else "0",
                    style = QType.numericBig,
                    fontSize = 34.sp,
                    color = tone
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (sLeft > 0) "s 后 S 波" else "S 波已到",
                    style = QType.monoLabel,
                    fontSize = 9.5.sp,
                    color = tone.copy(alpha = 0.86f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    q.place,
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(84.dp).padding(bottom = 6.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                val h = size.height
                drawRect(p.line, size = Size(size.width, h))
                drawRect(tone, size = Size(size.width * frac.toFloat(), h))
                // P 波到达刻度
                val px = size.width * pFrac.toFloat()
                drawRect(
                    p.text.copy(alpha = 0.55f),
                    topLeft = Offset(px - 0.75f.dp.toPx(), 0f),
                    size = Size(1.5f.dp.toPx(), h)
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (pLeft > 0) "P %+.1fs".format(pLeft) else "P 已过 %.1fs".format(-pLeft),
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim
                )
                Text(
                    if (sLeft > 0) "S %+.1fs".format(sLeft) else "S 已过 %.1fs".format(-sLeft),
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    color = tone
                )
                Text(
                    "${Fmt.num(dist, 0)} km",
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "此处推定烈度 ${Shaking.csisLabel(csis)} · 深 ${Fmt.num(q.depthKm, 0)} km · 点此定位",
                style = QType.monoLabel,
                fontSize = 8.5.sp,
                color = p.textDim.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}