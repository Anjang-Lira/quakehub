package com.lira.quakehub.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.components.DailyActivityChart
import com.lira.quakehub.ui.components.DepthHistogram
import com.lira.quakehub.ui.components.EmptyHint
import com.lira.quakehub.ui.components.GhostButton
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.HLine
import com.lira.quakehub.ui.components.MagBadge
import com.lira.quakehub.ui.components.Panel
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.ScreenHead
import com.lira.quakehub.ui.components.StatBlock
import com.lira.quakehub.ui.components.VLine
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.rememberNow
import com.lira.quakehub.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private data class Range(val label: String, val days: Int)

@Composable
fun HistoryScreen(
    container: AppContainer,
    settings: AppSettings,
    wide: Boolean,
    onOpenEvent: (String) -> Unit
) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val now = rememberNow(30_000)
    var range by remember { mutableStateOf(Range("7 天", 7)) }
    var minMag by remember { mutableStateOf(0.0) }
    var list by remember { mutableStateOf<List<Quake>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var exportPath by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableStateOf(0) }

    LaunchedEffect(range, minMag, reloadTick) {
        loading = true
        val to = System.currentTimeMillis()
        val from = if (range.days == 0) 0L else to - range.days * 24L * 3600_000
        list = container.repository.history(from, to, minMag, 5000)
        loading = false
    }

    val maxMag = list.maxOfOrNull { it.mag } ?: 0.0
    val meanDepth = if (list.isEmpty()) 0.0 else list.map { it.depthKm }.average()
    val totalEnergy = list.sumOf { it.energyJoules }
    val eqMag = if (totalEnergy > 0) (Math.log10(totalEnergy) - 4.8) / 1.5 else 0.0

    val days = remember(list, range, now) {
        buildDays(list, range, now)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHead(
            title = "历史记录",
            subtitle = "本地归档 ${list.size} 条 · ${if (range.days == 0) "全部时间" else "近 ${range.days} 天"} · 库容 ${settings.minMagStore} 级以上"
        ) {
            GhostButton("刷新", QI.Refresh, { reloadTick++ })
            GhostButton("导出 CSV", QI.Download, {
                scope.launch {
                    val f = container.repository.exportCsv(list)
                    exportPath = f.absolutePath
                }
            })
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("时间", style = QType.label, color = p.textDim)
            Spacer(Modifier.width(6.dp))
            listOf(
                Range("24h", 1), Range("7 天", 7), Range("30 天", 30), Range("90 天", 90), Range("全部", 0)
            ).forEach {
                HChip(it.label, range == it, { range = it }, Modifier.padding(end = 5.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("震级", style = QType.label, color = p.textDim)
            Spacer(Modifier.width(6.dp))
            listOf(0.0, 2.5, 4.0, 5.0).forEach {
                HChip(
                    if (it == 0.0) "全部" else "≥${Fmt.num(it, 1)}",
                    minMag == it,
                    { minMag = it },
                    Modifier.padding(end = 5.dp)
                )
            }
        }

        if (exportPath != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "已导出：$exportPath",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.clickable { exportPath = null }) {
                    Text("知道了", style = MaterialTheme.typography.labelMedium, color = p.textDim)
                }
            }
        }

        HLine()

        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f), contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatBlock("事件数", "${list.size}", "次", p.text, Modifier.weight(1f))
                    VLine(modifier = Modifier.height(30.dp))
                    Spacer(Modifier.width(12.dp))
                    StatBlock("最大震级", Fmt.num(maxMag, 1), "M", magColor(maxMag), Modifier.weight(1f))
                    if (wide) {
                        VLine(modifier = Modifier.height(30.dp))
                        Spacer(Modifier.width(12.dp))
                        StatBlock("平均深度", Fmt.num(meanDepth, 0), "km", p.text, Modifier.weight(1f))
                        VLine(modifier = Modifier.height(30.dp))
                        Spacer(Modifier.width(12.dp))
                        StatBlock("累计能量", Fmt.num(eqMag, 1), "M当量", p.amber, Modifier.weight(1f))
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(if (wide) 1.4f else 1f), title = "每日频次 / 最大震级", subtitle = "柱=次数 线=最大震级") {
                DailyActivityChart(days, height = 140.dp)
            }
            if (wide) {
                Panel(Modifier.weight(1f), title = "震源深度分布", subtitle = "km 分档") {
                    DepthHistogram(list, height = 140.dp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("时间", style = QType.label, color = p.textDim, modifier = Modifier.width(86.dp))
                Text("M", style = QType.label, color = p.textDim, modifier = Modifier.width(38.dp))
                Text("位置", style = QType.label, color = p.textDim, modifier = Modifier.weight(1f))
                if (wide) Text("深度", style = QType.label, color = p.textDim, modifier = Modifier.width(58.dp))
                if (wide) Text("源", style = QType.label, color = p.textDim, modifier = Modifier.width(56.dp))
                Text("距离", style = QType.label, color = p.textDim, modifier = Modifier.width(58.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            HLine()
            if (list.isEmpty()) {
                EmptyHint(if (loading) "读取本地库…" else "该条件下暂无记录。切换实时观测页刷新后，事件会持续归档到这里。")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.uid }) { q ->
                        HistoryRow(q, settings.homeLat, settings.homeLon, wide) { onOpenEvent(q.uid) }
                        HLine()
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(q: Quake, lat: Double?, lon: Double?, wide: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(Fmt.full(q.timeMs).substring(5, 16), style = QType.numericSmall, color = p.textDim, modifier = Modifier.width(86.dp))
        Text(Fmt.num(q.mag, 1), style = QType.numeric.copy(fontSize = 12.sp), color = magColor(q.mag), modifier = Modifier.width(38.dp))
        Text(q.place, style = MaterialTheme.typography.bodySmall, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (wide) {
            Text("${Fmt.num(q.depthKm, 0)}", style = QType.numericSmall, color = p.textDim, modifier = Modifier.width(58.dp))
            Text("${q.contributors.size}", style = QType.numericSmall, color = p.textDim, modifier = Modifier.width(56.dp))
        }
        val d = q.distanceTo(lat, lon)
        Text(
            d?.let { Fmt.num(it, 0) } ?: "—",
            style = QType.numericSmall,
            color = p.textDim,
            modifier = Modifier.width(58.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

private fun buildDays(list: List<Quake>, range: Range, now: Long): List<Triple<Long, Int, Double>> {
    val days = if (range.days == 0) {
        list.lastOrNull()?.let {
            ((now - it.timeMs) / (24L * 3600_000)).toInt().coerceIn(1, 90)
        } ?: 7
    } else range.days
    val today = Fmt.dayKey(now)
    val out = ArrayList<Triple<Long, Int, Double>>()
    for (i in days - 1 downTo 0) {
        val d: LocalDate = today.minusDays(i.toLong())
        val start = d.atStartOfDay(Fmt.LOCAL).toInstant().toEpochMilli()
        val end = d.plusDays(1).atStartOfDay(Fmt.LOCAL).toInstant().toEpochMilli()
        val inDay = list.filter { it.timeMs in start until end }
        out += Triple(start, inDay.size, inDay.maxOfOrNull { it.mag } ?: 0.0)
    }
    return out
}