package com.daisuco.co.engine.banqi

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — TÌM KIẾM ITERATIVE DEEPENING + LẤY MẪU + BỎ PHIẾU:
 *  • Quân úp chưa biết loại → với mỗi MẪU (sample), xáo ngẫu nhiên các loại
 *    thành 1 thế đủ thông tin hợp lệ, chạy ALPHA-BETA từ sâu 2 lên tới
 *    DEPTH TỐI ĐA (Đại sư tới 10 tầng, Tập sự 2-3 tầng) trong khung thời gian.
 *  • Mỗi mẫu bầu 1 nước tốt nhất → nước được bầu nhiều nhất thắng (tie: giá trị).
 *  • Transposition table (Zobrist) + sắp nước ăn trước + quiescence bắt quân.
 *  • Ăn Tướng = MATE. legalActions() đã lọc nước để tướng không bị chiếu.
 *  • Mở cờ đa dạng: nước đầu của máy chọn ngẫu nhiên trong 5 nước tốt nhất.
 *  • RNG seed theo hash BỎ QUA loại quân úp → không bao giờ "nhìn trộm",
 *    cùng thế ngửa = cùng hành vi (tái lập được cho test).
 */
object BanqiAI {
    val VALUE = intArrayOf(0, 10000, 170, 190, 280, 500, 300, 95) // theo type XqC: K,A,E,H,R,C,P
    private const val MATE = 1000000

    class BQ(val depth: Int, val samples: Int, val timeMs: Int, val noise: Int, val blunder: Double)

    /** Sức mạnh riêng cờ úp suy từ strength s (0..9):
     *  Tập sự   ~1.5 → sâu 2-3 tầng, 1 mẫu, nhiễu + blunder cao (người thắng ~50%)
     *  Đại sư   ~6.5 → sâu tới 10 tầng, 2 mẫu, gần như không lỗi (người thắng ~5-10%) */
    fun params(diff: Int, bias: Float): BQ {
        val s = (Strength.base(diff) + bias.coerceIn(-Strength.biasRange(diff), Strength.biasRange(diff)))
            .coerceIn(0.0, Strength.MAX_S)
        val p = Strength.compute(diff, bias)
        val depth = if (diff == Strength.DAI_SU) (1 + s * 1.35).toInt().coerceIn(6, 10)
                    else (1 + s * 1.15).toInt().coerceIn(2, 3)
        val samples = if (depth <= 3) 1 else 2
        val timeMs = when {
            depth >= 9 -> 5000
            depth >= 8 -> 4200
            depth >= 6 -> 3500
            else -> p.timeMs
        }
        return BQ(depth, samples, timeMs, p.noise, p.blunder)
    }

    private fun capVal(pc: Int): Int = if (pc == 0) 0 else VALUE[BanqiC.typeOf(pc)]

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (6f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    // ---------- Zobrist cho transposition table ----------
    private val Z: Array<LongArray> = Array(90) { LongArray(32) }
    private val ZTURN: Long
    init {
        val zr = java.util.Random(20261224L)
        for (r in 0 until 90) for (c in 0 until 32) Z[r][c] = zr.nextLong()
        ZTURN = zr.nextLong()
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

    /** Tất cả nước đi kiểu cờ tướng của bên color (thế mẫu đã ngửa hết quân) */
    private fun allMoves(p: BanqiXQ, color: Int): ArrayList<Int> {
        val out = ArrayList<Int>()
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || BanqiC.isHidden(pc) || BanqiC.colorOf(pc) != color) continue
            out.addAll(p.genPieceMoves(s))
        }
        return out
    }

    /** Xáo ngẫu nhiên loại quân úp thành thế đầy đủ thông tin hợp lệ */
    private fun sample(pos: BanqiXQ, rnd: java.util.Random): BanqiXQ {
        val s = BanqiXQ()
        s.restore(pos.copyBoard(), pos.turn)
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

    /** Hash Zobrist của thế (đã ngửa hết) */
    private fun hashOf(p: BanqiXQ): Long {
        var h = 0L
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc != 0) h = h xor Z[s][pc]
        }
        if (p.turn == XqC.BLACK) h = h xor ZTURN
        return h
    }

    private class TimeUp : Exception()

    private class TTE(val depth: Int, val score: Int, val flag: Int, val best: Int) // flag 0 exact, 1 lower, 2 upper

    /** Một phiên tìm kiếm (mỗi mẫu một phiên, TT riêng) */
    private class Search(val timeMs: Int) {
        val deadline = System.currentTimeMillis() + timeMs
        var nodes = 0
        val tt = HashMap<Long, TTE>()

        private fun tick() {
            if ((nodes and 1023) == 0 && System.currentTimeMillis() > deadline) throw TimeUp()
        }

        /** ID từ sâu 2 tới maxDepth. Trả về (nước tốt nhất, điểm) cho bên tới lượt.
         *  Hết giờ giữa chừng → giữ nước của tầng sâu HOÀN CHỈNH gần nhất. */
        fun root(p: BanqiXQ, maxDepth: Int): Pair<Int, Int> {
            var h = hashOf(p)
            var moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return 0 to 0
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var bestM = 0; var bestV = -MATE * 2
            for (d in 2..maxDepth) {
                try {
                    var a = -MATE * 2; var bm = 0
                    if (bestM != 0) { moves.remove(bestM); moves.add(0, bestM) }
                    for (m in moves) {
                        val cap = p.b[BanqiMV.to(m)]
                        if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) { bm = m; a = MATE - d; break }
                        val nh = childHash(h, p, m)
                        p.make(m)
                        val v = -ab(p, d - 1, -MATE * 2, -a, nh, 1)
                        p.undoOne()
                        if (v > a) { a = v; bm = m }
                    }
                    if (bm != 0) { bestM = bm; bestV = a }
                    if (a > MATE / 2) break // đã thấy chiếu bí
                } catch (e: TimeUp) {
                    break // giữ kết quả tầng sâu hoàn chỉnh gần nhất
                }
            }
            return bestM to bestV
        }

        private fun childHash(h: Long, p: BanqiXQ, m: Int): Long {
            val f = BanqiMV.from(m); val t = BanqiMV.to(m)
            var nh = h xor Z[f][p.b[f]]
            val cap = p.b[t]
            if (cap != 0) nh = nh xor Z[t][cap]
            nh = nh xor Z[t][p.b[f]]
            return nh xor ZTURN
        }

        private fun ab(p: BanqiXQ, depth: Int, alpha0: Int, beta0: Int, h: Long, ply: Int): Int {
            var alpha = alpha0
            var beta = beta0
            nodes++; tick()
            val ttE = tt[h]
            if (ttE != null && ttE.depth >= depth) {
                when (ttE.flag) {
                    0 -> return ttE.score
                    1 -> if (ttE.score > alpha) alpha = ttE.score
                    2 -> if (ttE.score < beta) beta = ttE.score
                }
                if (alpha >= beta) return ttE.score
            }
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - ply) else 0
            if (depth <= 0) return qsearch(p, alpha, beta, 4, ply)
            ttE?.best?.let { if (moves.remove(it)) moves.add(0, it) }
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var best = -MATE * 2; var bm = 0
            for (m in moves) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) {
                    best = MATE - ply; bm = m; break
                }
                val nh = childHash(h, p, m)
                p.make(m)
                val v = -ab(p, depth - 1, -beta, -alpha, nh, ply + 1)
                p.undoOne()
                if (v > best) { best = v; bm = m }
                if (v > alpha) alpha = v
                if (alpha >= beta) break
            }
            val flag = when { best <= alpha0 -> 2; best >= beta0 -> 1; else -> 0 }
            if (tt.size < 300_000) tt[h] = TTE(depth, best, flag, bm)
            return best
        }

        private fun qsearch(p: BanqiXQ, alpha: Int, beta: Int, qsDepth: Int, ply: Int): Int {
            nodes++; tick()
            var best = evalSide(p)
            if (qsDepth <= 0) return best
            var a = alpha
            val caps = allMoves(p, p.turn).filter { p.b[BanqiMV.to(it)] != 0 }
                .sortedByDescending { capVal(p.b[BanqiMV.to(it)]) }
            for (m in caps) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - (ply + 1)
                p.make(m)
                val v = -qsearch(p, -beta, -a, qsDepth - 1, ply + 1)
                p.undoOne()
                if (v > best) best = v
                if (v > a) a = v
                if (a >= beta) break
            }
            return best
        }
    }

    /** Chọn nước cho `me`. Trả về 0 nếu không còn nước hợp lệ. */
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
                val v = try {
                    -Search(400).root(sample(pos, rnd), 3).second
                } catch (e: TimeUp) { 0 }
                pos.undoOne()
                scored.add(m to v)
            }
            scored.sortByDescending { it.second }
            val top = scored.take(5).map { it.first }
            return top[rnd.nextInt(top.size)]
        }

        // BỎ PHIẾU QUA CÁC MẪU
        val deadline = System.currentTimeMillis() + bq.timeMs
        val votes = HashMap<Int, Int>()
        val values = HashMap<Int, Long>()
        var completed = 0
        for (k in 1..bq.samples) {
            val s = sample(pos, rnd)
            val remain = deadline - System.currentTimeMillis()
            if (remain < 600) break
            try {
                val (bm, v) = Search(remain.toInt().coerceAtMost(bq.timeMs)).root(s, bq.depth)
                if (bm != 0) {
                    votes[bm] = (votes[bm] ?: 0) + 1
                    values[bm] = (values[bm] ?: 0L) + v
                    completed++
                }
            } catch (e: TimeUp) {
                break // hết giờ chung
            }
        }
        if (completed == 0) {
            // dự phòng: chấm nhanh 1 tầng
            var bm = actions[0]; var bv = Int.MIN_VALUE
            for (m in actions) {
                val sc = capVal(pos.b[BanqiMV.to(m)]) + centerBonus(BanqiMV.to(m))
                if (sc > bv) { bv = sc; bm = m }
            }
            return bm
        }
        var best = 0; var bestVotes = -1; var bestVal = Long.MIN_VALUE
        for ((m, c) in votes) {
            val v = values[m] ?: 0L
            if (c > bestVotes || (c == bestVotes && v > bestVal)) { best = m; bestVotes = c; bestVal = v }
        }
        // blunder (chủ yếu cấp Tập sự): thi thoảng cố tình đi nước khác
        if (rnd.nextDouble() < bq.blunder) {
            val others = actions.filter { it != best }
            if (others.isNotEmpty()) return others[rnd.nextInt(others.size)]
        }
        return best
    }
}
