package com.lira.quakehub.data

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.GZIPInputStream

private const val TAG = "Feeds"

data class FetchResult(val source: FeedSource, val quakes: List<Quake>, val status: SourceStatus)

object Feeds {

    private const val UA = "QuakeHub/1.0 (Android; seismic monitor)"

    fun fetch(source: FeedSource, gqEndpoint: String = ""): FetchResult {
        val started = System.currentTimeMillis()
        return try {
            val list = when (source) {
                FeedSource.USGS -> fetchUsgs()
                FeedSource.EMSC -> fetchEmsc()
                FeedSource.GFZ -> fetchGfz()
                FeedSource.CENC -> fetchCenc()
                FeedSource.JMA -> fetchJma()
                FeedSource.JMA2 -> fetchJmaOfficial()
                FeedSource.GEONET -> fetchGeonet()
                FeedSource.GQ -> fetchGq(gqEndpoint)
            }
            FetchResult(
                source,
                list,
                SourceStatus(
                    source = source,
                    ok = true,
                    count = list.size,
                    latencyMs = System.currentTimeMillis() - started,
                    fetchedAtMs = System.currentTimeMillis()
                )
            )
        } catch (t: Throwable) {
            Log.w(TAG, "${source.id} 拉取失败", t)
            FetchResult(
                source,
                emptyList(),
                SourceStatus(
                    source = source,
                    ok = false,
                    latencyMs = System.currentTimeMillis() - started,
                    error = t.message ?: t.javaClass.simpleName,
                    fetchedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    // ---------------------------------------------------------------- USGS

    private fun fetchUsgs(): List<Quake> {
        val out = LinkedHashMap<String, Quake>()
        // 最近 1 天全量 + 最近一周 M4.5+，兼顾实时性与可回溯范围
        for (url in listOf(
            "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_day.geojson",
            "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson"
        )) {
            val root = JSONObject(get(url))
            val arr = root.optJSONArray("features") ?: continue
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val p = f.optJSONObject("properties") ?: continue
                if (p.optString("type") != "earthquake") continue
                val g = f.optJSONObject("geometry") ?: continue
                val c = g.optJSONArray("coordinates") ?: continue
                if (c.length() < 2) continue
                val mag = p.optDouble("mag", Double.NaN)
                if (mag.isNaN()) continue
                val id = f.optString("id", "").ifEmpty { "usgs_$i" }
                val depth = if (c.length() > 2) c.optDouble(2, 10.0) else 10.0
                val q = Quake(
                    uid = "usgs:$id",
                    timeMs = p.optLong("time", 0L),
                    updatedMs = p.optLong("updated", p.optLong("time", 0L)),
                    lon = c.optDouble(0, 0.0),
                    lat = c.optDouble(1, 0.0),
                    depthKm = depth,
                    mag = mag,
                    magType = p.optString("magType", "m").uppercase(Locale.US),
                    place = p.optString("place", "未知区域"),
                    status = p.optString("status", "automatic"),
                    url = p.optString("url", null),
                    contributors = listOf(Contribution(FeedSource.USGS.id, mag, depth, id, p.optString("status", "automatic")))
                )
                out[q.uid] = q
            }
        }
        return out.values.toList()
    }

    // ---------------------------------------------------------------- EMSC

    private fun fetchEmsc(): List<Quake> {
        val url = "https://www.seismicportal.eu/fdsnws/event/1/query?format=json&limit=200&orderby=time"
        val root = JSONObject(get(url))
        val arr = root.optJSONArray("features") ?: return emptyList()
        val out = ArrayList<Quake>(arr.length())
        for (i in 0 until arr.length()) {
            val f = arr.optJSONObject(i) ?: continue
            val p = f.optJSONObject("properties") ?: continue
            val type = p.optString("evtype", "ke")
            if (type != "ke" && type != "se") continue
            val mag = p.optDouble("mag", Double.NaN)
            if (mag.isNaN()) continue
            val time = parseIso(p.optString("time", "")) ?: continue
            val g = f.optJSONObject("geometry")?.optJSONArray("coordinates")
            val lon = g?.optDouble(0, 0.0) ?: p.optDouble("lon", 0.0)
            val lat = g?.optDouble(1, 0.0) ?: p.optDouble("lat", 0.0)
            val depth = p.optDouble("depth", g?.optDouble(2, 10.0) ?: 10.0)
            val id = p.optString("unid", "emsc_$i")
            val place = p.optString("flynn_region", "未知区域")
            out += Quake(
                uid = "emsc:$id",
                timeMs = time,
                updatedMs = parseIso(p.optString("lastupdate", "")) ?: time,
                lat = lat,
                lon = lon,
                depthKm = depth,
                mag = mag,
                magType = p.optString("magtype", "m").uppercase(Locale.US),
                place = place.replace('_', ' '),
                status = "reviewed",
                contributors = listOf(Contribution(FeedSource.EMSC.id, mag, depth, id, "reviewed"))
            )
        }
        return out
    }

    // ---------------------------------------------------------------- GFZ

    private fun fetchGfz(): List<Quake> {
        val url = "https://geofon.gfz-potsdam.de/fdsnws/event/1/query?format=text&limit=120&orderby=time"
        val text = get(url)
        val out = ArrayList<Quake>()
        text.lineSequence().forEachIndexed { index, raw ->
            if (index == 0 || raw.isBlank() || raw.startsWith("#")) return@forEachIndexed
            val parts = raw.split('|')
            if (parts.size < 14) return@forEachIndexed
            val id = parts[0]
            val time = parseLocalIso(parts[1]) ?: return@forEachIndexed
            val lat = parts[2].toDoubleOrNull() ?: return@forEachIndexed
            val lon = parts[3].toDoubleOrNull() ?: return@forEachIndexed
            val depth = parts[4].toDoubleOrNull() ?: 10.0
            val magType = parts[9].ifBlank { "M" }.uppercase(Locale.US)
            val mag = parts[10].toDoubleOrNull() ?: return@forEachIndexed
            val place = parts[12].ifBlank { "未知区域" }
            val evType = parts.getOrNull(13) ?: "earthquake"
            if (!evType.contains("earthquake", true)) return@forEachIndexed
            out += Quake(
                uid = "gfz:$id",
                timeMs = time,
                updatedMs = time,
                lat = lat,
                lon = lon,
                depthKm = depth,
                mag = mag,
                magType = magType,
                place = place,
                status = "reviewed",
                contributors = listOf(Contribution(FeedSource.GFZ.id, mag, depth, id, "reviewed"))
            )
        }
        return out
    }

    // ---------------------------------------------------------------- CENC

    private fun fetchCenc(): List<Quake> {
        val url = "https://api.wolfx.jp/cenc_eqlist.json"
        val root = JSONObject(get(url))
        val out = ArrayList<Quake>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = root.optJSONObject(k) ?: continue
            val mag = o.optString("magnitude").toDoubleOrNull() ?: continue
            val lat = o.optString("latitude").toDoubleOrNull() ?: continue
            val lon = o.optString("longitude").toDoubleOrNull() ?: continue
            val depth = o.optString("depth").toDoubleOrNull() ?: 10.0
            val time = parseFixed(o.optString("time"), "yyyy-MM-dd HH:mm:ss", 8) ?: continue
            val id = o.optString("EventID", k)
            val place = o.optString("placeName").ifEmpty { o.optString("location", "未知区域") }
            val status = o.optString("type", "reviewed")
            out += Quake(
                uid = "cenc:$id",
                timeMs = time,
                updatedMs = parseFixed(o.optString("ReportTime"), "yyyy-MM-dd HH:mm:ss", 8) ?: time,
                lat = lat,
                lon = lon,
                depthKm = depth,
                mag = mag,
                magType = "M",
                place = place,
                status = if (status == "reviewed") "reviewed" else "automatic",
                intensity = o.optString("intensity").toDoubleOrNull(),
                url = "https://news.ceic.ac.cn/",
                contributors = listOf(Contribution(FeedSource.CENC.id, mag, depth, id, status))
            )
        }
        return out
    }

    // ---------------------------------------------------------------- JMA

    private fun fetchJma(): List<Quake> {
        val url = "https://api.wolfx.jp/jma_eqlist.json"
        val root = JSONObject(get(url))
        val out = ArrayList<Quake>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = root.optJSONObject(k) ?: continue
            val magText = o.optString("magnitude")
            val mag = magText.toDoubleOrNull() ?: continue
            val lat = o.optString("latitude").toDoubleOrNull() ?: continue
            val lon = o.optString("longitude").toDoubleOrNull() ?: continue
            val depth = o.optString("depth").filter { it.isDigit() }.toDoubleOrNull() ?: 10.0
            val time = parseFixed(o.optString("time_full"), "yyyy/MM/dd HH:mm:ss", 9)
                ?: parseFixed(o.optString("time"), "yyyy/MM/dd HH:mm", 9)
                ?: continue
            val id = o.optString("EventID", k)
            out += Quake(
                uid = "jma:$id",
                timeMs = time,
                updatedMs = time,
                lat = lat,
                lon = lon,
                depthKm = depth,
                mag = mag,
                magType = "Mj",
                place = o.optString("location", "未知区域"),
                status = "reviewed",
                shindo = o.optString("shindo").trim().ifBlank { null },
                contributors = listOf(Contribution(FeedSource.JMA.id, mag, depth, id, "reviewed"))
            )
        }
        return out
    }

    // ---------------------------------------------------------------- JMA 官方 XML
    //
    // data.jma.go.jp 的 Atom 订阅源给出「震源・震度に関する情報」的条目，正文在各自的 XML 里。
    // 两级抓取：先拿 feed 定位条目，再按 id 取详报，解析结果按 id 缓存，避免每轮重复下载。

    private val jma2Cache = LinkedHashMap<String, Quake>()

    private fun fetchJmaOfficial(): List<Quake> {
        val feed = get("https://www.data.jma.go.jp/developer/xml/feed/eqvol.xml")
        val now = System.currentTimeMillis()
        val entries = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
            .findAll(feed).map { it.groupValues[1] }.toList()

        data class Ref(val id: String, val updatedMs: Long)
        val refs = entries.mapNotNull { e ->
            val title = Regex("<title>(.*?)</title>").find(e)?.groupValues?.get(1) ?: return@mapNotNull null
            if (!title.contains("震源")) return@mapNotNull null
            val id = Regex("<id>(.*?)</id>").find(e)?.groupValues?.get(1) ?: return@mapNotNull null
            val updated = Regex("<updated>(.*?)</updated>").find(e)?.groupValues?.get(1)
                ?.let { parseIso(it) } ?: return@mapNotNull null
            if (now - updated > 12L * 3600_000) return@mapNotNull null
            Ref(id, updated)
        }.distinctBy { it.id }.take(4)

        val out = ArrayList<Quake>()
        for (ref in refs) {
            val cached = jma2Cache[ref.id]
            if (cached != null) {
                out += cached
                continue
            }
            val q = runCatching { parseJmaReport(get(ref.id), ref.id, ref.updatedMs) }.getOrNull() ?: continue
            jma2Cache[ref.id] = q
            out += q
        }
        while (jma2Cache.size > 80) {
            val oldest = jma2Cache.minByOrNull { it.value.timeMs }?.key ?: break
            jma2Cache.remove(oldest)
        }
        return out
    }

    private fun parseJmaReport(xml: String, reportUrl: String, updatedMs: Long): Quake? {
        // 震度速報没有震源要素，直接跳过
        val coord = Regex("<jmx_eb:Coordinate[^>]*>([^<]+)</jmx_eb:Coordinate>")
            .find(xml)?.groupValues?.get(1)?.trim() ?: return null
        val m = Regex("([+-]\\d+(?:\\.\\d+)?)([+-]\\d+(?:\\.\\d+)?)([+-]\\d+(?:\\.\\d+)?)")
            .find(coord) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lon = m.groupValues[2].toDoubleOrNull() ?: return null
        val depth = kotlin.math.abs(m.groupValues[3].toDoubleOrNull() ?: 0.0) / 1000.0

        val mag = Regex("<jmx_eb:Magnitude[^>]*>([^<]+)</jmx_eb:Magnitude>")
            .find(xml)?.groupValues?.get(1)?.trim()?.toDoubleOrNull() ?: return null
        val place = Regex("<Hypocenter>.*?<Area>\\s*<Name>([^<]+)</Name>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)?.trim()?.ifBlank { null } ?: "日本付近"
        val origin = Regex("<OriginTime>([^<]+)</OriginTime>")
            .find(xml)?.groupValues?.get(1)?.let { parseIso(it) } ?: updatedMs
        val maxInt = Regex("<MaxInt>([^<]+)</MaxInt>")
            .find(xml)?.groupValues?.get(1)?.trim()?.ifBlank { null }

        val eid = reportUrl.substringAfterLast("/").substringBefore("_").ifBlank { reportUrl.takeLast(24) }
        return Quake(
            uid = "jma2:$eid",
            timeMs = origin,
            updatedMs = updatedMs,
            lat = lat,
            lon = lon,
            depthKm = depth,
            mag = mag,
            magType = "Mj",
            place = place,
            status = "reviewed",
            shindo = maxInt,
            url = "https://www.jma.go.jp/bosai/quake/",
            contributors = listOf(Contribution(FeedSource.JMA2.id, mag, depth, eid, "reviewed"))
        )
    }

    // ---------------------------------------------------------------- GeoNet 新西兰

    private fun fetchGeonet(): List<Quake> {
        val root = JSONObject(get("https://api.geonet.org.nz/quake?MMI=-1"))
        val arr = root.optJSONArray("features") ?: return emptyList()
        val out = ArrayList<Quake>()
        for (i in 0 until arr.length()) {
            val f = arr.optJSONObject(i) ?: continue
            val p = f.optJSONObject("properties") ?: continue
            val g = f.optJSONObject("geometry") ?: continue
            val c = g.optJSONArray("coordinates") ?: continue
            if (c.length() < 2) continue
            val lon = c.optDouble(0, Double.NaN)
            val lat = c.optDouble(1, Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val mag = p.optDouble("magnitude", Double.NaN)
            if (mag.isNaN()) continue
            val time = parseIso(p.optString("time")) ?: continue
            val id = p.optString("publicID").ifBlank { "geo-$i" }
            out += Quake(
                uid = "geonet:$id",
                timeMs = time,
                updatedMs = time,
                lat = lat,
                lon = lon,
                depthKm = p.optDouble("depth", 10.0),
                mag = mag,
                magType = "M",
                place = p.optString("locality").ifBlank { "New Zealand" },
                status = if (p.optString("quality") == "best") "reviewed" else "automatic",
                url = "https://www.geonet.org.nz/earthquake/$id",
                contributors = listOf(Contribution(FeedSource.GEONET.id, mag, p.optDouble("depth", 10.0), id, "reviewed"))
            )
        }
        return out
    }

    // ---------------------------------------------------------------- GlobalQuake

    /**
     * GlobalQuake 的实验性自动解算结果。
     *
     * 官方不提供公开 HTTP 接口（GlobalQuakeServer 已停止对外发布），
     * 所以这里做成可配置端点，兼容三种常见形态：
     *   1. `[{ lat, lon, depth, magnitude, time, region }]`
     *   2. `{ "quakes": [ ... ] }` / `data` / GeoJSON `features`
     *   3. GeoJSON Feature（geometry.coordinates + properties）
     */
    private fun fetchGq(endpoint: String): List<Quake> {
        if (endpoint.isBlank()) throw IllegalStateException("未配置端点（设置 → 数据源 → GlobalQuake）")
        val text = get(endpoint)
        val arr: JSONArray = runCatching { JSONArray(text) }.getOrNull()
            ?: runCatching {
                val o = JSONObject(text)
                o.optJSONArray("quakes") ?: o.optJSONArray("data") ?: o.optJSONArray("features")
            }.getOrNull()
            ?: return emptyList()

        val out = ArrayList<Quake>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val props = o.optJSONObject("properties") ?: o
            val coords = o.optJSONObject("geometry")?.optJSONArray("coordinates")

            val lat = numOrNull(props, "lat", "latitude")
                ?: coords?.optDouble(1)?.takeIf { !it.isNaN() } ?: continue
            val lon = numOrNull(props, "lon", "lng", "longitude")
                ?: coords?.optDouble(0)?.takeIf { !it.isNaN() } ?: continue
            val mag = numOrNull(props, "mag", "magnitude", "M") ?: continue
            val depth = numOrNull(props, "depth", "depthKm", "depth_km")
                ?: coords?.optDouble(2)?.takeIf { !it.isNaN() } ?: 10.0
            val time = gqTime(props) ?: continue
            val id = props.optString("id")
                .ifEmpty { props.optString("eventId") }
                .ifEmpty { props.optString("event_id") }
                .ifEmpty { "n%d".format(time / 1000) }
            val place = props.optString("region")
                .ifEmpty { props.optString("place") }
                .ifEmpty { props.optString("location") }
                .ifEmpty { "未知区域" }
            val intensity = numOrNull(props, "maxIntensity", "intensity", "max_intensity")

            out += Quake(
                uid = "gq:$id",
                timeMs = time,
                updatedMs = time,
                lat = lat,
                lon = lon,
                depthKm = depth,
                mag = mag,
                magType = props.optString("magType", "M").ifBlank { "M" }.uppercase(Locale.US),
                place = place,
                status = "automatic",
                intensity = intensity,
                contributors = listOf(Contribution(FeedSource.GQ.id, mag, depth, id, "automatic"))
            )
        }
        return out
    }

    private fun numOrNull(o: JSONObject, vararg keys: String): Double? {
        for (k in keys) {
            if (!o.has(k) || o.isNull(k)) continue
            val v = o.optDouble(k, Double.NaN)
            if (!v.isNaN()) return v
            val s = o.optString(k).toDoubleOrNull()
            if (s != null) return s
        }
        return null
    }

    private fun gqTime(o: JSONObject): Long? {
        for (k in listOf("time", "timeMs", "time_ms", "originTime", "origin_time", "timestamp", "date")) {
            if (!o.has(k) || o.isNull(k)) continue
            val d = o.optDouble(k, Double.NaN)
            if (!d.isNaN()) return if (d > 1e11) d.toLong() else (d * 1000).toLong()
            val s = o.optString(k)
            s.toLongOrNull()?.let { return if (it > 1e11) it else it * 1000 }
            parseIso(s)?.let { return it }
            parseFixed(s, "yyyy-MM-dd HH:mm:ss", 0)?.let { return it }
        }
        return null
    }

    // ---------------------------------------------------------------- 工具

    private fun get(url: String): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "application/json,text/plain,*/*")
                setRequestProperty("Accept-Encoding", "gzip")
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText().take(160) } ?: ""
                throw IllegalStateException("HTTP $code $err")
            }
            val stream = conn.inputStream
            val encoding = conn.contentEncoding ?: ""
            val reader = if (encoding.contains("gzip", true)) {
                BufferedReader(InputStreamReader(GZIPInputStream(stream), Charsets.UTF_8))
            } else {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
            }
            return reader.use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseIso(s: String): Long? = try {
        OffsetDateTime.parse(s).toInstant().toEpochMilli()
    } catch (t: Throwable) {
        try {
            Instant.parse(s).toEpochMilli()
        } catch (t2: Throwable) {
            null
        }
    }

    private fun parseLocalIso(s: String): Long? = try {
        LocalDateTime.parse(s).toInstant(ZoneOffset.UTC).toEpochMilli()
    } catch (t: Throwable) {
        null
    }

    private fun parseFixed(s: String, pattern: String, hoursOffset: Int): Long? = try {
        val f = DateTimeFormatter.ofPattern(pattern, Locale.US)
        LocalDateTime.parse(s.trim(), f)
            .atOffset(ZoneOffset.ofHours(hoursOffset))
            .toInstant()
            .toEpochMilli()
    } catch (t: Throwable) {
        null
    }

    @Suppress("unused")
    private fun JSONArray.nullSafe(i: Int): JSONObject? = optJSONObject(i)
}