package com.lira.quakehub

import android.content.Context
import com.lira.quakehub.data.QuakeRepository
import com.lira.quakehub.util.Alerts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * 应用级容器：持有仓库、数据库与协程作用域。
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: QuakeRepository = QuakeRepository(appContext, scope)

    /** 全局提示音 / TTS：搜索器与开发者面板共用一套引擎 */
    val alerts: Alerts = Alerts(appContext)

    fun shutdown() {
        repository.stop()
        alerts.release()
        scope.cancel()
    }
}