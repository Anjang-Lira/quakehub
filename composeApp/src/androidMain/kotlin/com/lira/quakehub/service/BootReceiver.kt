package com.lira.quakehub.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lira.quakehub.AppGraph

/** 开机 / 自更新后恢复挂机（只在用户此前开过挂机时） */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val enabled = AppGraph.get(context).repository.settings.state.value.backgroundWatch
        if (enabled) QuakeWatchService.start(context)
    }
}