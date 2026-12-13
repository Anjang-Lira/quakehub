package com.lira.quakehub

import android.content.Context

/**
 * 进程内单例容器：Activity 与后台挂机服务共用同一套仓库 / 数据库 / 提示音，
 * 避免前台与 Service 各自开一个 SQLite 与轮询循环。
 */
object AppGraph {

    @Volatile
    private var instance: AppContainer? = null

    fun get(context: Context): AppContainer {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: AppContainer(context.applicationContext).also { instance = it }
        }
    }

    fun peek(): AppContainer? = instance
}
