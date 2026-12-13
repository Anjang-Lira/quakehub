package com.lira.quakehub.analysis

import com.lira.quakehub.data.Quake
import com.lira.quakehub.util.Geo
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

// ------------------------------------------------------------------ 走时

data class Arrival(
    val epicentralKm: Double,
    val hypocentralKm: Double,
    val tPSec: Double,
    val tSSec: Double
) {
    val spSec: Double get() = tSSec - tPSec
}

object TravelTime {

    /** 均匀速度近似：Vp 6.1 km/s，Vs 3.5 km/s（地壳平均值），用于近场快速估计 */
    const val VP = 6.1
    const val VS = 3.5

    fun compute(depthKm: Double, epicentralKm: Double): Arrival {
        val h = Geo.hypocentral(max(depthKm, 1.0), max(epicentralKm, 0.0))
        val tp = h / VP
        val ts = h / VS
        return Arrival(epicentralKm, h, tp, ts)
    }
}

// ------------------------------------------------------------------ 震动强度

object Shaking {

    /**
     * 福岛·田中 (1990) 峰值加速度衰减式，log10 PGA[gal] = 0.41M - log10(R + 0.032·10^(0.41M)) - 0.0034R + 1.30
     */
    fun pgaGal(mag: Double, hypocentralKm: Double): Double {
        val r = max(hypocentralKm, 3.0)
        val m = max(mag, 3.0)
        val logA = 0.41 * m - log10(r + 0.032 * 10.0.pow(0.41 * m)) - 0.0034 * r + 1.30
        return 10.0.pow(logA)
    }

    /** 计测震度：I = 2.68 + 1.72·log10(PGA) */
    fun instrumentedIntensity(pga: Double): Double {
        if (pga <= 0.0) return 0.0
        return (2.68 + 1.72 * log10(pga)).coerceIn(0.0, 7.5)
    }

    fun shindoLabel(i: Double): String = when {
        i < 0.5 -> "0"
        i < 1.5 -> "1"
        i < 2.5 -> "2"
        i < 3.5 -> "3"
        i < 4.5 -> "4"
        i < 5.0 -> "5 弱"
        i < 5.5 -> "5 強"
        i < 6.0 -> "6 弱"
        i < 6.5 -> "6 強"
        else -> "7"
    }

    /** 中国地震烈度参考换算：6 度≈50 gal，每翻倍递增一度 */
    fun csisIntensity(pga: Double): Double {
        if (pga <= 3.0) return 1.0
        return (6.0 + log10(pga / 50.0) / log10(2.0)).coerceIn(1.0, 12.0)
    }

    fun csisLabel(i: Double): String {
        val roman = listOf("Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ", "Ⅵ", "Ⅶ", "Ⅷ", "Ⅸ", "Ⅹ", "Ⅺ", "Ⅻ")
        val idx = (i.toInt() - 1).coerceIn(0, 11)
        val frac = i - i.toInt()
        return roman[idx] + if (frac >= 0.66) "（强）" else if (frac >= 0.33) "（中）" else ""
    }
}

// ------------------------------------------------------------------ 统计

data class GRFit(val a: Double, val b: Double)

data class ProbPoint(val mag: Double, val days: Int, val probability: Double, val expectedCount: Double)

data class RegionStats(
    val sampleSize: Int,
    val days: Double,
    val mc: Double,
    val fit: GRFit?,
    val bValue: Double?,
    val maxMag: Double,
    val meanDepth: Double,
    val grCurve: List<Pair<Double, Double>>,
    val probabilities: List<ProbPoint>,
    val expectedMax7d: Double?,
    val ratePerDay: Double,
    val confidence: String
)

object SeismicStats {

    private const val D_M = 0.1

    /** 最大曲率法估计完备震级 Mc */
    fun estimateMc(mags: List<Double>): Double {
        if (mags.isEmpty()) return 0.0
        val bins = HashMap<Int, Int>()
        mags.forEach {
            val k = floor(it / D_M).toInt()
            bins[k] = (bins[k] ?: 0) + 1
        }
        val mode = bins.maxByOrNull { it.value }?.key ?: 0
        return (mode * D_M) + 0.2
    }

    /** Aki-Utsu 最大似然 b 值 */
    fun bValue(mags: List<Double>, mc: Double): Double? {
        val above = mags.filter { it >= mc - 1e-9 }
        if (above.size < 12) return null
        val mean = above.average()
        val denom = mean - (mc - D_M / 2)
        if (denom <= 0.01) return null
        return log10(Math.E) / denom
    }

    /** 累计频次拟合 log10N = a - bM */
    fun grFit(points: List<Pair<Double, Double>>): GRFit? {
        if (points.size < 4) return null
        val n = points.size
        val sx = points.sumOf { it.first }
        val sy = points.sumOf { it.second }
        val sxx = points.sumOf { it.first * it.first }
        val sxy = points.sumOf { it.first * it.second }
        val denom = n * sxx - sx * sx
        if (abs(denom) < 1e-9) return null
        val slope = (n * sxy - sx * sy) / denom
        val intercept = (sy - slope * sx) / n
        return GRFit(intercept, -slope)
    }

    fun cumulativeCurve(mags: List<Double>, mc: Double, step: Double = 0.2): List<Pair<Double, Double>> {
        if (mags.isEmpty()) return emptyList()
        val maxMag = mags.max()
        val out = ArrayList<Pair<Double, Double>>()
        var m = floor(mc / step) * step
        while (m <= maxMag + 1e-9) {
            val count = mags.count { it >= m - 1e-9 }
            if (count > 0) out += m to log10(count.toDouble())
            m += step
        }
        return out
    }

    fun analyze(
        quakes: List<Quake>,
        days: Double,
        magTargets: List<Double> = listOf(4.0, 5.0, 6.0),
        horizons: List<Int> = listOf(7, 30)
    ): RegionStats {
        val mags = quakes.map { it.mag }
        val mc = if (mags.isEmpty()) 0.0 else estimateMc(mags)
        val curve = cumulativeCurve(mags, mc)
        val fit = grFit(curve)
        val b = bValue(mags, mc)
        val rate = if (days > 0) mags.count { it >= mc } / days else 0.0

        val probs = ArrayList<ProbPoint>()
        if (fit != null && days > 0) {
            for (m in magTargets) {
                val ratePerDay = 10.0.pow(fit.a - fit.b * m) / days
                for (d in horizons) {
                    val expected = ratePerDay * d
                    probs += ProbPoint(m, d, 1.0 - exp(-expected), expected)
                }
            }
        }
        val expectedMax = if (fit != null && fit.b > 0.1) {
            // 7 天内期望出现 1 次对应的震级
            fit.a - log10(days / 7.0) / fit.b
        } else null

        val confidence = when {
            quakes.size >= 300 -> "较高"
            quakes.size >= 80 -> "中等"
            quakes.size >= 25 -> "偏低"
            else -> "不足"
        }

        return RegionStats(
            sampleSize = quakes.size,
            days = days,
            mc = mc,
            fit = fit,
            bValue = b,
            maxMag = mags.maxOrNull() ?: 0.0,
            meanDepth = if (quakes.isEmpty()) 0.0 else quakes.map { it.depthKm }.average(),
            grCurve = curve,
            probabilities = probs,
            expectedMax7d = expectedMax,
            ratePerDay = rate,
            confidence = confidence
        )
    }
}

// ------------------------------------------------------------------ 余震

data class AftershockPoint(val hours: Double, val ratePerHour: Double)

data class AftershockForecast(
    val mainshock: Quake,
    val sequence: List<Quake>,
    val p: Double,
    val k: Double,
    val observed: List<Pair<Double, Int>>,
    val predicted: List<AftershockPoint>,
    val expected24h: Double,
    val expected7d: Double
)

object Aftershock {

    /** 在 mainshock 周边 60 km / 7 天内挑选序列事件 */
    fun sequenceOf(mainshock: Quake, pool: List<Quake>): List<Quake> = pool.filter {
        it.uid != mainshock.uid &&
            it.timeMs >= mainshock.timeMs - 3 * 3600_000L &&
            it.timeMs <= mainshock.timeMs + 7L * 24 * 3600_000 &&
            Geo.distanceKm(mainshock.lat, mainshock.lon, it.lat, it.lon) <= 60.0
    }.sortedBy { it.timeMs }

    /**
     * 修正大森定律 n(t) = K / (t + c)^p，c = 0.05 天，p 在 0.6~1.6 网格搜索最小二乘拟合。
     */
    fun forecast(mainshock: Quake, pool: List<Quake>, now: Long = System.currentTimeMillis()): AftershockForecast? {
        val seq = sequenceOf(mainshock, pool)
        if (seq.size < 3) return null
        val t0 = mainshock.timeMs
        val hoursTotal = ((now - t0) / 3600_000.0).coerceIn(1.0, 168.0)
        val bins = 12
        val binHours = hoursTotal / bins
        val counts = IntArray(bins)
        seq.forEach {
            val h = (it.timeMs - t0) / 3600_000.0
            if (h in 0.0..hoursTotal) {
                val idx = (h / binHours).toInt().coerceIn(0, bins - 1)
                counts[idx]++
            }
        }
        val observed = (0 until bins).map { (it + 0.5) * binHours to counts[it] }
        val c = 0.05 * 24.0 // 小时
        var bestP = 1.1
        var bestK = 0.0
        var bestErr = Double.MAX_VALUE
        var p = 0.6
        while (p <= 1.61) {
            // p 固定时 K 有闭式最小二乘解
            var num = 0.0
            var den = 0.0
            observed.forEach { (t, n) ->
                val x = 1.0 / (t + c).pow(p)
                num += x * n
                den += x * x
            }
            val k = if (den > 0) num / den else 0.0
            var err = 0.0
            observed.forEach { (t, n) ->
                val pred = k / (t + c).pow(p)
                err += (pred - n) * (pred - n)
            }
            if (err < bestErr) {
                bestErr = err; bestP = p; bestK = k
            }
            p += 0.05
        }
        val predicted = (0 until 48).map {
            val t = 1.0 + it * 6.0
            AftershockPoint(t, bestK / (t + c).pow(bestP))
        }
        fun integrate(fromH: Double, toH: Double): Double {
            if (bestP == 1.0) return bestK * ln((toH + c) / (fromH + c))
            return bestK / (1 - bestP) * ((toH + c).pow(1 - bestP) - (fromH + c).pow(1 - bestP))
        }
        val elapsed = ((now - t0) / 3600_000.0).coerceAtLeast(0.0)
        return AftershockForecast(
            mainshock = mainshock,
            sequence = seq,
            p = bestP,
            k = bestK,
            observed = observed,
            predicted = predicted,
            expected24h = integrate(elapsed, elapsed + 24.0).coerceAtLeast(0.0),
            expected7d = integrate(elapsed, elapsed + 168.0).coerceAtLeast(0.0)
        )
    }
}

// ------------------------------------------------------------------ 活动指数

data class ActivityComponent(val name: String, val score: Double, val detail: String)

data class ActivityIndex(val total: Double, val level: String, val components: List<ActivityComponent>)

object ActivityIndexer {

    fun compute(pool: List<Quake>, now: Long = System.currentTimeMillis()): ActivityIndex {
        if (pool.isEmpty()) {
            return ActivityIndex(0.0, "无数据", emptyList())
        }
        val dayMs = 24L * 3600_000
        val last24 = pool.filter { it.timeMs >= now - dayMs }
        val prev6 = pool.filter { it.timeMs in (now - 7 * dayMs)..(now - dayMs) }
        val dailyMean = prev6.size / 6.0

        val components = ArrayList<ActivityComponent>()

        // 1. 日频次相对异常
        val rateScore = when {
            dailyMean < 1.0 && last24.size >= 3 -> 70.0
            dailyMean < 1.0 -> 30.0
            else -> ((last24.size / dailyMean) * 25.0).coerceIn(0.0, 100.0)
        }
        components += ActivityComponent(
            "24 小时频次",
            rateScore,
            "近 24 h ${last24.size} 次 / 周均 ${"%.1f".format(dailyMean)} 次"
        )

        // 2. 最大震级
        val maxMag = pool.maxOf { it.mag }
        val magScore = ((maxMag - 2.0) / 5.0 * 100.0).coerceIn(0.0, 100.0)
        components += ActivityComponent("最大震级", magScore, "M${"%.1f".format(maxMag)}")

        // 3. b 值（偏低意味着应力水平相对高）
        val mags = pool.map { it.mag }
        val mc = SeismicStats.estimateMc(mags)
        val b = SeismicStats.bValue(mags, mc)
        val bScore = if (b == null) 40.0 else (((1.1 - b) / 0.6) * 100.0).coerceIn(0.0, 100.0)
        components += ActivityComponent("b 值", bScore, if (b == null) "样本不足" else "b = ${"%.2f".format(b)}")

        // 4. 浅源比例
        val shallow = pool.count { it.depthKm <= 20.0 } / pool.size.toDouble()
        components += ActivityComponent("浅源占比", (shallow * 100.0), "≤20 km 占 ${"%.0f".format(shallow * 100)}%")

        // 5. 空间聚集度：以最强事件为中心 100 km 内事件占比
        val strongest = pool.maxByOrNull { it.mag }!!
        val near = pool.count { Geo.distanceKm(strongest.lat, strongest.lon, it.lat, it.lon) <= 100.0 }
        val cluster = (near / pool.size.toDouble() * 100.0)
        components += ActivityComponent("聚集度", cluster, "最强事件 100 km 内 $near 次")

        val weights = doubleArrayOf(0.30, 0.25, 0.20, 0.10, 0.15)
        var total = 0.0
        components.forEachIndexed { i, c -> total += c.score * weights[i] }
        total = total.coerceIn(0.0, 100.0)

        val level = when {
            total < 25 -> "平静"
            total < 45 -> "偏低"
            total < 65 -> "正常"
            total < 80 -> "偏高"
            else -> "显著"
        }
        return ActivityIndex(total, level, components)
    }
}