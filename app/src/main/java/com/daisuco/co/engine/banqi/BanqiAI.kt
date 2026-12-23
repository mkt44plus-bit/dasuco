package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI Cờ Úp — chơi với THÔNG TIN KHÔNG ĐẦY ĐỦ:
 *  • KHÔNG nhìn màu quân úp. Chỉ biết: quân đã lật + tập hợp các quân chưa lọc ra.
 *  • Đánh giá từng nước:
 *      - Ăn quân: + giá trị quân ăn được
 *      - Đi: điểm nhỏ (tiến về giữa, tránh đứng kề quân địch ăn được mình)
 *      - LẬT: kỳ vọng trung bình trên các quân chưa lọc ra — mỗi quân "hệ" sẽ
 *        thành của mình, trừ đi nguy cơ bị đối phương ăn ngay sau khi lật
 *      - RỦI RO: sau nước đi, cộng trọng số giá trị quân mình đứng trong tầm ăn
 *        của đối phương (kề nhau đúng hạng / pháo có ngòi)
 *  • Độ khó: nhiễu điểm + tỉ lệ "lơ đãng" chọn nước ngẫu nhiên.
 */
object BanqiAI {

    /** Bộ quân chưa được lật ra (theo TYPE, màu chưa biết) — suy từ bàn nhìn thấy */
    private fun unseenTypes(pos: BanqiPosition): IntArray {
        val counts = IntArray(8)
        // Bộ đầy đủ ban đầu: K×2? — đúng ra mỗi loại 2 (đỏ 1 + đen 1), chốt 10
        counts[XqC.K] = 2; counts[XqC.A] = 4; counts[XqC.E] = 4; counts[XqC.R] = 4
        counts[XqC.H] = 4; counts[XqC.C] = 4; counts[XqC.P] = 10
        for (s in 0 until BanqiC.SIZE) {
            val pc = pos.b[s]
            if (pc != 0 && !BanqiC.isHidden(pc)) counts[XqC.typeOf(pc)]--
        }
        return counts
    }

    /** Ô s có bị quân ĐÃ LẬT màu `by` ăn ngay không (cho ước lượng rủi ro) */
    private fun attackedBy(pos: BanqiPosition, s: Int, by: Int): Boolean {
        val pc = pos.b[s]
        if (pc == 0 || BanqiC.isHidden(pc) || XqC.colorOf(pc) == by) return false
        // Quân kề
        for (t in pos.neighbors(s)) {
            val q = pos.b[t]
            if (q == 0 || BanqiC.isHidden(q) || XqC.colorOf(q) != by) continue
            if (XqC.typeOf(q) == XqC.C) continue // pháo không ăn kề (phải có ngòi)
            if (BanqiC.canCapture(q, pc)) return true
        }
        // Pháo có ngòi trên 4 hướng
        val r = BanqiC.row(s); val c = BanqiC.col(s)
        for (d in intArrayOf(-BanqiC.COLS, BanqiC.COLS, -1, 1)) {
            var t = s + d
            var screen = false
            while (t in 0 until BanqiC.SIZE) {
                if (d == -1 && BanqiC.col(t) == BanqiC.COLS - 1) break
                if (d == 1 && BanqiC.col(t) == 0) break
                val q = pos.b[t]
                if (q == 0) { t += d; continue }
                if (!screen) { screen = true; t += d; continue }
                // quân sau ngòi
                if (!BanqiC.isHidden(q) && XqC.colorOf(q) == by && XqC.typeOf(q) == XqC.C &&
                    BanqiC.canCapture(q, pc)) return true
                break
            }
        }
        return false
    }

    /** Tổng giá trị quân của `color` đang đứng trong tầm ăn của đối phương */
    private fun riskOf(pos: BanqiPosition, color: Int): Int {
        var risk = 0
        for (s in 0 until BanqiC.SIZE) {
            val pc = pos.b[s]
            if (pc != 0 && !BanqiC.isHidden(pc) && XqC.colorOf(pc) == color &&
                attackedBy(pos, s, 1 - color)) {
                risk += (BanqiC.VALUE[XqC.typeOf(pc)] * 0.85f).toInt()
            }
        }
        return risk
    }

    private fun centerBonus(s: Int): Int {
        val dr = BanqiC.row(s) - 3.5f; val dc = BanqiC.col(s) - 1.5f
        return (3f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    /** Chọn hành động cho `me` */
    fun bestMove(pos: BanqiPosition, me: Int, noise: Int, blunderProb: Double): Int {
        val actions = pos.legalActions()
        if (actions.isEmpty()) return 0
        val unseen = unseenTypes(pos)
        val totalUnseen = unseen.sum()
        val hiddenSquares = ArrayList<Int>()
        for (s in 0 until BanqiC.SIZE) if (pos.b[s] != 0 && BanqiC.isHidden(pos.b[s])) hiddenSquares.add(s)

        val scored = ArrayList<Triple<Int, Int, Int>>() // (action, score, order)
        val rnd = java.util.Random()
        for ((idx, m) in actions.withIndex()) {
            var score = 0
            if (BanqiC.isFlip(m)) {
                // Kỳ vọng trên các quân chưa lọc ra (lật xong sẽ là CỦA MÌNH)
                val sq = BanqiC.from(m)
                if (totalUnseen > 0) {
                    var ev = 0f
                    for (t in 1..7) {
                        if (unseen[t] <= 0) continue
                        val w = unseen[t].toFloat() / totalUnseen
                        ev += w * (BanqiC.VALUE[t] - 60) // -60: lật xong có thể bị săn
                    }
                    // nguy cơ: quân vừa lật tại ô đó có thể bị ăn ngay bởi quân địch kề/ngòi
                    var threat = 0f
                    for (t in 1..7) {
                        if (unseen[t] <= 0) continue
                        val w = unseen[t].toFloat() / totalUnseen
                        val probe = BanqiC.openPiece(t, me)
                        val saved = pos.b[sq]
                        pos.b[sq] = probe
                        if (attackedBy(pos, sq, 1 - me)) threat += w * BanqiC.VALUE[t] * 0.85f
                        pos.b[sq] = saved
                    }
                    score = (ev - threat).toInt() + centerBonus(sq) / 2
                } else score = -9999 // hết quân úp thì không thể có nước lật
            } else {
                val from = BanqiC.from(m); val to = BanqiC.to(m)
                val captured = pos.b[to]
                score += if (captured != 0) BanqiC.VALUE[XqC.typeOf(captured)] else 0
                score += centerBonus(to) - centerBonus(from)
                // mô phỏng nước đi rồi đo rủi ro bị phản ăn
                val savedF = pos.b[from]; val savedT = pos.b[to]
                pos.b[to] = savedF; pos.b[from] = 0
                score -= (riskOf(pos, me) * 0.8f).toInt()
                pos.b[from] = savedF; pos.b[to] = savedT
            }
            score += if (noise > 0) (rnd.nextGaussian() * noise).toInt() else 0
            scored.add(Triple(m, score, idx))
        }
        scored.sortByDescending { it.second }
        var chosen = scored[0]
        if (rnd.nextDouble() < blunderProb && scored.size > 1) {
            chosen = scored[1 + rnd.nextInt(scored.size - 1)]
        }
        return chosen.first
    }
}
