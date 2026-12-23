package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP (kiểu VN: quân đi như cờ tướng đầy đủ) — chơi với thông tin KHÔNG ĐẦY ĐỦ:
 *  • KHÔNG nhìn loại quân úp của mình và đối phương.
 *  • Chỉ biết: các quân ĐÃ LẬT + bộ quân chưa lọc ra của mình (đếm loại).
 *  • Chấm điểm từng hành động:
 *      - ĂN: + giá trị quân ăn (Xe 500, Pháo 300, Mã 280, Tượng 190, Sĩ 170, Tướng 10 000)
 *      - ĐI thường: điểm tiến về trung tâm + tránh ô bị địch ăn
 *      - LẬT: kỳ vọng trên các loại quân còn lại của mình — quân tốt thì ưu tiên
 *        lật ở ô ít nguy cơ bị săn, quân xấu thì lật chỗ an toàn
 *      - RỦI RO: sau nước đi, cộng giá trị quân mình đứng trong tầm ăn của
 *        các quân ĐÃ LẬT của đối phương (quân úp của địch không tính trước được)
 */
object BanqiAI {
    val VALUE = intArrayOf(0, 10000, 170, 190, 500, 280, 300, 95) // K,A,E,R,H,C,S (theo type XqC)

    /** Bộ loại quân CHƯA LẬT của màu `color` (đếm từ bộ đầu trừ các quân đã lật) */
    private fun unseenTypes(pos: BanqiXQ, color: Int): IntArray {
        val counts = IntArray(8)
        counts[XqC.K] = 1; counts[XqC.A] = 2; counts[XqC.E] = 2
        counts[XqC.R] = 2; counts[XqC.H] = 2; counts[XqC.C] = 2; counts[XqC.P] = 5
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0 && !BanqiC.isHidden(pc) && XqC.colorOf(pc) == color) counts[XqC.typeOf(pc)]--
        }
        return counts
    }

    /** Ô s có bị quân ĐÃ LẬT màu `by` ăn ngay không (dựa trên nước đi cờ tướng) */
    private fun attackedBy(pos: BanqiXQ, s: Int, by: Int): Boolean {
        val saved = pos.b[s]
        val probe = BanqiC.openPiece(XqC.R, 1 - by) // giả lập quân mồi cùng màu với ô s
        pos.b[s] = probe
        for (t in 0 until 90) {
            val q = pos.b[t]
            if (q == 0 || BanqiC.isHidden(q) || XqC.colorOf(q) != by) continue
            for (mv in pos.genPieceMoves(t)) {
                if (BanqiMV.to(mv) == s) {
                    pos.b[s] = saved
                    return true
                }
            }
        }
        pos.b[s] = saved
        return false
    }

    /** Tổng giá trị quân của `color` đang trong tầm ăn của đối phương đã lật */
    private fun riskOf(pos: BanqiXQ, color: Int): Int {
        var risk = 0
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0 && !BanqiC.isHidden(pc) && XqC.colorOf(pc) == color) {
                val t = XqC.typeOf(pc)
                if (t == XqC.K) continue // tướng bị ăn = thua, xử lý riêng ở capture
                if (attackedBy(pos, s, 1 - color)) risk += (VALUE[t] * 0.75f).toInt()
            }
        }
        return risk
    }

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (4f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.55f).toInt().coerceAtLeast(0)
    }

    /** Chọn hành động cho `me` */
    fun bestMove(pos: BanqiXQ, me: Int, noise: Int, blunderProb: Double): Int {
        val actions = pos.legalActions()
        if (actions.isEmpty()) return 0
        val unseen = unseenTypes(pos, me)
        val totalUnseen = unseen.sum()
        val rnd = java.util.Random()

        val scored = ArrayList<Pair<Int, Int>>() // (action, score)
        for (m in actions) {
            var score = 0
            if (BanqiMV.isFlip(m)) {
                val sq = BanqiMV.from(m)
                // Kỳ vọng theo loại quân còn lại (lật xong đi ngay quân đó)
                if (totalUnseen > 0) {
                    var ev = 0f
                    for (t in 1..7) {
                        if (unseen[t] <= 0) continue
                        val w = unseen[t].toFloat() / totalUnseen
                        ev += w * (VALUE[t] * 0.55f + centerBonus(sq) * 0.4f)
                        // quân quý (Xe/Pháo/Mã) lật ra ngay chỗ bị săn là mất trắng: trừ điểm mạnh
                        val probe = BanqiC.openPiece(t, me)
                        val saved = pos.b[sq]
                        pos.b[sq] = probe
                        if (attackedBy(pos, sq, 1 - me)) ev -= w * VALUE[t] * 0.7f
                        pos.b[sq] = saved
                    }
                    score = ev.toInt()
                } else score = -9999
            } else {
                val to = BanqiMV.to(m)
                val captured = pos.b[to]
                score += if (captured != 0) {
                    val vt = XqC.typeOf(captured)
                    if (vt == XqC.K) VALUE[XqC.K] * 10 // ăn Tướng = thắng
                    else VALUE[vt]
                } else 0
                score += centerBonus(to)
                // mô phỏng rồi đo rủi ro bị phản ăn
                val from = BanqiMV.from(m)
                val savedF = pos.b[from]; val savedT = pos.b[to]
                pos.b[to] = savedF; pos.b[from] = 0
                score -= (riskOf(pos, me) * 0.8f).toInt()
                pos.b[from] = savedF; pos.b[to] = savedT
            }
            score += if (noise > 0) (rnd.nextGaussian() * noise).toInt() else 0
            scored.add(Pair(m, score))
        }
        scored.sortByDescending { it.second }
        var chosen = scored[0]
        if (rnd.nextDouble() < blunderProb && scored.size > 1) {
            chosen = scored[1 + rnd.nextInt(scored.size - 1)]
        }
        return chosen.first
    }
}
