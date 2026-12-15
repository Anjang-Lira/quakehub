package com.lira.quakehub.ui.beta

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.lira.quakehub.AppContainer
import com.lira.quakehub.ui.MagScheme
import com.lira.quakehub.ui.QuakeHubTheme
import com.lira.quakehub.ui.SeismoPalette
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

@Composable
fun BetaApp(container: AppContainer) {
    val settings by container.repository.settings.state.collectAsState()
    val snapshot by container.repository.snapshot.collectAsState()
    LaunchedEffect(Unit) { container.repository.start() }
    LaunchedEffect(settings.magScheme) {
        SeismoPalette.scheme = MagScheme.entries.firstOrNull { it.id == settings.magScheme } ?: MagScheme.JMA_MAG
    }
    QuakeHubTheme(settings.themeMode, settings.md3Bold) {
        val base = LocalDensity.current
        val scale = settings.uiScale.coerceIn(0.85f, 2.0f)
        CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
            BetaShell(container, snapshot, settings)
        }
    }
}
