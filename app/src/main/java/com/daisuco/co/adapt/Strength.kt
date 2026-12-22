package com.daisuco.co.adapt

import kotlin.math.abs

/**
 * Mô hình sức mạnh máy. Mỗi độ khó có mức cơ bản; bias (từ thống kê người chơi)
 * dịch sức mạnh quanh mức đó để xác suất thắng của người chơi hội tụ về ~20%
 * (cập nhật Robbins–Monro trong Prefs.recordResult).
 */
object Strength {
    // Bảng sức mạnh s=0..9: depth, timeMs, noise (điểm cộng nhiễu), blunderProb
    private val TABLE = arrayOf(
        Params(1, 150, 150, 0.45),   // 0
        Params(2, 250, 100, 0.32),   // 1
        Params(3, 400, 70, 0.20),    // 2
        Params(4, 700, 45, 0.12),    // 3
        Params(5, 1000, 28, 0.07),   // 4
        Params(6, 1500, 16, 0.04),   // 5
        Params(7, 2200, 9, 0.02),    // 6
        Params(8, 3000, 4, 0.0),     // 7
        Params(9, 4200, 0, 0.0),     // 8
        Params(10, 5000, 0, 0.0),    // 9
    )

    class Params(val depth: Int, val timeMs: Int, val noise: Int, val blunder: Double)

    const val MAX_S = 9.0

    /** Mức cơ bản theo độ khó chọn trên UI (0..5) */
    fun base(diff: Int): Double = when (diff) {
        0 -> 1.0   // Tập sự
        1 -> 2.5   // Trung cấp
        2 -> 4.0   // Khó
        3 -> 5.5   // Chuyên gia
        4 -> 7.0   // Đại sư
        5 -> 8.5   // Thần cờ
        else -> 4.0
    }

    fun diffName(diff: Int): String = when (diff) {
        0 -> "Tập sự"; 1 -> "Trung cấp"; 2 -> "Khó"; 3 -> "Chuyên gia"; 4 -> "Đại sư"; else -> "Thần cờ"
    }

    /** Bias tối đa quanh mức cơ bản (càng cao càng khó "trượt" quá xa) */
    fun biasRange(diff: Int): Float = if (diff >= 5) 0.6f else 1.5f

    fun compute(diff: Int, bias: Float): Params {
        val clamped = base(diff) + bias.coerceIn(-biasRange(diff), biasRange(diff))
        val s = clamped.coerceIn(0.0, MAX_S)
        val i = s.toInt().coerceAtMost(TABLE.size - 2)
        val f = s - i
        val a = TABLE[i]; val b = TABLE[i + 1]
        return Params(
            depth = Math.round(a.depth + (b.depth - a.depth) * f).toInt().coerceAtLeast(1),
            timeMs = (a.timeMs + (b.timeMs - a.timeMs) * f).toInt(),
            noise = Math.round(a.noise + (b.noise - a.noise) * f).toInt(),
            blunder = a.blunder + (b.blunder - a.blunder) * f
        )
    }
}
