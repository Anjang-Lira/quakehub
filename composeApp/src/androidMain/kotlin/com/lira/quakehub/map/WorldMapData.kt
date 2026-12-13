package com.lira.quakehub.map

import android.content.Context
import androidx.compose.ui.graphics.Path
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * 烘焙好的等距圆柱底图：世界坐标 x∈[0,2000]，y∈[0,1000]。
 * 陆地为填充路径，海岸线与国界为描边路径。
 */
class WorldMapData(
    val landPath: Path,
    val coastPath: Path,
    val borderPath: Path,
    val ringCount: Int,
    val borderCount: Int
)

object WorldMapLoader {

    const val WORLD_W = 2000f
    const val WORLD_H = 1000f

    @Volatile
    private var cache: WorldMapData? = null

    fun load(context: Context): WorldMapData =
        cache ?: synchronized(this) {
            cache ?: read(context).also { cache = it }
        }

    private fun read(context: Context): WorldMapData {
        val bytes = context.assets.open("map/world.bin").use { it.readBytes() }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(4)
        val landCount = buf.int
        val land = Path()
        val coast = Path()
        repeat(landCount) {
            readRing(buf, land, coast, close = true)
        }
        val borderCount = buf.int
        val borders = Path()
        repeat(borderCount) {
            readRing(buf, borders, null, close = false)
        }
        return WorldMapData(land, coast, borders, landCount, borderCount)
    }

    private fun readRing(buf: ByteBuffer, fill: Path, stroke: Path?, close: Boolean) {
        val n = buf.int
        var prevX = Float.NaN
        for (i in 0 until n) {
            val x = buf.float
            val y = buf.float
            val jump = !prevX.isNaN() && abs(x - prevX) > WORLD_W * 0.5f
            if (i == 0 || jump) {
                fill.moveTo(x, y)
                stroke?.moveTo(x, y)
            } else {
                fill.lineTo(x, y)
                stroke?.lineTo(x, y)
            }
            prevX = x
        }
        if (close) {
            fill.close()
            stroke?.close()
        }
    }

    /** 经纬度 → 世界坐标 */
    fun project(lat: Double, lon: Double): Pair<Float, Float> {
        val x = ((lon + 180.0) / 360.0 * WORLD_W).toFloat()
        val y = ((90.0 - lat) / 180.0 * WORLD_H).toFloat()
        return x to y
    }

    fun lonOf(worldX: Float): Double = worldX / WORLD_W * 360.0 - 180.0
    fun latOf(worldY: Float): Double = 90.0 - worldY / WORLD_H * 180.0
}

/** 少量参考城市，放大后作为定位锚点 */
data class RefCity(val name: String, val lat: Double, val lon: Double)

val REF_CITIES = listOf(
    RefCity("北京", 39.90, 116.40),
    RefCity("上海", 31.23, 121.47),
    RefCity("广州", 23.13, 113.26),
    RefCity("南宁", 22.82, 108.32),
    RefCity("成都", 30.57, 104.07),
    RefCity("乌鲁木齐", 43.83, 87.62),
    RefCity("台北", 25.03, 121.57),
    RefCity("香港", 22.32, 114.17),
    RefCity("东京", 35.68, 139.69),
    RefCity("首尔", 37.57, 126.98),
    RefCity("马尼拉", 14.60, 120.98),
    RefCity("雅加达", -6.21, 106.85),
    RefCity("新德里", 28.61, 77.21),
    RefCity("德黑兰", 35.69, 51.39),
    RefCity("伊斯坦布尔", 41.01, 28.98),
    RefCity("雅典", 37.98, 23.73),
    RefCity("莫斯科", 55.75, 37.62),
    RefCity("伦敦", 51.51, -0.13),
    RefCity("巴黎", 48.86, 2.35),
    RefCity("雷克雅未克", 64.15, -21.94),
    RefCity("纽约", 40.71, -74.01),
    RefCity("洛杉矶", 34.05, -118.24),
    RefCity("墨西哥城", 19.43, -99.13),
    RefCity("圣地亚哥", -33.45, -70.67),
    RefCity("安克雷奇", 61.22, -149.90),
    RefCity("火奴鲁鲁", 21.31, -157.86),
    RefCity("悉尼", -33.87, 151.21),
    RefCity("奥克兰", -36.85, 174.76)
)