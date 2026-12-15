package com.lira.quakehub.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.data.FeedSource
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.data.LocationProvider
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.components.GhostButton
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.HLine
import com.lira.quakehub.ui.components.Panel
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.ScreenHead
import com.lira.quakehub.ui.components.StatusDot
import com.lira.quakehub.ui.components.Toggle
import com.lira.quakehub.notify.Notify
import com.lira.quakehub.service.QuakeWatchService
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: AppContainer,
    snapshot: FeedSnapshot,
    wide: Boolean
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var notifOk by remember { mutableStateOf(Notify.canPost(context)) }
    val notifPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifOk = granted || Notify.canPost(context) }
    val settingsState = container.repository.settings.state
    val settings by settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    val locProvider = remember { LocationProvider(context) }

    var manualLat by remember { mutableStateOf(settings.homeLat?.let { Fmt.num(it, 4) } ?: "") }
    var manualLon by remember { mutableStateOf(settings.homeLon?.let { Fmt.num(it, 4) } ?: "") }
    var dbCount by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var locMsg by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var gqAsk by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { dbCount = container.repository.dbCount() }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        if (granted) {
            locProvider.requestOnce { loc ->
                if (loc != null) {
                    container.repository.settings.update {
                        it.copy(
                            homeLat = loc.latitude,
                            homeLon = loc.longitude,
                            homeLabel = String.format(java.util.Locale.US, "定位 %.3f, %.3f", loc.latitude, loc.longitude),
                            useAutoLocation = true
                        )
                    }
                    manualLat = Fmt.num(loc.latitude, 4)
                    manualLon = Fmt.num(loc.longitude, 4)
                    locMsg = "定位成功，精度约 ${loc.accuracy.toInt()} m"
                } else {
                    locMsg = "未取得定位，请稍后重试或手动填写坐标"
                }
            }
        } else {
            locMsg = "未授予定位权限，可手动填写坐标"
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        ScreenHead(
            title = "设置",
            subtitle = "数据源 / 刷新策略 / 位置 / 显示"
        )

        Panel(title = "数据源", subtitle = "多源并行拉取，跨源去重") {
            FeedSource.entries.forEach { src ->
                val st = snapshot.statuses.firstOrNull { it.source == src }
                val enabled = src.id in settings.enabledSources
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(
                        when {
                            st == null -> p.textDim.copy(alpha = 0.4f)
                            st.ok -> p.accent
                            else -> p.red
                        },
                        6.dp
                    )
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(src.label, style = MaterialTheme.typography.bodyMedium, color = p.text)
                            Spacer(Modifier.width(6.dp))
                            Text(src.short, style = QType.monoLabel, color = p.textDim)
                        }
                        Text(
                            when {
                                st == null -> src.note
                                st.ok -> "${st.count} 条 · ${st.latencyMs} ms · ${Fmt.time(st.fetchedAtMs)}"
                                else -> "失败：${st.error ?: "未知错误"}"
                            },
                            style = QType.monoLabel,
                            color = if (st?.ok == false) p.red.copy(alpha = 0.85f) else p.textDim,
                            fontSize = 11.sp
                        )
                    }
                    Toggle(enabled, { checked ->
                        // GlobalQuake 是实验性源：开启前必须确认「仅供参考」
                        if (checked && src.id == FeedSource.GQ.id) gqAsk = true
                        else container.repository.settings.update {
                            it.copy(
                                enabledSources = if (checked) it.enabledSources + src.id
                                else it.enabledSources - src.id
                            )
                        }
                    })
                }
                if (src != FeedSource.entries.last()) HLine()
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "CENC / JMA 经公开镜像聚合，USGS / EMSC / GFZ 为官方 FDSN 接口。",
                style = MaterialTheme.typography.bodySmall, color = p.textDim, fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "GlobalQuake 为社区实验性自动解算（SeedLink 台阵 + 自研定位），" +
                    "不是官方台网发布，震级与位置可能偏离正式测定，只作对照参考。" +
                    if (settings.gqEndpoint.isBlank()) "当前未配置端点，可在开发者面板填写。"
                    else "端点：${settings.gqEndpoint}",
                style = MaterialTheme.typography.bodySmall, color = p.amber.copy(alpha = 0.9f), fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "刷新与入库", subtitle = "轮询周期 / 入库阈值") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("自动轮询", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("按设定周期拉取全部启用数据源", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.autoRefresh, onChange = { v ->
                    container.repository.settings.update { it.copy(autoRefresh = v) }
                })
            }
            Spacer(Modifier.height(10.dp))
            Text("刷新间隔", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(30, 60, 120, 300).forEach { sec ->
                    HChip(
                        if (sec < 60) "${sec}s" else "${sec / 60}min",
                        settings.refreshSec == sec,
                        { container.repository.settings.update { it.copy(refreshSec = sec) } },
                        Modifier.padding(end = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("入库最小震级", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(0.0f, 1.0f, 2.0f, 4.0f).forEach { m ->
                    HChip(
                        if (m == 0f) "全部" else "M≥${Fmt.num(m.toDouble(), 1)}",
                        settings.minMagStore == m,
                        { container.repository.settings.update { it.copy(minMagStore = m) } },
                        Modifier.padding(end = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("归档保留", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(7, 30, 90, 365).forEach { d ->
                    HChip(
                        "${d}天",
                        settings.keepDays == d,
                        {
                            container.repository.settings.update { it.copy(keepDays = d) }
                            scope.launch {
                                container.repository.prune(d)
                                dbCount = container.repository.dbCount()
                            }
                        },
                        Modifier.padding(end = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("按保留期清理", QI.Trash, {
                    scope.launch {
                        container.repository.prune(settings.keepDays)
                        dbCount = container.repository.dbCount()
                    }
                })
                Spacer(Modifier.width(10.dp))
                Text(
                    if (snapshot.lastDurationMs > 0) "上次拉取 ${snapshot.lastDurationMs} ms" else "",
                    style = QType.monoLabel,
                    color = p.textDim,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "位置", subtitle = "用于距离、波到时与震度估算") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动定位", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        if (settings.homeLat != null)
                            "${settings.homeLabel} · ${Geo.formatLat(settings.homeLat!!)} ${Geo.formatLon(settings.homeLon!!)}"
                        else "尚未设置位置",
                        style = QType.monoLabel,
                        color = if (settings.homeLat != null) p.accent else p.textDim,
                        fontSize = 11.sp
                    )
                }
                Toggle(settings.useAutoLocation, onChange = { v ->
                    container.repository.settings.update { it.copy(useAutoLocation = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("获取当前位置", QI.Pin, {
                    if (locProvider.hasPermission()) {
                        locProvider.requestOnce { loc ->
                            if (loc != null) {
                                container.repository.settings.update {
                                    it.copy(
                                        homeLat = loc.latitude,
                                        homeLon = loc.longitude,
                                        homeLabel = String.format(java.util.Locale.US, "定位 %.3f, %.3f", loc.latitude, loc.longitude)
                                    )
                                }
                                manualLat = Fmt.num(loc.latitude, 4)
                                manualLon = Fmt.num(loc.longitude, 4)
                                locMsg = "定位成功"
                            } else locMsg = "定位超时，请重试"
                        }
                    } else {
                        permLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            )
                        )
                    }
                }, color = p.accent)
                Spacer(Modifier.width(8.dp))
                if (locMsg != null) {
                    Text(locMsg!!, style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("手动坐标", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CoordField("纬度", manualLat, { manualLat = it }, Modifier.weight(1f))
                CoordField("经度", manualLon, { manualLon = it }, Modifier.weight(1f))
                GhostButton("保存", QI.Check, {
                    val lat = manualLat.toDoubleOrNull()
                    val lon = manualLon.toDoubleOrNull()
                    if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                        container.repository.settings.update {
                            it.copy(
                                homeLat = lat,
                                homeLon = lon,
                                homeLabel = "手动坐标",
                                useAutoLocation = false
                            )
                        }
                        locMsg = "已保存"
                    } else {
                        locMsg = "坐标格式不正确"
                    }
                })
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "显示", subtitle = "主题 / 时间制") {
            Text("主题", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf("dark" to "深色", "black" to "纯黑", "light" to "浅色").forEach { (id, label) ->
                    HChip(label, settings.themeMode == id, {
                        container.repository.settings.update { it.copy(themeMode = id) }
                    }, Modifier.padding(end = 5.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("使用 UTC 显示", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("适用于对照国际台网公报", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.useUtc, onChange = { v ->
                    container.repository.settings.update { it.copy(useUtc = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("到时示意波形", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("在事件详情中显示合成包络", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.showSynthetic, onChange = { v ->
                    container.repository.settings.update { it.copy(showSynthetic = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("激进 MD3", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "药丸筛选片、28 dp 浮层圆角、更厚的容器色阶（MD3 Expressive 方向）",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
                    )
                }
                Toggle(settings.md3Bold, onChange = { v ->
                    container.repository.settings.update { it.copy(md3Bold = v) }
                })
            }
            if (settings.md3Bold) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("地图圆角", style = MaterialTheme.typography.bodyMedium, color = p.text)
                        Text(
                            "把底图四角切成 20 dp 圆角，和浮层形状对齐；关掉就是整块直角铺满",
                            style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
                        )
                    }
                    Toggle(settings.mapRound, onChange = { v ->
                        container.repository.settings.update { it.copy(mapRound = v) }
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("界面缩放", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(1.0f, 1.15f, 1.25f, 1.4f, 1.6f).forEach { v ->
                    HChip(
                        "${(v * 100).toInt()}%",
                        kotlin.math.abs(settings.uiScale - v) < 0.01f,
                        { container.repository.settings.update { it.copy(uiScale = v) } },
                        Modifier.padding(end = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("震级配色", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(4.dp))
            Text(
                "全部是公开台网的标准色阶，不掺自选色；震度块始终用 JMA 九色。",
                style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
            )
            Spacer(Modifier.height(5.dp))
            Row {
                com.lira.quakehub.ui.MagScheme.entries.forEach { sch ->
                    HChip(sch.label, settings.magScheme == sch.id, {
                        container.repository.settings.update { it.copy(magScheme = sch.id) }
                    }, Modifier.padding(end = 5.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("随波面自动缩放", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("P/S 圆扩大时视野跟着拉远，衰减后推回震中", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.autoZoom, onChange = { v ->
                    container.repository.settings.update { it.copy(autoZoom = v) }
                })
            }
            Spacer(Modifier.height(12.dp))
            Text("地图图层默认值", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(4.dp))
            listOf(
                Triple("国界", settings.mapBorders, "b"),
                Triple("经纬网", settings.mapGrid, "g"),
                Triple("参考城市", settings.mapCities, "c"),
                Triple("震度场", settings.mapIntensity, "i")
            ).forEach { (label, value, key) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = p.text, modifier = Modifier.weight(1f))
                    Toggle(value, onChange = { v ->
                        container.repository.settings.update {
                            when (key) {
                                "b" -> it.copy(mapBorders = v)
                                "g" -> it.copy(mapGrid = v)
                                "c" -> it.copy(mapCities = v)
                                else -> it.copy(mapIntensity = v)
                            }
                        }
                    })
                }
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动跟随最新事件", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "按「跳转阈值」触发，6 小时内的事件才跟随",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
                    )
                }
                Toggle(settings.autoFollow, onChange = { v ->
                    container.repository.settings.update { it.copy(autoFollow = v) }
                })
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "自动跳转", subtitle = "新事件到达时把镜头推过去") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("新事件自动回放", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "时间倒回震前 30 秒并标黄，再按 2× 往前走展示 P/S 扩散；实时数据照常入库",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
                Toggle(settings.autoEventReplay, onChange = { v ->
                    container.repository.settings.update { it.copy(autoEventReplay = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("波面到达秒表", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "按震中距与深度推 P/S 走时，在右下角倒数到 S 波抵达；S 波过境 90 秒后自动收起",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
                Toggle(settings.waveClock, onChange = { v ->
                    container.repository.settings.update { it.copy(waveClock = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("本地强震闪烁告警", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "M≥3 且震中 120 km 内、或此处推定震度 ≥3 时，顶部弹对应震级色的大卡并持续闪烁，可手动关闭",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
                Toggle(settings.localAlarm, onChange = { v ->
                    container.repository.settings.update { it.copy(localAlarm = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("跳转阈值", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("达到该震级的新事件会把视野拉到震中", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row {
                listOf(2.0f, 3.0f, 4.0f, 4.5f, 5.0f).forEach { m ->
                    HChip("M≥${Fmt.num(m.toDouble(), 1)}", kotlin.math.abs(settings.jumpMinMag - m) < 0.01f, {
                        container.repository.settings.update { it.copy(jumpMinMag = m) }
                    }, Modifier.padding(end = 5.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "视野按震级换算：M7 以上拉到 1.9×，M4 以下停在 3.8×，保证整圈 P/S 波面都在画面内。",
                style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "气象预警", subtitle = "中央气象台 + 中国天气网 · 60 秒一拉") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("接收预警信号", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("暴雨 / 台风 / 高温 / 大雾等四色预警", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherAlerts, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherAlerts = v) }
                    if (v) scope.launch { runCatching { container.repository.refreshWeather(force = true) } }
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("只显示与我相关", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("按「我的位置」地名匹配标题；关闭后显示全国", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherLocalOnly, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherLocalOnly = v) }
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("橙色以上响铃", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("新到橙/红预警时响两遍并朗读", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherSound, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherSound = v) }
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("右侧浮窗提示", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("新预警在地图右上弹出卡片，到时自动收起", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherFloat, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherFloat = v) }
                })
            }
            Spacer(Modifier.height(5.dp))
            Text("浮窗停留", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(4, 6, 8, 12, 20, 30).forEach { sec ->
                    HChip("${sec}s", settings.weatherFloatSec == sec, {
                        container.repository.settings.update { it.copy(weatherFloatSec = sec) }
                    })
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("新预警语音播报", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("仅橙 / 红触发；黄蓝只弹窗", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherTtsNew, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherTtsNew = v) }
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("旧预警定期轮播", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("隔一段时间把已有预警显示一次，不朗读", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.weatherCycle, onChange = { v ->
                    container.repository.settings.update { it.copy(weatherCycle = v) }
                })
            }
            if (settings.weatherCycle) {
                Spacer(Modifier.height(5.dp))
                Text("轮播间隔", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(5, 10, 15, 30, 60).forEach { min ->
                        HChip("${min} 分", settings.weatherCycleSec == min * 60, {
                            container.repository.settings.update { it.copy(weatherCycleSec = min * 60) }
                        })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "双源合并：中央气象台（省市）与中国天气网（全国县级），按区域+灾种+级别去重。",
                    style = QType.monoLabel, color = p.textDim, fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                GhostButton("立即同步", QI.Refresh, {
                    scope.launch { runCatching { container.repository.refreshWeather(force = true) } }
                }, color = p.accent)
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "提醒", subtitle = "提示音 / 语音播报 / 触发阈值") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("新事件提示音", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("EEW 上行四音，走闹钟流（比通知流响得多）", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.alertSound, onChange = { v ->
                    container.repository.settings.update { it.copy(alertSound = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("语音播报", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("系统 TTS 朗读地点 / 震级 / 深度 / 此处推定", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.alertSpeech, onChange = { v ->
                    container.repository.settings.update { it.copy(alertSpeech = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("响铃次数", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("一遍约 1.9 秒；3 遍 ≈ 6 秒，桌面挂机不易漏", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Row {
                    listOf(1, 2, 3, 5).forEach { n ->
                        HChip("${n}×", settings.alertRepeat == n, {
                            container.repository.settings.update { it.copy(alertRepeat = n) }
                        }, Modifier.padding(start = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("音量增强", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("响铃时把闹钟音量顶到 85%，并抢音频焦点", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.alertBoost, onChange = { v ->
                    container.repository.settings.update { it.copy(alertBoost = v) }
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("震动", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("与响铃同节奏，手机放桌上也能察觉", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                Toggle(settings.alertVibrate, onChange = { v ->
                    container.repository.settings.update { it.copy(alertVibrate = v) }
                })
            }
            Spacer(Modifier.height(10.dp))
            Text("触发阈值", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(3.0f, 4.0f, 4.5f, 5.0f, 6.0f).forEach { m ->
                    HChip("M≥${Fmt.num(m.toDouble(), 1)}", kotlin.math.abs(settings.alertMinMag - m) < 0.01f, {
                        container.repository.settings.update { it.copy(alertMinMag = m) }
                    }, Modifier.padding(end = 5.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "低于阈值的震不会响铃、不会朗读，但仍会进列表和地图。",
                style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "后台挂机", subtitle = "前台服务 + 系统通知") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("后台常驻", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "关掉界面或锁屏后仍按刷新间隔拉取；常驻通知显示最新一条，可一键停止",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
                    )
                }
                Toggle(settings.backgroundWatch, onChange = { v ->
                    container.repository.settings.update { it.copy(backgroundWatch = v) }
                    if (v) {
                        if (!Notify.canPost(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        QuakeWatchService.start(context)
                    } else {
                        QuakeWatchService.stop(context)
                    }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("新事件推送", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text(
                        "命中阈值时发系统通知（速报通道，独立响铃与震动，不受界面提示音影响）",
                        style = QType.monoLabel, color = p.textDim, fontSize = 11.sp
                    )
                }
                Toggle(settings.watchNotify, onChange = { v ->
                    container.repository.settings.update { it.copy(watchNotify = v) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Text("推送阈值", style = QType.label, color = p.textDim)
            Spacer(Modifier.height(5.dp))
            Row {
                listOf(3.0f, 4.0f, 4.5f, 5.0f, 6.0f).forEach { m ->
                    HChip("M≥${Fmt.num(m.toDouble(), 1)}", kotlin.math.abs(settings.watchMinMag - m) < 0.01f, {
                        container.repository.settings.update { it.copy(watchMinMag = m) }
                    }, Modifier.padding(end = 5.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(if (notifOk) p.accent else p.amber, 5.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (notifOk) "通知权限已授予 · 挂机中状态：${if (settings.backgroundWatch) "运行" else "未运行"}"
                    else "通知权限未授予，推送会被系统静默丢弃",
                    style = QType.monoLabel,
                    color = if (notifOk) p.textDim else p.amber,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!notifOk) {
                    GhostButton("授权", QI.Check, {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }, color = p.amber)
                } else if (settings.backgroundWatch) {
                    GhostButton("立即推送一条", QI.Pulse, {
                        snapshot.quakes.maxByOrNull { it.timeMs }?.let { q ->
                            Notify.quake(
                                context, q,
                                q.distanceTo(settings.homeLat, settings.homeLon)
                            )
                        }
                    })
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Panel(title = "本地数据", subtitle = "SQLite 归档") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$dbCount 条事件", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("跨源合并后的事件数，可用于离线历史与统计", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                }
                GhostButton(if (exporting) "导出中…" else "导出全部", QI.Export, {
                    if (!exporting) {
                        exporting = true
                        scope.launch {
                            val all = container.repository.history(0, System.currentTimeMillis(), 0.0, 20000)
                            container.repository.exportCsv(all)
                            exporting = false
                            locMsg = "已导出到 应用目录/exports"
                        }
                    }
                })
                Spacer(Modifier.width(8.dp))
                GhostButton("清空", QI.Trash, { confirmClear = true }, color = p.red)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (settings.devMode) {
            DevPanel(
                container = container,
                snapshot = snapshot,
                settings = settings,
                dbCount = dbCount,
                onRefreshDbCount = { scope.launch { dbCount = container.repository.dbCount() } }
            )
        } else {
            Panel(title = "开发者", subtitle = "测试工具与场景模拟") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("开发者选项", style = MaterialTheme.typography.bodyMedium, color = p.text)
                        Text("开启后可注入模拟地震、自检声音与朗读、查看运行期诊断", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
                    }
                    Toggle(settings.devMode, onChange = { v ->
                        container.repository.settings.update { it.copy(devMode = v) }
                    })
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (gqAsk) {
            // M3 dialog：容器 surface-container-high、28 dp 圆角、标题 headline-small、正文 body-medium
            AlertDialog(
                onDismissRequest = { gqAsk = false },
                title = { Text("启用 GlobalQuake？") },
                text = {
                    Column {
                        Text(
                            "GlobalQuake 是社区项目，靠公开 SeedLink 台阵自动定位并估算震级，" +
                                "不是任何官方台网的正式测定。它出结果比官方快，但虚报、震级偏差、" +
                                "重复事件都出现过，只能当参考，不要用于避险决策。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (settings.gqEndpoint.isBlank())
                                "官方没有公开 HTTP 接口，需要先在「开发者」面板填一个端点，否则该源会显示未配置。"
                            else "端点：${settings.gqEndpoint}",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.amber
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        container.repository.settings.update {
                            it.copy(enabledSources = it.enabledSources + FeedSource.GQ.id)
                        }
                        gqAsk = false
                    }) { Text("明白了，启用") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { gqAsk = false }) { Text("取消") }
                }
            )
        }

        Panel(title = "关于", contentPadding = 12.dp) {
            Text("震枢 QuakeHub 1.0.0", style = MaterialTheme.typography.bodyMedium, color = p.text)
            Spacer(Modifier.height(4.dp))
            Text(
                "Compose Multiplatform + Material 3 实现的地震监测台。数据来自 CENC、JMA、USGS、EMSC、GFZ 的公开接口，" +
                    "仅做观测聚合与统计推断，不提供地震预报，也不替代官方发布。",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("构建：Kotlin 2.0.21 · CMP 1.7.3 · AGP 8.5.2", style = QType.monoLabel, color = p.textDim, fontSize = 11.sp)
        }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空本地归档？") },
            text = { Text("将删除全部 $dbCount 条事件，历史记录与统计推断的样本会一并消失。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        container.repository.clearHistory()
                        dbCount = 0
                    }
                }) { Text("清空", color = p.red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun CoordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' || c == '-' }) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = MaterialTheme.shapes.extraSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}
