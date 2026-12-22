package com.daisuco.co.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hiệu ứng âm thanh tổng hợp trực tiếp (không cần file tài nguyên):
 * đi quân = tiếng gỗ gõ, ăn quân = tiếng trầm hơn, chiếu = chime, thắng/thua = hợp âm.
 */
object SoundFx {
    const val MOVE = 0
    const val CAPTURE = 1
    const val CHECK = 2
    const val WIN = 3
    const val LOSE = 4
    const val SELECT = 5

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val cache = HashMap<Int, ShortArray>()

    var enabled = true

    private fun tone(f: Double, ms: Int, vol: Double, decay: Double, sr: Int = 22050): ShortArray {
        val n = ms * sr / 1000
        val out = ShortArray(n)
        var i = 0
        while (i < n) {
            val t = i.toDouble() / sr
            val env = exp(-decay * t) * vol
            var v = sin(2 * PI * f * t) * env
            // Harmonic nhẹ cho giọng "gỗ"
            v += 0.3 * sin(2 * PI * f * 2.0 * t) * env
            out[i] = (v * 32767 * 0.6).toInt().toShort()
            i++
        }
        return out
    }

    private fun noise(ms: Int, vol: Double, decay: Double, sr: Int = 22050): ShortArray {
        val n = ms * sr / 1000
        val out = ShortArray(n)
        val r = Random(7)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            lp = lp * 0.7 + (r.nextDouble() * 2 - 1) * 0.3 // lọc thấp đơn giản
            out[i] = (lp * exp(-decay * t) * vol * 32767 * 0.8).toInt().toShort()
        }
        return out
    }

    private fun concat(vararg parts: ShortArray): ShortArray {
        var total = 0
        for (p in parts) total += p.size
        val out = ShortArray(total)
        var o = 0
        for (p in parts) { System.arraycopy(p, 0, out, o, p.size); o += p.size }
        return out
    }

    private fun mix(a: ShortArray, b: ShortArray): ShortArray {
        val out = ShortArray(min(a.size, b.size))
        for (i in out.indices) {
            val v = (a[i] + b[i]) / 2
            out[i] = v.toShort()
        }
        return out
    }

    private fun silence(ms: Int, sr: Int = 22050): ShortArray = ShortArray(ms * sr / 1000)

    private fun build(id: Int): ShortArray = when (id) {
        MOVE -> mix(tone(190.0, 70, 0.9, 55.0), noise(70, 0.8, 90.0))
        CAPTURE -> mix(tone(120.0, 110, 1.0, 38.0), noise(110, 1.0, 60.0))
        SELECT -> mix(tone(320.0, 45, 0.5, 80.0), noise(45, 0.4, 120.0))
        CHECK -> concat(tone(660.0, 90, 0.7, 18.0), tone(880.0, 130, 0.7, 16.0))
        WIN -> concat(
            tone(523.25, 120, 0.8, 12.0), tone(659.25, 120, 0.8, 12.0),
            tone(783.99, 140, 0.85, 10.0), tone(1046.5, 260, 0.9, 8.0)
        )
        LOSE -> concat(
            tone(392.0, 160, 0.8, 10.0), tone(329.63, 160, 0.8, 10.0),
            tone(261.63, 320, 0.85, 7.0)
        )
        else -> silence(50)
    }

    fun play(id: Int) {
        if (!enabled) return
        try {
            val samples = cache.getOrPut(id) { build(id) }
            val sr = 22050
            val bufSize = AudioTrack.getMinBufferSize(
                sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(samples.size * 2 + 1024)
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            // Giải phóng sau khi phát xong
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try { track.pause(); track.flush(); track.release() } catch (_: Exception) {}
            }, samples.size * 1000L / sr + 120)
        } catch (e: Throwable) {
            // Không bao giờ để âm làm ứng dụng chết
            android.util.Log.w("SoundFx", "play failed: ${e.message}")
        }
    }
}
