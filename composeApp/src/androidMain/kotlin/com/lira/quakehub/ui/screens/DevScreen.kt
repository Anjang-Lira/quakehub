package com.lira.quakehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.Contribution
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.data.Quake
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.components.GhostButton
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.HLine
import com.lira.quakehub.ui.components.KVRow
import com.lira.quakehub.ui.components.Panel
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.Toggle
import com.lira.quakehub.util.Fmt
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * 开发者面板：注入模拟地震、批量造序列、测试提示音与朗读、查看运行期诊断。
 * 注入的事件 status = "synthetic"，不进归档库，界面会打「模拟」标签。
 */
@Composable
fun DevPanel(
    container: AppContainer,
    snapshot: FeedSnapshot,
    settings: AppSettings,
    dbCount: Int,
    onRefreshDbCount: () -> Unit
) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current

    // 模拟参数
    var mag by remember { mutableStateOf(6.5) }
    var depth by remember { mutableStateOf(10.0) }
    var shindo by remember { mutableStateOf("5+") }
    var lat by remember { mutableStateOf(Fmt.num(settings.homeLat ?: 22.817, 3)) }
    var lon by remember { mutableStateOf(Fmt.num(settings.homeLon ?: 108.366, 3)) }
    var place by remember { mutableStateOf("模拟事件 · 南宁西乡塘") }
    var msg by remember { mutableStateOf<String?>(null) }

    fun inject(
        m: Double,
        d: Double,
        la: Double,
        lo: Double,
        nm: String,
        sh: String?,
        atMs: Long = System.currentTimeMillis()
    ) {
        val uid = "SIM-%d-%d".format(atMs, (m * 10).toInt())
        val q = Quake(
            uid = uid,
            timeMs = atMs,
            updatedMs = atMs,
            lat = la,
            lon = lo,
            depthKm = d,
            mag = m,
            magType = "Ms",
            place = nm,
            status = "synthetic",
            shindo = sh,
            contributors = listOf(Contribution("sim", m, d, uid, "automatic"))
        )
        container.repository.injectSynthetic(q)
    }

    fun injectForm() {
        val la = lat.toDoubleOrNull()
        val lo = lon.toDoubleOrNull()
        if (la == null || lo == null || la !in -90.0..90.0 || lo !in -180.0..180.0) {
            msg = "坐标不合法"
            return
        }
        inject(mag, depth, la, lo, place.ifBlank { "模拟事件" }, shindo.ifBlank { null })
        msg = "已注入 M%.1f / 深 %.0f km".format(mag, depth)
    }

    Panel(title = "开发者 · 地震模拟", subtitle = "注入模拟源，验证跟随 / 提示音 / 波面 / 震度场") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("开发者选项", style = MaterialTheme.typography.bodyMedium, color = p.text)
                Text("关闭后本面板隐藏，模拟事件仍留在内存里", style = QType.monoLabel, color = p.textDim, fontSize = 9.5.sp)
            }
            Toggle(settings.devMode, onChange = { v ->
                container.repository.settings.update { it.copy(devMode = v) }
            })
        }
        Spacer(Modifier.height(10.dp))

        Text("预设场景", style = QType.label, color = p.textDim)
        Spacer(Modifier.height(5.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HChip("近场 M6.8", false, {
                    inject(6.8, 12.0, 22.817, 108.366, "广西南宁市西乡塘区（模拟）", "5+")
                    msg = "已注入近场 M6.8"
                })
                HChip("能登 震度6強", false, {
                    inject(6.3, 16.0, 37.50, 137.27, "能登半島沖（模拟）", "6+")
                    msg = "已注入能登 M6.3"
                })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HChip("远场 M7.5", false, {
                    inject(7.5, 30.0, 38.30, 142.37, "日本本州东岸远海（模拟）", "4")
                    msg = "已注入远场 M7.5"
                })
                HChip("深发 600 km", false, {
                    inject(5.9, 600.0, 45.0, 130.0, "黑龙江深发地震（模拟）", "3")
                    msg = "已注入深发地震"
                })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HChip("群震 ×12", false, {
                    val now = System.currentTimeMillis()
                    repeat(12) { i ->
                        val a = i * 0.7
                        inject(
                            3.0 + (i % 4) * 0.4,
                            8.0 + i % 3 * 4,
                            24.30 + sin(a) * 0.25,
                            102.10 + cos(a) * 0.25,
                            "云南通海震群 #${i + 1}（模拟）",
                            null,
                            now - (12 - i) * 6L * 60_000
                        )
                    }
                    msg = "已注入 12 条震群序列（6 分钟间隔）"
                })
                HChip("清空模拟", false, {
                    container.repository.clearSynthetic()
                    msg = "模拟事件已清空"
                })
            }
        }

        Spacer(Modifier.height(12.dp))
        HLine()
        Spacer(Modifier.height(10.dp))

        Text("震级", style = QType.label, color = p.textDim)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(3.0, 4.5, 5.5, 6.5, 7.5, 8.5).forEach { m ->
                HChip("M%.1f".format(m), mag == m, { mag = m })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("深度", style = QType.label, color = p.textDim)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(5.0, 10.0, 30.0, 100.0, 600.0).forEach { d ->
                HChip("%.0f km".format(d), depth == d, { depth = d })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("最大震度（JMA）", style = QType.label, color = p.textDim)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("3", "4", "5-", "5+", "6-", "6+", "7").forEach { s ->
                HChip(s.replace("-", "弱").replace("+", "強"), shindo == s, { shindo = s })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DevField("纬度", lat, { lat = it }, Modifier.weight(1f))
            DevField("经度", lon, { lon = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        DevField("地名", place, { place = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton("注入事件", QI.Warning, { injectForm() }, color = p.amber)
            GhostButton("用我的位置", QI.Pin, {
                settings.homeLat?.let { lat = Fmt.num(it, 3) }
                settings.homeLon?.let { lon = Fmt.num(it, 3) }
                place = "模拟事件 · ${settings.homeLabel}"
                msg = "已填入当前位置"
            })
        }
        msg?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = QType.monoLabel, color = p.accent, fontSize = 9.5.sp)
        }
    }

    Spacer(Modifier.height(10.dp))

    Panel(title = "开发者 · 气象预警模拟", subtitle = "验证浮窗、朗读与轮播链路") {
        var wMsg by remember { mutableStateOf<String?>(null) }

        fun push(level: String, kind: String, region: String) {
            val now = System.currentTimeMillis()
            container.repository.pushWeather(
                com.lira.quakehub.data.WeatherAlert(
                    id = "sim-w-%d".format(now),
                    title = "$region 发布$kind${level}色预警信号",
                    kind = kind,
                    level = level,
                    region = region,
                    timeMs = now,
                    url = "https://www.nmc.cn/"
                )
            )
            wMsg = "已推送 ${level}色$kind：$region"
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HChip("橙·暴雨·南宁", false, { push("橙", "暴雨", "广西壮族自治区南宁市") })
            HChip("红·台风·防城港", false, { push("红", "台风", "广西壮族自治区防城港市") })
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HChip("黄·大雾·桂林", false, { push("黄", "大雾", "广西壮族自治区桂林市") })
            HChip("蓝·大风·北海", false, { push("蓝", "大风", "广西壮族自治区北海市") })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("推送全网最新一条", QI.Globe, {
                scope.launch {
                    val list = container.repository.weather.value
                    val top = list.firstOrNull()
                    if (top == null) wMsg = "还没有拉到预警，先点「立即同步」"
                    else {
                        container.repository.pushWeather(top)
                        wMsg = "已推送：${top.region} ${top.kind}"
                    }
                }
            }, color = p.accent)
            GhostButton("立即同步", QI.Refresh, {
                scope.launch {
                    runCatching { container.repository.refreshWeather(force = true) }
                    wMsg = "已请求同步，共 ${container.repository.weather.value.size} 条"
                }
            })
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "推送按当前设置走：浮窗 ${if (settings.weatherFloat) "开" else "关"} · " +
                "停留 ${settings.weatherFloatSec}s · 朗读 ${if (settings.weatherTtsNew) "开" else "关"}",
            style = QType.monoLabel, color = p.textDim, fontSize = 9.5.sp
        )
        wMsg?.let {
            Spacer(Modifier.height(5.dp))
            Text(it, style = QType.monoLabel, color = p.accent, fontSize = 9.5.sp)
        }
    }

    Spacer(Modifier.height(10.dp))

    Panel(title = "开发者 · GlobalQuake 端点", subtitle = "实验性源需要自备 JSON 端点") {
        var ep by remember { mutableStateOf(settings.gqEndpoint) }
        var gqMsg by remember { mutableStateOf<String?>(null) }

        Text(
            "兼容三种 JSON：数组 / {quakes:[…]} / GeoJSON features；" +
                "字段接受 lat/lon(depth)、(magnitude|mag)、(time|timeMs|originTime)，" +
                "时间支持秒、毫秒与 ISO。官方无公开接口，端点自备。",
            style = QType.monoLabel, color = p.textDim, fontSize = 9.sp, lineHeight = 13.sp
        )
        Spacer(Modifier.height(6.dp))
        DevField("端点 URL", ep, { ep = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton("保存", QI.Check, {
                container.repository.settings.update { it.copy(gqEndpoint = ep.trim()) }
                gqMsg = "已保存"
            }, color = p.accent)
            GhostButton("拉取一次", QI.Refresh, {
                container.repository.settings.update { it.copy(gqEndpoint = ep.trim()) }
                scope.launch {
                    gqMsg = "拉取中…"
                    runCatching { container.repository.refresh() }
                    val st = container.repository.snapshot.value.statuses
                        .firstOrNull { it.source == com.lira.quakehub.data.FeedSource.GQ }
                    gqMsg = when {
                        st == null -> "该源未启用（设置 → 数据源）"
                        st.ok -> "成功 ${st.count} 条 · ${st.latencyMs} ms"
                        else -> "失败：${st.error ?: "未知"}"
                    }
                }
            })
            if (com.lira.quakehub.data.FeedSource.GQ.id !in settings.enabledSources) {
                GhostButton("启用该源", QI.Plus, {
                    container.repository.settings.update {
                        it.copy(enabledSources = it.enabledSources + com.lira.quakehub.data.FeedSource.GQ.id)
                    }
                    gqMsg = "已启用（仅供参考）"
                }, color = p.amber)
            }
        }
        gqMsg?.let {
            Spacer(Modifier.height(5.dp))
            Text(it, style = QType.monoLabel, color = p.accent, fontSize = 9.5.sp)
        }
    }

    Spacer(Modifier.height(10.dp))

    Panel(title = "开发者 · 功能自检", subtitle = "逐项验证声音、朗读与刷新链路") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("播放警音", QI.Pulse, {
                container.alerts.testAlert(settings.alertRepeat, settings.alertBoost)
            }, color = p.accent)
            GhostButton("朗读测试", QI.Analytics, {
                container.alerts.speak(
                    "地震速报。模拟事件，广西南宁市西乡塘区，震级 6.8 级，深度 12 公里，最大震度 5 强，此处推定震度 4。"
                )
            }, color = p.accent)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "播放警音按当前设置（${settings.alertRepeat} 遍 / 增强${if (settings.alertBoost) "开" else "关"}）；" +
                "注入 ≥ M${Fmt.num(settings.alertMinMag.toDouble(), 1)} 的事件会同时触发横幅、跳转与朗读。",
            style = QType.monoLabel, color = p.textDim, fontSize = 9.5.sp
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("立即刷新", QI.Refresh, {
                scope.launch { container.repository.refresh() }
            }, color = p.accent)
            GhostButton("清空归档", QI.Trash, {
                scope.launch {
                    container.repository.clearHistory()
                    onRefreshDbCount()
                }
            }, color = p.red)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("显示 FPS / 绘制耗时", style = MaterialTheme.typography.bodyMedium, color = p.text)
                Text("在右上 HUD 追加帧率读数", style = QType.monoLabel, color = p.textDim, fontSize = 9.5.sp)
            }
            Toggle(settings.devFps, onChange = { v ->
                container.repository.settings.update { it.copy(devFps = v) }
            })
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("显示相机叠加层", style = MaterialTheme.typography.bodyMedium, color = p.text)
                Text("右下角打印 zoom / 相机中心 / 面板宽度 / 事件数", style = QType.monoLabel, color = p.textDim, fontSize = 9.5.sp)
            }
            Toggle(settings.devOverlay, onChange = { v ->
                container.repository.settings.update { it.copy(devOverlay = v) }
            })
        }
    }

    Spacer(Modifier.height(10.dp))

    Panel(title = "开发者 · 运行期诊断", subtitle = "当前会话的实时状态") {
        KVRow("快照事件", "${snapshot.quakes.size} 条")
        KVRow("其中模拟", "${snapshot.quakes.count { it.status == "synthetic" }} 条")
        KVRow("归档条目", "$dbCount 条 · 保留 ${settings.keepDays} 天")
        KVRow("上次刷新", if (snapshot.lastAttemptMs > 0) Fmt.time(snapshot.lastAttemptMs) else "—")
        KVRow("刷新耗时", if (snapshot.lastDurationMs > 0) "${snapshot.lastDurationMs} ms" else "—")
        KVRow("数据源", "${snapshot.liveSources}/${snapshot.totalSources} 在线")
        snapshot.statuses.forEach { st ->
            KVRow(
                "  ${st.source.short}",
                if (st.ok) "${st.count} 条 · ${st.latencyMs} ms" else "失败：${st.error ?: "-"}"
            )
        }
        KVRow("画布尺寸", "${cfg.screenWidthDp} × ${cfg.screenHeightDp} dp")
        KVRow("密度", "%.2f × 缩放 %.2f".format(density.density, settings.uiScale))
        KVRow("自动跟随", if (settings.autoFollow) "开" else "关")
    }
}

@Composable
private fun DevField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, style = QType.monoLabel, color = p.textDim, fontSize = 9.sp)
        Spacer(Modifier.height(3.dp))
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
                onValueChange = onChange,
                singleLine = true,
                textStyle = QType.numeric.copy(color = p.text),
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
        }
    }
}