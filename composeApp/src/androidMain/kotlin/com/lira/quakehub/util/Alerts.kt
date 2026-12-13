package com.lira.quakehub.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 提示音与语音播报。
 *
 * ToneGenerator 走通知流，音量普遍偏低，且会被系统音效策略压过，
 * 所以这里改成「自己合成 WAV → MediaPlayer 走 STREAM_ALARM（闹钟流）」，
 * 并在系统允许时把闹钟流音量抬到 85%。同时补上震动，保证桌面端挂机时听得到、
 * 手机端放在桌上也感觉得到。
 */
class Alerts(context: Context) {

    private val app = context.applicationContext
    private val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val main = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    private var player: MediaPlayer? = null
    private var focus: Any? = null
    private var chimeFile: File? = null
    private var tickFile: File? = null

    /** 一遍四音上行，约 1.9 s */
    private val chimeMs: Long = 1900L

    init {
        runCatching {
            tts = TextToSpeech(app) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    runCatching { tts?.language = Locale.SIMPLIFIED_CHINESE }
                    runCatching { tts?.setSpeechRate(0.95f) }
                    pending?.let { speakNow(it) }
                    pending = null
                }
            }
        }
    }

    // ---------------------------------------------------------------- 语音

    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "qh${System.currentTimeMillis()}")
        }
    }

    // ---------------------------------------------------------------- 提示音

    /**
     * 紧急提示音：EEW 风格的上行四音，重复 [repeat] 遍。
     * 走闹钟流 + 抢音频焦点 + 抬音量 + 震动。
     */
    fun alertTone(repeat: Int = 3, boost: Boolean = true, vibrate: Boolean = true) {
        runCatching {
            if (boost) raiseAlarmVolume()
            val f = chimeFile ?: buildChime().also { chimeFile = it }
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.isLooping = repeat > 1
            mp.setOnCompletionListener { done ->
                runCatching { done.release() }
                if (player === done) player = null
            }
            mp.prepare()
            mp.start()
            player?.let { runCatching { it.release() } }
            player = mp
            if (repeat > 1) {
                main.postDelayed({ runCatching { if (player === mp) mp.stop() } }, chimeMs * repeat)
            }
        }
        if (vibrate) vibrate(repeat)
    }

    /** 数据刷新时的轻提示（不震动、不抬音量） */
    fun tick() {
        runCatching {
            val f = tickFile ?: buildSingle(880.0, 0.07).also { tickFile = it }
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener { it.release() }
            mp.prepare()
            mp.start()
        }
    }

    /** 只播警音、不震动（开发者面板自检用） */
    fun testAlert(repeat: Int, boost: Boolean) = alertTone(repeat, boost, vibrate = false)

    fun stopAll() {
        main.removeCallbacksAndMessages(null)
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { tts?.stop() }
    }

    fun release() {
        stopAll()
        runCatching { tts?.shutdown() }
        tts = null
        chimeFile = null
        tickFile = null
    }

    // ---------------------------------------------------------------- 音量 / 震动

    private fun raiseAlarmVolume() {
        runCatching {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val want = (max * 0.85f).toInt().coerceAtLeast(1)
            if (cur < want) am.setStreamVolume(AudioManager.STREAM_ALARM, want, 0)
        }
        // 抢瞬时焦点：别的播放器会让一让
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
                am.requestAudioFocus(req)
                focus = req
            }
        }
    }

    private fun vibrate(repeat: Int) {
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (v == null || !v.hasVibrator()) return
            val n = repeat.coerceIn(1, 5)
            val pattern = LongArray(n * 3) { i ->
                when (i % 3) {
                    0 -> if (i == 0) 0L else 160L
                    1 -> 240L
                    else -> 200L
                }
            }
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    // ---------------------------------------------------------------- WAV 合成

    private fun buildChime(): File {
        val sr = 44100
        val notes = listOf(
            1046.5 to 0.30, // C6
            1318.5 to 0.30, // E6
            1568.0 to 0.30, // G6
            2093.0 to 0.42  // C7
        )
        val n = (sr * chimeMs / 1000L).toInt()
        val buf = ShortArray(n)
        var idx = 0
        for ((freq, dur) in notes) {
            val len = (sr * dur).toInt()
            for (i in 0 until len) {
                if (idx >= n) break
                val t = i.toDouble() / sr
                val env = min(1.0, i / (sr * 0.012)) * Math.exp(-3.2 * t / dur)
                val v = (sin(2 * PI * freq * t) * 0.72 +
                    sin(2 * PI * freq * 2 * t) * 0.20 +
                    sin(2 * PI * freq * 3 * t) * 0.08) * env
                buf[idx++] = (v * 0.92 * Short.MAX_VALUE).toInt().toShort()
            }
            idx = minOf(n, idx + (sr * 0.07).toInt())
        }
        return writeWav(buf, sr, File(app.cacheDir, "qh_chime.wav"))
    }

    private fun buildSingle(freq: Double, dur: Double): File {
        val sr = 44100
        val len = (sr * dur).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sr
            val env = min(1.0, i / (sr * 0.004)) * Math.exp(-6.0 * t / dur)
            buf[i] = (sin(2 * PI * freq * t) * env * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
        return writeWav(buf, sr, File(app.cacheDir, "qh_tick.wav"))
    }

    private fun writeWav(samples: ShortArray, sr: Int, out: File): File {
        val dataBytes = samples.size * 2
        val header = ByteArray(44)
        fun putStr(pos: Int, s: String) {
            for (i in s.indices) header[pos + i] = s[i].code.toByte()
        }
        fun putIntLE(pos: Int, v: Int) {
            header[pos] = (v and 0xFF).toByte()
            header[pos + 1] = ((v shr 8) and 0xFF).toByte()
            header[pos + 2] = ((v shr 16) and 0xFF).toByte()
            header[pos + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun putShortLE(pos: Int, v: Int) {
            header[pos] = (v and 0xFF).toByte()
            header[pos + 1] = ((v shr 8) and 0xFF).toByte()
        }
        putStr(0, "RIFF")
        putIntLE(4, 36 + dataBytes)
        putStr(8, "WAVE")
        putStr(12, "fmt ")
        putIntLE(16, 16)
        putShortLE(20, 1)          // PCM
        putShortLE(22, 1)          // mono
        putIntLE(24, sr)
        putIntLE(28, sr * 2)
        putShortLE(32, 2)
        putShortLE(34, 16)
        putStr(36, "data")
        putIntLE(40, dataBytes)

        out.outputStream().use { os ->
            os.write(header)
            val b = ByteArray(dataBytes)
            samples.forEachIndexed { i, s ->
                b[i * 2] = (s.toInt() and 0xFF).toByte()
                b[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
            }
            os.write(b)
        }
        return out
    }
}