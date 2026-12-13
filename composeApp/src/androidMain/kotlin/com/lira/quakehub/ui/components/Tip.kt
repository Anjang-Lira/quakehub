package com.lira.quakehub.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.lira.quakehub.ui.LocalPalette

enum class TipSide { Top, Bottom, Right, Left }

/**
 * 鼠标悬停提示。桌面端按钮全部带图标，没有文字说明就只能靠猜，
 * 所以凡是纯图标的控件都套一层 Tip：悬停 260 ms 后浮出短标签。
 */
@Composable
fun Tip(
    text: String,
    side: TipSide = TipSide.Bottom,
    content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val p = LocalPalette.current
    Box(Modifier.hoverable(src)) {
        content()
        if (hovered) {
            val d = LocalDensity.current
            val gap = with(d) { 26.dp.roundToPx() }
            val align: Alignment = when (side) {
                TipSide.Bottom -> Alignment.BottomCenter
                TipSide.Top -> Alignment.TopCenter
                TipSide.Right -> Alignment.CenterEnd
                TipSide.Left -> Alignment.CenterStart
            }
            val offset = when (side) {
                TipSide.Bottom -> IntOffset(0, gap)
                TipSide.Top -> IntOffset(0, -gap)
                TipSide.Right -> IntOffset(gap, 0)
                TipSide.Left -> IntOffset(-gap, 0)
            }
            Popup(
                alignment = align,
                offset = offset,
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    color = p.surfaceHigh,
                    contentColor = p.text,
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, p.lineStrong),
                    shadowElevation = 3.dp
                ) {
                    Text(
                        text,
                        fontSize = 10.sp,
                        color = p.text,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}