package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — chơi với thông tin KHÔNG ĐẦY ĐỦ:
 *  • KHÔNG nhìn loại thật của quân úp (của mình và của đối phương).
 *  • Chấm điểm từng hành động:
 *      - ĂN: + giá trị quân ăn; ăn quân ÚP thì tính theo giá trị kỳ vọng của
 *        bộ loại chưa mở của đối phương (Tướng úp giảm trọng số)
 *      - ĐI MÙ: điểm kỳ vọng quân hóa kiếp tại ô đích + tránh ô bị săn
 *      - ĐI thường: điểm tiến về trung tâm + tránh phản ăn
 *  • legalActions() đã tự lọc nước để tướng không bị chiếu → AI luôn đi nước hợp lệ.
 */
object BanqiAI {
    val VALUE = intArrayOf(0, 10000, 170, 190, 280, 500, 300, 95) // theo type XqC: K,A,E,H,R,C,P

    /** Bộ loại quân CHƯA LẬT của màu `color` (đếm từ bộ đầu trừ các quân đã lật) */
    private fun unseenTypes(pos: BanqiXQ, color: Int): IntArray {
        val counts = IntArray(8)
        counts[XqC.A] = 2; counts[XqC.E] = 2
        counts[XqC.R] = 2; counts[XqC.H] = 2; counts[XqC.C] = 2; counts[XqC.P] = 5
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0 && !BanqiC.isHidden(pc) && XqC.colorOf(pc) == color) counts[XqC.typeOf(pc)]--
        }
        return counts
    }

    /** Giá trị kỳ vọng khi ăn 1 quân CÒN ÚP của màu `victimColor`
     *  (trung bình có trọng số trên bộ loại chưa mở; Tướng giảm trọng số
     *  để AI không mải săn may rủi) */
    private fun expectedCapture(pos: BanqiXQ, victimColor: Int): Int {
        val unseen = unseenTypes(pos, victimColor)
        val total = unseen.sum()
        if (total <= 0) return 0
        var ev = 0f
        for (t in 1..7) {
            if (unseen[t] <= 0) continue
            val v = if (t == XqC.K) 3000f else VALUE[t].toFloat()
            ev += (unseen[t].toFloat() / total) * v
        }
        return ev.toInt()
    }

    /** Ô s có bị quân ĐÃ LẬT màu `by` ăn ngay không (dựa trên nước đi cờ úp) */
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

    /** Tổng giá trị quân của `color` đang trong tầm ăn của đối phương đã lật
     *  (quân úp của mình cũng có thể bị ăn — tính theo giá trị kỳ vọng) */
    private fun riskOf(pos: BanqiXQ, color: Int): Int {
        var risk = 0
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc == 0 || BanqiC.colorOf(pc) != color) continue
            if (!attackedBy(pos, s, 1 - color)) continue
            if (BanqiC.isHidden(pc)) {
                risk += (expectedCapture(pos, color) * 0.75f).toInt()
            } else {
                val t = XqC.typeOf(pc)
                if (t != XqC.K) risk += (VALUE[t] * 0.75f).toInt()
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
            val from = BanqiMV.from(m); val to = BanqiMV.to(m)
            val captured = pos.b[to]
            // ĂN: quân ngửa tính giá trị thật, quân úp tính kỳ vọng
            score += when {
                captured == 0 -> 0
                BanqiC.isHidden(captured) -> expectedCapture(pos, 1 - me)
                else -> {
                    val vt = XqC.typeOf(captured)
                    if (vt == XqC.K) VALUE[XqC.K] * 10 // ăn Tướng = thắng
                    else VALUE[vt]
                }
            }
            if (BanqiMV.isBlind(m)) {
                // ĐI MÙ: quân hóa kiếp tại ô đích — kỳ vọng theo loại chưa mở của mình
                var ev = 0f
                if (totalUnseen > 0) {
                    for (t in 1..7) {
                        if (unseen[t] <= 0) continue
                        val w = unseen[t].toFloat() / totalUnseen
                        val probe = BanqiC.openPiece(t, me)
                        val savedFrom = pos.b[from]; val savedTo = pos.b[to]
                        pos.b[to] = probe; pos.b[from] = 0
                        var sv = VALUE[t] * 0.5f + centerBonus(to) * 0.35f
                        if (attackedBy(pos, to, 1 - me)) sv -= VALUE[t] * 0.6f
                        pos.b[from] = savedFrom; pos.b[to] = savedTo
                        ev += w * sv
                    }
                }
                score += ev.toInt()
            } else {
                score += centerBonus(to)
                // mô phỏng rồi đo rủi ro bị phản ăn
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
