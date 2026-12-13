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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface)
            .border(BorderStroke(1.dp, p.line), RoundedCornerShape(10.dp))
    ) {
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
                    fontSize = 11.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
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
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        }
        Column(Modifier.padding(contentPadding), content = content)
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (filled) color.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(text, style = QType.monoLabel, color = color, maxLines = 1)
    }
}

@Composable
fun HChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(if (selected) p.accentSoft.copy(alpha = 0.55f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = if (selected) p.accent else p.textDim,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier
                .height(1.5.dp)
                .width(if (selected) 14.dp else 0.dp)
                .background(if (selected) p.accent else Color.Transparent)
        )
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
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, p.line, RoundedCornerShape(6.dp))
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
            .clip(RoundedCornerShape(2.dp))
            .background(c.copy(alpha = if (dim) 0.05f else 0.10f))
            .border(1.dp, c.copy(alpha = 0.35f), RoundedCornerShape(2.dp)),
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
            Text("M", style = QType.monoLabel, fontSize = 8.sp, color = c.copy(alpha = 0.7f))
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

@Composable
fun HLine(color: Color = LocalPalette.current.line, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun VLine(color: Color = LocalPalette.current.line, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().width(1.dp).background(color))
}

@Composable
fun StatusDot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size)).background(color))
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val p = LocalPalette.current
    val track = if (checked) p.accent.copy(alpha = 0.85f) else p.surfaceHigher
    val knob = if (checked) Color(0xFF06201C) else p.textDim
    Row(
        modifier = Modifier
            .width(34.dp)
            .height(17.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(track)
            .border(1.dp, if (checked) p.accent.copy(alpha = 0.6f) else p.line, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start
    ) {
        Box(
            Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(knob)
        )
    }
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
        Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = QType.label, color = p.textDim)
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
                    Box(Modifier.weight(1f).height(1.dp).background(p.line))
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    subtitle,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = p.textDim,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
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
