package com.lira.quakehub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.ui.LocalMd3Bold
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.magLabel

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val shape = MaterialTheme.shapes.large
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column {
        if (title != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surfaceHigh)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = p.text,
                    maxLines = 1,
                    softWrap = false
                )
                if (subtitle != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        subtitle,
                        style = QType.monoLabel,
                        color = p.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                trailing?.invoke()
            }
        }
        Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun TinyChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val p = LocalPalette.current
    val alpha = if (filled) 0.20f else 0.11f
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = alpha))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(text, style = QType.monoLabel, color = color, maxLines = 1)
    }
}

/**
 * M3 filter chip 的度量：高 32 dp、圆角 8 dp、label-large；选中态用 secondary-container 填充，
 * 未选中用 outline 描边——这是 MD3 chip 的原样规格，不是自造的小方块。
 */
@Composable
fun HChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val bold = LocalMd3Bold.current
    Surface(
        modifier = modifier.padding(end = 6.dp).clickable { onClick() },
        shape = if (bold) RoundedCornerShape(50) else RoundedCornerShape(8.dp),
        color = if (selected) p.chipBg else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, p.outlineC.copy(alpha = 0.5f))
    ) {
        Box(
            // 高度固定 32 dp：激进 UI 只把方角变药丸、内距稍加宽，绝不改尺寸，
            // 否则工具条会比面板里的 chip 大一圈，看着就像排版错位
            Modifier.height(32.dp).padding(horizontal = if (bold) 15.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) p.onChip else p.textDim,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    icon: QI? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.textDim
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(p.surfaceHigh)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            QIcon(icon, color, 14.dp)
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun MagBadge(mag: Double, size: Dp = 46.dp, dim: Boolean = false) {
    val c = if (dim) LocalPalette.current.textDim else magColor(mag)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(c.copy(alpha = if (dim) 0.07f else 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                magLabel(mag),
                style = QType.numeric,
                fontSize = (size.value * 0.36f).sp,
                color = c,
                fontWeight = FontWeight.SemiBold
            )
            Text("M", style = QType.monoLabel, fontSize = 11.sp, color = c.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun StatBlock(
    label: String,
    value: String,
    unit: String? = null,
    color: Color = LocalPalette.current.text,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, style = QType.label, color = p.textDim)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = QType.numeric, fontSize = 17.sp, color = color)
            if (unit != null) {
                Spacer(Modifier.width(2.dp))
                Text(unit, style = QType.numericSmall, color = p.textDim, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

@Composable
fun KVRow(
    label: String,
    value: String,
    valueColor: Color = LocalPalette.current.text,
    mono: Boolean = true
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.textDim, modifier = Modifier.widthIn(min = 68.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            value,
            style = if (mono) QType.numericSmall else MaterialTheme.typography.bodySmall,
            color = valueColor,
            modifier = Modifier.weight(1f)
        )
    }
}

/** 分隔用「凹槽」而不是「画出来的线」：颜色取沉底槽，读起来是结构缝，不是描边 */
@Composable
fun HLine(color: Color = LocalPalette.current.sunken, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun VLine(color: Color = LocalPalette.current.sunken, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().width(1.dp).background(color))
}

/** 段落之间的呼吸：一条 6 dp 的沉底槽，取代满屏 1 dp 细线 */
@Composable
fun Gutter(height: androidx.compose.ui.unit.Dp = 6.dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).background(LocalPalette.current.sunken))
}

@Composable
fun StatusDot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size)).background(color))
}

/** 直接用 M3 Switch：轨道 52×32、滑块 24/16，thumb 与 track 全部走 colorScheme */
@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = p.textDim)
    }
}

@Composable
fun SectionLabel(text: String, trailing: String? = null) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = p.textDim
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(trailing, style = QType.monoLabel, color = p.textDim.copy(alpha = 0.8f))
        }
    }
}

@Composable
fun ScreenHead(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit = {}
) {
    val p = LocalPalette.current
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        color = p.text,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(7.dp))
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    subtitle,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = p.textDim,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                trailing()
            }
        }
    }
}
