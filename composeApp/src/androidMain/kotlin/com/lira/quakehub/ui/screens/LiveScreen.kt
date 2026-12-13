package com.lira.quakehub.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.data.FeedSource
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.components.EmptyHint
import com.lira.quakehub.ui.components.GhostButton
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.HLine
import com.lira.quakehub.ui.components.KVRow
import com.lira.quakehub.ui.components.MagBadge
import com.lira.quakehub.ui.ShindoTag
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.quakeShindoColor
import com.lira.quakehub.ui.quakeShindoLabel
import com.lira.quakehub.ui.components.Panel
import com.lira.quakehub.ui.components.PolarPlot
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.QIcon
import com.lira.quakehub.ui.components.ScreenHead
import com.lira.quakehub.ui.components.SectionLabel
import com.lira.quakehub.ui.components.StatusDot
import com.lira.quakehub.ui.components.Tip
import com.lira.quakehub.ui.components.TipSide
import com.lira.quakehub.ui.components.SyntheticTrace
import com.lira.quakehub.ui.components.TinyChip
import com.lira.quakehub.ui.components.WeatherStrip
import com.lira.quakehub.ui.components.VLine
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.rememberNow
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlin.math.abs

private enum class SortMode(val label: String) { Time("时间"), Mag("震级"), Dist("距离") }

@Composable
fun LiveScreen(
    container: AppContainer,
    snapshot: FeedSnapshot,
    settings: AppSettings,
    wide: Boolean,
    selectedUid: String?,
    onSelect: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: (String) -> Unit
) {
    val p = LocalPalette.current
    var minMag by remember { mutableStateOf(0.0) }
    var sort by remember { mutableStateOf(SortMode.Time) }
    var query by remember { mutableStateOf("") }
    val now = rememberNow(5000)
    val homeLat = settings.homeLat
    val homeLon = settings.homeLon

    val filtered = remember(snapshot.quakes, minMag, sort, query, homeLat, homeLon) {
        val base = snapshot.quakes.filter { q ->
            q.mag >= minMag && (query.isBlank() || q.place.contains(query, true))
        }
        when (sort) {
            SortMode.Time -> base.sortedByDescending { it.timeMs }
            SortMode.Mag -> base.sortedByDescending { it.mag }
            SortMode.Dist -> base.sortedBy { it.distanceTo(homeLat, homeLon) ?: Double.MAX_VALUE }
        }
    }
    val selected = snapshot.quakes.firstOrNull { it.uid == selectedUid }

    if (!wide && selected != null) {
        EventDetail(
            container = container,
            q = selected,
            settings = settings,
            pool = snapshot.quakes,
            onBack = { onSelect(null) },
            onOpenMap = onOpenMap
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        if (wide) {
            ScreenHead(
                title = "实时观测",
                subtitle = buildString {
                    append("最后同步 ")
                    append(if (snapshot.lastSuccessMs > 0) Fmt.time(snapshot.lastSuccessMs) else "—")
                    append(" · 自动刷新 ")
                    append(settings.refreshSec)
                    append("s · ")
                    append(snapshot.quakes.size)
                    append(" 条事件")
                }
            ) {
                MetricInline("24h", snapshot.quakes.count { it.timeMs > now - 24 * 3600_000L }.toString(), null)
                MetricInline("最大", Fmt.num(snapshot.quakes.maxOfOrNull { it.mag } ?: 0.0, 1), "M")
                MetricInline("源", "${snapshot.liveSources}/${snapshot.totalSources}", null)
            }
        } else {
            // 气象预警：一行条，点开才铺开
            if (settings.weatherAlerts) {
                val weather by container.repository.weather.collectAsState()
                val kw = remember(settings.homeLabel) {
                    settings.homeLabel.split(' ', '·', ',', '，', '-')
                        .map { it.trim() }
                        .filter { it.length >= 2 }
                }
                WeatherStrip(
                    alerts = weather,
                    keywords = kw,
                    localOnly = settings.weatherLocalOnly,
                    compact = !wide
                )
                HLine()
            }
        }

        if (settings.homeLat == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(p.amber.copy(alpha = 0.06f))
                    .clickable { onOpenSettings() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QIcon(QI.Pin, p.amber, 13.dp)
                Spacer(Modifier.width(7.dp))
                Text(
                    "尚未设置位置：距离、P/S 波到时与震度估算需要你的坐标",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.amber,
                    modifier = Modifier.weight(1f)
                )
                QIcon(QI.Chevron, p.amber, 13.dp)
            }
        }

        if (snapshot.error != null) {
            Row(
                Modifier.fillMaxWidth().background(p.red.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QIcon(QI.Warning, p.red, 13.dp)
                Spacer(Modifier.width(6.dp))
                Text("数据源异常：${snapshot.error}", style = MaterialTheme.typography.bodySmall, color = p.red)
            }
        }

        // 工具条：数值筛选保留文字（它们是阈值不是按钮），其它一律图标 + 悬停提示
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(0.0, 2.5, 4.0, 5.5).forEach { m ->
                HChip(
                    text = if (m == 0.0) "全" else "${Fmt.num(m, 1)}",
                    selected = minMag == m,
                    onClick = { minMag = m },
                    modifier = Modifier.padding(end = 2.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            SortBtn(sort) { sort = SortMode.entries[(sort.ordinal + 1) % SortMode.entries.size] }
            Spacer(Modifier.width(2.dp))
            SearchBox(query, { query = it })
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(2.dp))
                Text(
                    "${filtered.size} 条",
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 8.5.sp,
                    color = p.textDim,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        HLine()

        if (wide) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("24 小时震级时序", style = QType.label, color = p.textDim)
                    Spacer(Modifier.weight(1f))
                    Text("点大小 = 震级 · 颜色 = 强度", style = QType.monoLabel, color = p.textDim)
                }
                com.lira.quakehub.ui.components.MagnitudeTimeChart(
                    quakes = snapshot.quakes,
                    nowMs = now,
                    hoursSpan = 24.0,
                    height = 118.dp,
                    zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL
                )
            }
            HLine()
        }

        if (!wide) {
            if (filtered.isEmpty()) {
                EmptyHint(if (snapshot.loading) "正在拉取多源数据…" else "暂无符合条件的记录")
            } else {
                QuakeList(filtered, homeLat, homeLon, now, null, onSelect, Modifier.fillMaxSize())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(0.56f).fillMaxHeight()) {
                    if (filtered.isEmpty()) {
                        EmptyHint(if (snapshot.loading) "正在拉取多源数据…" else "暂无符合条件的记录")
                    } else {
                        QuakeList(filtered, homeLat, homeLon, now, selectedUid, onSelect, Modifier.fillMaxSize())
                    }
                }
                VLine()
                Column(Modifier.weight(0.44f).fillMaxHeight()) {
                    if (selected == null) {
                        EmptyHint("从左侧选择一条事件，查看波到时、影响估计与源交叉校验")
                    } else {
                        EventDetail(container, selected, settings, snapshot.quakes, null, onOpenMap)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuakeList(
    list: List<Quake>,
    homeLat: Double?,
    homeLon: Double?,
    now: Long,
    selectedUid: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    if (list.isEmpty()) {
        EmptyHint("暂无符合条件的记录")
        return
    }
    val newest = list.first()
    val rest = list.drop(1)
    Column(modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
        // ── 框一：最新 ──
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(p.surfaceHigh)
                .border(1.dp, p.line, RoundedCornerShape(8.dp))
        ) {
            BoxTitle("最新", "1 条")
            HLine(color = p.line)
            QuakeRow(newest, homeLat, homeLon, now, newest.uid == selectedUid, true, flat = true) {
                onSelect(newest.uid)
            }
        }
        Spacer(Modifier.height(8.dp))
        // ── 框二：历史 ──
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(p.surfaceHigh)
                .border(1.dp, p.line, RoundedCornerShape(8.dp))
        ) {
            BoxTitle("历史", "${rest.size} 条")
            HLine(color = p.line)
            if (rest.isEmpty()) {
                EmptyHint("24 小时内没有更早的事件")
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(rest, key = { _, q -> q.uid }) { _, q ->
                        QuakeRow(q, homeLat, homeLon, now, q.uid == selectedUid, false, flat = true) {
                            onSelect(q.uid)
                        }
                        HLine(color = p.line.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

/** 分组框的居中标题条：标题居中，条数靠右 */
@Composable
private fun BoxTitle(title: String, count: String) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(26.dp)) {
        Text(
            title,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.SemiBold,
            color = p.text,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.Center)
        )
        Text(
            count,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            color = p.textDim,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 9.dp)
        )
    }
}

@Composable
private fun QuakeRow(
    q: Quake,
    homeLat: Double?,
    homeLon: Double?,
    now: Long,
    selected: Boolean,
    isLatest: Boolean,
    flat: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val dist = q.distanceTo(homeLat, homeLon)
    val mc = magColor(q.mag)
    val sh = quakeShindoColor(q)
    val shLabel = quakeShindoLabel(q)
    val onMag = if (mc.luminance() > 0.62f) Color(0xFF14100A) else Color.White
    // 卡片式：每条事件一块，左边是「震级」大色块（SREV 把最大震度做成块，我们把震级做成块）
    Box(
        if (flat) Modifier.fillMaxWidth()
        else Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (flat) Modifier.background(if (selected) p.surfaceHigher else Color.Transparent)
                    else Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) p.surfaceHigher else p.surface)
                        .border(
                            1.dp,
                            if (selected) p.accent.copy(alpha = 0.55f) else p.line,
                            RoundedCornerShape(8.dp)
                        )
                )
                .clickable { onClick() }
                .padding(end = 7.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.height(46.dp)) {
                Box(
                    Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(
                            when {
                                isLatest -> p.accent
                                selected -> p.text.copy(alpha = 0.5f)
                                else -> Color.Transparent
                            }
                        )
                )
                Column(
                    Modifier
                        .width(48.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(mc),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "震级",
                        fontSize = 7.5.sp,
                        lineHeight = 8.sp,
                        letterSpacing = 0.4.sp,
                        color = onMag.copy(alpha = 0.8f),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        Fmt.num(q.mag, 1),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 19.sp,
                        lineHeight = 20.sp,
                        letterSpacing = (-0.5).sp,
                        fontWeight = FontWeight.Bold,
                        color = onMag,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        q.place,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (sh != null && shLabel != null) {
                        Spacer(Modifier.width(4.dp))
                        ShindoTag(shLabel, sh)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (q.status == "synthetic") "SYN" else (q.contributors.firstOrNull()?.source?.uppercase() ?: "---"),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        lineHeight = 9.sp,
                        letterSpacing = 0.3.sp,
                        color = if (q.status == "synthetic") p.amber else p.textDim.copy(alpha = 0.65f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    Fmt.time(q.timeMs),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = p.textDim,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "深 ${Fmt.num(q.depthKm, 0)}km",
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        color = p.text.copy(alpha = 0.9f),
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.width(3.dp).height(11.dp).background(depthBarColor2(q.depthKm)))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        dist?.let { if (it < 10) "${Fmt.num(it, 1)}km" else "${Fmt.num(it, 0)}km" } ?: "—",
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        color = if ((dist ?: 9999.0) < 300.0) p.accent else p.textDim,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** 深度色条（列表版，和 hero 同一套分档） */
private fun depthBarColor2(km: Double): Color = when {
    km < 30 -> Color(0xFFE2703A)
    km < 70 -> Color(0xFFD9A227)
    km < 300 -> Color(0xFF3E8FB0)
    else -> Color(0xFF5B6F8C)
}

/** 图标按钮：只有图形和悬停提示，没有文字标签 */
@Composable
private fun IconAction(icon: QI, tip: String, color: Color, onClick: () -> Unit) {
    Tip(tip, TipSide.Left) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .border(1.dp, LocalPalette.current.line, RoundedCornerShape(7.dp))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) { QIcon(icon, color, 14.dp) }
    }
}

/** 排序：一枚图标循环三种模式，文字只出现在悬停提示里 */
@Composable
private fun SortBtn(sort: SortMode, onCycle: () -> Unit) {
    val p = LocalPalette.current
    val icon = when (sort) {
        SortMode.Time -> QI.Clock
        SortMode.Mag -> QI.Analytics
        SortMode.Dist -> QI.Pin
    }
    Tip("排序：${sort.label}", TipSide.Left) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .clickable { onCycle() },
            contentAlignment = Alignment.Center
        ) { QIcon(icon, p.textDim, 14.dp) }
    }
}

/** 搜索：默认只有一枚放大镜，点开才展开输入框 */
@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    var open by remember { mutableStateOf(value.isNotEmpty()) }
    if (!open) {
        Tip("搜索地区", TipSide.Left) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .clickable { open = true },
                contentAlignment = Alignment.Center
            ) { QIcon(QI.Search, p.textDim, 14.dp) }
        }
    } else {
        Row(
            Modifier
                .widthIn(min = 120.dp, max = 190.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(p.surfaceHigh)
                .border(1.dp, p.accent.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                .padding(start = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QIcon(QI.Search, p.textDim, 12.dp)
            Spacer(Modifier.width(5.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        "地区",
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = p.textDim.copy(alpha = 0.6f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = p.text
                    ),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onChange(""); open = false },
                contentAlignment = Alignment.Center
            ) { QIcon(QI.Close, p.textDim, 11.dp) }
        }
    }
}

@Composable
private fun MetricInline(label: String, value: String, unit: String?) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.End) {
        Text(label, style = QType.label, fontSize = 8.sp, color = p.textDim, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = QType.numeric, color = p.text, fontSize = 13.sp)
            if (unit != null) Text(unit, style = QType.monoLabel, fontSize = 8.5.sp, color = p.textDim)
        }
    }
}

// ------------------------------------------------------------------ 事件详情

@Composable
fun EventDetail(
    container: AppContainer,
    q: Quake,
    settings: AppSettings,
    pool: List<Quake>,
    onBack: (() -> Unit)?,
    onOpenMap: ((String) -> Unit)? = null
) {
    val p = LocalPalette.current
    val now = rememberNow(1000)
    val context = LocalContext.current
    val homeLat = settings.homeLat
    val homeLon = settings.homeLon

    val epicentral = q.distanceTo(homeLat, homeLon)
    val arrival = epicentral?.let { TravelTime.compute(q.depthKm, it) }
    val pAt = arrival?.let { q.timeMs + (it.tPSec * 1000).toLong() }
    val sAt = arrival?.let { q.timeMs + (it.tSSec * 1000).toLong() }
    val pga = epicentral?.let { Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, it)) }
    val shindo = pga?.let { Shaking.instrumentedIntensity(it) }
    val csis = pga?.let { Shaking.csisIntensity(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        if (onBack != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onBack() }.padding(bottom = 10.dp)) {
                QIcon(QI.Back, p.textDim, 16.dp)
                Spacer(Modifier.width(4.dp))
                Text("返回列表", style = MaterialTheme.typography.labelMedium, color = p.textDim)
            }
        }

        Panel(contentPadding = 14.dp) {
            Row(verticalAlignment = Alignment.Top) {
                MagBadge(q.mag, 58.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(q.place, style = MaterialTheme.typography.titleMedium, color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TinyChip(if (q.status == "reviewed") "正式测定" else "自动测定",
                            if (q.status == "reviewed") p.accent else p.amber)
                        Spacer(Modifier.width(5.dp))
                        TinyChip("${q.contributors.size} 源", p.textDim)
                        if (q.intensity != null) {
                            Spacer(Modifier.width(5.dp))
                            TinyChip("烈度 ${Fmt.num(q.intensity, 0)}", p.amber)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            HLine()
            Spacer(Modifier.height(10.dp))
            KVRow("发震时刻", Fmt.full(q.timeMs, Fmt.LOCAL) + "  本地")
            KVRow("UTC", Fmt.full(q.timeMs, Fmt.UTC))
            KVRow("坐标", "${Geo.formatLat(q.lat)}  ${Geo.formatLon(q.lon)}")
            KVRow("深度", "${Fmt.num(q.depthKm, 1)} km")
            KVRow("震级", "M${Fmt.num(q.mag, 1)}  (${q.magType})", magColor(q.mag))
            KVRow("能量", formatEnergy(q.energyJoules))
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onOpenMap != null) {
                    IconAction(QI.Globe, "在地图上定位", p.accent) { onOpenMap(q.uid) }
                    Spacer(Modifier.width(4.dp))
                }
                if (q.url != null) {
                    IconAction(QI.Export, "打开数据源页面", p.textDim) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(q.url)))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "影响估计", subtitle = if (epicentral == null) "未设置位置" else "基于经验衰减式") {
            if (epicentral == null || arrival == null || pga == null || shindo == null || csis == null) {
                Text(
                    "在「设置」中开启定位或填写坐标后，可计算该事件到你所在位置的波到时与震动强度。",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        KVRow("震中距", "${Fmt.num(epicentral, 1)} km  ${Geo.compass(Geo.bearingDeg(homeLat!!, homeLon!!, q.lat, q.lon))}方向")
                        KVRow("震源距", "${Fmt.num(arrival.hypocentralKm, 1)} km")
                        KVRow("P 波", Fmt.time(pAt!!) + "  (t+${Fmt.num(arrival.tPSec, 1)} s)")
                        KVRow("S 波", Fmt.time(sAt!!) + "  (t+${Fmt.num(arrival.tSSec, 1)} s)")
                        KVRow("S-P", "${Fmt.num(arrival.spSec, 1)} s", p.amber)
                    }
                }
                Spacer(Modifier.height(8.dp))
                val remainP = pAt!! - now
                val remainS = sAt!! - now
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.surfaceHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(if (remainP > 0) p.amber else if (remainS > 0) p.accent else p.textDim, 6.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        when {
                            remainP > 0 -> "P 波预计 ${remainP / 1000} s 后到达，S 波 ${remainS / 1000} s 后到达"
                            remainS > 0 -> "P 波已到达 ${-remainP / 1000} s，S 波尚有 ${remainS / 1000} s"
                            now - (sAt) < 10 * 60_000L -> "主要震动已通过 ${(now - sAt) / 60_000} 分钟"
                            else -> "该事件的主要震动已过去"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remainP > 0) p.amber else p.text
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMini("推定 PGA", "${Fmt.num(pga, 0)}", "gal", p.text)
                    StatMini("日本震度", Shaking.shindoLabel(shindo), null, magColor(shindo + 1.4))
                    StatMini("中国烈度", Shaking.csisLabel(csis), null, p.amber)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "PGA 由福岛·田中(1990)衰减式估算，震度按计测震度经验式换算，仅作量级参考。",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim,
                    fontSize = 10.sp
                )
            }
        }

        if (settings.showSynthetic && arrival != null) {
            Spacer(Modifier.height(10.dp))
            Panel(title = "到时示意", subtitle = "合成包络 · 非实测波形") {
                SyntheticTrace(arrival, q.mag)
                Spacer(Modifier.height(4.dp))
                Text(
                    "横轴为时间轴，绿色 P 标记与橙色 S 标记按均匀速度模型落在相应位置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Panel(title = "周边 7 天事件分布", subtitle = "以你为圆心") {
            val nearby = pool.filter { it.timeMs > now - 7L * 24 * 3600_000 }
            PolarPlot(nearby, homeLat, homeLon, 3000.0, height = 240.dp)
            if (homeLat == null) {
                Text("未设置位置，无法绘制以你为中心的分布。", style = MaterialTheme.typography.bodySmall, color = p.textDim)
            }
        }

        Spacer(Modifier.height(10.dp))
        Panel(title = "源交叉校验", subtitle = "同一事件的多源测定") {
            q.contributors.sortedBy { it.source }.forEach { c ->
                val src = FeedSource.fromId(c.source)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(if (c.status == "reviewed") p.accent else p.amber, 5.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(src.short, style = QType.numericSmall, color = p.text, modifier = Modifier.width(44.dp))
                    Text(src.label, style = MaterialTheme.typography.bodySmall, color = p.textDim, modifier = Modifier.weight(1f))
                    Text("M${Fmt.num(c.mag, 1)}", style = QType.numericSmall, color = magColor(c.mag))
                    Spacer(Modifier.width(10.dp))
                    Text("${Fmt.num(c.depthKm, 0)} km", style = QType.numericSmall, color = p.textDim)
                }
            }
            if (q.contributors.size > 1) {
                val mags = q.contributors.map { it.mag }
                val spread = mags.max() - mags.min()
                Spacer(Modifier.height(6.dp))
                HLine()
                Spacer(Modifier.height(6.dp))
                Text(
                    "各源最大震级差 ${Fmt.num(spread, 1)}，深度差 ${Fmt.num(q.contributors.maxOf { it.depthKm } - q.contributors.minOf { it.depthKm }, 0)} km",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "数据来源：CENC / JMA / USGS / EMSC / GFZ。本页数值为观测与经验估算，不构成地震预报。",
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim.copy(alpha = 0.75f),
            fontSize = 10.sp
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatMini(label: String, value: String, unit: String?, color: Color) {
    val p = LocalPalette.current
    Column(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(p.surfaceHigh)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, style = QType.label, color = p.textDim)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = QType.numeric, fontSize = 16.sp, color = color)
            if (unit != null) {
                Spacer(Modifier.width(2.dp))
                Text(unit, style = QType.monoLabel, color = p.textDim, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

private fun formatEnergy(j: Double): String {
    if (j <= 0) return "—"
    val units = listOf("J", "kJ", "MJ", "GJ", "TJ", "PJ", "EJ")
    var v = j
    var i = 0
    while (v >= 1000 && i < units.lastIndex) {
        v /= 1000.0
        i++
    }
    return String.format(java.util.Locale.US, "%.2f %s", v, units[i])
}

@Suppress("unused")
private fun absSigned(v: Double): Double = abs(v)