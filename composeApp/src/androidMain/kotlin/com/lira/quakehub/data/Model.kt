package com.lira.quakehub.data

import kotlinx.serialization.Serializable

/** 可信数据源。顺序即交叉校验时的优先级：本地权威台网优先。 */
enum class FeedSource(
    val id: String,
    val label: String,
    val short: String,
    val homepage: String,
    val zoneOffsetHours: Int,
    val note: String
) {
    CENC("cenc", "中国地震台网", "CENC", "https://news.ceic.ac.cn/", 8, "中国及邻区正式测定"),
    JMA("jma", "日本气象厅", "JMA", "https://www.jma.go.jp/bosai/quake/", 9, "日本及周边震度速报"),
    USGS("usgs", "美国地质调查局", "USGS", "https://earthquake.usgs.gov/", 0, "全球自动测定"),
    EMSC("emsc", "欧洲地中海地震中心", "EMSC", "https://www.emsc-csem.org/", 0, "欧洲与全球实时"),
    GFZ("gfz", "德国地学中心", "GFZ", "https://geofon.gfz-potsdam.de/", 0, "GEOFON 台网"),
    /** 气象厅官方 XML 速报（data.jma.go.jp），不经第三方镜像 */
    JMA2("jma2", "气象厅直连", "JMA2", "https://www.data.jma.go.jp/", 9, "官方 XML 速报，国内可直连"),
    /** 新西兰 GeoNet，覆盖太平洋板块南段 */
    GEONET("geonet", "GeoNet 新西兰", "GEO", "https://www.geonet.org.nz/", 12, "新西兰台网实时"),

    /** 实验性：GlobalQuake 的自动解算结果，非官方台网发布，仅供对照参考 */
    GQ("gq", "GlobalQuake", "GQ", "https://globalquake.net/", 0, "实验性自动解算，仅供参考");

    companion object {
        fun fromId(id: String?): FeedSource = entries.firstOrNull { it.id == id } ?: USGS
    }
}

@Serializable
data class Contribution(
    val source: String,
    val mag: Double,
    val depthKm: Double,
    val id: String,
    val status: String = "reviewed"
)

/**
 * 一次地震事件。同一事件会被多个源报道，合并为一条，contributors 保留各源测定值用于交叉核验。
 */
data class Quake(
    val uid: String,
    val timeMs: Long,
    val updatedMs: Long = timeMs,
    val lat: Double,
    val lon: Double,
    val depthKm: Double,
    val mag: Double,
    val magType: String = "M",
    val place: String,
    val status: String = "reviewed",
    val url: String? = null,
    val intensity: Double? = null,
    /** 日本气象厅最大震度原文，如 "5+"、"6-"；只有 JMA 源会给。 */
    val shindo: String? = null,
    val contributors: List<Contribution> = emptyList(),
    val firstSeenMs: Long = timeMs
) {
    val primarySource: FeedSource
        get() = FeedSource.fromId(contributors.minByOrNull { it.source.priority() }?.source)

    private fun String.priority(): Int =
        when (this) {
            FeedSource.CENC.id -> 0
            FeedSource.JMA.id, FeedSource.JMA2.id -> 1
            FeedSource.USGS.id -> 2
            FeedSource.EMSC.id -> 3
            else -> 4
        }

    val sourceCount: Int get() = contributors.size

    /** 释放能量（焦耳），Gutenberg-Richter 经验式 */
    val energyJoules: Double get() = Math.pow(10.0, 1.5 * mag + 4.8)

    fun distanceTo(lat0: Double?, lon0: Double?): Double? {
        if (lat0 == null || lon0 == null) return null
        return com.lira.quakehub.util.Geo.distanceKm(lat0, lon0, lat, lon)
    }
}

data class SourceStatus(
    val source: FeedSource,
    val ok: Boolean,
    val count: Int = 0,
    val latencyMs: Long = 0,
    val error: String? = null,
    val fetchedAtMs: Long = 0
)

data class FeedSnapshot(
    val quakes: List<Quake> = emptyList(),
    val statuses: List<SourceStatus> = emptyList(),
    val loading: Boolean = false,
    val lastSuccessMs: Long = 0,
    val lastAttemptMs: Long = 0,
    /** 上一次 refresh 的总耗时（ms），开发者面板用 */
    val lastDurationMs: Long = 0,
    val error: String? = null
) {
    val liveSources: Int get() = statuses.count { it.ok }
    val totalSources: Int get() = statuses.size
}