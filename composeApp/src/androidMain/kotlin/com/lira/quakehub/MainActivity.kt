package com.lira.quakehub

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.lira.quakehub.notify.Notify
import com.lira.quakehub.service.QuakeWatchService
import com.lira.quakehub.ui.QuakeHubApp
import com.lira.quakehub.ui.beta.BetaApp

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 与后台挂机服务共用同一个容器，避免两份数据库 / 两条轮询
        container = AppGraph.get(this)

        val s = container.repository.settings.state.value
        if (s.backgroundWatch) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notify.canPost(this)) {
                notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            QuakeWatchService.start(this)
        }

        setContent {
            // beta 渠道走另一套工作台 UI，正式版保持原样
            if (BuildConfig.FLAVOR == "beta") BetaApp(container) else QuakeHubApp(container)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 挂机开着时容器要留给服务用，不能在这里释放
        if (isFinishing && !container.repository.settings.state.value.backgroundWatch) {
            container.shutdown()
        }
    }
}