package com.lira.quakehub.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.Shindo
import com.lira.quakehub.util.Fmt

/**
 * 「震度 → 该做什么」。
 *
 * 震度数字本身没有行动含义，J-Quake 在这件事上做得最好：给一个震度，立刻配一句
 * 该做的动作和一句为什么。这里按气象厅的震度阶给同样结构的中文版，
 * 说法尽量落在地面动作上（护头、别跑楼梯、别用电梯），而不是「保持冷静」这种空话。
 */
data class ShindoAction(val action: String, val desc: String)

fun actionFor(shindo: Double): ShindoAction = when {
    shindo < 1.5 -> ShindoAction("继续观察", "仅仪器可感，通常无人在意；顺手确认一下应急包还在原处。")
    shindo < 2.5 -> ShindoAction("留意吊灯", "悬挂物轻摆，高层住户口感更明显；先看一眼逃生通道有没有堆东西。")
    shindo < 3.5 -> ShindoAction("留意落物", "器皿作响、吊灯大幅摆动；把架上的易倒物挪下来，别站在玻璃旁。")
    shindo < 4.5 -> ShindoAction("远离玻璃", "器皿可能跌落、电线大幅摇晃；离开窗边和高柜，鞋放在床边备用。")
    shindo < 5.0 -> ShindoAction("护住头颈", "多数人会感到恐惧、想抓住东西；钻桌下护住头颈，不要往楼梯口跑。")
    shindo < 5.5 -> ShindoAction("蹲下避险", "不抓扶难以行走，未固定家具会移动；就地蹲下，远离书架与吊柜。")
    shindo < 6.0 -> ShindoAction("趴低护头", "站立困难，未固定家具移动倾覆；趴低护头，等摇晃停了再撤。")
    shindo < 6.5 -> ShindoAction("趴伏护头", "无法站立，家具大多移动倾倒；趴下护住头颈，绝对不要乘电梯。")
    else -> ShindoAction("趴伏护头", "剧烈摇晃，老旧建筑可能倾斜；趴伏护头，停止后沿墙有序撤离。")
}

/** 右上角常驻：当前事件在此处的推定震度 + 该做什么 */
@Composable
fun ActionCard(
    shindo: Double?,
    place: String?,
    distKm: Double?,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val label = shindo?.let { Shindo.labelFor(it) } ?: "—"
    val tone = shindo?.let { Shindo.colorFor(it) } ?: p.lineStrong
    val act = shindo?.let { actionFor(it) } ?: ShindoAction("等待定位", "打开定位后这里会给出「你所在位置」的推定震度与对应动作。")

    androidx.compose.material3.Surface(
        color = p.surface.copy(alpha = 0.93f),
        shape = if (com.lira.quakehub.ui.LocalMd3Bold.current) MaterialTheme.shapes.large else MaterialTheme.shapes.small,
        modifier = modifier.width(196.dp)
    ) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("行动建议", style = QType.monoLabel, color = p.textDim)
                Spacer(Modifier.weight(1f))
                Text(
                    if (place != null) "此处推定" else "未定位",
                    style = QType.monoLabel,
                    fontSize = 11.sp,
                    color = p.textDim.copy(alpha = 0.8f)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 震度小方块：沿用官方震度色阶，和地图推计震度同一套
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tone),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = QType.numeric,
                        fontSize = if (label.length > 2) 11.sp else 15.sp,
                        color = if (tone.luminance() > 0.55f) Color(0xFF1A1A1A) else Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        act.action,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.text
                    )
                    Text(
                        "震度 $label · 对应动作",
                        style = QType.monoLabel,
                        fontSize = 11.sp,
                        color = p.textDim
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                act.desc,
                style = QType.monoLabel,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = p.textDim
            )
            if (distKm != null || place != null) {
                Spacer(Modifier.height(5.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.sunken))
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        place?.let { append(it) }
                        if (distKm != null) {
                            if (place != null) append(" · ")
                            append("距 ").append(Fmt.num(distKm, 0)).append(" km")
                        }
                    },
                    style = QType.monoLabel,
                    fontSize = 11.sp,
                    color = p.textDim.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 本地告警：震级 ≥3 且「发生在你附近」或「此处推定震度 ≥3」时的强制提示。
 * 颜色直接取震级配色，边框与底色按 650 ms 节拍呼吸，用来打断手上正在做的事。
 */
@Composable
fun LocalAlarmCard(
    q: Quake,
    siteShindo: Double,
    distKm: Double,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val tone = com.lira.quakehub.ui.magColor(q.mag)
    val act = actionFor(siteShindo)
    val trans = rememberInfiniteTransition(label = "alarm")
    val beat by trans.animateFloat(
        initialValue = 0.42f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "beat"
    )

    Box(
        modifier
            .widthIn(min = 400.dp, max = 520.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tone.copy(alpha = 0.10f + 0.14f * beat))
            .border(2.dp, tone.copy(alpha = 0.35f + 0.65f * beat), RoundedCornerShape(8.dp))
    ) {
        Box(Modifier.align(Alignment.CenterStart).width(5.dp).height(88.dp).background(tone))
        Row(
            Modifier.padding(start = 15.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "M",
                        style = QType.monoLabel,
                        fontSize = 11.sp,
                        color = tone,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        Fmt.num(q.mag, 1),
                        style = QType.numeric,
                        fontSize = 32.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = tone,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    "震度 ${Shindo.labelFor(siteShindo)}",
                    style = QType.monoLabel,
                    fontSize = 11.sp,
                    color = p.text.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.width(1.dp).height(44.dp).background(tone.copy(alpha = 0.45f)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TinyChip("本地告警", tone)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (siteShindo >= 3.5) "立刻${act.action}" else act.action,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.text,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    q.place,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.5.sp,
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${act.desc}　距 ${Fmt.num(distKm, 0)} km · 深 ${Fmt.num(q.depthKm, 0)} km",
                    style = QType.monoLabel,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = p.textDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) { QIcon(QI.Close, p.textDim, 12.dp) }
        }
    }
}

/** 供外部判断用：不给震度时按震中距粗判 */
fun isLocalImpact(q: Quake, distKm: Double?, siteShindo: Double?): Boolean {
    if (q.mag < 3.0) return false
    val near = distKm != null && distKm <= 120.0
    val strong = siteShindo != null && siteShindo >= 3.0
    return near || strong
}