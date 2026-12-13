package com.lira.quakehub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

/**
 * 右侧气象预警浮窗：新预警进来时弹出，按设定秒数自动收起。
 *
 * 和侧栏那条 strip 的分工：strip 常驻、只给一条摘要；浮窗是一次性的提示，
 * 所以做得比 strip 醒目 —— 级别色压在左侧竖条 + 灾种大字 + 区域换行。
 */
@Composable
fun WeatherFloatCard(
    alert: WeatherAlert,
    /** 0..1，剩余时间占比，用来画底部倒计时进度 */
    progress: Float,
    speaking: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val c = weatherLevelColor(alert.level)

    Row(
        modifier
            .height(IntrinsicSize.Min)
            .widthIn(min = 240.dp, max = 330.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.surface)
            .border(1.dp, p.line, RoundedCornerShape(12.dp))
            .clickable { onDismiss() }
    ) {
        // 级别色竖条：一眼就能分辨红橙黄蓝
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(c)
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QIcon(QI.Warning, c, 13.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "气象预警",
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim,
                    maxLines = 1
                )
                Spacer(Modifier.width(6.dp))
                LevelTagBox(alert.level, c)
                if (speaking) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "朗读中",
                        style = QType.monoLabel,
                        fontSize = 8.5.sp,
                        color = c,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    Fmt.timeShort(alert.timeMs),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = p.textDim,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                QIcon(QI.Close, p.textDim, 11.dp)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                alert.kind,
                fontSize = 21.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = c,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                alert.region,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = p.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(9.dp))
            // 倒计时进度
            Box(Modifier.fillMaxWidth().height(2.dp).background(p.line)) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(c.copy(alpha = 0.9f))
                )
            }
        }
    }
}

/**
 * 负责倒计时：单独用 100 ms 的节拍，避免跟主界面 1 s 的 now 一起跳格。
 */
@Composable
fun WeatherFloatHost(
    alert: WeatherAlert,
    untilMs: Long,
    speaking: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val now = com.lira.quakehub.ui.rememberNow(100)
    val total = (untilMs - (untilMs - 8000L)).coerceAtLeast(1L)
    WeatherFloatCard(
        alert = alert,
        progress = ((untilMs - now).coerceAtLeast(0L).toFloat() / total.toFloat()),
        speaking = speaking,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@Composable
private fun LevelTagBox(level: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(color)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            if (level.isEmpty()) "—" else "${level}色",
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}
