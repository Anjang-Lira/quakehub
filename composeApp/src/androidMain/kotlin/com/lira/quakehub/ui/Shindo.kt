package com.lira.quakehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.analysis.Shaking

/**
 * 震度配色：直接采用气象厅「推计震度分布图」的官方色阶，
 * 这是强震监视器 / J-Quake 一类软件最容易被一眼认出的视觉元素。
 */
object Shindo {

    val C1 = Color(0xFFF2F2FF)
    val C2 = Color(0xFF00AAFF)
    val C3 = Color(0xFF0041FF)
    val C4 = Color(0xFFFAE696)
    val C5L = Color(0xFFFFE600)
    val C5U = Color(0xFFFF9900)
    val C6L = Color(0xFFFF2800)
    val C6U = Color(0xFFA50021)
    val C7 = Color(0xFFB40068)

    /** 色阶条目：标签 → 代表色 */
    val scale: List<Pair<String, Color>> = listOf(
        "1" to C1,
        "2" to C2,
        "3" to C3,
        "4" to C4,
        "5−" to C5L,
        "5+" to C5U,
        "6−" to C6L,
        "6+" to C6U,
        "7" to C7
    )

    fun colorFor(i: Double): Color = when {
        i < 1.5 -> C1
        i < 2.5 -> C2
        i < 3.5 -> C3
        i < 4.5 -> C4
        i < 5.0 -> C5L
        i < 5.5 -> C5U
        i < 6.0 -> C6L
        i < 6.5 -> C6U
        else -> C7
    }

    fun labelFor(i: Double): String = when {
        i < 0.5 -> "0"
        i < 1.5 -> "1"
        i < 2.5 -> "2"
        i < 3.5 -> "3"
        i < 4.5 -> "4"
        i < 5.0 -> "5弱"
        i < 5.5 -> "5強"
        i < 6.0 -> "6弱"
        i < 6.5 -> "6強"
        else -> "7"
    }

    /** JMA 原始 shindo 字符串（"1" "4" "5-" "6+" "7"）→ 颜色 */
    fun colorOfRaw(raw: String?): Color? {
        val k = raw?.trim() ?: return null
        return when {
            k.startsWith("7") -> C7
            k.startsWith("6+") -> C6U
            k.startsWith("6") -> C6L
            k.startsWith("5+") -> C5U
            k.startsWith("5") -> C5L
            k.startsWith("4") -> C4
            k.startsWith("3") -> C3
            k.startsWith("2") -> C2
            k.startsWith("1") -> C1
            else -> null
        }
    }

    /** 中国烈度配色，与 JMA 色阶对齐，便于一眼比较 */
    fun csisColor(i: Double): Color = when {
        i < 5.5 -> C2
        i < 6.5 -> C5L
        i < 7.5 -> C5U
        i < 8.5 -> C6L
        i < 9.5 -> C6U
        else -> C7
    }

    fun csisLabel(i: Double): String {
        val roman = listOf("Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ", "Ⅵ", "Ⅶ", "Ⅷ", "Ⅸ", "Ⅹ", "Ⅺ", "Ⅻ")
        return roman[(i.toInt() - 1).coerceIn(0, 11)]
    }

    fun onColor(c: Color): Color =
        if (c.luminance() > 0.55f) Color(0xFF101412) else Color(0xFFF7FAF9)
}

/** 方形震度块：上「震度」下数值，底色为该震度的官方配色 */
@Composable
fun ShindoBlock(
    value: String,
    color: Color,
    caption: String = "震度",
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .border(1.dp, color.copy(alpha = 0.9f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                caption,
                fontSize = (size.value * 0.155f).sp,
                color = Shindo.onColor(color).copy(alpha = 0.72f),
                fontWeight = FontWeight.Medium
            )
            Text(
                value,
                fontSize = (size.value * 0.34f).sp,
                color = Shindo.onColor(color),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** 横向小标签，用于列表与卡片 */
@Composable
fun ShindoTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 0.4.sp,
            fontWeight = FontWeight.SemiBold,
            color = Shindo.onColor(color),
            maxLines = 1
        )
    }
}

/** 图例用的震度色阶条 */
@Composable
fun ShindoScaleBar(modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val p = LocalPalette.current
    Column(modifier) {
        Row(Modifier.height(height)) {
            Shindo.scale.forEach { (label, color) ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(height)
                        .background(color),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 8.sp,
                        color = Shindo.onColor(color).copy(alpha = 0.8f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("陆地受灾着色", fontSize = 9.sp, color = p.textDim)
            Text("JMA 色阶", fontSize = 9.sp, color = p.textDim.copy(alpha = 0.7f))
        }
    }
}

/** 波及时刻的行内状态：P / S 两枚标记 + 文字 */
@Composable
fun WaveStatusRow(
    pLabel: String,
    sLabel: String,
    pDone: Boolean,
    sDone: Boolean,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        WaveTag("P", pLabel, if (pDone) Shindo.C2 else LocalPalette.current.textDim, pDone)
        Spacer6()
        WaveTag("S", sLabel, if (sDone) Shindo.C5U else LocalPalette.current.textDim, sDone)
    }
}

@Composable
private fun WaveTag(tag: String, text: String, color: Color, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color.copy(alpha = if (done) 0.22f else 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Text(tag, fontSize = 8.sp, color = color, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.width(3.dp))
        Text(
            text,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontSize = 10.5.sp,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun Spacer6() {
    Box(Modifier.width(10.dp))
}

/** 便捷：一个事件在地图上应该显示的震度文本与颜色 */
fun quakeShindoLabel(q: com.lira.quakehub.data.Quake): String? =
    q.shindo?.let { "震度$it" } ?: q.intensity?.let { "烈${Shaking.csisLabel(it)}" }

fun quakeShindoColor(q: com.lira.quakehub.data.Quake): Color? =
    Shindo.colorOfRaw(q.shindo) ?: q.intensity?.let { Shindo.csisColor(it) }