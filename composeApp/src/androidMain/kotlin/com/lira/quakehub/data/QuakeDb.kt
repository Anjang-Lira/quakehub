package com.lira.quakehub.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lira.quakehub.util.Geo
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地事件库。跨源去重：同一事件（±120 s、±120 km）合并为一行，各源测定值写入 contrib_json。
 */
class QuakeDb(context: Context) : SQLiteOpenHelper(context, "quakehub.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE events (
                uid TEXT PRIMARY KEY,
                time_ms INTEGER NOT NULL,
                updated_ms INTEGER NOT NULL,
                lat REAL NOT NULL,
                lon REAL NOT NULL,
                depth REAL NOT NULL,
                mag REAL NOT NULL,
                mag_type TEXT NOT NULL,
                place TEXT NOT NULL,
                status TEXT NOT NULL,
                url TEXT,
                intensity REAL,
                shindo TEXT,
                contrib_json TEXT NOT NULL,
                first_seen_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_time ON events(time_ms)")
        db.execSQL("CREATE INDEX idx_mag ON events(mag)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 1 → 2：新增 JMA 震度列，保留已有归档
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE events ADD COLUMN shindo TEXT") }
        }
    }

    /** 写入并跨源合并，返回合并后的完整列表数量变化 */
    fun upsertAll(quakes: List<Quake>, now: Long = System.currentTimeMillis()) {
        if (quakes.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (q in quakes) {
                val existing = findNear(db, q)
                if (existing == null) {
                    db.insertWithOnConflict("events", null, toValues(q, now), SQLiteDatabase.CONFLICT_REPLACE)
                } else {
                    val merged = merge(existing, q)
                    db.update("events", toValues(merged, existing.firstSeenMs), "uid = ?", arrayOf(existing.uid))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun findNear(db: SQLiteDatabase, q: Quake): Quake? {
        val cursor = db.rawQuery(
            "SELECT * FROM events WHERE time_ms BETWEEN ? AND ? ORDER BY ABS(time_ms - ?) LIMIT 8",
            arrayOf((q.timeMs - 120_000).toString(), (q.timeMs + 120_000).toString(), q.timeMs.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                val row = fromCursor(it)
                val dist = Geo.distanceKm(row.lat, row.lon, q.lat, q.lon)
                if (dist <= 120.0) return row
            }
        }
        return null
    }

    private fun merge(a: Quake, b: Quake): Quake {
        val contribs = LinkedHashMap<String, Contribution>()
        a.contributors.forEach { contribs[it.source] = it }
        b.contributors.forEach { old ->
            val prev = contribs[old.source]
            if (prev == null || old.status == "reviewed") contribs[old.source] = old
        }
        val list = contribs.values.toList()
        val primary = list.minByOrNull { priority(it.source) } ?: list.first()
        // 同一源重复上报时以正式测定为准；震级取主源值
        val mag = primary.mag
        val depth = primary.depthKm
        return a.copy(
            lat = b.lat,
            lon = b.lon,
            depthKm = depth,
            mag = mag,
            magType = b.magType,
            place = if (b.place.isNotBlank()) b.place else a.place,
            status = if (list.any { it.status == "reviewed" }) "reviewed" else "automatic",
            url = b.url ?: a.url,
            intensity = b.intensity ?: a.intensity,
            updatedMs = maxOf(a.updatedMs, b.updatedMs),
            contributors = list
        )
    }

    private fun priority(id: String): Int = when (id) {
        FeedSource.CENC.id -> 0
        FeedSource.JMA.id -> 1
        FeedSource.USGS.id -> 2
        FeedSource.EMSC.id -> 3
        else -> 4
    }

    private fun toValues(q: Quake, firstSeen: Long): ContentValues = ContentValues().apply {
        put("uid", q.uid)
        put("time_ms", q.timeMs)
        put("updated_ms", q.updatedMs)
        put("lat", q.lat)
        put("lon", q.lon)
        put("depth", q.depthKm)
        put("mag", q.mag)
        put("mag_type", q.magType)
        put("place", q.place)
        put("status", q.status)
        put("url", q.url)
        if (q.intensity != null) put("intensity", q.intensity) else putNull("intensity")
        if (q.shindo != null) put("shindo", q.shindo) else putNull("shindo")
        put("contrib_json", encode(q.contributors))
        put("first_seen_ms", firstSeen)
    }

    private fun encode(list: List<Contribution>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("s", it.source)
                    .put("m", it.mag)
                    .put("d", it.depthKm)
                    .put("id", it.id)
                    .put("st", it.status)
            )
        }
        return arr.toString()
    }

    private fun decode(json: String): List<Contribution> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Contribution(
                source = o.optString("s"),
                mag = o.optDouble("m", 0.0),
                depthKm = o.optDouble("d", 10.0),
                id = o.optString("id"),
                status = o.optString("st", "reviewed")
            )
        }
    } catch (t: Throwable) {
        emptyList()
    }

    private fun fromCursor(c: android.database.Cursor): Quake = Quake(
        uid = c.getString(c.getColumnIndexOrThrow("uid")),
        timeMs = c.getLong(c.getColumnIndexOrThrow("time_ms")),
        updatedMs = c.getLong(c.getColumnIndexOrThrow("updated_ms")),
        lat = c.getDouble(c.getColumnIndexOrThrow("lat")),
        lon = c.getDouble(c.getColumnIndexOrThrow("lon")),
        depthKm = c.getDouble(c.getColumnIndexOrThrow("depth")),
        mag = c.getDouble(c.getColumnIndexOrThrow("mag")),
        magType = c.getString(c.getColumnIndexOrThrow("mag_type")),
        place = c.getString(c.getColumnIndexOrThrow("place")),
        status = c.getString(c.getColumnIndexOrThrow("status")),
        url = c.getString(c.getColumnIndexOrThrow("url")),
        intensity = if (c.isNull(c.getColumnIndexOrThrow("intensity"))) null
        else c.getDouble(c.getColumnIndexOrThrow("intensity")),
        shindo = runCatching { c.getString(c.getColumnIndexOrThrow("shindo")) }.getOrNull(),
        contributors = decode(c.getString(c.getColumnIndexOrThrow("contrib_json"))),
        firstSeenMs = c.getLong(c.getColumnIndexOrThrow("first_seen_ms"))
    )

    fun query(fromMs: Long, toMs: Long, minMag: Double = 0.0, limit: Int = 3000): List<Quake> {
        val out = ArrayList<Quake>()
        readableDatabase.rawQuery(
            "SELECT * FROM events WHERE time_ms BETWEEN ? AND ? AND mag >= ? ORDER BY time_ms DESC LIMIT ?",
            arrayOf(fromMs.toString(), toMs.toString(), minMag.toString(), limit.toString())
        ).use { c ->
            while (c.moveToNext()) out += fromCursor(c)
        }
        return out
    }

    fun count(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM events", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    fun maxMagSince(fromMs: Long): Double =
        readableDatabase.rawQuery("SELECT MAX(mag) FROM events WHERE time_ms >= ?", arrayOf(fromMs.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getDouble(0) else 0.0
        }

    fun clear() {
        writableDatabase.execSQL("DELETE FROM events")
    }

    fun deleteOlderThan(ms: Long) {
        writableDatabase.execSQL("DELETE FROM events WHERE time_ms < ?", arrayOf(ms))
    }
}