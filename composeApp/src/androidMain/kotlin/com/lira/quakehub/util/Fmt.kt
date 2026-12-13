package com.lira.quakehub.util

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object Fmt {

    val LOCAL: ZoneId = ZoneId.systemDefault()
    val UTC: ZoneId = ZoneOffset.UTC

    private fun fmt(pattern: String, zone: ZoneId): DateTimeFormatter =
        DateTimeFormatter.ofPattern(pattern, Locale.US).withZone(zone)

    fun time(ms: Long, zone: ZoneId = LOCAL): String =
        fmt("HH:mm:ss", zone).format(Instant.ofEpochMilli(ms))

    fun timeShort(ms: Long, zone: ZoneId = LOCAL): String =
        fmt("HH:mm", zone).format(Instant.ofEpochMilli(ms))

    fun date(ms: Long, zone: ZoneId = LOCAL): String =
        fmt("MM-dd", zone).format(Instant.ofEpochMilli(ms))

    fun full(ms: Long, zone: ZoneId = LOCAL): String =
        fmt("yyyy-MM-dd HH:mm:ss", zone).format(Instant.ofEpochMilli(ms))

    fun dayLabel(ms: Long): String = date(ms)

    fun dayKey(ms: Long, zone: ZoneId = LOCAL): LocalDate =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** 相对时间：刚刚 / 3 分钟前 / 2 小时前 */
    fun ago(ms: Long, now: Long = System.currentTimeMillis()): String {
        val d = now - ms
        if (d < 0) return "未来"
        val s = d / 1000
        return when {
            s < 45 -> "刚刚"
            s < 3600 -> "${s / 60} 分钟前"
            s < 86400 -> "${s / 3600} 小时前"
            s < 86400L * 30 -> "${s / 86400} 天前"
            else -> date(ms)
        }
    }

    fun duration(ms: Long): String {
        val total = (ms / 1000).toInt().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun num(v: Double, digits: Int = 1): String =
        String.format(Locale.US, "%.${digits}f", v)

    fun dateStamp(ms: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(ms))
}