package com.daisuco.co.util

import android.content.Context
import android.content.SharedPreferences

/** Lưu trạng thái toàn cục: độ khó thích nghi, thống kê, cài đặt */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("dasuco", Context.MODE_PRIVATE)
    }

    // ---------- Âm thanh / gợi ý ----------
    var soundOn: Boolean
        get() = sp.getBoolean("soundOn", true)
        set(v) = sp.edit().putBoolean("soundOn", v).apply()

    // ---------- Độ khó thích nghi (để người chơi thắng ~20%) ----------
    // bias dịch "sức mạnh máy" quanh mức cơ bản của độ khó.
    // Cập nhật kiểu Robbins–Monro: thắng +0.8, thua −0.2 → hội tụ tại P(thắng)=20%.
    fun bias(game: Int, diff: Int): Float = sp.getFloat("bias_${game}_${diff}", 0f)
    fun setBias(game: Int, diff: Int, v: Float) = sp.edit().putFloat("bias_${game}_${diff}", v).apply()

    fun recordResult(game: Int, diff: Int, playerWon: Boolean?, /* null = hòa */) {
        val k = "stats_${game}_${diff}"
        val s = sp.getString(k, "0/0/0") ?: "0/0/0"
        val parts = s.split("/")
        var (w, d, l) = Triple(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        when (playerWon) {
            true -> w++
            false -> l++
            null -> d++
        }
        sp.edit().putString(k, "$w/$d/$l").apply()
        // Điều chỉnh bias theo MỤC TIÊU của từng cấp (Robbins–Monro):
        //   thắng  → bias += (1 - target);  thua → bias -= target;  hòa → nudge rất nhẹ
        val cur = bias(game, diff)
        val target = com.daisuco.co.adapt.Strength.targetWin(diff).toFloat()
        val next = when (playerWon) {
            true -> cur + (1f - target)
            false -> cur - target
            null -> cur + (target - 0.5f) * 0.2f
        }
        setBias(game, diff, next)
    }

    fun stats(game: Int, diff: Int): Triple<Int, Int, Int> {
        val s = sp.getString("stats_${game}_${diff}", "0/0/0") ?: "0/0/0"
        val p = s.split("/")
        return Triple(p[0].toInt(), p[1].toInt(), p[2].toInt())
    }

    fun statsAll(game: Int): Triple<Int, Int, Int> {
        var w = 0; var d = 0; var l = 0
        for (i in 0 until 6) {
            val t = stats(game, i)
            w += t.first; d += t.second; l += t.third
        }
        return Triple(w, d, l)
    }

    fun resetStats() {
        for (g in 0..1) for (d in 0 until 6) {
            sp.edit().putString("stats_${g}_$d", "0/0/0").putFloat("bias_${g}_$d", 0f).apply()
        }
    }

    // ---------- Sách khai triển tùy chỉnh ----------
    fun customLines(game: Int): MutableList<String> =
        (sp.getString("lines_$game", "") ?: "")
            .split("\n").filter { it.isNotBlank() }.toMutableList()

    fun setCustomLines(game: Int, lines: List<String>) =
        sp.edit().putString("lines_$game", lines.joinToString("\n")).apply()

    // ---------- Kiểm tra cập nhật ----------
    var lastUpdateCheck: Long
        get() = sp.getLong("lastUpdateCheck", 0L)
        set(v) = sp.edit().putLong("lastUpdateCheck", v).apply()
}
