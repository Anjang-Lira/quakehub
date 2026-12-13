package com.lira.quakehub.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.lira.quakehub.AppGraph
import com.lira.quakehub.data.Quake
import com.lira.quakehub.notify.Notify
import com.lira.quakehub.util.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 后台挂机：前台服务里自己跑一条轮询循环。
 *
 * - 与前台共用 AppGraph 的仓库，不会开第二份数据库
 * - 每轮 refresh() 后比较最新事件 uid，命中阈值就发系统通知
 * - 常驻通知里始终显示「挂机中 + 最新一条」，点开回到主界面
 */
class QuakeWatchService : Service() {

    companion object {
        const val ACTION_START = "com.lira.quakehub.WATCH_START"
        const val ACTION_STOP = "com.lira.quakehub.WATCH_STOP"

        fun start(ctx: Context) {
            val i = Intent(ctx, QuakeWatchService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }

        fun stop(ctx: Context) {
            // 直接停服务，避免在后台调用 startService 触发 O+ 的后台启动限制
            runCatching { ctx.stopService(Intent(ctx, QuakeWatchService::class.java)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var lastUid: String? = null
    private var lastText: String = "正在连接数据源…"
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notify.ensureChannels(this)
        runCatching {
            startForeground(Notify.ID_SERVICE, Notify.service(this, "震枢 · 后台挂机", lastText))
        }
        // 挂机期间保持 CPU 可唤醒（屏幕熄灭时轮询不被压死）
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QuakeHub:watch")?.apply {
                setReferenceCounted(false)
                acquire(6 * 3600_000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) loop = scope.launch { runLoop() }
        return START_STICKY
    }

    private suspend fun runLoop() {
        val repo = AppGraph.get(this).repository
        // 首轮只对齐基线，不为「已经发生的事」推送
        var baselineDone = false
        while (scope.isActive) {
            val cfg = repo.settings.state.value
            val ok = runCatching { repo.refresh() }.isSuccess
            val snap = repo.snapshot.value
            val latest: Quake? = snap.quakes.maxByOrNull { it.timeMs }

            if (latest != null) {
                if (!baselineDone) {
                    lastUid = latest.uid
                    baselineDone = true
                } else if (latest.uid != lastUid) {
                    lastUid = latest.uid
                    val dist = latest.distanceTo(cfg.homeLat, cfg.homeLon)
                    val hit = latest.mag >= cfg.watchMinMag
                    if (hit && cfg.watchNotify && Notify.canPost(this)) {
                        Notify.quake(this, latest, dist)
                    }
                }
                lastText = buildString {
                    append("最新 M${Fmt.num(latest.mag, 1)} · ")
                    append(latest.place)
                    append(" · ")
                    append(Fmt.time(latest.timeMs))
                    if (!ok) append(" · 本轮拉取失败")
                }
            } else {
                lastText = if (ok) "暂无事件 · 每 ${cfg.refreshSec}s 拉取" else "数据源暂时不可达，稍后重试"
            }

            runCatching {
                val nm = getSystemService(android.app.NotificationManager::class.java)
                nm?.notify(
                    Notify.ID_SERVICE,
                    Notify.service(this, "震枢 · 后台挂机中", lastText)
                )
            }

            // 设置里关掉挂机就自己退出
            if (!repo.settings.state.value.backgroundWatch) {
                stopSelf()
                return
            }
            val sec = repo.settings.state.value.refreshSec.coerceIn(30, 600)
            delay(sec * 1000L)
        }
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        runCatching { wakeLock?.release() }
        wakeLock = null
        super.onDestroy()
    }
}