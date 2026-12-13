package com.lira.quakehub.data

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 中国气象局系统的预警信号，两个官方入口并行取、按「区域 + 灾种 + 级别」去重：
 *
 *  A. 中央气象台 www.nmc.cn `/rest/findAlarm` —— 精简版，含省市级，无坐标；
 *  B. 中国天气网 product.weather.com.cn `grepalarm_cn.php` —— 全国县级全量（千条级），
 *     带经纬度，需要 Referer 才放行（否则 403）。
 *
 * 标题形如「广西壮族自治区南宁市气象台发布暴雨橙色预警信号」，
 * 这里直接从标题里拆「发布单位 / 灾种 / 级别」，不依赖它的图片编码。
 */
data class WeatherAlert(
    val id: String,
    val title: String,
    val kind: String,
    val level: String,
    val region: String,
    val timeMs: Long,
    val url: String,
    /** nmc = 中央气象台，cma = 中国天气网 */
    val feed: String = "nmc",
    val lat: Double? = null,
    val lon: Double? = null
) {
    val levelRank: Int
        get() = when (level) {
            "红" -> 4
            "橙" -> 3
            "黄" -> 2
            "蓝" -> 1
            else -> 0
        }

    /** 跨源去重键：同一地同灾种同级别视为同一条 */
    val dedupeKey: String get() = "$region|$kind|$level"
}

/** 一条待推送的预警。fresh=true 表示本轮新出现，可参与语音播报。 */
data class WeatherPush(val alert: WeatherAlert, val fresh: Boolean = true)

object WeatherAlerts {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
    private const val NMC = "http://www.nmc.cn/rest/findAlarm?pageNo=1&pageSize=120"
    private const val CMA = "http://product.weather.com.cn/alarm/grepalarm_cn.php"

    private val timeFmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA)
    private val cmaFmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA)
    private val levelRe = Regex("(红|橙|黄|蓝)色预警")
    private val cmaFileRe = Regex("-([0-9]{14})-")

    /**
     * 两个源都试，谁能用就用谁；合并后按级别、时间排序。
     * @return 合并列表；两源都失败时抛异常（交给仓库记状态）
     */
    fun fetch(): List<WeatherAlert> {
        val merged = LinkedHashMap<String, WeatherAlert>()
        var errors = mutableListOf<String>()

        runCatching { fetchNmc() }
            .onSuccess { list -> list.forEach { merged.putIfAbsent(it.dedupeKey, it) } }
            .onFailure { errors += "中央气象台：${it.message}" }

        runCatching { fetchCma() }
            .onSuccess { list ->
                list.forEach { a ->
                    // 中国天气网条目更全、带坐标：同键时优先保留它
                    val prev = merged[a.dedupeKey]
                    if (prev == null || prev.timeMs < a.timeMs) merged[a.dedupeKey] = a
                }
            }
            .onFailure { errors += "中国天气网：${it.message}" }

        if (merged.isEmpty()) {
            throw IllegalStateException(errors.joinToString("；").ifEmpty { "两个预警源都返回空" })
        }
        return merged.values.sortedWith(
            compareByDescending<WeatherAlert> { it.levelRank }.thenByDescending { it.timeMs }
        )
    }

    // ---------------------------------------------------------------- 中央气象台

    private fun fetchNmc(): List<WeatherAlert> {
        val root = JSONObject(get(NMC, null))
        val data = root.optJSONObject("data") ?: return emptyList()
        val out = LinkedHashMap<String, WeatherAlert>()

        fun take(arr: org.json.JSONArray?) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("alertid")
                val title = o.optString("title")
                if (id.isEmpty() || title.isEmpty()) continue
                out["nmc:$id"] = parse(id, title, o.optString("issuetime"), o.optString("url"), "nmc")
            }
        }

        take(data.optJSONObject("page")?.optJSONArray("list"))
        take(data.optJSONArray("provinceAlarms"))
        return out.values.toList()
    }

    // ---------------------------------------------------------------- 中国天气网

    /**
     * 返回 `var alarminfo={"count":"1017","data":[[区域, 文件, lon, lat, id, id2, 标题], …]}`
     * 这里剥掉 var 外壳再当 JSON 读。
     */
    private fun fetchCma(): List<WeatherAlert> {
        val raw = get(CMA, "http://www.weather.com.cn/")
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalStateException("返回格式异常")
        val root = JSONObject(raw.substring(start, end + 1))
        val arr = root.optJSONArray("data") ?: return emptyList()

        val out = ArrayList<WeatherAlert>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONArray(i) ?: continue
            if (row.length() < 7) continue
            val region = row.optString(0)
            val file = row.optString(1)
            val lon = row.optString(2).toDoubleOrNull()
            val lat = row.optString(3).toDoubleOrNull()
            val id = row.optString(4)
            val title = row.optString(6)
            if (title.isEmpty()) continue
            val ms = cmaFileRe.find(file)?.groupValues?.get(1)
                ?.let { runCatching { cmaFmt.parse(it)?.time }.getOrNull() } ?: 0L
            val a = parse(
                id.ifEmpty { file },
                title,
                "",
                "http://www.weather.com.cn/alarm/newalarmcontent.phtml?id=$file",
                "cma",
                ms
            )
            out += a.copy(region = region.ifBlank { a.region }, lat = lat, lon = lon)
        }
        return out
    }

    // ---------------------------------------------------------------- 解析

    private fun parse(
        id: String,
        title: String,
        time: String,
        url: String,
        feed: String,
        timeMsOverride: Long = 0L
    ): WeatherAlert {
        val level = levelRe.find(title)?.groupValues?.get(1) ?: ""
        val after = title.substringAfter("发布", title)
        val kind = when {
            level.isNotEmpty() && after.contains("${level}色预警") ->
                after.substringBefore("${level}色预警").trim()
            else -> after.substringBefore("预警").trim()
        }
        val region = if (title.contains("气象台")) title.substringBefore("气象台")
        else title.substringBefore("发布").ifEmpty { "—" }
        val ms = timeMsOverride.takeIf { it > 0 }
            ?: runCatching { timeFmt.parse(time)?.time ?: 0L }.getOrDefault(0L)
        return WeatherAlert(
            id = "$feed:$id",
            title = title,
            kind = kind.ifEmpty { "预警" },
            level = level,
            region = region,
            timeMs = ms,
            url = if (url.startsWith("http")) url else "http://www.nmc.cn$url",
            feed = feed
        )
    }

    private fun get(url: String, referer: String?): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "application/json,text/plain,*/*")
                if (referer != null) setRequestProperty("Referer", referer)
                // 预警要「实时」：绕开中间缓存
                setRequestProperty("Cache-Control", "no-cache")
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}