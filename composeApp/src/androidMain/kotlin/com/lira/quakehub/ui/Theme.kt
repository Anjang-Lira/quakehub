package com.lira.quakehub.ui

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 语义色板。全部字段都由 Material 3 的 ColorScheme 映射而来（动态取色优先），
 * 因此界面配色严格跟随 Material You，而不是另一套自定义配色。
 */
data class Palette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHigher: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val accentSoft: Color,
    val amber: Color,
    val red: Color,
    val green: Color,
    val chartGrid: Color,
    val isDark: Boolean,
    /** 沉底槽：用「凹下去的填充」代替 1 dp 分隔线，层级靠色阶而不是描边 */
    val sunken: Color = background,
    /** 浮层边缘：只在真正的浮动卡片上用一档极弱的描边，其余一律靠阴影 */
    val edge: Color = line,
    /** M3 chip：选中态 = secondary-container，未选中 = 透明底 + outline 描边 */
    val chipBg: Color = accentSoft,
    val onChip: Color = text,
    val outlineC: Color = lineStrong,
    val mapOcean: Color = background,
    val mapLand: Color = surfaceHigher,
    val mapCoast: Color = lineStrong,
    val mapBorder: Color = line,
    val mapGrid: Color = chartGrid
)

// M3 种子色（青绿，贴近地震监测的冷静气质）；动态取色不可用时使用
private const val SEED_PRIMARY_DARK = 0xFF4DD9D2
private const val ON_PRIMARY_DARK = 0xFF003734
private const val PRIMARY_CONTAINER_DARK = 0xFF00504D
private const val ON_PRIMARY_CONTAINER_DARK = 0xFF70F6EF

private val FallbackDark: ColorScheme = darkColorScheme(
    primary = Color(SEED_PRIMARY_DARK),
    onPrimary = Color(ON_PRIMARY_DARK),
    primaryContainer = Color(PRIMARY_CONTAINER_DARK),
    onPrimaryContainer = Color(ON_PRIMARY_CONTAINER_DARK),
    secondary = Color(0xFFB0CCC8),
    onSecondary = Color(0xFF1B3532),
    secondaryContainer = Color(0xFF324B48),
    onSecondaryContainer = Color(0xFFCCE8E4),
    tertiary = Color(0xFFE9C071),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF59440C),
    onTertiaryContainer = Color(0xFFFFDF9B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1513),
    onBackground = Color(0xFFDDE4E1),
    surface = Color(0xFF0E1513),
    onSurface = Color(0xFFDDE4E1),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C6),
    outline = Color(0xFF889390),
    outlineVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color(0xFF090F0E),
    surfaceContainerLow = Color(0xFF161D1B),
    surfaceContainer = Color(0xFF1A211F),
    surfaceContainerHigh = Color(0xFF242B29),
    surfaceContainerHighest = Color(0xFF2F3634),
    inverseSurface = Color(0xFFDDE4E1),
    inverseOnSurface = Color(0xFF2B3230),
    inversePrimary = Color(0xFF006A66)
)

private val FallbackLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF006A66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9CF1E9),
    onPrimaryContainer = Color(0xFF00201F),
    secondary = Color(0xFF4A6360),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E4),
    onSecondaryContainer = Color(0xFF051F1D),
    tertiary = Color(0xFF7C5800),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF9B),
    onTertiaryContainer = Color(0xFF271900),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4FBF8),
    onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF4FBF8),
    onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E2),
    onSurfaceVariant = Color(0xFF3F4947),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF5F2),
    surfaceContainer = Color(0xFFE8EFEC),
    surfaceContainerHigh = Color(0xFFE3EAE7),
    surfaceContainerHighest = Color(0xFFDDE4E1),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EF),
    inversePrimary = Color(0xFF4DD9D2)
)

/** 把 Material 3 的 token 映射成界面使用的语义色板。 */
private fun paletteOf(cs: ColorScheme, pureBlack: Boolean): Palette {
    val bg = if (pureBlack) Color(0xFF000000) else cs.surface
    val lowest = if (pureBlack) Color(0xFF07090A) else cs.surfaceContainerLowest
    val low = if (pureBlack) Color(0xFF0B0E10) else cs.surfaceContainerLow
    val cont = if (pureBlack) Color(0xFF121618) else cs.surfaceContainer
    val contHigh = if (pureBlack) Color(0xFF181D20) else cs.surfaceContainerHigh
    val contHighest = if (pureBlack) Color(0xFF1F2529) else cs.surfaceContainerHighest
    // 陆地与海洋必须分得开，否则 M3 底图会糊成一片
    val light = cs.surface.luminance() > 0.5f
    // 浅色：陆地压深到中灰，海洋留白再掺一点冷色，海岸线立刻立起来
    val land = if (light) lerp(contHighest, cs.onSurface, 0.20f)
    else lerp(contHigh, cs.onSurface, 0.11f)
    val ocean = if (light) lerp(cs.surfaceContainerLowest, cs.outlineVariant, 0.38f)
    else lowest
    return Palette(
        background = bg,
        surface = cont,
        surfaceHigh = contHigh,
        surfaceHigher = contHighest,
        // 线条退到「几乎看不见」，层级交给 surface / surfaceHigh / surfaceHigher 三档填充与留白
        line = cs.outlineVariant.copy(alpha = if (light) 0.42f else 0.26f),
        lineStrong = cs.outline.copy(alpha = if (light) 0.75f else 0.62f),
        text = cs.onSurface,
        textDim = cs.onSurfaceVariant,
        accent = cs.primary,
        accentSoft = cs.primaryContainer,
        amber = cs.tertiary,
        red = cs.error,
        green = cs.secondary,
        chartGrid = cs.outlineVariant.copy(alpha = 0.45f),
        isDark = cs.surface.luminance() < 0.5f,
        sunken = low,
        chipBg = cs.secondaryContainer,
        onChip = cs.onSecondaryContainer,
        outlineC = cs.outline,
        edge = cs.outlineVariant.copy(alpha = if (light) 0.26f else 0.16f),
        mapOcean = ocean,
        mapLand = land,
        mapCoast = if (light) cs.outline.copy(alpha = 0.9f) else cs.outline.copy(alpha = 0.8f),
        mapBorder = if (light) cs.outline.copy(alpha = 0.42f) else cs.outlineVariant.copy(alpha = 0.65f),
        mapGrid = cs.outlineVariant.copy(alpha = 0.45f)
    )
}

private val FallbackPaletteDark = paletteOf(FallbackDark, false)

val LocalPalette = staticCompositionLocalOf { FallbackPaletteDark }

/** 激进 MD3：药丸 chip、更大圆角、更厚的容器色阶 */
val LocalMd3Bold = staticCompositionLocalOf { false }

object QType {
    val numeric = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 14.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.Medium
    )
    val numericBig = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 30.sp,
        letterSpacing = (-1).sp,
        fontWeight = FontWeight.Bold
    )
    val numericSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        letterSpacing = 0.sp
    )
    val label = TextStyle(
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        fontWeight = FontWeight.Medium
    )
    val monoLabel = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp
    )
}

/**
 * Material 3 标准字阶（2024 baseline type scale，单位 sp / 行高 sp）：
 * display 57/64 · headline 32/40 · title-large 22/28 · title-medium 16/24 · title-small 14/20
 * body-large 16/24 · body-medium 14/20 · body-small 12/16 · label-large 14/20 · label-medium 12/16 · label-small 11/16
 * 不自己发明字号，全部照抄 token。
 */
private val AppTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = 0.sp),
        headlineLarge = base.headlineLarge.copy(fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = 0.sp),
        headlineMedium = base.headlineMedium.copy(fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = base.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp),
        titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp, fontWeight = FontWeight.Medium),
        titleSmall = base.titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp, fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Medium)
    )
}

/** Material 3 标准形状：extraSmall 4 / small 8 / medium 12 / large 16 / extraLarge 28 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** 动态取色：Android 12+ 用系统壁纸色，更低版本回落到 M3 种子色。 */
@Composable
fun currentColorScheme(mode: String): ColorScheme {
    val context = LocalContext.current
    val wantDark = mode != "light"
    val dynamic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            if (wantDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }.getOrNull()
    } else null
    return dynamic ?: if (wantDark) FallbackDark else FallbackLight
}

@Composable
fun QuakeHubTheme(mode: String = "dark", bold: Boolean = false, content: @Composable () -> Unit) {
    val scheme = currentColorScheme(mode)
    val p = paletteOf(scheme, pureBlack = mode == "black")
    CompositionLocalProvider(LocalPalette provides p, LocalMd3Bold provides bold) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/**
 * 震级配色方案。全部取自公开的台网/机构标准配色，不再自造：
 * - JMA_MAG：气象厅震度九色阶，按震级近似映射
 * - USGS_MAG：USGS 地震地图的震级点色阶
 * - EMSC_MAG：欧洲-地中海台网惯用的蓝绿黄橙红
 * - MONO：单色灰阶，弱化震级、只看位置时用
 */
enum class MagScheme(val id: String, val label: String) {
    JMA_MAG("jma_mag", "JMA 震度"),
    USGS_MAG("usgs_mag", "USGS 震级"),
    EMSC_MAG("emsc_mag", "EMSC 台网"),
    MONO("mono", "单色")
}

object SeismoPalette {

    var scheme by mutableStateOf(MagScheme.JMA_MAG)

    fun mag(mag: Double): Color = when (scheme) {
        MagScheme.JMA_MAG -> when {
            mag < 3.0 -> Color(0xFF78909C)
            mag < 4.0 -> Color(0xFF00AAFF)   // 震度2 蓝
            mag < 5.0 -> Color(0xFFFFE600)   // 震度5弱 黄
            mag < 6.0 -> Color(0xFFFF9900)   // 震度5强 橙
            mag < 7.0 -> Color(0xFFFF2800)   // 震度6弱 红
            else -> Color(0xFFA50021)        // 震度6强以上 深红
        }
        MagScheme.USGS_MAG -> when {
            mag < 1.0 -> Color(0xFFB0BEC5)
            mag < 2.0 -> Color(0xFF78909C)
            mag < 3.0 -> Color(0xFF4A90D9)
            mag < 4.0 -> Color(0xFF3FBF6F)
            mag < 5.0 -> Color(0xFFF2C200)
            mag < 6.0 -> Color(0xFFF28C00)
            mag < 7.0 -> Color(0xFFE8380D)
            else -> Color(0xFFB3006B)
        }
        MagScheme.EMSC_MAG -> when {
            mag < 2.0 -> Color(0xFF90A4AE)
            mag < 3.0 -> Color(0xFF4DA6FF)
            mag < 4.0 -> Color(0xFF35C46A)
            mag < 5.0 -> Color(0xFFF5D547)
            mag < 6.0 -> Color(0xFFF08A24)
            mag < 7.0 -> Color(0xFFD93025)
            else -> Color(0xFF8E24AA)
        }
        MagScheme.MONO -> when {
            mag < 3.0 -> Color(0xFF5F6B73)
            mag < 5.0 -> Color(0xFF7D8A93)
            mag < 7.0 -> Color(0xFFA3AEB6)
            else -> Color(0xFFCFD8DC)
        }
    }
}

fun magColor(mag: Double): Color = SeismoPalette.mag(mag)

fun magLabel(mag: Double): String = String.format(java.util.Locale.US, "%.1f", mag)