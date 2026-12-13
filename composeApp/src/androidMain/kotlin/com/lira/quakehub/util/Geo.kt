package com.lira.quakehub.util

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {

    const val EARTH_RADIUS_KM = 6371.0088

    /** 大圆距离（km） */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_KM * atan2(sqrt(a), sqrt(1 - a))
    }

    /** 方位角（度，正北为 0，顺时针） */
    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dl = Math.toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun hypocentral(depthKm: Double, epicentralKm: Double): Double =
        sqrt(depthKm * depthKm + epicentralKm * epicentralKm)

    fun compass(bearing: Double): String {
        val dirs = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        val idx = (((bearing + 22.5) % 360) / 45.0).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    fun formatLat(v: Double): String =
        String.format(java.util.Locale.US, "%.2f°%s", abs(v), if (v >= 0) "N" else "S")

    fun formatLon(v: Double): String =
        String.format(java.util.Locale.US, "%.2f°%s", abs(v), if (v >= 0) "E" else "W")
}