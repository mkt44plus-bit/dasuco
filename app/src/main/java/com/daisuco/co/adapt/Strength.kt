package com.daisuco.co.adapt

/**
 * Mô hình sức mạnh máy — CHỈ 2 CẤP ĐỘ:
 *  • Tập sự  : máy tự cân chỉnh để người chơi thắng ~50%
 *  • Đại sư  : máy mạnh gần tối đa, người chơi chỉ thắng ~10–15%
 * Cả hai đều có học bám (bias) hiệu chỉnh quanh mức cơ bản.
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
    const val COUNT = 2
    const val TAP_SU = 0
    const val DAI_SU = 1

    fun diffName(diff: Int): String = if (diff == DAI_SU) "Đại sư" else "Tập sự"

    /** Mức cơ bản theo cấp (bias dịch quanh mức này) */
    fun base(diff: Int): Double = if (diff == DAI_SU) 6.5 else 1.5

    /** Tỉ lệ thắng MỤC TIÊU của người chơi (hội tụ Robbins–Monro):
     *  Tập sự 50/50 — Đại sư người chơi chỉ thắng 5–10% (chọn 8%) */
    fun targetWin(diff: Int): Double = if (diff == DAI_SU) 0.08 else 0.50

    /** Biên bias được phép dịch quanh mức cơ bản */
    fun biasRange(diff: Int): Float = if (diff == DAI_SU) 2.0f else 2.2f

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
