package com.lira.quakehub.map

import com.lira.quakehub.analysis.Shaking
import com.lira.quakehub.data.Quake
import com.lira.quakehub.util.Geo
import kotlin.math.cos

/** 推计震度网格单元：以震中为中心按规则经纬网格采样衰减式得到 */
data class ICell(val lat: Double, val lon: Double, val shindo: Double, val pga: Double)

object IntensityField {

    const val CELL_DEG = 0.4

    /**
     * 在震中周边生成推计震度网格（默认半径 900 km、0.4° 一格），
     * 只保留震度 ≥ 1.2 的格子，数量通常几百个，足以画出标准软件那种
     * 「震度分布图」的色块，同时不至于拖慢每帧重绘。
     */
    fun build(q: Quake, maxKm: Double = 900.0, cellDeg: Double = CELL_DEG): List<ICell> {
        if (q.mag < 3.0) return emptyList()
        val out = ArrayList<ICell>(1024)
        val range = (maxKm / 111.0 / cellDeg).toInt() + 1
        for (i in -range..range) {
            val lat = q.lat + i * cellDeg
            if (lat < -84.0 || lat > 84.0) continue
            val lonStep = cellDeg / cos(Math.toRadians(lat)).coerceAtLeast(0.18)
            for (j in -range..range) {
                val lon = q.lon + j * lonStep
                val d = Geo.distanceKm(q.lat, q.lon, lat, lon)
                if (d > maxKm) continue
                val pga = Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, d))
                val s = Shaking.instrumentedIntensity(pga)
                if (s < 1.2) continue
                out += ICell(lat, lon, s, pga)
            }
        }
        return out
    }

    /** 该事件的推计震度峰值（震中附近），用于卡片上的「推定最大震度」 */
    fun peakShindo(q: Quake): Double {
        val pga = Shaking.pgaGal(q.mag, Geo.hypocentral(q.depthKm, 0.0))
        return Shaking.instrumentedIntensity(pga)
    }
}