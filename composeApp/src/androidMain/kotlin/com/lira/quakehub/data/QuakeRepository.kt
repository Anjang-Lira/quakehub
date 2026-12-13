package com.lira.quakehub.data

import android.content.Context
import com.lira.quakehub.util.Geo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class QuakeRepository(context: Context, private val scope: CoroutineScope) {

    val db: QuakeDb = QuakeDb(context)
    val settings: SettingsStore = SettingsStore(context)
    private val appContext = context.applicationContext

    private val _snapshot = MutableStateFlow(FeedSnapshot())
    val snapshot: StateFlow<FeedSnapshot> = _snapshot.asStateFlow()

    private var loopJob: Job? = null

    // ---------- 气象预警（中国气象局） ----------
    private val _weather = MutableStateFlow<List<WeatherAlert>>(emptyList())
    val weather: StateFlow<List<WeatherAlert>> = _weather.asStateFlow()
    private val _weatherMs = MutableStateFlow(0L)
    val weatherMs: StateFlow<Long> = _weatherMs.asStateFlow()
    /** 待推送的预警（新到的），供 UI 弹浮窗 / 朗读一次 */
    private val _weatherPush = MutableStateFlow<WeatherPush?>(null)
    val weatherPush: StateFlow<WeatherPush?> = _weatherPush.asStateFlow()
    private val weatherSeen = mutableSetOf<String>()
    private var weatherBaseline = false
    private val refreshMutex = Mutex()

    init {
        // 启动即回填本地库，避免首屏空白
        scope.launch {
            val cached = withContext(Dispatchers.IO) {
                db.query(System.currentTimeMillis() - 3L * 24 * 3600_000, System.currentTimeMillis(), 0.0, 400)
            }
            if (cached.isNotEmpty() && _snapshot.value.quakes.isEmpty()) {
                _snapshot.value = _snapshot.value.copy(quakes = cached, lastSuccessMs = cached.first().updatedMs)
            }
        }
    }

    fun start() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive) {
                if (settings.state.value.autoRefresh) {
                    runCatching { refresh() }
                }
                if (settings.state.value.weatherAlerts) {
                    runCatching { refreshWeather() }
                }
                val sec = settings.state.value.refreshSec.coerceIn(30, 600)
                delay(sec * 1000L)
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    /** 拉一次气象预警；60 秒内不重复拉（预警是分钟级事件，5 分钟太慢） */
    suspend fun refreshWeather(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - _weatherMs.value < 60_000L && _weather.value.isNotEmpty()) return
        val list = withContext(Dispatchers.IO) { WeatherAlerts.fetch() }
        if (list.isEmpty()) return
        _weather.value = list
        _weatherMs.value = System.currentTimeMillis()
        if (!weatherBaseline) {
            // 首次只对齐基线，不为历史预警响铃
            weatherSeen.addAll(list.map { it.id })
            weatherBaseline = true
            return
        }
        val fresh = list.filter { it.id !in weatherSeen }
        weatherSeen.addAll(list.map { it.id })
        if (weatherSeen.size > 400) {
            val keep = list.map { it.id }.toSet()
            weatherSeen.retainAll(keep)
        }
        fresh.filter { it.levelRank >= 2 }.maxWithOrNull(
            compareBy<WeatherAlert> { it.levelRank }.thenBy { it.timeMs }
        )?.let { _weatherPush.value = WeatherPush(it, fresh = true) }
    }

    fun clearWeatherPush() {
        _weatherPush.value = null
    }

    /** 开发者用：手动造一条推送，验证浮窗 / 朗读链路 */
    fun pushWeather(alert: WeatherAlert, fresh: Boolean = true) {
        _weatherPush.value = WeatherPush(alert, fresh)
    }

    /** 把一条模拟事件塞进当前快照（不落库），用于开发者场景测试 */
    fun injectSynthetic(q: Quake) {
        val cur = _snapshot.value
        val list = (listOf(q) + cur.quakes)
            .distinctBy { it.uid }
            .sortedByDescending { it.timeMs }
        _snapshot.value = cur.copy(quakes = list, lastSuccessMs = maxOf(cur.lastSuccessMs, q.timeMs))
    }

    fun clearSynthetic() {
        val cur = _snapshot.value
        val kept = cur.quakes.filter { it.status != "synthetic" }
        if (kept.size != cur.quakes.size) _snapshot.value = cur.copy(quakes = kept)
    }

    suspend fun refresh() = refreshMutex.withLock {
        val t0 = System.currentTimeMillis()
        val cfg = settings.state.value
        val enabled = FeedSource.entries.filter { it.id in cfg.enabledSources }
        _snapshot.value = _snapshot.value.copy(loading = true, error = null)

        val results = coroutineScope {
            enabled.map { src ->
                async(Dispatchers.IO) { Feeds.fetch(src, cfg.gqEndpoint) }
            }.awaitAll()
        }

        val fresh = results.flatMap { it.quakes }
        val merged = withContext(Dispatchers.Default) {
            mergeCrossSource(fresh)
                .filter { it.mag >= cfg.minMagStore.toDouble() }
                .sortedByDescending { it.timeMs }
        }

        if (merged.isNotEmpty()) {
            withContext(Dispatchers.IO) { db.upsertAll(merged) }
        }

        val statuses = results.map { it.status }
        val anyOk = statuses.any { it.ok }
        val err = if (!anyOk) statuses.firstOrNull()?.error ?: "全部数据源不可达" else null

        _snapshot.value = FeedSnapshot(
            quakes = if (merged.isNotEmpty()) merged else _snapshot.value.quakes,
            statuses = statuses,
            loading = false,
            lastSuccessMs = if (anyOk) System.currentTimeMillis() else _snapshot.value.lastSuccessMs,
            lastAttemptMs = System.currentTimeMillis(),
            lastDurationMs = System.currentTimeMillis() - t0,
            error = err
        )
    }

    suspend fun history(fromMs: Long, toMs: Long, minMag: Double = 0.0, limit: Int = 3000): List<Quake> =
        withContext(Dispatchers.IO) { db.query(fromMs, toMs, minMag, limit) }

    suspend fun dbCount(): Int = withContext(Dispatchers.IO) { db.count() }

    suspend fun clearHistory() = withContext(Dispatchers.IO) { db.clear() }

    suspend fun prune(keepDays: Int) = withContext(Dispatchers.IO) {
        db.deleteOlderThan(System.currentTimeMillis() - keepDays * 24L * 3600_000)
    }

    suspend fun exportCsv(list: List<Quake>): File = withContext(Dispatchers.IO) {
        val dir = File(appContext.getExternalFilesDir(null), "exports").apply { mkdirs() }
        val file = File(dir, "quakehub_${com.lira.quakehub.util.Fmt.dateStamp()}.csv")
        val sb = StringBuilder()
        sb.appendLine("time_utc,magnitude,mag_type,depth_km,latitude,longitude,place,sources,status,intensity,url")
        list.forEach { q ->
            sb.appendLine(
                listOf(
                    com.lira.quakehub.util.Fmt.full(q.timeMs, com.lira.quakehub.util.Fmt.UTC),
                    String.format(Locale.US, "%.1f", q.mag),
                    q.magType,
                    String.format(Locale.US, "%.1f", q.depthKm),
                    String.format(Locale.US, "%.3f", q.lat),
                    String.format(Locale.US, "%.3f", q.lon),
                    "\"${q.place.replace("\"", "'")}\"",
                    q.contributors.joinToString("/") { it.source.uppercase(Locale.US) },
                    q.status,
                    q.intensity?.toString() ?: "",
                    q.url ?: ""
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString())
        file
    }

    // ---------------------------------------------------------------- 合并

    /**
     * 跨源合并：时间窗 ±120 s、空间窗 120 km。命中则合并 contributors，保留各源震级用于对比。
     */
    private fun mergeCrossSource(input: List<Quake>): List<Quake> {
        if (input.isEmpty()) return emptyList()
        val sorted = input.sortedBy { it.timeMs }
        val groups = ArrayList<MutableList<Quake>>()
        for (q in sorted) {
            var target: MutableList<Quake>? = null
            for (g in groups) {
                val head = g.first()
                if (q.timeMs - head.timeMs > 130_000) continue
                for (m in g) {
                    if (kotlin.math.abs(q.timeMs - m.timeMs) <= 120_000 &&
                        Geo.distanceKm(q.lat, q.lon, m.lat, m.lon) <= 120.0
                    ) {
                        target = g
                        break
                    }
                }
                if (target != null) break
            }
            if (target == null) groups += mutableListOf(q) else target += q
        }
        return groups.map { mergeGroup(it) }
    }

    private fun mergeGroup(group: List<Quake>): Quake {
        val contribs = LinkedHashMap<String, Contribution>()
        for (q in group) {
            for (c in q.contributors) {
                val prev = contribs[c.source]
                // 同一源正式测定优先
                if (prev == null || (prev.status != "reviewed" && c.status == "reviewed")) {
                    contribs[c.source] = c
                }
            }
        }
        val list = contribs.values.toList().ifEmpty {
            group.map { Contribution(FeedSource.USGS.id, it.mag, it.depthKm, it.uid, it.status) }
        }
        val primary = group.minByOrNull { srcPriority(it.contributors.firstOrNull()?.source) } ?: group.first()
        val intensity = group.firstNotNullOfOrNull { it.intensity }
        val shindo = group.firstNotNullOfOrNull { it.shindo }
        val url = primary.url ?: group.firstNotNullOfOrNull { it.url }
        return Quake(
            uid = primary.uid,
            timeMs = primary.timeMs,
            updatedMs = group.maxOf { it.updatedMs },
            lat = primary.lat,
            lon = primary.lon,
            depthKm = primary.depthKm,
            mag = primary.mag,
            magType = primary.magType,
            place = primary.place,
            status = if (list.any { it.status == "reviewed" }) "reviewed" else "automatic",
            url = url,
            intensity = intensity,
            shindo = shindo,
            contributors = list
        )
    }

    private fun srcPriority(id: String?): Int = when (id) {
        FeedSource.CENC.id -> 0
        FeedSource.JMA.id -> 1
        FeedSource.USGS.id -> 2
        FeedSource.EMSC.id -> 3
        FeedSource.GFZ.id -> 4
        FeedSource.GQ.id -> 6
        else -> 5
    }

    fun shutdown() {
        stop()
        db.close()
    }
}