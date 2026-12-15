package com.lira.quakehub.ui

import com.lira.quakehub.ui.components.isLocalImpact
import com.lira.quakehub.ui.components.LocalAlarmCard
import com.lira.quakehub.ui.components.ActionCard
import com.lira.quakehub.data.FeedSource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.quakehub.AppContainer
import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.analysis.TravelTime
import com.lira.quakehub.data.AppSettings
import com.lira.quakehub.data.WeatherAlert
import com.lira.quakehub.data.FeedSnapshot
import com.lira.quakehub.BuildConfig
import com.lira.quakehub.data.Quake
import com.lira.quakehub.map.IntensityField
import com.lira.quakehub.map.MapCamera
import com.lira.quakehub.map.MapZoom
import com.lira.quakehub.map.WorldMap
import com.lira.quakehub.map.WorldMapData
import com.lira.quakehub.map.WorldMapLoader
import com.lira.quakehub.ui.components.ActivityRibbon
import com.lira.quakehub.ui.components.EewBanner
import com.lira.quakehub.ui.components.HChip
import com.lira.quakehub.ui.components.MagHeroCard
import com.lira.quakehub.ui.components.MagBadge
import com.lira.quakehub.ui.components.QI
import com.lira.quakehub.ui.components.QIcon
import com.lira.quakehub.ui.components.Seismogram
import com.lira.quakehub.ui.components.WaveClock
import com.lira.quakehub.ui.components.StatusDot
import com.lira.quakehub.ui.components.Tip
import com.lira.quakehub.ui.components.TipSide
import com.lira.quakehub.ui.components.TinyChip
import com.lira.quakehub.ui.components.WaveMiniBar
import com.lira.quakehub.ui.components.WeatherFloatHost
import com.lira.quakehub.ui.components.weatherMatches
import com.lira.quakehub.ui.components.WeatherStrip
import com.lira.quakehub.ui.screens.HistoryScreen
import com.lira.quakehub.ui.screens.InferenceScreen
import com.lira.quakehub.ui.screens.LiveScreen
import com.lira.quakehub.ui.screens.SettingsScreen
import com.lira.quakehub.util.Alerts
import com.lira.quakehub.util.Fmt
import com.lira.quakehub.util.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

enum class Tab(val label: String, val icon: QI) {
    Live("实时", QI.Pulse),
    History("历史", QI.Clock),
    Inference("推测", QI.Analytics),
    Settings("设置", QI.Sliders)
}

class MapUiState(
    autoFollow: Boolean = true,
    autoZoom: Boolean = true,
    borders: Boolean = true,
    grid: Boolean = true,
    cities: Boolean = true,
    intensity: Boolean = true
) {
    var hours by mutableStateOf(24)
    var minMag by mutableStateOf(0.0)
    var showBorders by mutableStateOf(borders)
    var showGrid by mutableStateOf(grid)
    var showCities by mutableStateOf(cities)
    var showIntensity by mutableStateOf(intensity)
    var autoFollow by mutableStateOf(autoFollow)
    var autoZoom by mutableStateOf(autoZoom)
    var selectedUid by mutableStateOf<String?>(null)
    val camera = MapCamera()
}

class ReplayState {
    var active by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var cursorMs by mutableStateOf(0L)
    var endMs by mutableStateOf(0L)
    var speed by mutableStateOf(300)
    var archive by mutableStateOf<List<Quake>>(emptyList())
    var spanHours by mutableStateOf(24)

    val spanMs: Long get() = spanHours * 3600_000L
    val startMs: Long get() = endMs - spanMs
    val trailMs: Long get() = (spanMs / 8).coerceAtLeast(30 * 60_000L)
}

/**
 * 事件回放：时间倒回震前 leadSec 秒，然后按 speed 倍速往前走，
 * P/S 波面随光标扩张；实时数据仍在后台照常入库，退出即回到当下。
 * （和 24 小时归档回放是两套东西，互不干扰）
 */
class EventReplayState {
    var active by mutableStateOf(false)
    var quake by mutableStateOf<Quake?>(null)
    var cursorMs by mutableStateOf(0L)
    var speed by mutableStateOf(2f)
    var playing by mutableStateOf(true)
    var leadSec by mutableStateOf(30)
    var tailSec by mutableStateOf(300)

    val originMs: Long get() = quake?.timeMs ?: 0L
    val startMs: Long get() = originMs - leadSec * 1000L
    val endMs: Long get() = originMs + tailSec * 1000L
}

/**
 * 桌面式外壳：地图铺满，右侧一块可调宽度的悬浮侧栏，底部一条回放时间轴。
 * 固定 PC 布局，不做手机抽屉分支。
 */
@Composable
fun MapShell(container: AppContainer, snapshot: FeedSnapshot, settings: AppSettings) {
    val base = LocalDensity.current
    val scale = settings.uiScale.coerceIn(0.85f, 2.0f)
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
        MapScaffold(container, snapshot, settings)
    }
}

@Composable
private fun MapScaffold(container: AppContainer, snapshot: FeedSnapshot, settings: AppSettings) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(Tab.Live) }
    var panelOpen by remember { mutableStateOf(true) }
    var mapData by remember { mutableStateOf<WorldMapData?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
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
    // 任何图层开关都回写设置，下次启动保持
    fun persistLayers() {
        container.repository.settings.update {
            it.copy(
                autoFollow = map.autoFollow,
                autoZoom = map.autoZoom,
                mapBorders = map.showBorders,
                mapGrid = map.showGrid,
                mapCities = map.showCities,
                mapIntensity = map.showIntensity
            )
        }
    }
    val replay = remember { ReplayState() }
    val er = remember { EventReplayState() }
    val now = rememberNow(1000)

    fun startEventReplay(q: Quake) {
        if (replay.active) return
        er.quake = q
        er.cursorMs = q.timeMs - er.leadSec * 1000L
        er.active = true
        er.playing = true
        map.selectedUid = q.uid
    }

    fun stopEventReplay() {
        er.active = false
        er.playing = false
    }

    // 回放推进：50 ms 一跳，按倍数缩放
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

    // ---------- 提示音 / 语音播报（全局一套引擎） ----------
    val alerts = container.alerts

    val liveLatest = remember(snapshot.quakes, map.hours, map.minMag, now) {
        val from = now - map.hours * 3600_000L
        snapshot.quakes.filter { it.timeMs >= from && it.mag >= map.minMag }
            .maxByOrNull { it.timeMs }
    }
    var announcedUid by remember { mutableStateOf<String?>(null) }
    var baselineUid by remember { mutableStateOf<String?>(null) }
    var replaySeenMs by remember { mutableStateOf(0L) }
    var replaySeenUid by remember { mutableStateOf<String?>(null) }
    var eew by remember { mutableStateOf<Quake?>(null) }

    // ---------- 气象预警浮窗 ----------
    var wToast by remember { mutableStateOf<WeatherAlert?>(null) }
    var wToastSpeak by remember { mutableStateOf(false) }
    var wToastUntil by remember { mutableStateOf(0L) }
    var wCycleIdx by remember { mutableStateOf(0) }
    val weatherList by container.repository.weather.collectAsState()
    // collect 里要读「当前」设置，不能捕获首帧
    val cfgNow by rememberUpdatedState(settings)

    fun showWeather(a: WeatherAlert, speak: Boolean) {
        val cfg = cfgNow
        wToast = a
        wToastSpeak = speak
        wToastUntil = System.currentTimeMillis() + cfg.weatherFloatSec.coerceIn(3, 60) * 1000L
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

    // 旧预警定期轮播：只显示、不朗读，避免反复吵
    LaunchedEffect(settings.weatherCycle, settings.weatherCycleSec, settings.weatherAlerts) {
        if (!settings.weatherCycle || !settings.weatherAlerts) return@LaunchedEffect
        while (true) {
            delay(settings.weatherCycleSec.coerceIn(120, 7200) * 1000L)
            val cfg = cfgNow
            if (!cfg.weatherAlerts || !cfg.weatherFloat) continue
            if (wToast != null) continue
            val pool = weatherList.filter {
                !cfg.weatherLocalOnly || weatherMatches(it, cfg.homeLabel)
            }.ifEmpty { if (cfg.weatherLocalOnly) emptyList() else weatherList }
            if (pool.isEmpty()) continue
            val pick = pool[wCycleIdx.coerceAtLeast(0) % pool.size]
            wCycleIdx += 1
            showWeather(pick, speak = false)
        }
    }

    // 事件一到就切回放：只认「最新事件的发生时间」有没有前进，不依赖报警阈值/基线变量
    LaunchedEffect(liveLatest?.uid) {
        val q = liveLatest ?: return@LaunchedEffect
        if (replaySeenUid == null) {
            replaySeenUid = q.uid
            replaySeenMs = q.timeMs
            return@LaunchedEffect
        }
        if (q.uid == replaySeenUid) return@LaunchedEffect
        // 合并/回填可能把很久以前的事件塞到最前，只认跟上一场同量级时间的新事件
        val fresh = q.timeMs >= replaySeenMs - 120_000L
        replaySeenUid = q.uid
        replaySeenMs = q.timeMs
        if (!fresh || !cfgNow.autoEventReplay) return@LaunchedEffect
        startEventReplay(q)
    }

    LaunchedEffect(liveLatest?.uid, settings.alertSound, settings.alertSpeech, settings.alertMinMag) {
        val q = liveLatest ?: return@LaunchedEffect
        // 首次进入只对齐基线，不为「已经发生的事」报警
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
                append("地震速报。")
                append(q.place)
                append("，震级 ")
                append(Fmt.num(q.mag, 1))
                append(" 级，深度 ")
                append(Fmt.num(q.depthKm, 0))
                append(" 公里。")
                q.shindo?.let { append("最大震度 ").append(it.replace("-", "弱").replace("+", "強")).append("。") }
                val d = q.distanceTo(settings.homeLat, settings.homeLon)
                if (d != null) {
                    append("距你 ").append(Fmt.num(d, 0)).append(" 公里。")
                    val sd = Shaking.instrumentedIntensity(
                        Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, d))
                    )
                    append("此处推定震度 ").append(Shindo.labelFor(sd)).append("。")
                }
            }
            alerts.speak(parts)
        }
    }

    LaunchedEffect(eew?.uid) {
        val uid = eew?.uid ?: return@LaunchedEffect
        delay(12_000)
        if (eew?.uid == uid) eew = null
    }

    // ---------- 气象预警：新到的一条 → 浮窗 + （高级别）朗读 ----------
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
            // 新预警：橙/红才朗读，黄蓝只弹窗，免得一天响几十次
            val speak = cfg.weatherSound && cfg.weatherTtsNew && a.levelRank >= 3
            if (speak) {
                wToastSpeak = true
                alerts.alertTone(repeat = 2, boost = cfg.alertBoost, vibrate = cfg.alertVibrate)
                alerts.speak(
                    buildString {
                        append("气象预警。")
                        append(a.region)
                        append("，")
                        append(a.kind)
                        append("，")
                        append(if (a.level.isNotEmpty()) a.level else "")
                        append(if (a.level.isNotEmpty()) "色预警。" else "预警。")
                    }
                )
            }
            container.repository.clearWeatherPush()
        }
    }

    // 数据刷新：轻提示音（120 s 内只响一次，避免刷屏）
    var lastTickMs by remember { mutableStateOf(0L) }
    LaunchedEffect(snapshot.lastSuccessMs, settings.alertSound) {
        val t = snapshot.lastSuccessMs
        if (t <= 0L || !settings.alertSound) return@LaunchedEffect
        if (t - lastTickMs < 120_000L) return@LaunchedEffect
        lastTickMs = t
        alerts.tick()
    }

    LaunchedEffect(Unit) {
        runCatching { withContext(Dispatchers.IO) { WorldMapLoader.load(context) } }
            .onSuccess { mapData = it }
            .onFailure { loadError = it.message ?: "底图载入失败" }
    }
    LaunchedEffect(settings.homeLat, settings.homeLon) {
        val lat = settings.homeLat
        val lon = settings.homeLon
        if (lat != null && lon != null) map.camera.centerOn(lat, lon, 2.6f)
    }

    val liveEvents = remember(snapshot.quakes, map.hours, map.minMag, now) {
        val from = now - map.hours * 3600_000L
        snapshot.quakes.filter { it.timeMs >= from && it.mag >= map.minMag }
            .sortedByDescending { it.timeMs }
    }

    // 回放：进入或换窗口时，把本地归档和当前快照合并成回放素材
    LaunchedEffect(replay.active, replay.spanHours, replay.endMs, snapshot.lastSuccessMs) {
        if (!replay.active) return@LaunchedEffect
        val end = replay.endMs
        val from = end - replay.spanMs
        val archived = runCatching { container.repository.history(from, end, 0.0, 6000) }
            .getOrDefault(emptyList())
        val merged = (archived + snapshot.quakes)
            .distinctBy { it.uid }
            .filter { it.timeMs in from..end }
        replay.archive = merged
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

    val displayEvents = when {
        replay.active -> {
            val from = replay.cursorMs - replay.trailMs
            replay.archive.filter { it.timeMs in from..replay.cursorMs && it.mag >= map.minMag }
                .sortedByDescending { it.timeMs }
        }
        er.active -> {
            // 只显示「已经发生」的事件：光标之后的一律不提前泄露
            snapshot.quakes.filter {
                it.timeMs <= er.cursorMs && it.timeMs >= er.cursorMs - 12L * 3600_000 &&
                    it.mag >= map.minMag && it.timeMs >= now - map.hours * 3600_000L
            }.sortedByDescending { it.timeMs }
        }
        else -> liveEvents
    }

    val latest = liveEvents.firstOrNull()
    // 回放时主卡片跟着回放事件走，而不是跟着「现在最新」
    val heroQuake = if (er.active) er.quake else latest

    // 此处推定震度：行动卡与本地告警共用这一份计算
    val heroDist = heroQuake?.distanceTo(settings.homeLat, settings.homeLon)
    val heroShindo = if (heroQuake != null && heroDist != null) {
        Shaking.instrumentedIntensity(Shaking.pgaGal(heroQuake.mag, Geo.hypocentral(heroQuake.depthKm, heroDist)))
    } else null

    var alarmDismissedUid by remember { mutableStateOf<String?>(null) }
    // 只看三分钟内的新事件；一条本地事件只报一次，关掉就记住这条 uid
    val localAlarm = remember(snapshot.quakes, now / 2000, settings.homeLat, settings.homeLon, settings.localAlarm) {
        val hLat = settings.homeLat
        val hLon = settings.homeLon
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
    val selected = (if (replay.active) replay.archive else snapshot.quakes)
        .firstOrNull { it.uid == map.selectedUid }

    fun focus(uid: String, zoom: Float) {
        val q = (snapshot.quakes + replay.archive).firstOrNull { it.uid == uid } ?: return
        map.selectedUid = uid
        map.camera.centerOn(q.lat, q.lon, zoom)
    }

    // ---------- 自动跟随：新事件到达就把镜头推过去 ----------
    var followedUid by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(latest?.uid, map.autoFollow, replay.active, mapData) {
        if (replay.active || mapData == null) return@LaunchedEffect
        val q = latest ?: return@LaunchedEffect
        if (!map.autoFollow) return@LaunchedEffect
        if (q.uid == followedUid) return@LaunchedEffect
        followedUid = q.uid
        // 自动跳转门槛：只要不是 M1 噪声就推镜头，24 h 内的旧事件也允许（补拉时的回填）
        val ageMin = (System.currentTimeMillis() - q.timeMs) / 60_000.0
        val minMag = minOf(settings.jumpMinMag, 3.0f).coerceAtLeast(2.0f)
        if (q.mag < minMag || ageMin > 1440.0) return@LaunchedEffect
        // 震级越大，视野拉得越远：大震要把整圈波面装进画面
        val target = when {
            q.mag >= 7.0 -> 1.9f
            q.mag >= 6.0 -> 2.3f
            q.mag >= 5.0 -> 2.8f
            q.mag >= 4.0 -> 3.2f
            else -> 3.8f
        }
        map.selectedUid = null
        map.camera.animateTo(q.lat, q.lon, target)
    }

    // ---------- 随 P/S 波面扩张自动缩放 ----------
    // 波面越大视野越远；放到世界视图后，等波面衰减得差不多再把镜头推回震中。
    LaunchedEffect(map.autoZoom, latest?.uid, replay.active, mapData) {
        if (!map.autoZoom || replay.active || mapData == null) return@LaunchedEffect
        var pulledBack = false
        while (true) {
            delay(400)
            val q = latest ?: continue
            val elapsed = (System.currentTimeMillis() - q.timeMs) / 1000.0
            if (elapsed < 1.0 || elapsed > 1500.0) continue
            val w = map.camera.vpW
            val h = map.camera.vpH
            if (w <= 1f || h <= 1f) continue
            val base = maxOf(w / WorldMapLoader.WORLD_W, h / WorldMapLoader.WORLD_H)
            val rKm = elapsed * TravelTime.VS
            val margin = 0.44f * minOf(w, h)
            if (rKm in 20.0..4200.0) {
                // 屏幕像素 / 千米 = s / 20.03（世界高 1000px = 180°）
                val fitS = margin * 20.03f / rKm.toFloat()
                val fitZoom = (fitS / base).coerceIn(MapZoom.MIN, MapZoom.MAX)
                val target = minOf(map.camera.zoom, fitZoom)
                if (abs(target - map.camera.zoom) > 0.03f) {
                    map.camera.centerOn(q.lat, q.lon, target)
                }
            } else if (rKm > 4200.0 && !pulledBack) {
                pulledBack = true
                map.camera.animateTo(q.lat, q.lon, 3.4f, 900)
            }
        }
    }

    // ---------- 推计震度场：跟随「选中事件 / 最新事件 / 回放事件」 ----------
    val focusQuake = if (er.active) er.quake else (selected ?: latest)
    val intensityCells = remember(focusQuake?.uid, focusQuake?.mag, focusQuake?.depthKm, map.showIntensity) {
        val q = focusQuake
        if (q == null || !map.showIntensity || q.mag < 3.0) emptyList()
        else IntensityField.build(
            q,
            maxKm = if (q.mag >= 6.5) 1800.0 else 1200.0,
            cellDeg = if (q.mag >= 6.5) 0.5 else 0.4
        ).sortedBy { it.shindo }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        var panelW by remember(maxWidth) { mutableStateOf((maxWidth * 0.17f).coerceIn(320.dp, 440.dp)) }
        val railW = 80.dp
        val effW = if (panelOpen) panelW else 0.dp
        // 地图左缘让位：M3 导航栏 80 dp + 面板 + 12 dp 缝
        val insetLeft = with(density) { (railW + effW + 12.dp).toPx() }
        val limitW = maxWidth

        // ---------------- 地图 ----------------
        when {
            loadError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("底图载入失败：$loadError", color = p.red, style = MaterialTheme.typography.bodyMedium)
            }
            mapData == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("载入底图…", color = p.textDim, style = MaterialTheme.typography.bodyMedium)
            }
            else -> WorldMap(
                modifier = Modifier.fillMaxSize().clip(
                    if (settings.md3Bold && settings.mapRound) RoundedCornerShape(20.dp)
                    else RoundedCornerShape(0.dp)
                ),
                data = mapData!!,
                quakes = displayEvents,
                selectedUid = map.selectedUid,
                homeLat = settings.homeLat,
                homeLon = settings.homeLon,
                showBorders = map.showBorders,
                showGrid = map.showGrid,
                showCities = map.showCities,
                camera = map.camera,
                insetLeftPx = insetLeft,
                fadeNowMs = if (replay.active) replay.cursorMs else 0L,
                fadeWindowMs = if (replay.active) replay.trailMs else 0L,
                intensityCells = intensityCells,
                pulseUid = when {
                    replay.active -> null
                    er.active -> er.quake?.uid
                    else -> latest?.uid
                },
                waveQuake = when {
                    replay.active -> null
                    er.active -> er.quake
                    else -> focusQuake
                },
                nowMs = if (er.active) er.cursorMs else now,
                onTapEvent = { q ->
                    map.selectedUid = q?.uid
                    if (q != null) tab = Tab.Live
                },
                // 手动拖动只关掉「波面自动缩放」（它会每 400 ms 把镜头拽回去），
                // 自动跳转必须留着：新事件一到就要把镜头推过去，这是监视软件的命门
                onUserPan = {
                    if (map.autoZoom) {
                        map.autoZoom = false
                        persistLayers()
                    }
                }
            )
        }

        // ---------------- 左上：状态 + 图例 ----------------
        HudBar(
            snapshot = snapshot,
            uiScale = settings.uiScale,
            onScale = { v ->
                scope.launch {
                    container.repository.settings.update { it.copy(uiScale = v.coerceIn(0.85f, 1.9f)) }
                }
            },
            onRefresh = { scope.launch { container.repository.refresh() } },
            fps = if (settings.devFps) rememberFps() else null,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 12.dp)
        )

        // 本地告警：震级≥3 且近场 / 此处推定震度≥3，闪烁大卡抢占顶部，普通速报横幅让位
        val alarmHit = localAlarm?.takeIf { !er.active && !replay.active && it.first.uid != alarmDismissedUid }
        if (alarmHit != null) {
            LocalAlarmCard(
                q = alarmHit.first,
                siteShindo = alarmHit.second,
                distKm = alarmHit.third,
                onClose = { alarmDismissedUid = alarmHit.first.uid },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
            )
        }

        // 速报横幅：实时事件与回放共用同一层，回放时标注「回放速报 / 非实时」
        val bannerQ = if (er.active) er.quake else eew
        if (bannerQ != null && alarmHit == null) {
            EewBanner(
                q = bannerQ,
                settings = settings,
                now = if (er.active) er.cursorMs else now,
                replayMode = er.active,
                onClose = { if (er.active) stopEventReplay() else eew = null },
                onLocate = { eew = null; focus(bannerQ.uid, 2.4f) },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
            )
        }

        // ---------------- 右侧信息列：图例 → 行动卡 → 气象预警 ----------------
        // 三块统一放进一个 Column，间距 8 dp，不再各自用固定 top 偏移（那才会互相压）
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 68.dp, bottom = 96.dp)
                .width(260.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapLegend(
                showIntensity = map.showIntensity,
                intensityText = focusQuake?.let { quakeShindoLabel(it) }
            )
            if (!replay.active) {
                ActionCard(
                    shindo = heroShindo,
                    place = heroQuake?.place,
                    distKm = heroDist
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = wToast != null && settings.weatherFloat,
                enter = androidx.compose.animation.fadeIn() +
                    androidx.compose.animation.slideInVertically(initialOffsetY = { -it / 3 }),
                exit = androidx.compose.animation.fadeOut()
            ) {
                val a = wToast
                if (a != null) {
                    WeatherFloatHost(
                        alert = a,
                        untilMs = wToastUntil,
                        speaking = wToastSpeak,
                        onDismiss = { wToast = null; wToastSpeak = false }
                    )
                }
            }
        }

        // 水印：只在右下角留一行低透明度署名，面板里不再放品牌标志
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(11)
            Spacer(Modifier.width(5.dp))
            Text(
                "震枢 QuakeHub",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                letterSpacing = 0.6.sp,
                color = p.textDim.copy(alpha = 0.34f),
                maxLines = 1,
                softWrap = false
            )
        }

        // 开发者叠加层：相机 / 缩放 / 面板宽度
        if (settings.devOverlay) {
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 70.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.background.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    "zoom %.2f  cx %.3f  cy %.3f".format(map.camera.zoom, map.camera.cx, map.camera.cy),
                    style = QType.monoLabel, fontSize = 9.sp, color = p.textDim, maxLines = 1
                )
                Text(
                    "panel %.0f dp  insets %.0f px  events %d".format(panelW.value, insetLeft, liveEvents.size),
                    style = QType.monoLabel, fontSize = 9.sp, color = p.textDim, maxLines = 1
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.CenterStart)
                // 必须让开 80 dp 的 rail，否则这一列浮动按钮会被侧栏整片盖住
                // （自动跟随、缩放、回到我的位置、24 h 回放都在这儿）
                .padding(start = railW + effW + 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatBtn(QI.Plus, tip = "放大（滚轮同效）") {
                map.camera.zoom = (map.camera.zoom * 1.45f).coerceAtMost(MapZoom.MAX)
                map.camera.clamp()
            }
            Spacer(Modifier.height(6.dp))
            FloatBtn(QI.Minus, tip = "缩小") {
                map.camera.zoom = (map.camera.zoom / 1.45f).coerceAtLeast(MapZoom.MIN)
                map.camera.clamp()
            }
            Spacer(Modifier.height(6.dp))
            FloatBtn(QI.Scan, tip = "回到我的位置") {
                val lat = settings.homeLat
                val lon = settings.homeLon
                if (lat != null && lon != null) map.camera.centerOn(lat, lon, 2.6f)
                else {
                    map.camera.zoom = 1f
                    map.camera.cx = 0.78f
                    map.camera.cy = 0.47f
                    map.camera.clamp()
                }
                map.selectedUid = null
            }
            Spacer(Modifier.height(6.dp))
            FloatBtn(QI.Target, active = map.autoFollow, tip = "自动跟随最新震中") {
                map.autoFollow = !map.autoFollow
                persistLayers()
                if (map.autoFollow) {
                    followedUid = null
                    scope.launch {
                        latest?.let { map.camera.animateTo(it.lat, it.lon, 3.1f) }
                        followedUid = latest?.uid
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            FloatBtn(QI.Clock, active = replay.active, tip = "回放 24 小时") {
                replay.active = !replay.active
                if (replay.active) {
                    stopEventReplay()
                    replay.endMs = System.currentTimeMillis()
                    replay.cursorMs = replay.endMs - replay.spanMs / 6
                    replay.playing = true
                } else {
                    replay.playing = false
                    replay.archive = emptyList()
                }
            }
        }

        // ---------------- 底部左：筛选（压在活动带之上，让开 rail + 面板） ----------------
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = railW + effW + 16.dp,
                    bottom = when {
                        replay.active || er.active -> 168.dp
                        else -> 88.dp
                    }
                )
        ) {
            FilterBar(
                hours = map.hours,
                minMag = map.minMag,
                showBorders = map.showBorders,
                showGrid = map.showGrid,
                showCities = map.showCities,
                showIntensity = map.showIntensity,
                onHours = { map.hours = it },
                onMinMag = { map.minMag = it },
                onBorders = { map.showBorders = it; persistLayers() },
                onGrid = { map.showGrid = it; persistLayers() },
                onCities = { map.showCities = it; persistLayers() },
                onIntensity = { map.showIntensity = it; persistLayers() }
            )
        }

        // ---------------- 底部：24 h 活动带 ----------------
        // 回放/事件回放自己占底部时间轴，这时候把活动带收起来，免得两条时间轴打架
        if (!replay.active && !er.active) {
            ActivityRibbon(
                quakes = snapshot.quakes,
                nowMs = now,
                selectedUid = map.selectedUid,
                onPick = { q -> focus(q.uid, 3.0f); tab = Tab.Live },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = railW + effW + 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }

        // ---------------- 波面到达秒表 ----------------
        // 最新一场地震发震后 6 分钟内出现，S 波过境 90 s 后退场
        val clockQuake = when {
            replay.active || er.active -> null
            else -> latest?.takeIf { q ->
                settings.waveClock && settings.homeLat != null && settings.homeLon != null &&
                    now >= q.timeMs - 60_000L && now <= q.timeMs + 6L * 60_000L
            }
        }
        if (clockQuake != null) {
            val hLat = settings.homeLat
            val hLon = settings.homeLon
            if (hLat != null && hLon != null) {
                WaveClock(
                    q = clockQuake,
                    homeLat = hLat,
                    homeLon = hLon,
                    nowMs = now,
                    onClick = { focus(clockQuake.uid, 3.2f) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 110.dp)
                )
            }
        }

        // ---------------- 回放时间轴 ----------------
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
                    .padding(start = railW + effW + 16.dp, end = 16.dp, bottom = 12.dp)
            )
        }

        // ---------------- 事件回放条 ----------------
        if (er.active) {
            EventReplayBar(
                er = er,
                onExit = { stopEventReplay() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = railW + effW + 16.dp, end = 16.dp, bottom = if (replay.active) 96.dp else 12.dp)
            )
        }

        // ---------------- M3 NavigationRail：窗口左缘，只放图标 ----------------
        // 规格：容器 80 dp、24 dp 图标、56×32 药丸指示器（secondary-container）、目的地高 60 dp
        NavigationRail(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            header = {
                Tip(if (panelOpen) "收起面板" else "展开面板", TipSide.Right) {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { panelOpen = !panelOpen },
                        modifier = Modifier.padding(bottom = 8.dp).size(48.dp),
                        colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        QIcon(
                            QI.Chevron, MaterialTheme.colorScheme.onSecondaryContainer, 24.dp,
                            Modifier.rotate(if (panelOpen) 0f else 180f)
                        )
                    }
                }
            }
        ) {
            Tab.entries.forEach { t ->
                Tip(t.label, TipSide.Right) {
                    NavigationRailItem(
                        selected = t == tab,
                        onClick = { tab = t; panelOpen = true },   // 点图标必然展开面板
                        icon = { QIcon(t.icon, if (t == tab) p.text else p.textDim, 24.dp) }
                    )
                }
            }
        }

        // ---------------- 悬浮侧栏 ----------------
        if (panelOpen) {
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = railW + 8.dp, top = 10.dp, bottom = 10.dp)
                    .width(panelW)
                    .fillMaxHeight()
            ) {
                PanelCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    tab = tab,
                    latest = heroQuake,
                    settings = settings,
                    compact = panelW < 300.dp,
                    replayAtMs = if (er.active) er.cursorMs else null,
                    onTab = { tab = it },
                    onCollapse = { panelOpen = false },
                    onFocusLatest = { q -> focus(q.uid, 3.2f) },
                    onReplayLatest = { q -> startEventReplay(q) }
                ) {
                    PanelBody(
                        tab = tab,
                        container = container,
                        snapshot = snapshot,
                        settings = settings,
                        map = map,
                        onTab = { tab = it },
                        onFocus = { uid -> focus(uid, 3.4f) }
                    )
                }
                Box(
                    Modifier
                        .width(16.dp)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                panelW = (panelW + with(density) { drag.x.toDp() })
                                    .coerceIn(320.dp, limitW - 160.dp)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) { GripDots() }
            }
        } else {
            // 收起后用一张「最新地震」卡片占住左上角，点它即展开面板
            CollapsedLatestCard(
                q = latest,
                onOpen = { panelOpen = true },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = railW + 8.dp)
            )
        }
    }
}

/**
 * 收起侧栏后的「最新地震」卡片：挂在左上角，震级 + 地名 + 时间深度一屏可见，
 * 整卡可点，点一下侧栏就展开。它是收起态唯一的信息与入口，不再额外画书签条。
 */
@Composable
private fun CollapsedLatestCard(
    q: Quake?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Tip("展开面板", TipSide.Right) {
        androidx.compose.material3.Surface(
            modifier = modifier.width(258.dp).clickable { onOpen() },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (q != null) {
                    val c = magColor(q.mag)
                    Box(
                        Modifier
                            .size(width = 48.dp, height = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            Fmt.num(q.mag, 1),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 20.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = if (c.luminance() > 0.62f) Color(0xFF14100A) else Color.White,
                            maxLines = 1, softWrap = false
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            q.place,
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${Fmt.timeShort(q.timeMs)} · 深 ${Fmt.num(q.depthKm, 0)}km",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textDim,
                            maxLines = 1
                        )
                    }
                    QIcon(QI.Chevron, p.textDim, 16.dp, Modifier.rotate(180f))
                } else {
                    StatusDot(p.textDim, 6.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("等待数据…", style = MaterialTheme.typography.bodyMedium, color = p.textDim)
                }
            }
        }
    }
}

@Composable
private fun PanelBody(
    tab: Tab,
    container: AppContainer,
    snapshot: FeedSnapshot,
    settings: AppSettings,
    map: MapUiState,
    onTab: (Tab) -> Unit,
    onFocus: (String) -> Unit
) {
    when (tab) {
        Tab.Live -> LiveScreen(
            container = container,
            snapshot = snapshot,
            settings = settings,
            wide = false,
            selectedUid = map.selectedUid,
            onSelect = { map.selectedUid = it },
            onOpenSettings = { onTab(Tab.Settings) },
            onOpenMap = { uid -> onFocus(uid) }
        )
        Tab.History -> HistoryScreen(
            container = container,
            settings = settings,
            wide = false,
            onOpenEvent = { uid -> map.selectedUid = uid; onTab(Tab.Live) }
        )
        Tab.Inference -> InferenceScreen(
            container = container,
            snapshot = snapshot,
            settings = settings,
            wide = false
        )
        Tab.Settings -> SettingsScreen(
            container = container,
            snapshot = snapshot,
            wide = false
        )
    }
}

/**
 * 侧栏卡片：M3 surface 容器 + large 圆角 + 阴影；顶部常驻「最新监测」卡，
 * 震级、最大震度、深度、坐标、P/S 波到位情况、距你、本地推定震度一次看全。
 */
@Composable
private fun PanelCard(
    modifier: Modifier,
    tab: Tab,
    latest: Quake?,
    settings: AppSettings,
    compact: Boolean = false,
    replayAtMs: Long? = null,
    onTab: (Tab) -> Unit,
    onCollapse: () -> Unit,
    onFocusLatest: (Quake) -> Unit,
    onReplayLatest: (Quake) -> Unit = {},
    body: @Composable () -> Unit
) {
    val p = LocalPalette.current
    val clock = rememberNow(1000)
    // 彩蛋：连点侧栏标题 7 次进入，只在侧栏内渲染，返回按钮在彩蛋面板左上角
    var eggTaps by remember { mutableStateOf(0) }
    var egg by remember { mutableStateOf<Egg?>(null) }
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        if (egg != null) {
            EggPanel(egg = egg!!, onBack = { egg = null })
        } else
        Column(Modifier.fillMaxHeight()) {
            // M3 side sheet 头部：只放标题，收/展交给左缘 rail 顶部那一枚按钮，全局仅此一处
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = p.text,
                    modifier = Modifier.clickable {
                        eggTaps += 1
                        if (eggTaps >= EasterEggs.TAPS) {
                            egg = EasterEggs.of(BuildConfig.VERSION_NAME)
                            eggTaps = 0
                        }
                    }
                )
                if (eggTaps >= 4) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "再点 ${EasterEggs.TAPS - eggTaps} 次…",
                        style = QType.monoLabel, color = p.textDim, fontSize = 10.sp
                    )
                }
            }

            // 常驻监测块：最新震情 + 波形 + P/S 状态（挂机时这三点一直可见）
            if (latest != null) {
                MagHeroCard(
                    q = latest,
                    settings = settings,
                    now = replayAtMs ?: clock,
                    compact = compact,
                    replayMode = replayAtMs != null,
                    onReplay = { onReplayLatest(latest) },
                    onClick = { onFocusLatest(latest) }
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().background(p.surfaceHigh).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(p.textDim, 6.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("等待数据…", style = MaterialTheme.typography.bodyMedium, color = p.textDim)
                }
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(p.sunken))

            Box(Modifier.weight(1f).fillMaxWidth()) { body() }
        }
    }
}

/**
 * 侧栏顶部的「最新监测」卡 —— 参照 J-Quake / 強震モニタ 的震源速報版式：
 * 左上震级、右上震度色块（官方配色）、中间地名与详参、下面 P/S 波进度。
 */
/** P/S 波状态文案：未到 → 剩余秒数；已到 → 已过秒数 */
private fun waveText(q: Quake, arrival: com.lira.quakehub.analysis.Arrival?, now: Long, isP: Boolean): String {
    if (arrival == null) return "无位置"
    val sec = if (isP) arrival.tPSec else arrival.tSSec
    val at = q.timeMs + (sec * 1000).toLong()
    return if (now < at) "${((at - now) / 1000.0).let { String.format(java.util.Locale.US, "%.0f", it) }}s 后"
    else "已到 ${((now - at) / 1000.0).let { String.format(java.util.Locale.US, "%.0f", it) }}s"
}

/**
 * 地图左下角的聚焦卡：选中事件或最新事件。
 * 含推定波形 + P/S 到位标记 + 你所在位置的推定震度与加速度。
 */
@Composable
private fun FocusCard(
    q: Quake,
    settings: AppSettings,
    isLatest: Boolean,
    onLocate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val now = rememberNow(250)
    val dist = q.distanceTo(settings.homeLat, settings.homeLon)
    val arrival = dist?.let { TravelTime.compute(q.depthKm, it) }
    val pgaSite = dist?.let { Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, it)) }
    val siteShindo = pgaSite?.let { Shaking.instrumentedIntensity(it) }
    val peakPga = Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, 0.0))

    val color = quakeShindoColor(q) ?: (siteShindo?.let { Shindo.colorFor(it) } ?: p.accent)
    val blockValue = q.shindo?.replace("-", "弱")?.replace("+", "強")
        ?: q.intensity?.let { Shindo.csisLabel(it) }
        ?: siteShindo?.let { Shindo.labelFor(it) } ?: "—"
    val caption = if (q.shindo != null) "震度" else if (q.intensity != null) "烈度" else "推定"

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 3.dp,
        modifier = modifier.widthIn(min = 420.dp, max = 560.dp)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 震级优先：卡片左侧就是震级大字，震度块退到右侧
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "M",
                            style = QType.monoLabel,
                            fontSize = 9.sp,
                            color = magColor(q.mag).copy(alpha = 0.7f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Spacer(Modifier.width(1.dp))
                        Text(
                            Fmt.num(q.mag, 1),
                            style = QType.numeric,
                            fontSize = 38.sp,
                            lineHeight = 40.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = magColor(q.mag),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(Modifier.width(46.dp).height(3.dp).background(magColor(q.mag).copy(alpha = 0.8f)))
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.width(1.dp).height(38.dp).background(p.line))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isLatest) "最新震中" else "选中事件",
                            style = QType.monoLabel,
                            color = if (isLatest) p.accent else p.textDim
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(Fmt.ago(q.timeMs, now), style = QType.monoLabel, color = p.textDim)
                        if (q.status != "reviewed") {
                            Spacer(Modifier.width(5.dp))
                            TinyChip("速报", p.amber)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        q.place,
                        style = MaterialTheme.typography.titleSmall,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "深${Fmt.num(q.depthKm, 0)}km · ${Fmt.time(q.timeMs)}" +
                            (dist?.let { " · 距你${Fmt.num(it, 0)}km" } ?: ""),
                        style = QType.monoLabel,
                        color = p.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ShindoBlock(blockValue, color, caption = caption, size = 52.dp)
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(30.dp).clip(MaterialTheme.shapes.small).clickable { onLocate() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Pin, p.accent, 15.dp) }
                Spacer(Modifier.width(2.dp))
                // 一键复制速报：直接粘进群聊就能用，省得手打震级和深度
                var copied by remember(q.uid) { mutableStateOf(false) }
                LaunchedEffect(copied) {
                    if (copied) {
                        delay(1500)
                        copied = false
                    }
                }
                Tip(if (copied) "已复制" else "复制速报文本", TipSide.Top) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                clipboard.setText(
                                    AnnotatedString(
                                        quakeReportText(q, settings, siteShindo?.let { Shindo.labelFor(it) }, dist)
                                    )
                                )
                                copied = true
                            },
                        contentAlignment = Alignment.Center
                    ) { QIcon(if (copied) QI.Check else QI.Export, if (copied) p.green else p.textDim, 14.dp) }
                }
                if (!isLatest) {
                    Box(
                        Modifier.size(30.dp).clip(MaterialTheme.shapes.small).clickable { onClose() },
                        contentAlignment = Alignment.Center
                    ) { QIcon(QI.Close, p.textDim, 13.dp) }
                }
            }
            Spacer(Modifier.height(7.dp))
            Seismogram(
                originMs = q.timeMs,
                arrival = arrival,
                mag = q.mag,
                nowMs = now,
                height = 68.dp,
                pgaGal = pgaSite ?: peakPga
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WaveStatusRow(
                    pLabel = waveText(q, arrival, now, true),
                    sLabel = waveText(q, arrival, now, false),
                    pDone = arrival != null && now >= q.timeMs + (arrival.tPSec * 1000).toLong(),
                    sDone = arrival != null && now >= q.timeMs + (arrival.tSSec * 1000).toLong()
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "峰值 ${Fmt.num(peakPga, 0)} gal",
                    style = QType.monoLabel,
                    color = p.textDim
                )
                if (siteShindo != null && pgaSite != null) {
                    Spacer(Modifier.width(8.dp))
                    ShindoTag("此处 ${Shindo.labelFor(siteShindo)} · ${Fmt.num(pgaSite, 0)}gal", Shindo.colorFor(siteShindo))
                }
            }
        }
    }
}

@Composable
private fun RailTab(tab: Tab, selected: Boolean, vertical: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(if (vertical) Modifier.width(56.dp).height(52.dp) else Modifier.width(48.dp).height(40.dp)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(vertical = 3.dp)
                .clip(MaterialTheme.shapes.small)
                .background(if (selected) p.accentSoft else Color.Transparent)
                .clickable { onClick() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            QIcon(tab.icon, if (selected) p.accent else p.textDim, 17.dp)
            if (vertical) {
                Spacer(Modifier.height(3.dp))
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = if (selected) p.accent else p.textDim
                )
            }
        }
    }
}

@Composable
private fun GripDots() {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        repeat(9) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.lineStrong)
            )
        }
    }
}

@Composable
private fun HudBar(
    snapshot: FeedSnapshot,
    uiScale: Float,
    onScale: (Float) -> Unit,
    onRefresh: () -> Unit,
    fps: Int? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val now = rememberNow()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = if (LocalMd3Bold.current) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(Fmt.time(now, Fmt.LOCAL), style = QType.monoLabel, color = p.text, fontSize = 12.sp)
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                snapshot.statuses.forEach { st ->
                    StatusDot(if (st.ok) p.accent else p.red, 5.dp)
                    Spacer(Modifier.width(2.dp))
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                "${snapshot.liveSources}/${snapshot.totalSources}",
                style = QType.monoLabel,
                color = if (snapshot.liveSources == snapshot.totalSources) p.accent else p.red
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "${snapshot.quakes.size}",
                style = QType.monoLabel,
                color = if (snapshot.loading) p.accent else p.textDim
            )
            Spacer(Modifier.width(4.dp))
            ScaleBtn("A−") { onScale(uiScale - 0.05f) }
            Text(
                "${(uiScale * 100).toInt()}",
                style = QType.monoLabel,
                color = p.textDim,
                modifier = Modifier.width(24.dp),
                textAlign = TextAlign.Center
            )
            ScaleBtn("A+") { onScale(uiScale + 0.05f) }
            if (fps != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    "${fps}fps",
                    style = QType.monoLabel,
                    color = if (fps < 45) p.amber else p.textDim,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(Modifier.width(2.dp))
            Tip("立即刷新五个源", TipSide.Bottom) {
                Box(
                    Modifier.size(32.dp).clip(MaterialTheme.shapes.small).clickable { onRefresh() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Refresh, if (snapshot.loading) p.accent else p.textDim, 16.dp) }
            }
        }
    }
}

@Composable
private fun ScaleBtn(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Tip(if (text == "A+") "放大界面" else "缩小界面", TipSide.Bottom) {
        androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = p.textDim)
        }
    }
}

@Composable
private fun FloatBtn(
    icon: QI,
    active: Boolean = false,
    tip: String = "",
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Tip(if (active && tip.isNotEmpty()) "$tip · 已开启" else tip, TipSide.Left) {
        androidx.compose.material3.FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(40.dp),
            colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (active) p.chipBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (active) p.onChip else p.textDim
            )
        ) { QIcon(icon, if (active) p.onChip else p.textDim, 20.dp) }
    }
}

/**
 * 图例：上半是推计震度的官方色阶（最容易被认出的地震软件元素），
 * 下半是震级点大小。
 */
@Composable
internal fun MapLegend(
    showIntensity: Boolean,
    intensityText: String?,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val rows = listOf("M≥7" to 7.2, "M6" to 6.2, "M5" to 5.2, "M4" to 4.2, "M3" to 3.2, "< M3" to 1.5)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (LocalMd3Bold.current) MaterialTheme.shapes.large else MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(Modifier.width(168.dp).padding(horizontal = 9.dp, vertical = 8.dp)) {
            if (showIntensity) {
                Row(
                    Modifier.width(150.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("推计震度", style = QType.monoLabel, color = p.textDim)
                    Spacer(Modifier.weight(1f))
                    if (intensityText != null) {
                        Text(
                            intensityText,
                            style = QType.monoLabel,
                            color = p.amber,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                ShindoScaleBar(Modifier.width(150.dp))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(150.dp).height(1.dp).background(p.sunken))
                Spacer(Modifier.height(7.dp))
                Text("震级", style = QType.monoLabel, color = p.textDim)
                Spacer(Modifier.height(4.dp))
            }
            rows.forEach { (label, m) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 1.5.dp)
                ) {
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(8.dp)).background(magColor(m)))
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = QType.monoLabel, color = p.textDim)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FilterBar(
    hours: Int,
    minMag: Double,
    showBorders: Boolean,
    showGrid: Boolean,
    showCities: Boolean,
    showIntensity: Boolean,
    onHours: (Int) -> Unit,
    onMinMag: (Double) -> Unit,
    onBorders: (Boolean) -> Unit,
    onGrid: (Boolean) -> Unit,
    onCities: (Boolean) -> Unit,
    onIntensity: (Boolean) -> Unit
) {
    val p = LocalPalette.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 2.dp
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 窄栏里 chips 会自动折行，不再被裁掉
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ChipGroupLabel("时间")
                listOf(1 to "1h", 6 to "6h", 24 to "24h", 168 to "7d").forEach {
                    HChip(it.second, hours == it.first, { onHours(it.first) })
                }
            }
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ChipGroupLabel("震级")
                listOf(0.0, 3.0, 4.5, 6.0).forEach {
                    HChip(
                        if (it == 0.0) "全部" else "≥${Fmt.num(it, 1)}",
                        minMag == it,
                        { onMinMag(it) }
                    )
                }
            }
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ChipGroupLabel("图层")
                HChip("震度场", showIntensity, { onIntensity(!showIntensity) })
                HChip("国界", showBorders, { onBorders(!showBorders) })
                HChip("经纬网", showGrid, { onGrid(!showGrid) })
                HChip("城市", showCities, { onCities(!showCities) })
            }
        }
    }
}

@Composable
private fun ChipGroupLabel(text: String) {
    Text(
        text,
        style = QType.monoLabel,
        fontSize = 9.5.sp,
        color = LocalPalette.current.textDim,
        modifier = Modifier.padding(top = 4.dp, end = 2.dp)
    )
}

/**
 * 事件回放条：震前 30 s 起跑，可拖、可倍速。时间显示为琥珀色，和实时区分开。
 */
@Composable
internal fun EventReplayBar(
    er: EventReplayState,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val span = (er.endMs - er.startMs).coerceAtLeast(1000L).toFloat()
    val progress = ((er.cursorMs - er.startMs).toFloat() / span).coerceIn(0f, 1f)
    val lead = (er.cursorMs - er.originMs) / 1000L

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 3.dp,
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(
                    onClick = {
                        if (!er.playing && er.cursorMs >= er.endMs) er.cursorMs = er.startMs
                        er.playing = !er.playing
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = p.amber,
                        contentColor = p.background
                    ),
                    modifier = Modifier.size(40.dp)
                ) {
                    Text(if (er.playing) "❚❚" else "▶", fontSize = 13.sp, color = p.background)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.width(126.dp)) {
                    Text(
                        if (lead < 0) "震前 ${-lead} s" else "震后 ${lead} s",
                        style = QType.numeric,
                        color = p.amber
                    )
                    Text(
                        "事件回放 ${er.speed.toInt()}× · ${Fmt.time(er.cursorMs)}",
                        style = QType.monoLabel,
                        color = p.textDim,
                        fontSize = 9.sp
                    )
                }
                Spacer(Modifier.width(4.dp))
                Slider(
                    value = progress,
                    onValueChange = { v ->
                        er.playing = false
                        er.cursorMs = er.startMs + (span * v).toLong()
                    },
                    modifier = Modifier.weight(1f).height(30.dp)
                )
                Spacer(Modifier.width(6.dp))
                listOf(1f, 2f, 4f, 8f).forEach { sp ->
                    HChip("${sp.toInt()}×", er.speed == sp, { er.speed = sp })
                    Spacer(Modifier.width(3.dp))
                }
                Box(
                    Modifier.size(32.dp).clip(MaterialTheme.shapes.small).clickable { onExit() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Close, p.textDim, 14.dp) }
            }
        }
    }
}

@Composable
internal fun ReplayBar(
    replay: ReplayState,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val span = replay.spanMs.toFloat().coerceAtLeast(1f)
    val progress = ((replay.cursorMs - replay.startMs).toFloat() / span).coerceIn(0f, 1f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, p.lineStrong),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = {
                        if (!replay.playing && replay.cursorMs >= replay.endMs) {
                            replay.cursorMs = replay.startMs
                        }
                        replay.playing = !replay.playing
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = p.accent,
                        contentColor = p.background
                    ),
                    modifier = Modifier.size(40.dp)
                ) {
                    Text(if (replay.playing) "❚❚" else "▶", fontSize = 13.sp, color = p.background)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.width(118.dp)) {
                    Text(Fmt.time(replay.cursorMs), style = QType.numeric, color = p.text)
                    Text(
                        "${replay.spanHours}h 回放 · ${replay.archive.size} 条",
                        style = QType.monoLabel,
                        color = p.textDim
                    )
                }
                Spacer(Modifier.width(6.dp))
                Slider(
                    value = progress,
                    onValueChange = { v ->
                        replay.playing = false
                        replay.cursorMs = replay.startMs + (span * v).toLong()
                    },
                    modifier = Modifier.weight(1f).height(30.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(32.dp).clip(MaterialTheme.shapes.small).clickable { onExit() },
                    contentAlignment = Alignment.Center
                ) { QIcon(QI.Close, p.textDim, 14.dp) }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("速度", style = QType.monoLabel, color = p.textDim, modifier = Modifier.width(34.dp))
                listOf(60, 300, 1200).forEach { sp ->
                    HChip("${sp}×", replay.speed == sp, { replay.speed = sp }, Modifier.padding(end = 6.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("窗口", style = QType.monoLabel, color = p.textDim, modifier = Modifier.width(34.dp))
                listOf(24 to "24h", 168 to "7d").forEach {
                    HChip(it.second, replay.spanHours == it.first, {
                        replay.spanHours = it.first
                        replay.endMs = System.currentTimeMillis()
                        replay.cursorMs = replay.endMs - (it.first * 3600_000L) / 6
                    }, Modifier.padding(end = 6.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "游标前 ${replay.trailMs / 60000L} 分钟事件",
                    style = QType.monoLabel,
                    color = p.textDim
                )
            }
        }
    }
}

@Suppress("unused")
private fun absSigned(v: Double): Double = abs(v)

/** 纯文本速报，粘到哪儿都不会散版 */
private fun quakeReportText(q: Quake, settings: AppSettings, siteLabel: String?, distKm: Double?): String =
    buildString {
        append("【地震速报】")
        append(q.place)
        append(" M")
        append(Fmt.num(q.mag, 1))
        append('\n')
        append(Fmt.time(q.timeMs))
        append(" · 深 ")
        append(Fmt.num(q.depthKm, 0))
        append(" km")
        q.shindo?.let { append(" · 最大震度 ").append(it.replace("-", "弱").replace("+", "強")) }
        if (distKm != null) {
            append('\n')
            append("距此 ")
            append(Fmt.num(distKm, 0))
            append(" km")
            if (siteLabel != null) append(" · 此处推定震度 ").append(siteLabel)
        }
        val srcs = q.contributors.map { FeedSource.fromId(it.source).short }.distinct()
        if (srcs.isNotEmpty()) {
            append('\n')
            append("测定：")
            append(srcs.joinToString(" / "))
        }
        append('\n')
        append("— 震枢 QuakeHub")
    }