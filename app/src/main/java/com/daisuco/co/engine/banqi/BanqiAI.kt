package com.daisuco.co.engine.banqi

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — TÌM KIẾM ALPHA-BETA CÓ LẤY MẪU (sampling search):
 *  • Thông tin không đầy đủ: loại quân úp chưa biết → với MỖI nước at root,
 *    xáo ngẫu nhiên các loại quân úp thành 1 thế đầy đủ thông tin HỢP LỆ
 *    (đúng bộ quân còn lại của từng bên), chạy alpha-beta sâu trên thế đó,
 *    rồi LẤY TRUNG BÌNH điểm qua nhiều mẫu → nước ra chọn bền vững với may rủi.
 *  • Bên trong alpha-beta: sắp nước ăn trước (MVV), cắt tỉa alpha-beta,
 *    quiescence chỉ tìm nước ăn, ăn Tướng = điểm MATE.
 *  • Nước hợp lệ do BanqiXQ.legalActions() lọc sẵn (không để tướng bị chiếu).
 *  • Mở cờ đa dạng: 2 nước đầu chọn ngẫu nhiên trong top nước tốt nhất.
 */
object BanqiAI {
    val VALUE = intArrayOf(0, 10000, 170, 190, 280, 500, 300, 95) // theo type XqC: K,A,E,H,R,C,P
    private const val MATE = 1000000

    class BQ(val depth: Int, val samples: Int, val timeMs: Int, val noise: Int, val blunder: Double)

    /** Sức mạnh riêng cờ úp suy từ strength s (0..9): Tập sự ~1.5 → yếu; Đại sư ~6.5 → mạnh */
    fun params(diff: Int, bias: Float): BQ {
        val s = (Strength.base(diff) + bias.coerceIn(-Strength.biasRange(diff), Strength.biasRange(diff)))
            .coerceIn(0.0, Strength.MAX_S)
        val p = Strength.compute(diff, bias)
        return BQ(
            depth = (1 + s * 0.55).toInt().coerceIn(1, 5),
            samples = (1 + s * 0.5).toInt().coerceIn(1, 5),
            timeMs = p.timeMs,
            noise = p.noise,
            blunder = p.blunder
        )
    }

    private fun capVal(pc: Int): Int = if (pc == 0) 0 else VALUE[BanqiC.typeOf(pc)]

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (6f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    /** Tất cả nước đi kiểu cờ tướng của bên color (dùng trong thế mẫu đã ngửa hết) */
    private fun allMoves(p: BanqiXQ, color: Int): ArrayList<Int> {
        val out = ArrayList<Int>()
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || BanqiC.isHidden(pc) || BanqiC.colorOf(pc) != color) continue
            out.addAll(p.genPieceMoves(s))
        }
        return out
    }

    /** Điểm thế từ góc nhìn bên ĐI LƯỢT: vật chất + hơi hướng trung tâm */
    private fun evalSide(p: BanqiXQ): Int {
        var v = 0
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0) continue
            val sign = if (BanqiC.colorOf(pc) == p.turn) 1 else -1
            v += sign * (VALUE[BanqiC.typeOf(pc)] + centerBonus(s))
        }
        return v
    }

    /** Xáo ngẫu nhiên loại quân úp thành thế đầy đủ thông tin hợp lệ */
    private fun sample(pos: BanqiXQ, rnd: java.util.Random): BanqiXQ {
        val s = BanqiXQ()
        s.restore(pos.copyBoard(), pos.turn)
        // bộ loại chưa xuất hiện của từng bên (không có Tướng — tướng luôn ngửa)
        val unseen = arrayOf(IntArray(8), IntArray(8))
        for (c in 0..1) {
            unseen[c][XqC.A] = 2; unseen[c][XqC.E] = 2; unseen[c][XqC.R] = 2
            unseen[c][XqC.H] = 2; unseen[c][XqC.C] = 2; unseen[c][XqC.P] = 5
        }
        val pool = ArrayList<Int>()
        for (sq in 0 until 90) {
            val pc = s.b[sq]
            if (pc == 0) continue
            if (BanqiC.isHidden(pc)) pool.add(sq)
            else unseen[BanqiC.colorOf(pc)][BanqiC.typeOf(pc)] =
                (unseen[BanqiC.colorOf(pc)][BanqiC.typeOf(pc)] - 1).coerceAtLeast(0)
        }
        for (sq in pool.shuffled(rnd)) {
            val c = BanqiC.colorOf(s.b[sq])
            val types = ArrayList<Int>()
            for (t in 2..7) repeat(unseen[c][t]) { types.add(t) }
            if (types.isEmpty()) types.add(XqC.P)
            val t = types[rnd.nextInt(types.size)]
            s.b[sq] = BanqiC.hiddenPiece(t, c)
            unseen[c][t]--
        }
        return s
    }

    /** Alpha-beta trên thế mẫu (đủ thông tin). Ăn Tướng = MATE. */
    private fun alphabeta(p: BanqiXQ, depth: Int, alpha: Int, beta: Int, rootDepth: Int): Int {
        val turn = p.turn
        val moves = allMoves(p, turn)
        if (moves.isEmpty()) return if (p.inCheck(turn)) -(MATE - (rootDepth - depth)) else 0
        moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
        var best = -MATE * 2
        var a = alpha
        for (m in moves) {
            val cap = p.b[BanqiMV.to(m)]
            if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - (rootDepth - depth)
            p.make(m)
            val v = if (depth <= 1) -qsearch(p, -beta, -a, 4, rootDepth)
            else -alphabeta(p, depth - 1, -beta, -a, rootDepth)
            p.undoOne()
            if (v > best) best = v
            if (v > a) a = v
            if (a >= beta) break
        }
        return best
    }

    /** Quiescence: chỉ mở rộng nước ăn để tránh hậu quả tia chớp cuối tầng */
    private fun qsearch(p: BanqiXQ, alpha: Int, beta: Int, qsDepth: Int, rootDepth: Int): Int {
        var best = evalSide(p)
        if (qsDepth <= 0) return best
        var a = alpha
        val caps = allMoves(p, p.turn).filter { p.b[BanqiMV.to(it)] != 0 }
            .sortedByDescending { capVal(p.b[BanqiMV.to(it)]) }
        for (m in caps) {
            val cap = p.b[BanqiMV.to(m)]
            if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - (rootDepth + 4 - qsDepth)
            p.make(m)
            val v = -qsearch(p, -beta, -a, qsDepth - 1, rootDepth)
            p.undoOne()
            if (v > best) best = v
            if (v > a) a = v
            if (a >= beta) break
        }
        return best
    }

    /** Chọn nước cho `me`. Trả về 0 nếu không còn nước hợp lệ.
     *  RNG seed theo hash BỎ QUA loại quân úp → cùng thế ngửa = cùng hành vi
     *  (tái lập được, và tuyệt đối không phụ thuộc loại quân úp của đối phương). */
    fun bestMove(pos: BanqiXQ, me: Int, diff: Int, bias: Float): Int {
        val actions = pos.legalActions()
        if (actions.isEmpty()) return 0
        val bq = params(diff, bias)
        val ply = pos.undone.size
        val rnd = java.util.Random(
            (BanqiXQ.blindHash(pos.b, pos.turn).toLong() * 100003L) + diff * 131L + (bias * 1000).toLong()
        )

        // MỞ CỜ ĐA DẠNG: nước đầu của máy chọn ngẫu nhiên trong 5 nước tốt nhất
        if (ply <= 1) {
            val scored = ArrayList<Pair<Int, Int>>()
            for (m in actions) {
                pos.make(m)
                val s = sample(pos, rnd)
                val v = -alphabeta(s, 2, -MATE * 2, MATE * 2, 2)
                pos.undoOne()
                scored.add(m to v)
            }
            scored.sortByDescending { it.second }
            val top = scored.take(5).map { it.first }
            return top[rnd.nextInt(top.size)]
        }

        val deadline = System.currentTimeMillis() + bq.timeMs
        val ordered = actions.sortedByDescending { capVal(pos.b[BanqiMV.to(it)]) }
        val scores = IntArray(ordered.size)
        for (i in ordered.indices) {
            val m = ordered[i]
            pos.make(m)
            var sum = 0; var n = 0
            while (n < bq.samples) {
                val s = sample(pos, rnd)
                sum += alphabeta(s, bq.depth, -MATE * 2, MATE * 2, bq.depth)
                n++
                if (n >= 1 && System.currentTimeMillis() > deadline) break
            }
            pos.undoOne()
            // hết giờ: các nước còn lại chấm nhanh 1 tầng
            scores[i] = if (n > 0) sum / n else {
                val cap = pos.b[BanqiMV.to(m)]
                capVal(cap) + centerBonus(BanqiMV.to(m)) -
                    (if (BanqiMV.isBlind(m)) 0 else riskOfQuick(pos, me))
            }
        }

        // cộng nhiễu + chọn; blunder: thi thoảng cố ý đi nước hạng 2-3 (chỉ cấp yếu)
        var bi = 0; var bv = Int.MIN_VALUE
        val noised = IntArray(ordered.size)
        for (i in ordered.indices) {
            noised[i] = scores[i] + if (bq.noise > 0) (rnd.nextGaussian() * bq.noise).toInt() else 0
            if (noised[i] > bv) { bv = noised[i]; bi = i }
        }
        if (rnd.nextDouble() < bq.blunder && ordered.size > 1) {
            return ordered[1 + rnd.nextInt(minOf(3, ordered.size - 1))]
        }
        return ordered[bi]
    }

    /** Rủi ro thô: quân mình trong tầm ăn của quân ngửa địch (chấm nhanh khi hết giờ) */
    private fun riskOfQuick(pos: BanqiXQ, me: Int): Int {
        var risk = 0
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc == 0 || BanqiC.isHidden(pc) || BanqiC.colorOf(pc) != me) continue
            val t = BanqiC.typeOf(pc)
            if (t == XqC.K) continue
            val probe = BanqiC.openPiece(XqC.R, 1 - me)
            val saved = pos.b[s]
            pos.b[s] = probe
            var attacked = false
            for (q in 0 until 90) {
                val qp = pos.b[q]
                if (qp == 0 || BanqiC.isHidden(qp) || BanqiC.colorOf(qp) == me) continue
                if (pos.genPieceMoves(q).contains(s)) { attacked = true; break }
            }
            pos.b[s] = saved
            if (attacked) risk += (VALUE[t] * 0.75f).toInt()
        }
        return risk
    }
}
