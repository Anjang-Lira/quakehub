package com.lira.quakehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.analysis.ActivityIndexer
import com.lira.quakehub.analysis.Aftershock
import com.lira.quakehub.analysis.SeismicStats
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.components.ActivityGauge
import com.lira.quakehub.ui.components.GhostButton
import com.lira.quakehub.ui.components.GrChart
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.HLine
import com.lira.quakehub.ui.components.KVRow
import com.lira.quakehub.ui.components.OmoriChart
import com.lira.quakehub.ui.components.Panel
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.ScreenHead
import com.lira.quakehub.ui.components.VLine
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo

@Composable
fun InferenceScreen(
    container: AppContainer,
    snapshot: FeedSnapshot,
    settings: AppSettings,
    wide: Boolean
) {
    val p = LocalPalette.current
    var radius by remember { mutableStateOf(1000) }
    var windowDays by remember { mutableStateOf(30) }
    var pool by remember { mutableStateOf<List<Quake>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(windowDays, snapshot.lastSuccessMs) {
        loading = true
        val now = System.currentTimeMillis()
        pool = container.repository.history(now - windowDays * 24L * 3600_000, now, 0.0, 6000)
        loading = false
    }

    val scoped = remember(pool, radius, settings.homeLat, settings.homeLon) {
        val lat = settings.homeLat
        val lon = settings.homeLon
        if (lat == null || lon == null || radius >= 20000) pool
        else pool.filter { Geo.distanceKm(lat, lon, it.lat, it.lon) <= radius }
    }

    val stats = remember(scoped, windowDays) { SeismicStats.analyze(scoped, windowDays.toDouble()) }
    val activity = remember(scoped) { ActivityIndexer.compute(scoped) }
    val mainshock = remember(scoped) { scoped.maxByOrNull { it.mag } }
    val forecast = remember(scoped, mainshock) {
        mainshock?.let { Aftershock.forecast(it, scoped) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHead(
            title = "震情推测",
            subtitle = "基于本地归档 ${scoped.size} 条事件的统计推断 · 样本置信度 ${stats.confidence}"
        ) {
            if (loading) Text("计算中…", style = QType.monoLabel, color = p.textDim)
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("范围", style = QType.label, color = p.textDim)
            Spacer(Modifier.width(6.dp))
            listOf(300 to "300km", 1000 to "1000km", 3000 to "3000km", 20000 to "全球").forEach {
                HChip(it.second, radius == it.first, { radius = it.first }, Modifier.padding(end = 5.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("窗口", style = QType.label, color = p.textDim)
            Spacer(Modifier.width(6.dp))
            listOf(7 to "7 天", 30 to "30 天", 90 to "90 天").forEach {
                HChip(it.second, windowDays == it.first, { windowDays = it.first }, Modifier.padding(end = 5.dp))
            }
            Spacer(Modifier.weight(1f))
            if (settings.homeLat == null) {
                Text("未定位：按全球统计", style = QType.monoLabel, color = p.amber)
            }
        }
        HLine()

        val content: @Composable () -> Unit = {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Panel(Modifier.weight(1f), title = "活动指数", subtitle = "0–100 综合评分") {
                        ActivityGauge(activity.total, activity.level, height = 132.dp)
                        Spacer(Modifier.height(4.dp))
                        activity.components.forEach { c ->
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.name, style = MaterialTheme.typography.bodySmall, color = p.textDim, modifier = Modifier.weight(1f))
                                    Text("${Fmt.num(c.score, 0)}", style = QType.numericSmall, color = p.text)
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier
                                            .width(54.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(p.surfaceHigher)
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth((c.score / 100.0).toFloat().coerceIn(0f, 1f))
                                                .height(3.dp)
                                                .background(p.accent)
                                        )
                                    }
                                }
                                Text(c.detail, style = QType.monoLabel, color = p.textDim.copy(alpha = 0.75f), fontSize = 9.sp)
                            }
                        }
                    }
                    if (wide) {
                        Panel(Modifier.weight(1f), title = "Gutenberg–Richter", subtitle = "log₁₀N–M 拟合") {
                            GrChart(stats, height = 200.dp)
                            HLine()
                            Spacer(Modifier.height(6.dp))
                            KVRow("b 值", stats.bValue?.let { Fmt.num(it, 2) } ?: "样本不足", p.accent)
                            KVRow("Mc", Fmt.num(stats.mc, 1))
                            KVRow("a 值", stats.fit?.let { Fmt.num(it.a, 2) } ?: "—")
                            KVRow("样本", "${stats.sampleSize} 条 / ${windowDays} 天")
                            KVRow("日频次", "${Fmt.num(stats.ratePerDay, 1)} / 天")
                            KVRow("最大震级", "M${Fmt.num(stats.maxMag, 1)}", magColor(stats.maxMag))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Panel(title = "未来地震概率", subtitle = "泊松过程 · 基于观察速率外推") {
                    if (stats.probabilities.isEmpty()) {
                        Text("样本不足，无法给出概率估计。建议扩大范围或延长窗口，并保持后台刷新以累积归档。", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    } else {
                        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                            Text("震级", style = QType.label, color = p.textDim, modifier = Modifier.width(70.dp))
                            Text("7 天内", style = QType.label, color = p.textDim, modifier = Modifier.weight(1f))
                            Text("30 天内", style = QType.label, color = p.textDim, modifier = Modifier.weight(1f))
                        }
                        HLine()
                        stats.probabilities.chunked(2).forEach { pair ->
                            val m = pair.first().mag
                            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("M≥${Fmt.num(m, 1)}", style = QType.numeric, color = magColor(m), modifier = Modifier.width(70.dp))
                                pair.forEach { pp ->
                                    Column(Modifier.weight(1f)) {
                                        Text("${Fmt.num(pp.probability * 100, 1)}%", style = QType.numeric, color = p.text, fontSize = 15.sp)
                                        Text("期望 ${Fmt.num(pp.expectedCount, 2)} 次", style = QType.monoLabel, color = p.textDim)
                                    }
                                }
                            }
                            HLine()
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "以 M≥Mc 的观测年化速率按 G-R 关系外推；小样本下方差很大，仅表示相对量级。",
                            style = MaterialTheme.typography.bodySmall, color = p.textDim, fontSize = 10.sp
                        )
                    }
                }

                if (!wide) {
                    Spacer(Modifier.height(10.dp))
                    Panel(title = "Gutenberg–Richter", subtitle = "log₁₀N–M 拟合") {
                        GrChart(stats, height = 190.dp)
                        KVRow("b 值", stats.bValue?.let { Fmt.num(it, 2) } ?: "样本不足", p.accent)
                        KVRow("Mc", Fmt.num(stats.mc, 1))
                        KVRow("样本", "${stats.sampleSize} 条")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Panel(
                    title = "余震序列推演",
                    subtitle = if (forecast == null) "未识别到可拟合的序列" else "主震 M${Fmt.num(forecast.mainshock.mag, 1)} · ${forecast.sequence.size} 次余震"
                ) {
                    if (forecast == null) {
                        Text(
                            "当选定范围内出现 M≥4.0 且伴随 3 次以上近邻事件时，将自动套用修正大森定律拟合衰减曲线。",
                            style = MaterialTheme.typography.bodySmall, color = p.textDim
                        )
                    } else {
                        Text(
                            forecast.mainshock.place,
                            style = MaterialTheme.typography.bodySmall,
                            color = p.text,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(8.dp))
                        OmoriChart(forecast, height = 160.dp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCell("p 值", Fmt.num(forecast.p, 2), Modifier.weight(1f))
                            StatCell("未来 24h", "${Fmt.num(forecast.expected24h, 1)} 次", Modifier.weight(1f))
                            StatCell("未来 7 天", "${Fmt.num(forecast.expected7d, 1)} 次", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "n(t)=K/(t+c)^p，c=1.2 h，p 在 0.6–1.6 网格最小二乘搜索；柱为观测频次/小时。",
                            style = MaterialTheme.typography.bodySmall, color = p.textDim, fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                WaveCalculator()

                Spacer(Modifier.height(12.dp))
                Panel(title = "说明", contentPadding = 12.dp) {
                    Text(
                        "本页全部数值是统计推断，不是地震预报。地震短临预测目前没有可靠方法；" +
                            "这里给出的概率、b 值、余震衰减只用于理解当前序列的相对活跃程度。" +
                            "数据规模取决于本地归档量，首次使用样本少时结论不稳定。",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textDim,
                        fontSize = 10.5.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        content()
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(p.surfaceHigh)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, style = QType.label, color = p.textDim)
        Spacer(Modifier.height(2.dp))
        Text(value, style = QType.numeric, color = p.text, fontSize = 15.sp)
    }
}

@Composable
private fun WaveCalculator() {
    val p = LocalPalette.current
    var magText by remember { mutableStateOf("6.5") }
    var distText by remember { mutableStateOf("80") }
    var depthText by remember { mutableStateOf("10") }

    val mag = magText.toDoubleOrNull() ?: 0.0
    val dist = distText.toDoubleOrNull() ?: 0.0
    val depth = depthText.toDoubleOrNull() ?: 0.0
    val arrival = TravelTime.compute(depth, dist)
    val pga = Shaking.pgaGal(mag, arrival.hypocentralKm)
    val shindo = Shaking.instrumentedIntensity(pga)
    val csis = Shaking.csisIntensity(pga)

    Panel(title = "到时 / 震度手算", subtitle = "输入震级、震中距、深度") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("震级 M", magText, { magText = it }, Modifier.weight(1f))
            NumField("震中距 km", distText, { distText = it }, Modifier.weight(1f))
            NumField("深度 km", depthText, { depthText = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        KVRow("S-P 时间", "${Fmt.num(arrival.spSec, 1)} s", p.amber)
        KVRow("P 波走时", "${Fmt.num(arrival.tPSec, 1)} s")
        KVRow("S 波走时", "${Fmt.num(arrival.tSSec, 1)} s")
        KVRow("推定 PGA", "${Fmt.num(pga, 0)} gal")
        KVRow("日本震度", Shaking.shindoLabel(shindo), magColor(shindo + 1.4))
        KVRow("中国烈度", Shaking.csisLabel(csis), p.amber)
        Spacer(Modifier.height(4.dp))
        Text(
            "S-P 时间 ≈ 距离 ÷ 8 km/s，可用于粗略判断震中距。",
            style = MaterialTheme.typography.bodySmall, color = p.textDim, fontSize = 10.sp
        )
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, style = QType.label, color = p.textDim)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(p.surfaceHigh)
                .border(1.dp, p.line, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }) },
                singleLine = true,
                textStyle = QType.numeric.copy(color = p.text),
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
    }
}