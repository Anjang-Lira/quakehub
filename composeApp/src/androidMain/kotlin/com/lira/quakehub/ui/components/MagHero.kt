package com.lira.quakehub.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.Shindo
import com.lira.quakehub.ui.ShindoBlock
import com.lira.quakehub.ui.ShindoTag
import com.lira.quakehub.ui.WaveStatusRow
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.quakeShindoColor
import com.lira.quakehub.ui.quakeShindoLabel
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlin.math.max

/** 小色条：SREV 用一排「深さ / マグニチュード」色块承载二级信息，这里照做 */
@Composable
private fun BarChip(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(11.dp).background(color))
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            color = LocalPalette.current.textDim,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(4.dp))
        Text(
            value,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = LocalPalette.current.text,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * 震级大字卡 —— 版式对齐 SREV（リアルタイム地震ビューアー）的震源速報框：
 * 震级独占最大字号、决定整块的主色；地点、深度、时刻、距离全部降为二级，
 * 用色条小字排在下面，不再和震级抢视觉重心。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MagHeroCard(
    q: Quake,
    settings: AppSettings,
    now: Long,
    compact: Boolean = false,
    replayMode: Boolean = false,
    onReplay: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val ageSec = ((now - q.timeMs) / 1000L).coerceAtLeast(0L)
    val dist = q.distanceTo(settings.homeLat, settings.homeLon)
    val arrival = dist?.let { com.lira.quakehub.analysis.TravelTime.compute(q.depthKm, it) }
    val pgaSite = dist?.let { Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, it)) }
    val siteShindo = pgaSite?.let { Shaking.instrumentedIntensity(it) }

    // 传统地震监测软件的做法：震级就是一个填满的色块，白字压在上面
    val magBg = magColor(q.mag)
    val onMag = if (magBg.luminance() > 0.62f) Color(0xFF14100A) else Color(0xFFFFFFFF)
    val shLabel = quakeShindoLabel(q)
    val shColor = quakeShindoColor(q) ?: siteShindo?.let { Shindo.colorFor(it) }

    Column(
        modifier
            .fillMaxWidth()
            .background(p.surfaceHigh)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        // ① 状态行：只放状态与标记，不放装饰
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(if (replayMode) p.amber else if (ageSec < 300) p.accent else p.textDim, 4.dp)
            Spacer(Modifier.width(5.dp))
            val lead = (now - q.timeMs) / 1000L
            Text(
                when {
                    replayMode && lead < 0 -> "回放 · 震前 ${-lead}s"
                    replayMode -> "回放 · 震后 ${lead}s"
                    ageSec < 300 -> "最新 · ${ageSec}s 前"
                    else -> "最新 · ${Fmt.time(q.timeMs)}"
                },
                style = QType.monoLabel,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                letterSpacing = 0.4.sp,
                color = if (replayMode) p.amber else if (ageSec < 300) p.accent else p.textDim,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.weight(1f))
            if (q.status == "synthetic") {
                Text("模拟", fontSize = 8.5.sp, lineHeight = 10.sp, color = p.amber, maxLines = 1)
                Spacer(Modifier.width(6.dp))
            } else if (q.status != "reviewed") {
                Text("速报", fontSize = 8.5.sp, lineHeight = 10.sp, color = p.amber, maxLines = 1)
                Spacer(Modifier.width(6.dp))
            }
            if (onReplay != null && !replayMode) {
                Text(
                    "回放",
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = p.amber,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onReplay() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            if (shColor != null && shLabel != null) ShindoTag(shLabel, shColor)
        }

        // ② 巨幅震级色卡：整块面板宽度、独占三行高度，参照 SREV 的「最大震度」大卡
        Spacer(Modifier.height(5.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .height(if (compact) 78.dp else 86.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(magBg)
                .padding(start = 10.dp, end = 9.dp, top = 7.dp, bottom = 6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (replayMode) "回放震级" else "最新震级",
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = onMag.copy(alpha = 0.78f),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.weight(1f))
                if (shLabel != null) {
                    Text(
                        "震度 $shLabel",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        color = onMag.copy(alpha = 0.9f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "M",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = onMag.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = if (compact) 7.dp else 9.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    magText(q.mag),
                    fontFamily = FontFamily.Monospace,
                    fontSize = if (compact) 40.sp else 46.sp,
                    lineHeight = if (compact) 41.sp else 47.sp,
                    letterSpacing = (-2).sp,
                    fontWeight = FontWeight.Bold,
                    color = onMag,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // ③ 时间 → 地名（SREV 的顺序：先时间后地名，读起来像一句速报）
        Spacer(Modifier.height(6.dp))
        Text(
            Fmt.time(q.timeMs, if (settings.useUtc) Fmt.UTC else Fmt.LOCAL) + " ごろ",
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            color = p.textDim,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(2.dp))
        Text(
            q.place,
            fontSize = if (compact) 13.sp else 14.5.sp,
            lineHeight = if (compact) 16.sp else 18.sp,
            fontWeight = FontWeight.Bold,
            color = p.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(7.dp))

        // ④ 取值行：标签左、大号数值右、行末色条
        MetricRow("深度", "${Fmt.num(q.depthKm, 0)} km", depthBarColor(q.depthKm), big = true)
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line.copy(alpha = 0.65f)))
        MetricRow(
            "距你",
            if (dist == null) "—" else "${Fmt.num(dist, 0)} km",
            if (dist == null) p.textDim else if (dist < 300) p.accent else p.textDim.copy(alpha = 0.45f),
            big = true
        )

        // ⑤ 状态条：像 SREV 的「津波の心配なし」那样一条浅底横条，左右信息分开
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(p.surfaceHigher)
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaveStatusRow(
                pLabel = waveLabel(q, arrival, now, true),
                sLabel = waveLabel(q, arrival, now, false),
                pDone = arrival != null && now >= q.timeMs + (arrival.tPSec * 1000).toLong(),
                sDone = arrival != null && now >= q.timeMs + (arrival.tSSec * 1000).toLong()
            )
            Spacer(Modifier.weight(1f))
            if (siteShindo != null) {
                Text(
                    "推定 震度${Shindo.labelFor(siteShindo)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Shindo.colorFor(siteShindo),
                    maxLines = 1,
                    softWrap = false
                )
            } else if (dist != null) {
                Text(
                    "无本地台站估计",
                    fontSize = 9.sp,
                    color = p.textDim,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(5.dp))
        Seismogram(
            originMs = q.timeMs,
            arrival = arrival,
            mag = q.mag,
            nowMs = now,
            height = if (compact) 34.dp else 38.dp,
            pgaGal = pgaSite ?: Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, 0.0)),
            showAxis = false
        )
    }
}

/** 一行取值：标签靠左、数值靠右、行末一条 3dp 色条（留着颜色，但不做整行染色） */
@Composable
private fun MetricRow(label: String, value: String, bar: Color?, big: Boolean = false) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().height(if (big) 26.dp else 19.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontFamily = FontFamily.Monospace,
            fontSize = if (big) 9.5.sp else 8.5.sp,
            lineHeight = if (big) 11.sp else 10.sp,
            letterSpacing = 0.6.sp,
            color = p.textDim,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.weight(1f))
        Text(
            value,
            fontFamily = FontFamily.Monospace,
            fontSize = if (big) 16.sp else 12.5.sp,
            lineHeight = if (big) 17.sp else 13.sp,
            fontWeight = if (big) FontWeight.SemiBold else FontWeight.Medium,
            color = p.text,
            maxLines = 1,
            softWrap = false
        )
        if (bar != null) {
            Spacer(Modifier.width(5.dp))
            Box(Modifier.width(if (big) 4.dp else 3.dp).height(if (big) 15.dp else 11.dp).background(bar))
        }
    }
}

/** 深度色条：浅源偏暖、深源偏冷，只做旁注不抢震级 */
private fun depthBarColor(km: Double): Color = when {
    km < 30 -> Color(0xFFE2703A)
    km < 70 -> Color(0xFFD9A227)
    km < 300 -> Color(0xFF3E8FB0)
    else -> Color(0xFF5B6F8C)
}

/** 紧急速报横幅：新事件到达时压在地图上方，震级独占一行 —— 对齐 SREV 的 EEW 接管层 */
@Composable
fun EewBanner(
    q: Quake,
    settings: AppSettings,
    now: Long,
    onClose: () -> Unit,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
    replayMode: Boolean = false
) {
    val p = LocalPalette.current
    val c = magColor(q.mag)
    val dist = q.distanceTo(settings.homeLat, settings.homeLon)
    val pgaSite = dist?.let { Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, it)) }
    val siteShindo = pgaSite?.let { Shaking.instrumentedIntensity(it) }
    val pulse = rememberInfiniteTransition(label = "eew")
    val a by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "pulse"
    )
    val onColor = if (c.luminance() > 0.6f) Color(0xFF1A1208) else Color(0xFFFFF6F2)

    Surface(
        color = c,
        contentColor = onColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(2.dp, onColor.copy(alpha = 0.55f)),
        modifier = modifier.widthIn(min = 520.dp, max = 720.dp)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).alpha(a).background(onColor, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(7.dp))
                Text(
                    if (replayMode) "回放速报 · 演示" else "紧急地震速报 · 推定",
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                    color = onColor
                )
                if (replayMode) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "非实时",
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = onColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, onColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    Fmt.time(q.timeMs, if (settings.useUtc) Fmt.UTC else Fmt.LOCAL),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = onColor.copy(alpha = 0.85f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Close, onColor.copy(alpha = 0.8f), 14.dp) }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "M",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = onColor.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    magText(q.mag),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 56.sp,
                    lineHeight = 58.sp,
                    letterSpacing = (-2).sp,
                    fontWeight = FontWeight.Bold,
                    color = onColor,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(bottom = 6.dp)) {
                    Text(
                        q.place,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "深さ ${Fmt.num(q.depthKm, 0)} km" +
                            (dist?.let { " · 距你 ${Fmt.num(it, 0)} km" } ?: "") +
                            (siteShindo?.let { " · 此处推定 ${Shindo.labelFor(it)}" } ?: ""),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = onColor.copy(alpha = 0.9f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "P/S 波面已从震中扩散，点击定位震中",
                    fontSize = 9.5.sp,
                    color = onColor.copy(alpha = 0.8f)
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(onColor.copy(alpha = 0.16f))
                        .clickable { onLocate() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("定位震中", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = onColor)
                }
            }
        }
    }
}

private fun magText(m: Double): String = String.format(java.util.Locale.US, "%.1f", m)

/** P/S 波状态文案：未到 → 剩余秒数；已到 → 已过秒数 */
internal fun waveLabel(
    q: Quake,
    arrival: com.lira.quakehub.analysis.Arrival?,
    now: Long,
    isP: Boolean
): String {
    if (arrival == null) return "无位置"
    val sec = if (isP) arrival.tPSec else arrival.tSSec
    val at = q.timeMs + (sec * 1000).toLong()
    return if (now < at) {
        String.format(java.util.Locale.US, "%.0fs 后", max(0.0, (at - now) / 1000.0))
    } else {
        String.format(java.util.Locale.US, "已到 %.0fs", (now - at) / 1000.0)
    }
}
