package com.daisuco.co.engine.chess

/**
 * Đánh giá thế cờ (điểm dương = bên Trắng lợi). Dùng bảng PST kiểu
 * "simplified evaluation" của chessprogramming wiki + cấu trúc tốt cơ bản.
 */
object Eval {
    val MATERIAL = intArrayOf(0, 100, 320, 330, 500, 900, 20000)

    // PST viết theo index a1=0 (từ hàng 1 lên hàng 8) — dùng cho quân Trắng.
    // Quân Đen dùng bảng đảo hàng: table[s ^ 56]
    private val PST_P = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        5, 10, 10, -20, -20, 10, 10, 5,
        5, -5, -10, 0, 0, -10, -5, 5,
        0, 0, 0, 22, 22, 0, 0, 0,
        5, 5, 10, 27, 27, 10, 5, 5,
        10, 10, 20, 30, 30, 20, 10, 10,
        50, 50, 50, 50, 50, 50, 50, 50,
        0, 0, 0, 0, 0, 0, 0, 0
    )
    private val PST_N = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 5, 5, 0, -20, -40,
        -30, 5, 10, 15, 15, 10, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30,
        -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 10, 15, 15, 10, 0, -30,
        -40, -20, 0, 0, 0, 0, -20, -40,
        -50, -40, -30, -30, -30, -30, -40, -50
    )
    private val PST_B = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 5, 0, 0, 0, 0, 5, -10,
        -10, 10, 10, 10, 10, 10, 10, -10,
        -10, 0, 10, 10, 10, 10, 0, -10,
        -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 5, 10, 10, 5, 0, -10,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -20, -10, -10, -10, -10, -10, -10, -20
    )
    private val PST_R = intArrayOf(
        0, 0, 0, 5, 5, 0, 0, 0,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        5, 10, 10, 10, 10, 10, 10, 5,
        0, 0, 0, 0, 0, 0, 0, 0
    )
    private val PST_Q = intArrayOf(
        -20, -10, -10, -5, -5, -10, -10, -20,
        -10, 0, 5, 0, 0, 0, 0, -10,
        -10, 5, 5, 5, 5, 5, 0, -10,
        0, 0, 5, 5, 5, 5, 0, -5,
        -5, 0, 5, 5, 5, 5, 0, -5,
        -10, 0, 5, 5, 5, 5, 0, -10,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -20, -10, -10, -5, -5, -10, -10, -20
    )
    private val PST_K_MID = intArrayOf(
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -10, -20, -20, -20, -20, -20, -20, -10,
        20, 20, 0, 0, 0, 0, 20, 20,
        20, 30, 10, 0, 0, 10, 30, 20
    )
    private val PST_K_END = intArrayOf(
        -50, -40, -30, -20, -20, -30, -40, -50,
        -30, -20, -10, 0, 0, -10, -20, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -30, 0, 0, 0, 0, -30, -30,
        -50, -30, -30, -30, -30, -30, -30, -50
    )
    private val PST = arrayOf(IntArray(64), PST_P, PST_N, PST_B, PST_R, PST_Q, PST_K_MID)

    // Thưởng tốt tự do theo hàng (index 0 = hàng 1 … 7 = hàng 8)
    private val PASSED = intArrayOf(0, 5, 10, 20, 35, 60, 100, 0)
    private val FILE_PAWN = IntArray(8)
    private val FILE_PAWN_B = IntArray(8)

    /** Điểm từ góc nhìn Trắng */
    fun evalPos(p: Position): Int {
        var score = 0
        var npm = 0
        var wB = 0; var bB = 0
        val b = p.b
        for (f in 0 until 8) { FILE_PAWN[f] = 0; FILE_PAWN_B[f] = 0 }
        for (s in 0 until 64) {
            val pc = b[s]
            if (pc == 0) continue
            val t = C.typeOf(pc)
            val white = C.colorOf(pc) == C.WHITE
            if (t != C.P && t != C.K) npm += MATERIAL[t]
            when (t) {
                C.P -> { if (white) FILE_PAWN[C.file(s)]++ else FILE_PAWN_B[C.file(s)]++ }
                C.B -> if (white) wB++ else bB++
            }
        }
        val phase = kotlin.math.min(1.0, npm / 6400.0) // 1 = midgame đầy đủ quân
        var wKing = 4; var bKing = 60
        for (s in 0 until 64) {
            val pc = b[s]
            if (pc == 0) continue
            val t = C.typeOf(pc); val white = C.colorOf(pc) == C.WHITE
            val pstBase = if (t == C.K) {
                (PST_K_MID[s] * phase + PST_K_END[s] * (1 - phase)).toInt()
            } else PST[t][s]
            val v = MATERIAL[t] + pstBase
            if (white) score += v else score -= v
            when {
                white && t == C.K -> wKing = s
                !white && t == C.K -> bKing = s
            }
        }
        // Cặp tượng
        if (wB >= 2) score += 32
        if (bB >= 2) score -= 32

        // Cấu trúc tốt: đôi / cô lập / tự do
        for (f in 0 until 8) {
            if (FILE_PAWN[f] >= 2) score -= 14 * (FILE_PAWN[f] - 1)
            if (FILE_PAWN_B[f] >= 2) score += 14 * (FILE_PAWN_B[f] - 1)
            val wIsolated = FILE_PAWN[f] > 0 && (f == 0 || FILE_PAWN[f - 1] == 0) && (f == 7 || FILE_PAWN[f + 1] == 0)
            val bIsolated = FILE_PAWN_B[f] > 0 && (f == 0 || FILE_PAWN_B[f - 1] == 0) && (f == 7 || FILE_PAWN_B[f + 1] == 0)
            if (wIsolated) score -= 13
            if (bIsolated) score += 13
        }
        for (s in 0 until 64) {
            val pc = b[s]
            if (pc == 0 || C.typeOf(pc) != C.P) continue
            val white = C.colorOf(pc) == C.WHITE
            val f = C.file(s); val r = C.rank(s)
            var passed = true
            for (df in -1..1) {
                val nf = f + df
                if (nf < 0 || nf > 7) continue
                for (r2 in 0 until 8) {
                    val s2 = r2 * 8 + nf
                    val q = b[s2]
                    if (q == 0 || C.typeOf(q) != C.P) continue
                    if (white && C.colorOf(q) == C.BLACK && r2 > r) passed = false
                    if (!white && C.colorOf(q) == C.WHITE && r2 < r) passed = false
                }
            }
            if (passed) {
                if (white) score += PASSED[r] else score -= PASSED[7 - r]
            }
        }
        // Xe trên cột mở / nửa mở
        for (f in 0 until 8) {
            if (FILE_PAWN[f] == 0 && FILE_PAWN_B[f] == 0) {
                // cột hoàn toàn mở: xe nào ở đó được thưởng
                for (r in 0 until 8) {
                    val pc = b[r * 8 + f]
                    if (pc == C.wp(C.R)) score += 15
                    if (pc == C.bp(C.R)) score -= 15
                }
            } else if (FILE_PAWN[f] == 0 && FILE_PAWN_B[f] == 1) {
                for (r in 0 until 8) if (b[r * 8 + f] == C.bp(C.R)) score -= 8
            } else if (FILE_PAWN[f] == 1 && FILE_PAWN_B[f] == 0) {
                for (r in 0 until 8) if (b[r * 8 + f] == C.wp(C.R)) score += 8
            }
        }
        // Khiên tốt bảo vệ vua (midgame)
        if (phase > 0.5) {
            val k = wKing
            for (d in intArrayOf(7, 8, 9)) {
                val t = k + d
                if (t < 64 && kotlin.math.abs(C.file(t) - C.file(k)) <= 1 && b[t] == C.wp(C.P)) score += 10
            }
            val bk = bKing
            for (d in intArrayOf(-7, -8, -9)) {
                val t = bk + d
                if (t >= 0 && kotlin.math.abs(C.file(t) - C.file(bk)) <= 1 && b[t] == C.bp(C.P)) score -= 10
            }
        }
        return score
    }

    /** Điểm theo góc nhìn người đến lượt (negamax) */
    fun evalStm(p: Position): Int {
        val s = evalPos(p)
        return if (p.stm == C.WHITE) s + 8 else -s + 8
    }
}
