package com.lira.quakehub.analysis

import com.lira.quakehub.data.Quake
import com.lira.quakehub.util.Geo
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * β 渠道用的「更专业一点」的走时与衰减。
 *
 * 正式版为了不吓人只给均匀速度近似（Vp 6.1 / Vs 3.5）。这里再给一版分层：
 * 地壳 30 km 用 Vp 6.1 / Vs 3.5，之下按上地幔 Vp 8.1 / Vs 4.6 走，
 * 远震再加 Lg 与 Rayleigh 面波（3.6 / 3.5 km/s）。
 * 依然是解析近似，不是走时表，但量级对了，和台网报的 S−P 差不到几秒。
 */
object LayeredTravel {

    data class Times(
        val pSec: Double,
        val sSec: Double,
        val lgSec: Double,
        val rayleighSec: Double,
        val branch: String
    ) {
        val spSec: Double get() = sSec - pSec
    }

    private const val VP_CRUST = 6.1
    private const val VS_CRUST = 3.5
    private const val VP_MANTLE = 8.1
    private const val VS_MANTLE = 4.6
    private const val VP_SURFACE = 3.6
    private const val VS_SURFACE = 3.5

    fun compute(depthKm: Double, epicentralKm: Double): Times {
        val h = Geo.hypocentral(max(depthKm, 1.0), max(epicentralKm, 0.0))
        val crust = if (h <= 30.0) h else 30.0
        val mantle = (h - crust).coerceAtLeast(0.0)
        val tp = crust / VP_CRUST + mantle / VP_MANTLE
        val ts = crust / VS_CRUST + mantle / VS_MANTLE
        val lg = if (epicentralKm > 150.0) epicentralKm / VP_SURFACE else Double.NaN
        val lr = if (epicentralKm > 150.0) epicentralKm / VS_SURFACE else Double.NaN
        return Times(tp, ts, lg, lr, if (mantle > 0.0) "分层·壳+幔" else "分层·壳内")
    }
}

/**
 * 三套衰减关系。最大区别在近场与大震级时的斜率，换模型就能看出各家台网
 * 「推定震度」为什么差半档。
 */
enum class AttenModel(val id: String, val label: String, val note: String) {
    JMA("jma", "福岛·田中", "日本气象厅常用，近场偏保守"),
    CN("cn", "中国东部", "I = 5.019+1.446M−3.909lg(R+25)"),
    SIMPLE("simple", "简易对数", "log PGA = 0.5M−2lg(R+10)+2.2");

    companion object {
        fun of(id: String?): AttenModel = entries.firstOrNull { it.id == id } ?: JMA
    }
}

object AttenPro {

    fun pgaGal(model: AttenModel, mag: Double, hypocentralKm: Double): Double {
        val m = max(mag, 2.5)
        val r = max(hypocentralKm, 3.0)
        return when (model) {
            AttenModel.JMA -> Shaking.pgaGal(mag, hypocentralKm)
            AttenModel.CN -> {
                // 由烈度反推 PGA：I ≈ 0.92 + 1.63M − 3.49lg(R+25)；PGA ≈ 10^((I−2.68)/1.72)
                val i = 0.92 + 1.63 * m - 3.49 * log10(r + 25.0)
                if (i <= 1.0) 1.0 else 10.0.pow((i - 2.68) / 1.72)
            }
            AttenModel.SIMPLE -> 10.0.pow(0.5 * m - 2.0 * log10(r + 10.0) + 2.2)
        }
    }

    /** 中国烈度（简化：6 度≈50 gal，翻倍进一度） */
    fun csis(pgaGal: Double): Double {
        if (pgaGal <= 3.0) return 1.0
        return (6.0 + log10(pgaGal / 50.0) / log10(2.0)).coerceIn(1.0, 12.0)
    }
}

/**
 * 统计量的补充：b 值标准误、按 G-R 外推的年最大可能震级、能量释放率与应变释放。
 */
data class ProStats(
    val bStd: Double?,
    val mmaxYear: Double?,
    val energyRateW: Double?,
    val strainRelease: Double?,
    val note: String
)

object StatsPro {

    fun of(events: List<Quake>, days: Double, b: Double?, a: Double?): ProStats {
        val n = events.size
        val bStd = if (b != null && n > 0) b / sqrt(n.toDouble()) else null
        // 一年内期望出现 1 次的震级：log10(1/days*365.25) = a - b·M
        val mmax = if (b != null && a != null && b > 0.15 && days > 0.0) {
            (a - log10(365.25 / days)) / b
        } else null
        val total = events.sumOf { it.energyJoules }
        val secs = max(days, 0.05) * 86400.0
        val rate = if (total > 0.0) total / secs else null
        val strain = if (total > 0.0) sqrt(total) else null
        val note = when {
            n < 25 -> "样本偏少，b 值仅供参考"
            bStd != null && b != null && bStd > 0.25 * b -> "b 值离散度大"
            else -> "拟合可用"
        }
        return ProStats(bStd, mmax, rate, strain, note)
    }
}