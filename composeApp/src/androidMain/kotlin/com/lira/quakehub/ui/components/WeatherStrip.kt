package com.lira.quakehub.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.data.WeatherAlert
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.util.Fmt

/** 预警级别色：全部沿用气象部门公示的四色 */
fun weatherLevelColor(level: String): Color = when (level) {
    "红" -> Color(0xFFD32F2F)
    "橙" -> Color(0xFFEF6C00)
    "黄" -> Color(0xFFF9A825)
    "蓝" -> Color(0xFF1E88E5)
    else -> Color(0xFF607D8B)
}

/**
 * 「与我相关」判定：把「我的位置」标签切成词，任一 >=2 字的词出现在标题里即算命中。
 * 例：标签「南宁」命中「广西壮族自治区南宁市气象台发布暴雨橙色预警信号」。
 */
fun weatherMatches(a: WeatherAlert, label: String): Boolean {
    if (label.isBlank()) return false
    return label.split(' ', '·', ',', '，', '-', '/')
        .map { it.trim() }
        .filter { it.length >= 2 }
        .any { a.title.contains(it) }
}

/**
 * 气象预警条：默认只占一行，点开才铺列表 —— 窄侧栏里最省地方的分层做法。
 * compact 时区域名单独一行，免得被级别块和条数挤成省略号。
 */
@Composable
fun WeatherStrip(
    alerts: List<WeatherAlert>,
    keywords: List<String>,
    localOnly: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val p = LocalPalette.current
    var expanded by remember { mutableStateOf(false) }

    val local = remember(alerts, keywords) {
        if (keywords.isEmpty()) emptyList()
        else alerts.filter { a -> keywords.any { a.title.contains(it) } }
    }
    if (alerts.isEmpty()) return
    val localEmpty = localOnly && local.isEmpty()
    val shown = if (localOnly && local.isNotEmpty()) local else alerts
    val top = shown.first()

    Column(modifier.fillMaxWidth().background(p.surfaceHigh.copy(alpha = 0.55f))) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QIcon(QI.Warning, weatherLevelColor(top.level), 12.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                if (localEmpty) "气象预警 · 本地暂无" else "气象预警",
                style = QType.monoLabel,
                fontSize = 9.5.sp,
                color = p.textDim,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            LevelTag(top.level)
            Spacer(Modifier.width(5.dp))
            Text(
                top.kind,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = weatherLevelColor(top.level),
                maxLines = 1,
                softWrap = false
            )
            if (!compact) {
                Spacer(Modifier.width(5.dp))
                Text(
                    top.region,
                    fontSize = 9.5.sp,
                    color = p.textDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(
                if (localOnly && !localEmpty) "${shown.size}/${alerts.size}" else "${alerts.size}",
                style = QType.monoLabel,
                fontSize = 9.sp,
                color = p.textDim,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(4.dp))
            QIcon(QI.Chevron, p.textDim, 11.dp, Modifier.rotate(if (expanded) 90f else 0f))
        }

        // 窄栏：区域名换到第二行，随面板宽度折行
        if (compact) {
            Text(
                top.region,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                color = p.textDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 24.dp, end = 12.dp).fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                shown.take(8).forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LevelTag(a.level)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            a.kind,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = p.text,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(52.dp)
                        )
                        Text(
                            a.region,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            color = p.textDim,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            Fmt.timeShort(a.timeMs),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = p.textDim,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (shown.size > 8) {
                    Text(
                        "共 ${shown.size} 条，仅显示前 8 条",
                        fontSize = 9.sp,
                        color = p.textDim,
                        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelTag(level: String) {
    val c = weatherLevelColor(level)
    Box(
        Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(c)
            .padding(horizontal = 4.dp, vertical = 0.5.dp)
    ) {
        Text(
            if (level.isEmpty()) "—" else level,
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}