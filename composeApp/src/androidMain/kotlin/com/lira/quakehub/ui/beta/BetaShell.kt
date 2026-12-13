package com.lira.quakehub.ui.beta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.BuildConfig
import com.lira.quakehub.analysis.Aftershock
import com.lira.quakehub.analysis.AttenModel
import com.lira.quakehub.analysis.AttenPro
import com.lira.quakehub.analysis.LayeredTravel
import com.lira.quakehub.analysis.SeismicStats
import com.lira.quakehub.analysis.StatsPro
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.Contribution
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.data.FeedSource
import com.lira.quakehub.data.Quake
import com.lira.quakehub.data.WeatherAlert
import com.lira.quakehub.map.ICell
import com.lira.quakehub.map.WorldMap
import com.lira.quakehub.map.WorldMapData
import com.lira.quakehub.map.WorldMapLoader
import com.lira.quakehub.ui.EventReplayBar
import com.lira.quakehub.ui.EventReplayState
import com.lira.quakehub.ui.LocalPalette
import com.lira.quakehub.ui.MapLegend
import com.lira.quakehub.ui.ReplayBar
import com.lira.quakehub.ui.ReplayState
import com.lira.quakehub.ui.MapUiState
import com.lira.quakehub.ui.QType
import com.lira.quakehub.ui.Shindo
import com.lira.quakehub.ui.components.ActionCard
import com.lira.quakehub.ui.components.ActivityRibbon
import com.lira.quakehub.ui.components.DepthHistogram
import com.lira.quakehub.ui.components.EewBanner
import com.lira.quakehub.ui.components.GrChart
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.KVRow
import com.lira.quakehub.ui.components.LocalAlarmCard
import com.lira.quakehub.ui.components.MagnitudeTimeChart
import com.lira.quakehub.ui.components.OmoriChart
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.QIcon
import com.lira.quakehub.ui.components.SectionLabel
import com.lira.quakehub.ui.components.Seismogram
import com.lira.quakehub.ui.components.TinyChip
import com.lira.quakehub.ui.components.Tip
import com.lira.quakehub.ui.components.TipSide
import com.lira.quakehub.ui.components.Toggle
import com.lira.quakehub.ui.components.WeatherFloatHost
import com.lira.quakehub.ui.components.WeatherStrip
import com.lira.quakehub.ui.components.weatherMatches
import com.lira.quakehub.ui.components.WaveClock
import com.lira.quakehub.ui.components.isLocalImpact
import com.lira.quakehub.ui.magColor
import com.lira.quakehub.ui.rememberNow
import com.lira.quakehub.ui.screens.InferenceScreen
import com.lira.quakehub.ui.screens.SettingsScreen
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max

/**
 * β 工作台。
 *
 * 骨架和正式版一致：地图铺满、左侧竖向图标条、可调宽的悬浮侧栏、底部 24h 活动带。
 * 区别只在皮肤和内容：
 *  - 视觉收敛——没有大色块，震级色只出现在数字和 2 dp 细条上，圆角 3–6 dp，分隔全靠 1 dp 细线
 *  - 侧栏多了「数据」「统计」「开发者」三页，历史页带列排序、关注与体感过滤
 *  - 右侧可按需拉出一列详情（点行即出，不常驻），不抢地图
 */
private enum class BetaTab(val tip: String, val icon: QI) {
    Live("实时", QI.Pulse),
    History("数据", QI.Clock),
    Stats("统计", QI.Analytics),
    Inference("推测", QI.Globe),
    Dev("开发者", QI.Target),
    Tune("视图", QI.Scan),
    Prefs("设置", QI.Sliders)
}

private enum class BetaSort(val label: String) {
    Time("时间"), Mag("震级"), Depth("深度"), Dist("距离")
}

@Composable
fun BetaShell(container: AppContainer, snapshot: FeedSnapshot, settings: AppSettings) {
    val p = LocalPalette.current
    val now = rememberNow(1000)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(BetaTab.Live) }
    var panelOpen by remember { mutableStateOf(true) }
    var detailUid by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(BetaSort.Time) }
    var query by remember { mutableStateOf("") }
    var onlyWatched by remember { mutableStateOf(false) }
    var onlyFelt by remember { mutableStateOf(false) }
    var alarmDismissedUid by remember { mutableStateOf<String?>(null) }

    val map = remember {
        MapUiState(
            autoFollow = settings.autoFollow,
            autoZoom = settings.autoZoom,
            borders = settings.mapBorders,
            grid = settings.mapGrid,
            cities = settings.mapCities,
            intensity = settings.mapIntensity
        )
    }

    var mapData by remember { mutableStateOf<WorldMapData?>(null) }
    var mapError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        runCatching { WorldMapLoader.load(context) }
            .onSuccess { mapData = it }
            .onFailure { mapError = it.message ?: "底图载入失败" }
    }

    val hLat = settings.homeLat
    val hLon = settings.homeLon

    val liveEvents = remember(snapshot.quakes, map.hours, map.minMag, settings.betaPreset, hLat, hLon, now / 5000) {
        val from = now - map.hours * 3600_000L
        snapshot.quakes.filter {
            it.timeMs >= from && it.mag >= map.minMag && passesPreset(settings.betaPreset, it, hLat, hLon)
        }.sortedByDescending { it.timeMs }
    }
    // 历史/数据页用独立的排序与过滤，不跟随地图上的震级筛
    val tableEvents = remember(
        snapshot.quakes, map.hours, sort, query, onlyWatched, onlyFelt, settings.betaPreset,
        settings.watchedUids, settings.feltUids, hLat, hLon, now / 5000
    ) {
        val from = now - map.hours * 3600_000L
        val base = snapshot.quakes.filter { q ->
            q.timeMs >= from &&
                passesPreset(settings.betaPreset, q, hLat, hLon) &&
                (query.isBlank() || q.place.contains(query, true)) &&
                (!onlyWatched || q.uid in settings.watchedUids) &&
                (!onlyFelt || q.uid in settings.feltUids)
        }
        when (sort) {
            BetaSort.Time -> base.sortedByDescending { it.timeMs }
            BetaSort.Mag -> base.sortedByDescending { it.mag }
            BetaSort.Depth -> base.sortedByDescending { it.depthKm }
            BetaSort.Dist -> base.sortedBy { it.distanceTo(hLat, hLon) ?: Double.MAX_VALUE }
        }
    }

    val latest = liveEvents.firstOrNull()
    val detailQuake = tableEvents.firstOrNull { it.uid == detailUid }
        ?: liveEvents.firstOrNull { it.uid == detailUid }

    // 此处推定震度：给最新事件算一份，侧栏头部与告警共用
    val latestDist = latest?.distanceTo(hLat, hLon)
    val attenModel = AttenModel.of(settings.betaAtten)
    val latestPga = if (latest != null && latestDist != null) {
        AttenPro.pgaGal(attenModel, latest.mag, Geo.hypocentral(latest.depthKm, latestDist))
    } else null
    val latestShindo = latestPga?.let { Shaking.instrumentedIntensity(it) }

    // 密度热力层：按 6° 格统计窗口内事件数，给「哪里震得最勤」一个直观层
    val heatCells = remember(liveEvents.size, settings.betaHeat, map.hours) {
        if (!settings.betaHeat) emptyList() else {
            val cell = 6.0
            val buckets = HashMap<Long, Int>()
            liveEvents.take(800).forEach { q ->
                val la = ((q.lat / cell).toInt()).toLong()
                val lo = ((q.lon / cell).toInt()).toLong()
                val key = (la + 90L) * 1000L + (lo + 180L)
                buckets[key] = (buckets[key] ?: 0) + 1
            }
            buckets.map { (key, n) ->
                val la = key / 1000L - 90L
                val lo = key % 1000L - 180L
                val v = (1.6 + kotlin.math.ln(n.toDouble()) * 1.5).coerceAtMost(7.0)
                ICell(la * cell + cell / 2, lo * cell + cell / 2, v, v * 45.0)
            }
        }
    }

    val alarm = remember(snapshot.quakes, now / 2000, hLat, hLon, settings.localAlarm) {
        if (!settings.localAlarm || hLat == null || hLon == null) null
        else snapshot.quakes.asSequence()
            .filter { it.timeMs <= now && now - it.timeMs < 180_000L && it.mag >= 3.0 }
            .mapNotNull { q ->
                val d = q.distanceTo(hLat, hLon) ?: return@mapNotNull null
                val sd = Shaking.instrumentedIntensity(Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, d)))
                if (isLocalImpact(q, d, sd)) Triple(q, sd, d) else null
            }
            .maxByOrNull { it.second }
    }

    // ---------------- 回放 / 速报 / 声音 / 气象（与正式版同一套引擎） ----------------
    val er = remember { EventReplayState() }
    val replay = remember { ReplayState() }
    var eew by remember { mutableStateOf<Quake?>(null) }
    var announcedUid by remember { mutableStateOf<String?>(null) }
    var baselineUid by remember { mutableStateOf<String?>(null) }
    var replaySeenMs by remember { mutableStateOf(0L) }
    var replaySeenUid by remember { mutableStateOf<String?>(null) }
    val cfgNow by rememberUpdatedState(settings)
    val alerts = container.alerts
    val weatherList by container.repository.weather.collectAsState()
    val weatherKw = remember(settings.homeLabel) {
        settings.homeLabel.split(' ', '·', ',', '，', '-')
            .map { it.trim() }
            .filter { it.length >= 2 }
    }
    var wToast by remember { mutableStateOf<WeatherAlert?>(null) }
    var wToastSpeak by remember { mutableStateOf(false) }
    var wToastUntil by remember { mutableStateOf(0L) }
    var wCycleIdx by remember { mutableStateOf(0) }

    fun startEventReplay(q: Quake) {
        er.quake = q
        er.cursorMs = q.timeMs - er.leadSec * 1000L
        er.active = true
        er.playing = true
        detailUid = q.uid
        map.selectedUid = q.uid
    }

    fun stopEventReplay() {
        er.active = false
        er.playing = false
    }

    fun showWeather(a: WeatherAlert, speak: Boolean) {
        val cfg = cfgNow
        wToast = a
        wToastSpeak = speak
        wToastUntil = System.currentTimeMillis() + cfg.weatherFloatSec.coerceIn(3, 60) * 1000L
    }

    LaunchedEffect(er.active, er.playing, er.speed, er.quake?.uid) {
        if (!er.active || !er.playing) return@LaunchedEffect
        while (true) {
            delay(50)
            val next = er.cursorMs + (50 * er.speed).toLong()
            if (next >= er.endMs) {
                er.cursorMs = er.endMs
                er.playing = false
                break
            }
            er.cursorMs = next
        }
    }

    // 24h 归档回放
    LaunchedEffect(replay.active, replay.spanHours, replay.endMs, snapshot.lastSuccessMs) {
        if (!replay.active) return@LaunchedEffect
        val end = replay.endMs
        val from = end - replay.spanMs
        val archived = runCatching { container.repository.history(from, end, 0.0, 6000) }
            .getOrDefault(emptyList())
        replay.archive = (archived + snapshot.quakes)
            .distinctBy { it.uid }
            .filter { it.timeMs in from..end }
    }
    LaunchedEffect(replay.active, replay.playing, replay.speed) {
        if (!replay.active || !replay.playing) return@LaunchedEffect
        while (true) {
            delay(50)
            val next = replay.cursorMs + 50L * replay.speed
            if (next >= replay.endMs) {
                replay.cursorMs = replay.endMs
                replay.playing = false
                break
            }
            replay.cursorMs = next
        }
    }

    // 新事件自动进入回放：只认「发生时间有没有前进」，与报警阈值无关
    LaunchedEffect(latest?.uid) {
        val q = latest ?: return@LaunchedEffect
        if (replaySeenUid == null) {
            replaySeenUid = q.uid
            replaySeenMs = q.timeMs
            return@LaunchedEffect
        }
        if (q.uid == replaySeenUid) return@LaunchedEffect
        val fresh = q.timeMs >= replaySeenMs - 120_000L
        replaySeenUid = q.uid
        replaySeenMs = q.timeMs
        if (!fresh || !cfgNow.autoEventReplay) return@LaunchedEffect
        startEventReplay(q)
    }

    // 声音 / 语音播报
    LaunchedEffect(latest?.uid, settings.alertSound, settings.alertSpeech, settings.alertMinMag) {
        val q = latest ?: return@LaunchedEffect
        if (baselineUid == null) {
            baselineUid = q.uid
            announcedUid = q.uid
            return@LaunchedEffect
        }
        if (q.uid == announcedUid) return@LaunchedEffect
        announcedUid = q.uid
        if (q.mag < settings.alertMinMag) return@LaunchedEffect
        if (settings.alertSound) {
            alerts.alertTone(
                repeat = settings.alertRepeat.coerceIn(1, 5),
                boost = settings.alertBoost,
                vibrate = settings.alertVibrate
            )
        }
        eew = q
        if (settings.alertSpeech) {
            val parts = buildString {
                append("地震速报。").append(q.place)
                append("，震级 ").append(Fmt.num(q.mag, 1))
                append(" 级，深度 ").append(Fmt.num(q.depthKm, 0)).append(" 公里。")
                q.shindo?.let { append("最大震度 ").append(it.replace("-", "弱").replace("+", "強")).append("。") }
                val d = q.distanceTo(settings.homeLat, settings.homeLon)
                if (d != null) {
                    append("距你 ").append(Fmt.num(d, 0)).append(" 公里。")
                    val sd = Shaking.instrumentedIntensity(Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, d)))
                    append("此处推定震度 ").append(Shindo.labelFor(sd)).append("。")
                }
            }
            alerts.speak(parts)
        }
    }
    LaunchedEffect(eew?.uid) {
        val uid = eew?.uid ?: return@LaunchedEffect
        delay(20_000)
        if (eew?.uid == uid) eew = null
    }

    // 气象预警：新推入 → 浮窗（橙红才出声）
    LaunchedEffect(Unit) {
        container.repository.weatherPush.collect { push ->
            if (push == null) return@collect
            val cfg = cfgNow
            if (!cfg.weatherAlerts) {
                container.repository.clearWeatherPush()
                return@collect
            }
            val a = push.alert
            if (cfg.weatherLocalOnly && !weatherMatches(a, cfg.homeLabel)) {
                container.repository.clearWeatherPush()
                return@collect
            }
            if (cfg.weatherFloat) showWeather(a, speak = false)
            if (cfg.weatherSound && cfg.weatherTtsNew && a.levelRank >= 3) {
                wToastSpeak = true
                alerts.alertTone(repeat = 2, boost = cfg.alertBoost, vibrate = cfg.alertVibrate)
                alerts.speak("气象预警。${a.region}，${a.kind}，${a.level}色预警。")
            }
            container.repository.clearWeatherPush()
        }
    }
    LaunchedEffect(wToast?.id) {
        val id = wToast?.id ?: return@LaunchedEffect
        val left = wToastUntil - System.currentTimeMillis()
        delay(left.coerceAtLeast(200L))
        if (wToast?.id == id) {
            wToast = null
            wToastSpeak = false
        }
    }
    LaunchedEffect(settings.weatherCycle, settings.weatherCycleSec, settings.weatherAlerts) {
        if (!settings.weatherCycle || !settings.weatherAlerts) return@LaunchedEffect
        while (true) {
            delay(settings.weatherCycleSec.coerceIn(120, 7200) * 1000L)
            val cfg = cfgNow
            if (!cfg.weatherAlerts || !cfg.weatherFloat || wToast != null) continue
            val pool = weatherList.filter { !cfg.weatherLocalOnly || weatherMatches(it, cfg.homeLabel) }
            if (pool.isEmpty()) continue
            showWeather(pool[wCycleIdx % pool.size], speak = false)
            wCycleIdx += 1
        }
    }

    // 回放时把地图与列表都冻结在光标处
    val mapEvents = when {
        replay.active -> replay.archive.filter {
            it.timeMs in (replay.cursorMs - replay.trailMs)..replay.cursorMs
        }.sortedByDescending { it.timeMs }
        er.active -> liveEvents.filter { it.timeMs <= er.cursorMs }
        else -> liveEvents
    }
    val clockNow = if (er.active) er.cursorMs else now

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val limitW = maxWidth
        var panelW by remember(limitW) {
            mutableStateOf(settings.betaPanelW.dp.coerceIn(336.dp, (limitW - 200.dp).coerceAtLeast(336.dp)))
        }
        LaunchedEffect(settings.betaPanelW, limitW) {
            panelW = settings.betaPanelW.dp.coerceIn(336.dp, (limitW - 200.dp).coerceAtLeast(336.dp))
        }
        val effW = if (panelOpen) panelW else 0.dp
        val insetLeft = with(density) { (effW + 54.dp).toPx() }

        // ---------------- 地图 ----------------
        when {
            mapError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("底图载入失败：$mapError", color = p.red, style = QType.monoLabel)
            }
            mapData == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("载入底图…", color = p.textDim, style = QType.monoLabel)
            }
            else -> WorldMap(
                data = mapData!!,
                quakes = mapEvents,
                selectedUid = detailQuake?.uid ?: map.selectedUid,
                homeLat = hLat,
                homeLon = hLon,
                showBorders = map.showBorders,
                showGrid = map.showGrid,
                showCities = map.showCities,
                camera = map.camera,
                insetLeftPx = insetLeft,
                pulseUid = if (er.active) null else latest?.uid,
                waveQuake = if (er.active) er.quake else latest,
                nowMs = clockNow,
                onTapEvent = { q -> detailUid = q?.uid },
                intensityCells = heatCells,
                cellDeg = 6.0,
                onUserPan = {
                    map.autoFollow = false
                    map.autoZoom = false
                }
            )
        }

        // ---------------- 竖向图标条 ----------------
        BetaRail(
            tab = tab,
            onTab = {
                tab = it
                panelOpen = true
            },
            modifier = Modifier.align(Alignment.CenterStart)
        )

        // ---------------- 悬浮侧栏 ----------------
        if (panelOpen) {
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 44.dp, top = 10.dp, bottom = 52.dp)
                    .width(panelW)
                    .fillMaxHeight()
            ) {
                BetaPanel(
                    tab = tab,
                    latest = latest,
                    latestDist = latestDist,
                    latestShindo = latestShindo,
                    events = liveEvents,
                    tableEvents = tableEvents,
                    sort = sort,
                    query = query,
                    onlyWatched = onlyWatched,
                    onlyFelt = onlyFelt,
                    settings = settings,
                    snapshot = snapshot,
                    container = container,
                    now = now,
                    hours = map.hours,
                    map = map,
                    weather = weatherList,
                    weatherKeywords = weatherKw,
                    onReplay24h = {
                        replay.active = !replay.active
                        if (replay.active) {
                            stopEventReplay()
                            replay.endMs = System.currentTimeMillis()
                            replay.cursorMs = replay.endMs - replay.spanMs / 6
                            replay.playing = true
                        } else {
                            replay.playing = false
                        }
                    },
                    onHours = { map.hours = it },
                    minMag = map.minMag,
                    onMinMag = { map.minMag = it },
                    onSort = { sort = it },
                    onQuery = { query = it },
                    onWatched = { onlyWatched = it },
                    onFelt = { onlyFelt = it },
                    onPick = { detailUid = it },
                    onStartReplay = { q -> startEventReplay(q) },
                    selectedUid = detailQuake?.uid,
                    onCollapse = { panelOpen = false },
                    onRefresh = { scope.launch { runCatching { container.repository.refresh() } } },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                Box(
                    Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    container.repository.settings.update { it.copy(betaPanelW = panelW.value) }
                                }
                            ) { change, drag ->
                                change.consume()
                                panelW = (panelW + with(density) { drag.x.toDp() })
                                    .coerceIn(336.dp, limitW - 200.dp)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) { BetaGrip() }
            }
        } else {
            // 收起后留一枚窄书签，别让侧栏彻底消失
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 44.dp, top = 12.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(p.surface)
                    .border(1.dp, p.line, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .clickable { panelOpen = true }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    latest?.let { "M${Fmt.num(it.mag, 1)}" } ?: "—",
                    style = QType.monoLabel,
                    fontSize = 10.sp,
                    color = latest?.let { magColor(it.mag) } ?: p.textDim
                )
                Spacer(Modifier.height(4.dp))
                Text("展开", style = QType.monoLabel, fontSize = 8.sp, color = p.textDim)
            }
        }

        // ---------------- 右上 HUD ----------------
        BetaHud(
            snapshot = snapshot,
            now = now,
            onRefresh = { scope.launch { runCatching { container.repository.refresh() } } },
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 10.dp)
        )

        // ---------------- 本地告警 ----------------
        val alarmHit = alarm?.takeIf { it.first.uid != alarmDismissedUid && !er.active }
        if (alarmHit != null) {
            LocalAlarmCard(
                q = alarmHit.first,
                siteShindo = alarmHit.second,
                distKm = alarmHit.third,
                onClose = { alarmDismissedUid = alarmHit.first.uid },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
            )
        }

        // ---------------- 速报横幅（回放时标注「非实时」） ----------------
        val bannerQ = if (er.active) er.quake else eew
        if (bannerQ != null && alarmHit == null) {
            EewBanner(
                q = bannerQ,
                settings = settings,
                now = clockNow,
                replayMode = er.active,
                onClose = { if (er.active) stopEventReplay() else eew = null },
                onLocate = {
                    eew = null
                    map.selectedUid = bannerQ.uid
                    detailUid = bannerQ.uid
                },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
            )
        }

        // ---------------- 推计震度图例 ----------------
        MapLegend(
            showIntensity = map.showIntensity,
            intensityText = latestShindo?.let { Shindo.labelFor(it) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 78.dp)
        )

        // ---------------- 震度行动卡 ----------------
        ActionCard(
            shindo = latestShindo,
            place = latest?.place,
            distKm = latestDist,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 258.dp)
        )

        // ---------------- 气象预警浮窗 ----------------
        AnimatedVisibility(
            visible = wToast != null && settings.weatherFloat,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 432.dp)
        ) {
            val a = wToast
            if (a != null) {
                WeatherFloatHost(
                    alert = a,
                    untilMs = wToastUntil,
                    speaking = wToastSpeak,
                    onDismiss = {
                        wToast = null
                        wToastSpeak = false
                    }
                )
            }
        }

        // ---------------- 24h 回放条 ----------------
        if (replay.active) {
            ReplayBar(
                replay = replay,
                onExit = {
                    replay.active = false
                    replay.playing = false
                    replay.archive = emptyList()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = if (panelOpen) effW + 56.dp else 56.dp, end = 12.dp, bottom = 66.dp)
            )
        }

        // ---------------- 事件回放条 ----------------
        if (er.active) {
            EventReplayBar(
                er = er,
                onExit = { stopEventReplay() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = if (panelOpen) effW + 56.dp else 56.dp, end = 12.dp, bottom = if (replay.active) 96.dp else 66.dp)
            )
        }

        // ---------------- 详情浮列（点行才出） ----------------
        if (detailQuake != null) {
            BetaDetail(
                q = detailQuake,
                settings = settings,
                pool = snapshot.quakes,
                container = container,
                now = now,
                onClose = { detailUid = null },
                onWatchToggle = { q ->
                    val set = settings.watchedUids
                    container.repository.settings.update {
                        it.copy(watchedUids = if (q.uid in set) set - q.uid else set + q.uid)
                    }
                },
                onFeltToggle = { q ->
                    val set = settings.feltUids
                    container.repository.settings.update {
                        it.copy(feltUids = if (q.uid in set) set - q.uid else set + q.uid)
                    }
                },
                onReplay = { q -> startEventReplay(q) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp, top = 52.dp, bottom = 52.dp)
            )
        }

        // ---------------- 波面秒表 ----------------
        val clockQuake = latest?.takeIf { q ->
            settings.waveClock && hLat != null && hLon != null &&
                now >= q.timeMs - 60_000L && now <= q.timeMs + 6L * 60_000L
        }
        if (clockQuake != null && hLat != null && hLon != null) {
            WaveClock(
                q = clockQuake,
                homeLat = hLat,
                homeLon = hLon,
                nowMs = now,
                onClick = { detailUid = clockQuake.uid },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 56.dp)
            )
        }

        // ---------------- 底部 24h 活动带 ----------------
        ActivityRibbon(
            quakes = snapshot.quakes,
            nowMs = now,
            selectedUid = detailQuake?.uid,
            onPick = { q -> detailUid = q.uid },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        )

        // 水印：右下角一行，低透明度，占位在两块浮层之间
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "震枢 β · QuakeHub",
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                letterSpacing = 0.5.sp,
                color = p.textDim.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
private fun BetaRail(tab: BetaTab, onTab: (BetaTab) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier
            .width(40.dp)
            .fillMaxHeight()
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        BetaTab.entries.forEach { t ->
            val on = t == tab
            Tip(t.tip, TipSide.Right) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (on) p.surfaceHigher else Color.Transparent)
                        .clickable { onTab(t) },
                    contentAlignment = Alignment.Center
                ) {
                    QIcon(t.icon, if (on) p.accent else p.textDim, 14.dp)
                    if (on) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .width(2.dp)
                                .height(14.dp)
                                .background(p.accent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BetaGrip() {
    val p = LocalPalette.current
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(5) {
            Box(
                Modifier
                    .width(2.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(p.lineStrong)
            )
        }
    }
}

@Composable
private fun BetaHud(snapshot: FeedSnapshot, now: Long, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(p.surface.copy(alpha = 0.9f))
            .border(1.dp, p.line, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (snapshot.liveSources > 0) p.green else p.red)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "${snapshot.liveSources}/${snapshot.totalSources}",
            style = QType.monoLabel,
            fontSize = 9.sp,
            color = p.textDim
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "${snapshot.quakes.size} 条",
            style = QType.monoLabel,
            fontSize = 9.sp,
            color = p.textDim
        )
        Spacer(Modifier.width(8.dp))
        Text(
            Fmt.ago(snapshot.lastSuccessMs, now),
            style = QType.monoLabel,
            fontSize = 9.sp,
            color = p.textDim.copy(alpha = 0.8f)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(3.dp)).clickable { onRefresh() },
            contentAlignment = Alignment.Center
        ) { QIcon(QI.Refresh, if (snapshot.loading) p.accent else p.textDim, 11.dp) }
    }
}

/**
 * 侧栏。结构照正式版：顶部一行「震度/状态 + 收起」，下面按页切换内容，
 * 底部固定窗口与震级 chip。只是把卡片框、标题带都换成了细线分隔。
 */
@Composable
private fun BetaPanel(
    tab: BetaTab,
    latest: Quake?,
    latestDist: Double?,
    latestShindo: Double?,
    events: List<Quake>,
    tableEvents: List<Quake>,
    sort: BetaSort,
    query: String,
    onlyWatched: Boolean,
    onlyFelt: Boolean,
    settings: AppSettings,
    snapshot: FeedSnapshot,
    container: AppContainer,
    now: Long,
    hours: Int,
    map: MapUiState,
    weather: List<WeatherAlert>,
    weatherKeywords: List<String>,
    onReplay24h: () -> Unit,
    onHours: (Int) -> Unit,
    minMag: Double,
    onMinMag: (Double) -> Unit,
    onSort: (BetaSort) -> Unit,
    onQuery: (String) -> Unit,
    onWatched: (Boolean) -> Unit,
    onFelt: (Boolean) -> Unit,
    onPick: (String) -> Unit,
    onStartReplay: (Quake) -> Unit,
    selectedUid: String?,
    onCollapse: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(p.surface.copy(alpha = 0.97f))
            .border(1.dp, p.line, RoundedCornerShape(6.dp))
    ) {
        // 顶栏：标题 + 当前页动作
        Row(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tab.tip, style = QType.label, fontSize = 11.sp, color = p.text)
            Spacer(Modifier.width(6.dp))
            Text(
                BuildConfig.VERSION_NAME,
                style = QType.monoLabel,
                fontSize = 8.sp,
                color = p.textDim.copy(alpha = 0.7f)
            )
            Spacer(Modifier.weight(1f))
            if (tab == BetaTab.Live || tab == BetaTab.History) {
                Box(
                    Modifier.size(22.dp).clip(RoundedCornerShape(3.dp)).clickable { onRefresh() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Refresh, p.textDim, 11.dp) }
            }
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(3.dp)).clickable { onCollapse() },
                contentAlignment = Alignment.Center
            ) { QIcon(QI.Back, p.textDim, 11.dp) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                BetaTab.Live -> LivePane(
                    latest = latest,
                    latestDist = latestDist,
                    latestShindo = latestShindo,
                    events = events,
                    settings = settings,
                    now = now,
                    weather = weather,
                    weatherKeywords = weatherKeywords,
                    onReplay24h = onReplay24h,
                    onReplay = { q -> onStartReplay(q) },
                    onPick = onPick,
                    selectedUid = selectedUid
                )
                BetaTab.History -> DataPane(
                    events = tableEvents,
                    settings = settings,
                    now = now,
                    sort = sort,
                    query = query,
                    onlyWatched = onlyWatched,
                    onlyFelt = onlyFelt,
                    onSort = onSort,
                    onQuery = onQuery,
                    onWatched = onWatched,
                    onFelt = onFelt,
                    onPick = onPick,
                    selectedUid = selectedUid
                )
                BetaTab.Stats -> StatsPane(events = events, hours = hours, now = now, settings = settings)
                BetaTab.Dev -> DevPane(
                    container = container,
                    snapshot = snapshot,
                    events = events,
                    settings = settings,
                    now = now
                )
                BetaTab.Inference -> InferenceScreen(
                    container = container,
                    snapshot = snapshot,
                    settings = settings,
                    wide = false
                )
                BetaTab.Tune -> TunePane(
                    settings = settings,
                    map = map,
                    container = container,
                    snapshot = snapshot
                )
                BetaTab.Prefs -> SettingsScreen(container = container, snapshot = snapshot, wide = false)
            }
        }

        // 底部：窗口 / 震级
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Row(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 6.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1, 6, 24, 72).forEach { h -> HChip("${h}h", hours == h, { onHours(h) }) }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.width(1.dp).height(10.dp).background(p.line))
            Spacer(Modifier.width(6.dp))
            listOf(0.0, 2.0, 3.0, 4.5).forEach { m ->
                HChip(if (m == 0.0) "全部" else "M${Fmt.num(m, 1)}", abs(minMag - m) < 0.01, { onMinMag(m) })
            }
        }
    }
}

// ------------------------------------------------------------------ 实时

@Composable
private fun LivePane(
    latest: Quake?,
    latestDist: Double?,
    latestShindo: Double?,
    events: List<Quake>,
    settings: AppSettings,
    now: Long,
    weather: List<WeatherAlert>,
    weatherKeywords: List<String>,
    onReplay24h: () -> Unit,
    onReplay: (Quake) -> Unit,
    onPick: (String) -> Unit,
    selectedUid: String?
) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MiniAction("24h 归档回放", false) { onReplay24h() }
            Spacer(Modifier.weight(1f))
            Text("${events.size} 条", style = QType.monoLabel, fontSize = 8.sp, color = p.textDim)
        }
        Spacer(Modifier.height(6.dp))
        if (settings.weatherAlerts && weather.isNotEmpty()) {
            WeatherStrip(
                alerts = weather,
                keywords = weatherKeywords,
                localOnly = settings.weatherLocalOnly,
                compact = true
            )
            Spacer(Modifier.height(6.dp))
        }
        // 「最新」框
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
            Text("最新", style = QType.monoLabel, fontSize = 8.5.sp, letterSpacing = 1.4.sp, color = p.textDim)
        }
        if (latest == null) {
            Text(
                "等待数据…",
                style = QType.monoLabel,
                fontSize = 9.5.sp,
                color = p.textDim,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        } else {
            val zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL
            // 震级：横排，数字大、位置小，不用整块色卡
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    magText(settings, latest.mag),
                    style = QType.numeric,
                    fontSize = 40.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = magColor(latest.mag)
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.padding(bottom = 5.dp)) {
                    Text("M${latest.magType}", style = QType.monoLabel, fontSize = 9.sp, color = p.textDim)
                    Text(
                        "深 ${Fmt.num(latest.depthKm, 0)} km",
                        style = QType.monoLabel,
                        fontSize = 9.sp,
                        color = p.textDim
                    )
                }
                Spacer(Modifier.weight(1f))
                latestShindo?.let { sd ->
                    val heroPga = latestDist?.let {
                        AttenPro.pgaGal(AttenModel.of(settings.betaAtten), latest.mag, Geo.hypocentral(latest.depthKm, it))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            heroPga?.let { intensityText(settings, it) } ?: Shindo.labelFor(sd),
                            style = QType.numeric,
                            fontSize = 20.sp,
                            color = Shindo.colorFor(sd)
                        )
                        Text("此处震度", style = QType.monoLabel, fontSize = 8.sp, color = p.textDim)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${Fmt.time(latest.timeMs, zone)}",
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    Fmt.ago(latest.timeMs, now),
                    style = QType.monoLabel,
                    fontSize = 9.sp,
                    color = p.textDim.copy(alpha = 0.7f)
                )
                Spacer(Modifier.weight(1f))
                if (latest.status != "reviewed") TinyChip("速报", p.amber)
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(3.dp)).clickable { onReplay(latest) },
                    contentAlignment = Alignment.Center
                ) { Text("▶", fontSize = 8.sp, color = p.amber) }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                latest.place,
                style = MaterialTheme.typography.titleSmall,
                fontSize = 13.sp,
                color = p.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .clickable { onPick(latest.uid) }
            )
            latestDist?.let {
                Spacer(Modifier.height(2.dp))
                Text(
                    "距我 ${distText(settings, it, 0)} · ${Geo.compass(Geo.bearingDeg(settings.homeLat ?: 0.0, settings.homeLon ?: 0.0, latest.lat, latest.lon))}方向",
                    style = QType.monoLabel,
                    fontSize = 8.5.sp,
                    color = p.textDim
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))

        // 「历史」框
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
            Text("历史", style = QType.monoLabel, fontSize = 8.5.sp, letterSpacing = 1.4.sp, color = p.textDim)
        }
        Column(Modifier.fillMaxWidth()) {
            events.drop(1).take(40).forEach { q ->
                LiveRow(q, settings, now, q.uid == selectedUid) { onPick(q.uid) }
            }
            if (events.size <= 1) {
                Text(
                    "窗口内没有更多事件",
                    style = QType.monoLabel,
                    fontSize = 8.5.sp,
                    color = p.textDim.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveRow(q: Quake, settings: AppSettings, now: Long, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL
    val dist = q.distanceTo(settings.homeLat, settings.homeLon)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) p.surfaceHigh else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = if (settings.betaDensity == "cozy") 6.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(14.dp)
                .background(if (selected) magColor(q.mag) else Color.Transparent)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            magText(settings, q.mag),
            style = QType.numeric,
            fontSize = 11.sp,
            color = magColor(q.mag),
            maxLines = 1,
            modifier = Modifier.width(30.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                q.place,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 10.sp,
                color = p.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${Fmt.time(q.timeMs, zone)} · 深${Fmt.num(q.depthKm, 0)}" +
                    (dist?.let { " · ${distText(settings, it, 0)}" } ?: ""),
                style = QType.monoLabel,
                fontSize = 8.sp,
                color = p.textDim.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
        if (q.uid in settings.watchedUids) {
            Text("★", fontSize = 8.sp, color = p.amber)
        }
        if (q.uid in settings.feltUids) {
            Spacer(Modifier.width(3.dp))
            Text("✋", fontSize = 8.sp, color = p.textDim)
        }
    }
}

// ------------------------------------------------------------------ 数据（表）

@Composable
private fun DataPane(
    events: List<Quake>,
    settings: AppSettings,
    now: Long,
    sort: BetaSort,
    query: String,
    onlyWatched: Boolean,
    onlyFelt: Boolean,
    onSort: (BetaSort) -> Unit,
    onQuery: (String) -> Unit,
    onWatched: (Boolean) -> Unit,
    onFelt: (Boolean) -> Unit,
    onPick: (String) -> Unit,
    selectedUid: String?
) {
    val p = LocalPalette.current
    val zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL
    Column(Modifier.fillMaxSize()) {
        // 搜索 + 过滤（竖向空间有限，压缩成两行）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(p.surfaceHigher)
                    .border(1.dp, p.line, RoundedCornerShape(3.dp))
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QIcon(QI.Search, p.textDim, 9.dp)
                Spacer(Modifier.width(4.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("地名", style = QType.monoLabel, fontSize = 8.5.sp, color = p.textDim.copy(alpha = 0.65f))
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQuery,
                        singleLine = true,
                        textStyle = QType.monoLabel.copy(fontSize = 9.sp, color = p.text),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(20.dp).clip(RoundedCornerShape(3.dp)).clickable { onWatched(!onlyWatched) }
                    .background(if (onlyWatched) p.accentSoft.copy(alpha = 0.4f) else Color.Transparent),
                contentAlignment = Alignment.Center
            ) { Text("★", fontSize = 9.sp, color = if (onlyWatched) p.amber else p.textDim) }
            Spacer(Modifier.width(3.dp))
            Box(
                Modifier.size(20.dp).clip(RoundedCornerShape(3.dp)).clickable { onFelt(!onlyFelt) }
                    .background(if (onlyFelt) p.accentSoft.copy(alpha = 0.4f) else Color.Transparent),
                contentAlignment = Alignment.Center
            ) { Text("✋", fontSize = 9.sp, color = if (onlyFelt) p.textDim else p.textDim.copy(alpha = 0.5f)) }
        }
        // 表头
        Row(
            Modifier.fillMaxWidth().background(p.surfaceHigh).padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SortHead("时间", 44.dp, sort == BetaSort.Time) { onSort(BetaSort.Time) }
            SortHead("M", 26.dp, sort == BetaSort.Mag) { onSort(BetaSort.Mag) }
            SortHead("深", 26.dp, sort == BetaSort.Depth) { onSort(BetaSort.Depth) }
            SortHead("距我", 40.dp, sort == BetaSort.Dist) { onSort(BetaSort.Dist) }
            Text("位置", style = QType.monoLabel, fontSize = 8.sp, color = p.textDim, modifier = Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        LazyColumn(Modifier.fillMaxSize()) {
            items(events, key = { it.uid }) { q ->
                val on = q.uid == selectedUid
                val dist = q.distanceTo(settings.homeLat, settings.homeLon)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (on) p.surfaceHigh else Color.Transparent)
                        .clickable { onPick(q.uid) }
                        .padding(start = 6.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${Fmt.date(q.timeMs, zone).takeLast(5)} ${Fmt.time(q.timeMs, zone).take(5)}",
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = p.textDim,
                        maxLines = 1,
                        modifier = Modifier.width(44.dp)
                    )
                    Text(
                        Fmt.num(q.mag, 1),
                        style = QType.numeric,
                        fontSize = 10.sp,
                        color = magColor(q.mag),
                        maxLines = 1,
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        Fmt.num(q.depthKm, 0),
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = p.textDim,
                        maxLines = 1,
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        dist?.let { Fmt.num(it, 0) } ?: "—",
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = if (dist != null && dist < 300) p.amber else p.textDim,
                        maxLines = 1,
                        modifier = Modifier.width(40.dp)
                    )
                    Text(
                        q.place,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.5.sp,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (q.uid in settings.watchedUids) Text("★", fontSize = 8.sp, color = p.amber)
                    if (q.uid in settings.feltUids) {
                        Spacer(Modifier.width(2.dp))
                        Text("✋", fontSize = 8.sp, color = p.textDim)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line.copy(alpha = 0.3f)))
            }
        }
    }
}

@Composable
private fun SortHead(text: String, width: androidx.compose.ui.unit.Dp, active: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        if (active) "$text↓" else text,
        style = QType.monoLabel,
        fontSize = 8.sp,
        color = if (active) p.accent else p.textDim,
        maxLines = 1,
        modifier = Modifier.width(width).clickable { onClick() }
    )
}

// ------------------------------------------------------------------ 统计

@Composable
private fun StatsPane(events: List<Quake>, hours: Int, now: Long, settings: AppSettings) {
    val p = LocalPalette.current
    val stats = remember(events, hours) { SeismicStats.analyze(events, max(hours / 24.0, 0.5)) }
    val totalEnergy = remember(events) { events.sumOf { it.energyJoules } }
    val eqMag = if (totalEnergy > 0) log10(totalEnergy) / 1.5 else 0.0
    val peak = events.maxOfOrNull { it.mag } ?: 0.0
    val zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 8.dp)) {
        KVRow("事件", "${events.size} 条")
        KVRow("峰值", "M${Fmt.num(peak, 1)}")
        KVRow("能量当量", "M${Fmt.num(eqMag, 1)}", p.amber)
        KVRow("震群", "${cluster(events)}", if (cluster(events) > 0) p.accent else p.text)
        Spacer(Modifier.height(6.dp))
        SectionLabel("震级 — 时间", "${hours}h")
        MagnitudeTimeChart(events, now, hours.toDouble(), height = 132.dp)
        Spacer(Modifier.height(6.dp))
        SectionLabel("深度", "km")
        DepthHistogram(events, height = 110.dp)
        Spacer(Modifier.height(6.dp))
        SectionLabel("G-R", "Mc ${Fmt.num(stats.mc, 1)}")
        GrChart(stats, height = 138.dp)
        Spacer(Modifier.height(6.dp))
        SectionLabel("统计量")
        KVRow("样本", "${stats.sampleSize}")
        KVRow("b 值", stats.bValue?.let { Fmt.num(it, 2) } ?: "样本不足", p.accent)
        KVRow("a 值", stats.fit?.let { Fmt.num(it.a, 2) } ?: "—")
        KVRow("平均深度", "${Fmt.num(stats.meanDepth, 1)} km")
        KVRow("日频次", "${Fmt.num(stats.ratePerDay, 1)}")
        KVRow("7 天期望", stats.expectedMax7d?.let { "M${Fmt.num(it, 1)}" } ?: "—")
        KVRow("置信", stats.confidence)
        val pro = StatsPro.of(events, max(hours / 24.0, 0.5), stats.bValue, stats.fit?.a)
        KVRow("b 标准误", pro.bStd?.let { "±${Fmt.num(it, 2)}" } ?: "—")
        KVRow("年最大可能", pro.mmaxYear?.let { "M${Fmt.num(it, 1)}" } ?: "—", p.amber)
        KVRow("能量释放率", pro.energyRateW?.let { "${formatWatts(it)}" } ?: "—")
        KVRow("应变释放", pro.strainRelease?.let { "%.1f J^½".format(Locale.US, it / 1e6) } ?: "—")
        KVRow("可用性", pro.note)
        val omoriQ = remember(events) { events.maxByOrNull { it.timeMs } }
        val omori = remember(omoriQ?.uid, events.size) {
            omoriQ?.let { runCatching { Aftershock.forecast(it, events, now) }.getOrNull() }
        }
        if (omori != null) {
            Spacer(Modifier.height(6.dp))
            SectionLabel("余震（大森）", "p ${Fmt.num(omori.p, 2)}")
            OmoriChart(omori, height = 116.dp)
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                KVRow("24h 期望", "${Fmt.num(omori.expected24h, 1)} 次")
                KVRow("7d 期望", "${Fmt.num(omori.expected7d, 1)} 次")
            }
        }
        Spacer(Modifier.height(6.dp))
        SectionLabel("最近", Fmt.time(now, zone))
        events.take(6).forEach { q ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Fmt.time(q.timeMs, zone),
                    style = QType.monoLabel,
                    fontSize = 8.sp,
                    color = p.textDim,
                    modifier = Modifier.width(50.dp)
                )
                Text(
                    "M${Fmt.num(q.mag, 1)}",
                    style = QType.monoLabel,
                    fontSize = 8.sp,
                    color = magColor(q.mag),
                    modifier = Modifier.width(42.dp)
                )
                Text(
                    q.place,
                    style = QType.monoLabel,
                    fontSize = 8.sp,
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 开发者

@Composable
private fun DevPane(
    container: AppContainer,
    snapshot: FeedSnapshot,
    events: List<Quake>,
    settings: AppSettings,
    now: Long
) {
    val p = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var note by remember { mutableStateOf("") }

    fun inject(mag: Double, lat: Double, lon: Double, depth: Double, place: String) {
        val q = Quake(
            uid = "beta-test-$now-$mag",
            timeMs = System.currentTimeMillis(),
            lat = lat,
            lon = lon,
            depthKm = depth,
            mag = mag,
            place = place,
            status = "automatic",
            contributors = listOf(
                Contribution(source = FeedSource.GQ.id, mag = mag, depthKm = depth, id = "test")
            )
        )
        container.repository.injectSynthetic(q)
        note = "已注入 M${Fmt.num(mag, 1)} $place"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 8.dp)) {
        SectionLabel("造地震", "只进内存")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniAction("近场 M3.2 · 30 km", false) { inject(3.2, 22.90, 108.32, 8.0, "南宁西乡塘区（测试）") }
            MiniAction("近场 M4.9 · 12 km", false) { inject(4.9, 22.87, 108.28, 10.0, "南宁市区（测试）") }
            MiniAction("能登 M6.8", false) { inject(6.8, 37.50, 137.20, 16.0, "能登半島沖（测试）") }
            MiniAction("清空注入", false) {
                container.repository.clearSynthetic()
                note = "已清空"
            }
        }
        if (note.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(note, style = QType.monoLabel, fontSize = 8.5.sp, color = p.accent)
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("气象预警")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniAction("推送暴雨黄警", false) {
                container.repository.pushWeather(
                    WeatherAlert(
                        id = "beta-test-$now",
                        title = "南宁市气象台发布暴雨黄色预警",
                        kind = "暴雨",
                        level = "黄色",
                        region = settings.homeLabel,
                        timeMs = System.currentTimeMillis(),
                        url = "https://www.nmc.cn/",
                        feed = "nmc"
                    )
                )
                note = "已推送"
            }
            MiniAction("清空", false) { container.repository.clearWeatherPush() }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("数据源", "${snapshot.liveSources}/${snapshot.totalSources}")
        snapshot.statuses.forEach { st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (st.ok) p.green else p.red)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    st.source.short,
                    style = QType.monoLabel,
                    fontSize = 8.5.sp,
                    color = p.text,
                    modifier = Modifier.width(38.dp)
                )
                Text(
                    "${st.count}",
                    style = QType.monoLabel,
                    fontSize = 8.5.sp,
                    color = p.textDim,
                    modifier = Modifier.width(28.dp)
                )
                Text(
                    "${st.latencyMs}ms",
                    style = QType.monoLabel,
                    fontSize = 8.5.sp,
                    color = p.textDim,
                    modifier = Modifier.width(46.dp)
                )
                Text(
                    st.error ?: "",
                    style = QType.monoLabel,
                    fontSize = 7.5.sp,
                    color = p.red.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("工具")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniAction("事件 CSV → 剪贴板", false) {
                clipboard.setText(AnnotatedString(betaCsv(events)))
                note = "已复制 CSV ${events.size} 行"
            }
            MiniAction("快照 JSON → 剪贴板", false) {
                clipboard.setText(AnnotatedString(betaJson(events)))
                note = "已复制 ${events.size} 条"
            }
            MiniAction("清空本地历史", false) {
                scope.launch {
                    runCatching { container.repository.clearHistory() }
                    note = "已清空历史"
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("构建")
        KVRow("渠道", BuildConfig.FLAVOR)
        KVRow("版本", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        KVRow("包名", context.packageName)
        KVRow("机型", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        KVRow("系统", "API ${android.os.Build.VERSION.SDK_INT}")
        KVRow("快照", "${snapshot.quakes.size} 条 / ${snapshot.lastDurationMs} ms")
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("开发者叠加层", style = QType.monoLabel, fontSize = 8.5.sp, color = p.textDim)
            Spacer(Modifier.weight(1f))
            Toggle(settings.devOverlay, onChange = { v ->
                container.repository.settings.update { it.copy(devOverlay = v) }
            })
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("密度热力层", style = QType.monoLabel, fontSize = 8.5.sp, color = p.textDim)
            Spacer(Modifier.weight(1f))
            Toggle(settings.betaHeat, onChange = { v ->
                container.repository.settings.update { it.copy(betaHeat = v) }
            })
        }
    }
}

// ------------------------------------------------------------------ 详情浮列

@Composable
private fun BetaDetail(
    q: Quake,
    settings: AppSettings,
    pool: List<Quake>,
    container: AppContainer,
    now: Long,
    onClose: () -> Unit,
    onWatchToggle: (Quake) -> Unit,
    onFeltToggle: (Quake) -> Unit,
    onReplay: (Quake) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val zone = if (settings.useUtc) Fmt.UTC else Fmt.LOCAL
    val dist = q.distanceTo(settings.homeLat, settings.homeLon)
    val arr = dist?.let { TravelTime.compute(q.depthKm, it) }
    val pga = dist?.let { AttenPro.pgaGal(AttenModel.of(settings.betaAtten), q.mag, Geo.hypocentral(q.depthKm, it)) }
    val sd = pga?.let { Shaking.instrumentedIntensity(it) }
    val bearing = if (dist != null && settings.homeLat != null && settings.homeLon != null) {
        Geo.bearingDeg(settings.homeLat, settings.homeLon, q.lat, q.lon)
    } else null

    Column(
        modifier
            .width(320.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(p.surface.copy(alpha = 0.97f))
            .border(1.dp, p.line, RoundedCornerShape(6.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().height(28.dp).padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("事件", style = QType.label, fontSize = 10.sp, color = p.textDim)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(20.dp).clip(RoundedCornerShape(3.dp)).clickable { onClose() },
                contentAlignment = Alignment.Center
            ) { QIcon(QI.Close, p.textDim, 10.dp) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    Fmt.num(q.mag, 1),
                    style = QType.numeric,
                    fontSize = 26.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = magColor(q.mag)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "M${q.magType} · ${q.status}",
                    style = QType.monoLabel,
                    fontSize = 8.sp,
                    color = p.textDim,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Spacer(Modifier.weight(1f))
                sd?.let { ShindoBadge(it) }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                q.place,
                style = MaterialTheme.typography.titleSmall,
                fontSize = 12.sp,
                color = p.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${Fmt.date(q.timeMs, zone)} ${Fmt.time(q.timeMs, zone)} · ${Fmt.ago(q.timeMs, now)}",
                style = QType.monoLabel,
                fontSize = 8.5.sp,
                color = p.textDim
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniAction(if (q.uid in settings.watchedUids) "★" else "☆", q.uid in settings.watchedUids) {
                    onWatchToggle(q)
                }
                MiniAction("✋ 体感", q.uid in settings.feltUids) { onFeltToggle(q) }
                MiniAction("▶ 回放", false) { onReplay(q) }
                MiniAction("复制", false) {
                    clipboard.setText(AnnotatedString(betaReport(q, dist, sd)))
                }
            }
            Spacer(Modifier.height(8.dp))
            val layered = settings.betaTravel == "layered"
            val lt = dist?.let { LayeredTravel.compute(q.depthKm, it) }
            SectionLabel("走时", if (dist == null) "未定位" else if (layered) lt?.branch else "均匀 Vp 6.1 / Vs 3.5")
            KVRow("震中距", dist?.let { distText(settings, it, 0) } ?: "—")
            KVRow("方位", bearing?.let { "${Geo.compass(it)} ${Fmt.num(it, 0)}°" } ?: "—")
            if (layered && lt != null) {
                KVRow("P 波", "%+.1f s".format(Locale.US, lt.pSec))
                KVRow("S 波", "%+.1f s".format(Locale.US, lt.sSec))
                KVRow("S−P", "${Fmt.num(lt.spSec, 1)} s")
                if (!lt.lgSec.isNaN()) KVRow("Lg 面波", "%+.1f s".format(Locale.US, lt.lgSec))
                if (!lt.rayleighSec.isNaN()) KVRow("Rayleigh", "%+.1f s".format(Locale.US, lt.rayleighSec))
            } else if (arr != null) {
                KVRow("P 波", "%+.1f s".format(Locale.US, arr.tPSec))
                KVRow("S 波", "%+.1f s".format(Locale.US, arr.tSSec))
                KVRow("S−P", "${Fmt.num(arr.spSec, 1)} s")
            }
            KVRow("距离分级", dist?.let { distanceClass(it) } ?: "—")
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniAction("分层", layered) {
                    container.repository.settings.update { it.copy(betaTravel = "layered") }
                }
                MiniAction("均匀", !layered) {
                    container.repository.settings.update { it.copy(betaTravel = "uniform") }
                }
            }
            Spacer(Modifier.height(6.dp))
            SectionLabel("此处影响", AttenModel.of(settings.betaAtten).label)
            KVRow(
                "推定震度",
                pga?.let { intensityText(settings, it) } ?: "—",
                sd?.let { Shindo.colorFor(it) } ?: p.textDim
            )
            KVRow("PGA", pga?.let { "${Fmt.num(it, 1)} gal" } ?: "—")
            KVRow("中国烈度", pga?.let { Shaking.csisLabel(AttenPro.csis(it)) } ?: "—")
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AttenModel.entries.forEach { m ->
                    MiniAction(m.label, m.id == settings.betaAtten) {
                        container.repository.settings.update { it.copy(betaAtten = m.id) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            SectionLabel("能量")
            KVRow("释放", formatJoules(q.energyJoules))
            KVRow("TNT", "${Fmt.num(q.energyJoules / 4.184e9, 1)} 吨")
            val omori = remember(q.uid, pool.size, now / 30000) {
                runCatching { Aftershock.forecast(q, pool, now) }.getOrNull()
            }
            if (omori != null) {
                Spacer(Modifier.height(6.dp))
                SectionLabel("余震预测", "p ${Fmt.num(omori.p, 2)} · 序列 ${omori.sequence.size}")
                KVRow("24h 期望", "${Fmt.num(omori.expected24h, 1)} 次")
                KVRow("7d 期望", "${Fmt.num(omori.expected7d, 1)} 次")
            }
            Spacer(Modifier.height(6.dp))
            SectionLabel("备注")
            val saved = settings.betaNotes.firstOrNull { it.startsWith(q.uid + "\t") }?.substringAfter('\t') ?: ""
            var noteText by remember(q.uid) { mutableStateOf(saved) }
            BasicTextField(
                value = noteText,
                onValueChange = { noteText = it },
                singleLine = false,
                textStyle = QType.monoLabel.copy(fontSize = 9.sp, color = p.text),
                cursorBrush = SolidColor(p.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(p.surfaceHigher)
                    .border(1.dp, p.line, RoundedCornerShape(3.dp))
                    .padding(5.dp)
            )
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniAction("保存备注", false) {
                    val next = settings.betaNotes.filterNot { it.startsWith(q.uid + "\t") } +
                        if (noteText.isBlank()) emptyList() else listOf(q.uid + "\t" + noteText.trim())
                    container.repository.settings.update { it.copy(betaNotes = next.toSet()) }
                }
                MiniAction("清空", false) {
                    noteText = ""
                    container.repository.settings.update {
                        it.copy(betaNotes = it.betaNotes.filterNot { n -> n.startsWith(q.uid + "\t") }.toSet())
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            SectionLabel("波形")
            Seismogram(
                originMs = q.timeMs,
                arrival = arr,
                mag = q.mag,
                nowMs = now,
                height = 56.dp,
                pgaGal = pga
            )
            Spacer(Modifier.height(6.dp))
            SectionLabel("源比对", "${q.contributors.size}")
            q.contributors.sortedBy { it.source }.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        FeedSource.fromId(c.source).short,
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = p.textDim,
                        modifier = Modifier.width(40.dp)
                    )
                    Text(
                        "M${Fmt.num(c.mag, 1)}",
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = if (abs(c.mag - q.mag) > 0.4) p.amber else p.text,
                        modifier = Modifier.width(38.dp)
                    )
                    Text(
                        "深 ${Fmt.num(c.depthKm, 0)}",
                        style = QType.monoLabel,
                        fontSize = 8.sp,
                        color = p.textDim
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${Geo.formatLat(q.lat)} ${Geo.formatLon(q.lon)}",
                style = QType.monoLabel,
                fontSize = 7.5.sp,
                color = p.textDim.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun MiniAction(text: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        text,
        style = QType.monoLabel,
        fontSize = 8.5.sp,
        color = if (active) p.accent else p.textDim,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) p.accentSoft.copy(alpha = 0.35f) else p.surfaceHigher)
            .border(1.dp, if (active) p.accent.copy(alpha = 0.45f) else p.line, RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 3.dp)
    )
}

@Composable
private fun ShindoBadge(shindo: Double) {
    val tone = Shindo.colorFor(shindo)
    Text(
        "震度 ${Shindo.labelFor(shindo)}",
        style = QType.monoLabel,
        fontSize = 8.sp,
        color = tone,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .border(1.dp, tone.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

// ------------------------------------------------------------------ 小工具

private fun cluster(list: List<Quake>): Int {
    val cap = list.take(240)
    if (cap.size < 6) return 0
    var best = 0
    for (a in cap) {
        var n = 0
        for (b in cap) {
            if (abs(b.timeMs - a.timeMs) <= 6L * 3600_000L &&
                Geo.distanceKm(a.lat, a.lon, b.lat, b.lon) <= 200.0
            ) n++
        }
        if (n > best) best = n
    }
    return if (best >= 6) best else 0
}

private fun formatJoules(j: Double): String = when {
    j >= 1e18 -> "%.1f EJ".format(Locale.US, j / 1e18)
    j >= 1e15 -> "%.1f PJ".format(Locale.US, j / 1e15)
    j >= 1e12 -> "%.1f TJ".format(Locale.US, j / 1e12)
    j >= 1e9 -> "%.1f GJ".format(Locale.US, j / 1e9)
    else -> "%.1f MJ".format(Locale.US, j / 1e6)
}

private fun betaReport(q: Quake, distKm: Double?, shindo: Double?): String = buildString {
    append("【震枢 β】").append(q.place).append(" M").append(Fmt.num(q.mag, 1)).append('\n')
    append(Fmt.full(q.timeMs)).append(" · 深 ").append(Fmt.num(q.depthKm, 0)).append(" km\n")
    if (distKm != null) {
        append("距我 ").append(Fmt.num(distKm, 0)).append(" km")
        if (shindo != null) append(" · 推定震度 ").append(Shindo.labelFor(shindo))
        append('\n')
    }
    append("测定 ").append(q.contributors.map { FeedSource.fromId(it.source).short }.distinct().joinToString(" / "))
}

private fun betaJson(list: List<Quake>): String = buildString {
    append("[")
    list.forEachIndexed { i, q ->
        if (i > 0) append(",")
        append("{\"uid\":\"").append(q.uid).append("\",")
        append("\"t\":").append(q.timeMs).append(',')
        append("\"lat\":").append(q.lat).append(',')
        append("\"lon\":").append(q.lon).append(',')
        append("\"z\":").append(q.depthKm).append(',')
        append("\"m\":").append(q.mag).append(',')
        append("\"place\":\"").append(q.place.replace("\"", "'")).append("\"}")
    }
    append("]")
}
// ------------------------------------------------------------------ 视图（β 自定义）

@Composable
private fun TunePane(
    settings: AppSettings,
    map: MapUiState,
    container: AppContainer,
    snapshot: FeedSnapshot
) {
    val p = LocalPalette.current
    fun upd(block: (AppSettings) -> AppSettings) = container.repository.settings.update(block)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 8.dp)) {
        SectionLabel("区域预设", PRESETS.firstOrNull { it.first == settings.betaPreset }?.second ?: "全部")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PRESETS.forEach { (id, label) ->
                HChip(label, settings.betaPreset == id, { upd { it.copy(betaPreset = id) } })
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("单位与格式")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HChip("km", settings.betaUnits == "km", { upd { it.copy(betaUnits = "km") } })
            HChip("mi", settings.betaUnits == "mi", { upd { it.copy(betaUnits = "mi") } })
            Spacer(Modifier.width(6.dp))
            HChip("1 位小数", settings.betaMagDigits == 1, { upd { it.copy(betaMagDigits = 1) } })
            HChip("2 位小数", settings.betaMagDigits == 2, { upd { it.copy(betaMagDigits = 2) } })
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HChip("JMA 震度", settings.betaShindo == "jma", { upd { it.copy(betaShindo = "jma") } })
            HChip("中国烈度", settings.betaShindo == "csis", { upd { it.copy(betaShindo = "csis") } })
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("列表")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HChip("紧凑", settings.betaDensity == "compact", { upd { it.copy(betaDensity = "compact") } })
            HChip("宽松", settings.betaDensity == "cozy", { upd { it.copy(betaDensity = "cozy") } })
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("侧栏宽度", "${Fmt.num(settings.betaPanelW.toDouble(), 0)} dp")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf(336f, 360f, 400f, 440f, 480f, 520f).forEach { w ->
                HChip("${w.toInt()}", abs(settings.betaPanelW - w) < 1f, { upd { it.copy(betaPanelW = w) } })
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("走时与衰减")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HChip("分层壳+幔", settings.betaTravel == "layered", { upd { it.copy(betaTravel = "layered") } })
            HChip("均匀", settings.betaTravel == "uniform", { upd { it.copy(betaTravel = "uniform") } })
        }
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AttenModel.entries.forEach { m ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.label, style = QType.monoLabel, fontSize = 9.sp, color = p.text)
                        Text(m.note, style = QType.monoLabel, fontSize = 7.5.sp, color = p.textDim)
                    }
                    Toggle(m.id == settings.betaAtten, onChange = { v ->
                        if (v) upd { it.copy(betaAtten = m.id) }
                    })
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("地图图层")
        LayerRow("国界", map.showBorders) { map.showBorders = it }
        LayerRow("经纬网", map.showGrid) { map.showGrid = it }
        LayerRow("城市", map.showCities) { map.showCities = it }
        LayerRow("震度场", map.showIntensity) { map.showIntensity = it }
        LayerRow("密度热力", settings.betaHeat) { v -> upd { it.copy(betaHeat = v) } }
        LayerRow("跟随最新", map.autoFollow) { map.autoFollow = it }
        LayerRow("波面自动缩放", map.autoZoom) { map.autoZoom = it }

        Spacer(Modifier.height(8.dp))
        SectionLabel("数据源", "${settings.enabledSources.size}/${FeedSource.entries.size}")
        FeedSource.entries.forEach { src ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(src.short, style = QType.monoLabel, fontSize = 9.sp, color = p.text, modifier = Modifier.width(50.dp))
                Text(
                    src.note,
                    style = QType.monoLabel,
                    fontSize = 7.5.sp,
                    color = p.textDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Toggle(src.id in settings.enabledSources, onChange = { v ->
                    val set = settings.enabledSources
                    upd { it.copy(enabledSources = if (v) set + src.id else set - src.id) }
                })
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionLabel("备注", "${settings.betaNotes.size} 条")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniAction("清空备注", false) { upd { it.copy(betaNotes = emptySet()) } }
            MiniAction("恢复 β 默认", false) {
                upd {
                    it.copy(
                        betaUnits = "km", betaShindo = "jma", betaDensity = "compact",
                        betaMagDigits = 1, betaPanelW = 360f, betaPreset = "all",
                        betaTravel = "layered", betaAtten = "jma", betaHeat = false
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("当前窗口")
        KVRow("事件", "${snapshot.quakes.size} 条 / 源 ${snapshot.liveSources}")
        KVRow("窗口", "${map.hours}h · M${Fmt.num(map.minMag, 1)}+")
    }
}

@Composable
private fun LayerRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = QType.monoLabel, fontSize = 9.sp, color = p.text)
        Spacer(Modifier.weight(1f))
        Toggle(value, onChange = onChange)
    }
}

// ------------------------------------------------------------------ 小工具（β）

private val PRESETS = listOf(
    "all" to "全部",
    "japan" to "日本",
    "china" to "中国及邻区",
    "near" to "近场 300km",
    "strong" to "仅 M4.5+"
)

private fun passesPreset(preset: String, q: Quake, hLat: Double?, hLon: Double?): Boolean = when (preset) {
    "japan" -> q.lat in 24.0..46.5 && q.lon in 122.0..147.5
    "china" -> q.lat in 18.0..54.0 && q.lon in 73.0..136.0
    "near" -> hLat != null && hLon != null && (q.distanceTo(hLat, hLon) ?: Double.MAX_VALUE) <= 300.0
    "strong" -> q.mag >= 4.5
    else -> true
}

private fun magText(settings: AppSettings, v: Double): String = Fmt.num(v, settings.betaMagDigits)

private fun distText(settings: AppSettings, km: Double, digits: Int = 0): String =
    if (settings.betaUnits == "mi") "${Fmt.num(km / 1.609344, digits)} mi"
    else "${Fmt.num(km, digits)} km"

private fun intensityText(settings: AppSettings, pga: Double): String =
    if (settings.betaShindo == "csis") Shaking.csisLabel(AttenPro.csis(pga))
    else Shindo.labelFor(Shaking.instrumentedIntensity(pga))

private fun distanceClass(km: Double): String = when {
    km <= 300.0 -> "地方震 (≤300km)"
    km <= 1500.0 -> "近震 (≤1500km)"
    km <= 6000.0 -> "远震"
    else -> "极远震"
}

private fun formatWatts(w: Double): String = when {
    w >= 1e15 -> "%.1f PW".format(Locale.US, w / 1e15)
    w >= 1e12 -> "%.1f TW".format(Locale.US, w / 1e12)
    w >= 1e9 -> "%.1f GW".format(Locale.US, w / 1e9)
    else -> "%.1f MW".format(Locale.US, w / 1e6)
}

private fun betaCsv(list: List<Quake>): String = buildString {
    append("time_utc,lat,lon,depth_km,mag,mag_type,place,sources\n")
    list.forEach { q ->
        append(java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(q.timeMs)))
        append(',').append(q.lat).append(',').append(q.lon)
        append(',').append(q.depthKm).append(',').append(q.mag).append(',').append(q.magType)
        append(",\"").append(q.place.replace("\"", "'")).append("\"")
        append(',').append(q.contributors.map { FeedSource.fromId(it.source).short }.distinct().joinToString("/"))
        append('\n')
    }
}
