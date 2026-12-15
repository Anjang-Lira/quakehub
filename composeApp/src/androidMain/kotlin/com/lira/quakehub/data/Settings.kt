package com.lira.quakehub.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    /** GlobalQuake 是实验性源，默认不勾选 */
    val enabledSources: Set<String> = FeedSource.entries.filter { it.id != FeedSource.GQ.id }.map { it.id }.toSet(),
    val refreshSec: Int = 60,
    val minMagStore: Float = 2.0f,
    val autoRefresh: Boolean = true,
    val useAutoLocation: Boolean = true,
    val homeLat: Double? = null,
    val homeLon: Double? = null,
    val homeLabel: String = "未定位",
    val useUtc: Boolean = false,
    val themeMode: String = "dark",
    val showSynthetic: Boolean = true,
    val notifyMinMag: Float = 5.0f,
    val notifyEnabled: Boolean = false,
    /** 界面缩放倍数（PC 端整体放大用） */
    val uiScale: Float = 1.25f,
    /** 新事件提示音 */
    val alertSound: Boolean = true,
    /** 新事件语音播报 */
    val alertSpeech: Boolean = true,
    /** 触发播报/提示音的最小震级 */
    val alertMinMag: Float = 4.0f,
    /** 提示音重复遍数 */
    val alertRepeat: Int = 3,
    /** 提示音响起时把闹钟流音量顶上去 */
    val alertBoost: Boolean = true,
    /** 提示音同时震动 */
    val alertVibrate: Boolean = true,
    /** 自动跳转震中的最小震级 */
    val jumpMinMag: Float = 3.0f,
    /** 归档保留天数 */
    val keepDays: Int = 30,
    /** 地图图层默认值 */
    val mapBorders: Boolean = true,
    val mapGrid: Boolean = true,
    val mapCities: Boolean = true,
    val mapIntensity: Boolean = true,
    /** 自动跟随最新事件 */
    val autoFollow: Boolean = true,
    /** 随 P/S 波面扩张自动缩放 */
    val autoZoom: Boolean = true,
    /** 新事件自动进入事件回放（震前 30 s 起跑） */
    val autoEventReplay: Boolean = true,
    /** 地图右下角常驻「波面到达」秒表 */
    val waveClock: Boolean = true,
    /** 本地强震闪烁告警（近场或此处推定震度 ≥3） */
    val localAlarm: Boolean = true,
    /** beta 工作台：关注的事件 uid */
    val watchedUids: Set<String> = emptySet(),
    /** beta 工作台：我手动标记「感到摇晃」的事件 uid */
    val feltUids: Set<String> = emptySet(),
    // ---- β 专属的可调项（正式版不读） ----
    /** 距离单位：km / mi */
    val betaUnits: String = "km",
    /** 震度体系：jma / csis */
    val betaShindo: String = "jma",
    /** 列表密度：compact / cozy */
    val betaDensity: String = "compact",
    /** 震级小数位 1 / 2 */
    val betaMagDigits: Int = 1,
    /** 侧栏宽度 dp */
    val betaPanelW: Float = 360f,
    /** 预设：all / japan / china / near / strong */
    val betaPreset: String = "all",
    /** 走时模型：uniform / layered */
    val betaTravel: String = "layered",
    /** 衰减模型 id */
    val betaAtten: String = "jma",
    /** 地图密度热力层 */
    val betaHeat: Boolean = false,
    /** 激进 MD3：更大圆角、药丸 chip、更厚的容器色阶 */
    val md3Bold: Boolean = false,
    /** 激进 UI 下的子选项：地图是否切圆角 */
    val mapRound: Boolean = true,
    /** 事件备注："uid\t文本" */
    val betaNotes: Set<String> = emptySet(),
    /** 震级配色方案 id */
    val magScheme: String = "jma_mag",
    /** 中国气象局预警（默认开） */
    val weatherAlerts: Boolean = true,
    /** 只显示与我位置相关的预警 */
    val weatherLocalOnly: Boolean = true,
    /** 高级别预警响铃 */
    val weatherSound: Boolean = true,
    /** 右侧浮窗提示 */
    val weatherFloat: Boolean = true,
    /** 浮窗停留秒数 */
    val weatherFloatSec: Int = 8,
    /** 新预警是否语音朗读 */
    val weatherTtsNew: Boolean = true,
    /** 旧预警定期轮播（不朗读） */
    val weatherCycle: Boolean = true,
    /** 旧预警轮播间隔（秒） */
    val weatherCycleSec: Int = 600,
    /** GlobalQuake 自定义端点 */
    val gqEndpoint: String = "",
    /** 后台挂机：前台服务常驻轮询 */
    val backgroundWatch: Boolean = false,
    /** 挂机时对新事件发系统通知 */
    val watchNotify: Boolean = true,
    /** 系统通知的震级阈值 */
    val watchMinMag: Float = 4.5f,
    /** 开发者选项 */
    val devMode: Boolean = false,
    val devFps: Boolean = false,
    /** 开发者叠加层：缩放 / 相机 / 面板宽度 */
    val devOverlay: Boolean = false
)

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("quakehub_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private fun load(): AppSettings {
        val def = AppSettings()
        val sources = prefs.getStringSet("sources", def.enabledSources) ?: def.enabledSources
        return AppSettings(
            enabledSources = sources,
            refreshSec = prefs.getInt("refresh", def.refreshSec),
            minMagStore = prefs.getFloat("minmag", def.minMagStore),
            autoRefresh = prefs.getBoolean("autorefresh", def.autoRefresh),
            useAutoLocation = prefs.getBoolean("autoloc", def.useAutoLocation),
            homeLat = if (prefs.contains("lat")) prefs.getFloat("lat", 0f).toDouble() else null,
            homeLon = if (prefs.contains("lon")) prefs.getFloat("lon", 0f).toDouble() else null,
            homeLabel = prefs.getString("home_label", def.homeLabel) ?: def.homeLabel,
            useUtc = prefs.getBoolean("utc", def.useUtc),
            themeMode = prefs.getString("theme", def.themeMode) ?: def.themeMode,
            showSynthetic = prefs.getBoolean("synthetic", def.showSynthetic),
            notifyMinMag = prefs.getFloat("notify_mag", def.notifyMinMag),
            notifyEnabled = prefs.getBoolean("notify", def.notifyEnabled),
            uiScale = prefs.getFloat("ui_scale", def.uiScale),
            alertSound = prefs.getBoolean("alert_sound", def.alertSound),
            alertSpeech = prefs.getBoolean("alert_speech", def.alertSpeech),
            alertMinMag = prefs.getFloat("alert_mag", def.alertMinMag),
            alertRepeat = prefs.getInt("alert_repeat", def.alertRepeat),
            alertBoost = prefs.getBoolean("alert_boost", def.alertBoost),
            alertVibrate = prefs.getBoolean("alert_vibrate", def.alertVibrate),
            jumpMinMag = prefs.getFloat("jump_mag", def.jumpMinMag),
            keepDays = prefs.getInt("keep_days", def.keepDays),
            mapBorders = prefs.getBoolean("map_borders", def.mapBorders),
            mapGrid = prefs.getBoolean("map_grid", def.mapGrid),
            mapCities = prefs.getBoolean("map_cities", def.mapCities),
            mapIntensity = prefs.getBoolean("map_intensity", def.mapIntensity),
            autoFollow = prefs.getBoolean("auto_follow", def.autoFollow),
            autoZoom = prefs.getBoolean("auto_zoom", def.autoZoom),
            autoEventReplay = prefs.getBoolean("auto_event_replay", def.autoEventReplay),
            waveClock = prefs.getBoolean("wave_clock", def.waveClock),
            localAlarm = prefs.getBoolean("local_alarm", def.localAlarm),
            watchedUids = prefs.getStringSet("watched_uids", def.watchedUids) ?: def.watchedUids,
            feltUids = prefs.getStringSet("felt_uids", def.feltUids) ?: def.feltUids,
            betaUnits = prefs.getString("b_units", def.betaUnits) ?: def.betaUnits,
            betaShindo = prefs.getString("b_shindo", def.betaShindo) ?: def.betaShindo,
            betaDensity = prefs.getString("b_density", def.betaDensity) ?: def.betaDensity,
            betaMagDigits = prefs.getInt("b_digits", def.betaMagDigits),
            betaPanelW = prefs.getFloat("b_panelw", def.betaPanelW),
            betaPreset = prefs.getString("b_preset", def.betaPreset) ?: def.betaPreset,
            betaTravel = prefs.getString("b_travel", def.betaTravel) ?: def.betaTravel,
            betaAtten = prefs.getString("b_atten", def.betaAtten) ?: def.betaAtten,
            betaHeat = prefs.getBoolean("b_heat", def.betaHeat),
            betaNotes = prefs.getStringSet("b_notes", def.betaNotes) ?: def.betaNotes,
            md3Bold = prefs.getBoolean("md3_bold", def.md3Bold),
            mapRound = prefs.getBoolean("map_round", def.mapRound),
            magScheme = prefs.getString("mag_scheme", def.magScheme) ?: def.magScheme,
            weatherAlerts = prefs.getBoolean("weather_alerts", def.weatherAlerts),
            weatherLocalOnly = prefs.getBoolean("weather_local", def.weatherLocalOnly),
            weatherSound = prefs.getBoolean("weather_sound", def.weatherSound),
            weatherFloat = prefs.getBoolean("weather_float", def.weatherFloat),
            weatherFloatSec = prefs.getInt("weather_float_sec", def.weatherFloatSec),
            weatherTtsNew = prefs.getBoolean("weather_tts_new", def.weatherTtsNew),
            weatherCycle = prefs.getBoolean("weather_cycle", def.weatherCycle),
            weatherCycleSec = prefs.getInt("weather_cycle_sec", def.weatherCycleSec),
            gqEndpoint = prefs.getString("gq_endpoint", def.gqEndpoint) ?: def.gqEndpoint,
            backgroundWatch = prefs.getBoolean("bg_watch", def.backgroundWatch),
            watchNotify = prefs.getBoolean("watch_notify", def.watchNotify),
            watchMinMag = prefs.getFloat("watch_mag", def.watchMinMag),
            devMode = prefs.getBoolean("dev_mode", def.devMode),
            devFps = prefs.getBoolean("dev_fps", def.devFps),
            devOverlay = prefs.getBoolean("dev_overlay", def.devOverlay)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        _state.value = next
        prefs.edit().apply {
            putStringSet("sources", next.enabledSources)
            putInt("refresh", next.refreshSec)
            putFloat("minmag", next.minMagStore)
            putBoolean("autorefresh", next.autoRefresh)
            putBoolean("autoloc", next.useAutoLocation)
            if (next.homeLat != null) putFloat("lat", next.homeLat.toFloat()) else remove("lat")
            if (next.homeLon != null) putFloat("lon", next.homeLon.toFloat()) else remove("lon")
            putString("home_label", next.homeLabel)
            putBoolean("utc", next.useUtc)
            putString("theme", next.themeMode)
            putBoolean("synthetic", next.showSynthetic)
            putFloat("notify_mag", next.notifyMinMag)
            putBoolean("notify", next.notifyEnabled)
            putFloat("ui_scale", next.uiScale)
            putBoolean("alert_sound", next.alertSound)
            putBoolean("alert_speech", next.alertSpeech)
            putFloat("alert_mag", next.alertMinMag)
            putInt("alert_repeat", next.alertRepeat)
            putBoolean("alert_boost", next.alertBoost)
            putBoolean("alert_vibrate", next.alertVibrate)
            putFloat("jump_mag", next.jumpMinMag)
            putInt("keep_days", next.keepDays)
            putBoolean("map_borders", next.mapBorders)
            putBoolean("map_grid", next.mapGrid)
            putBoolean("map_cities", next.mapCities)
            putBoolean("map_intensity", next.mapIntensity)
            putBoolean("auto_follow", next.autoFollow)
            putBoolean("auto_zoom", next.autoZoom)
            putBoolean("auto_event_replay", next.autoEventReplay)
            putBoolean("wave_clock", next.waveClock)
            putBoolean("local_alarm", next.localAlarm)
            putStringSet("watched_uids", next.watchedUids)
            putStringSet("felt_uids", next.feltUids)
            putString("b_units", next.betaUnits)
            putString("b_shindo", next.betaShindo)
            putString("b_density", next.betaDensity)
            putInt("b_digits", next.betaMagDigits)
            putFloat("b_panelw", next.betaPanelW)
            putString("b_preset", next.betaPreset)
            putString("b_travel", next.betaTravel)
            putString("b_atten", next.betaAtten)
            putBoolean("b_heat", next.betaHeat)
            putStringSet("b_notes", next.betaNotes)
            putBoolean("md3_bold", next.md3Bold)
            putBoolean("map_round", next.mapRound)
            putString("mag_scheme", next.magScheme)
            putBoolean("weather_alerts", next.weatherAlerts)
            putBoolean("weather_local", next.weatherLocalOnly)
            putBoolean("weather_sound", next.weatherSound)
            putBoolean("bg_watch", next.backgroundWatch)
            putBoolean("watch_notify", next.watchNotify)
            putFloat("watch_mag", next.watchMinMag)
            putBoolean("dev_mode", next.devMode)
            putBoolean("dev_fps", next.devFps)
            putBoolean("dev_overlay", next.devOverlay)
        }.apply()
    }
}