package com.lira.quakehub.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lira.quakehub.AppContainer
import kotlinx.coroutines.delay

@Composable
fun rememberNow(periodMs: Long = 1000L): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(periodMs)
        }
    }
    return now
}

/** 每帧回调统计出的实时帧率，只在开发者模式里显示 */
@Composable
fun rememberFps(): Int {
    var fps by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        var frames = 0
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                if (last == 0L) last = t
                frames++
                if (t - last >= 1_000_000_000L) {
                    fps = frames
                    frames = 0
                    last = t
                }
            }
        }
    }
    return fps
}

@Composable
fun QuakeHubApp(container: AppContainer) {
    val settings by container.repository.settings.state.collectAsState()
    val snapshot by container.repository.snapshot.collectAsState()

    LaunchedEffect(Unit) { container.repository.start() }

    // 震级配色方案跟随设置
    LaunchedEffect(settings.magScheme) {
        SeismoPalette.scheme = MagScheme.entries.firstOrNull { it.id == settings.magScheme }
            ?: MagScheme.JMA_MAG
    }

    QuakeHubTheme(settings.themeMode, settings.md3Bold) {
        MapShell(container = container, snapshot = snapshot, settings = settings)
    }
}

@Composable
fun BrandMark(size: Int = 26) {
    val p = LocalPalette.current
    Canvas(Modifier.size(size.dp)) {
        val s = this.size.minDimension / 24f
        drawRoundRect(
            color = p.surfaceHigher,
            cornerRadius = CornerRadius(4f * s),
            size = this.size
        )
        val path = Path().apply {
            moveTo(3f * s, 12 * s)
            lineTo(7f * s, 12 * s)
            lineTo(9f * s, 7 * s)
            lineTo(12f * s, 18 * s)
            lineTo(15f * s, 4.5f * s)
            lineTo(17f * s, 16 * s)
            lineTo(19f * s, 12 * s)
            lineTo(21f * s, 12 * s)
        }
        drawPath(path, p.amber, style = Stroke(1.8f * s, cap = StrokeCap.Round))
        drawCircle(p.accent, 1.4f * s, Offset(20.5f * s, 5.5f * s))
    }
}