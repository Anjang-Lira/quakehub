package com.lira.quakehub.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.lira.quakehub.MainActivity
import com.lira.quakehub.R
import com.lira.quakehub.data.Quake
import com.lira.quakehub.util.Fmt

/**
 * 系统通知：常驻服务通道（低打扰）+ 地震速报通道（高优先级，可响铃震动）。
 */
object Notify {

    const val CH_SERVICE = "watch_service"
    const val CH_QUAKE = "quake_alert"
    const val CH_WEATHER = "weather_alert"

    const val ID_SERVICE = 1001
    private const val ID_QUAKE = 2001
    private const val ID_WEATHER = 3001

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return

        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "后台挂机", NotificationManager.IMPORTANCE_LOW).apply {
                description = "常驻通知：显示挂机状态与最新震情"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_QUAKE, "地震速报", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "新事件到达时推送，可响铃与震动"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 240, 140, 240)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_WEATHER, "气象预警", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "中国气象局预警与警报"
            }
        )
    }

    private fun openApp(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            ctx, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 常驻通知：不是可清理的提醒，只报告状态 */
    fun service(ctx: Context, title: String, text: String, stopAction: Boolean = true): Notification {
        val b = NotificationCompat.Builder(ctx, CH_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_quake)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(ctx))
        if (stopAction) {
            val stop = PendingIntent.getService(
                ctx, 1,
                Intent(ctx, com.lira.quakehub.service.QuakeWatchService::class.java)
                    .setAction(com.lira.quakehub.service.QuakeWatchService.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            b.addAction(0, "停止挂机", stop)
        }
        return b.build()
    }

    /** 地震速报：标题是震级 + 地名，正文给深度 / 时刻 / 距离 */
    fun quake(ctx: Context, q: Quake, distKm: Double?, replayLabel: Boolean = false) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val title = "M${Fmt.num(q.mag, 1)} · ${q.place}"
        val body = buildString {
            append("深 ${Fmt.num(q.depthKm, 0)} km · ${Fmt.time(q.timeMs)}")
            distKm?.let { append(" · 距你 ${Fmt.num(it, 0)} km") }
            q.shindo?.let { append(" · 震度$it") }
        }
        val n = NotificationCompat.Builder(ctx, CH_QUAKE)
            .setSmallIcon(R.drawable.ic_stat_quake)
            .setContentTitle(if (replayLabel) "回放速报 · $title" else title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setWhen(q.timeMs)
            .setShowWhen(true)
            .setContentIntent(openApp(ctx))
            .build()
        runCatching { nm.notify(ID_QUAKE, n) }
    }

    fun weather(ctx: Context, title: String, text: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val n = NotificationCompat.Builder(ctx, CH_WEATHER)
            .setSmallIcon(R.drawable.ic_stat_quake)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        runCatching { nm.notify(ID_WEATHER, n) }
    }

    fun canPost(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return ctx.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: true
        }
        return ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}