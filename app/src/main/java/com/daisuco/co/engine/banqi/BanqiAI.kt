package com.daisuco.co.engine.banqi

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — ĐÚNG LUẬT TUYỆT ĐỐI + TÌM KIẾM SÂU:
 *  • ROOT chỉ chọn trong các nước HỢP LỆ THẬT của bàn (legalActions đã lọc
 *    chiếu). Nước đi mù áp qua make() → quân hóa kiếp đúng luật. KHÔNG BAO
 *    GIỜ đem nước từ thế mẫu áp vào bàn thật (nguyên nhân mất quân cũ).
 *  • Chấm điểm mỗi nước thật: áp nước (make), xáo ngẫu nhiên quân úp còn lại
 *    thành các thế đủ thông tin, tìm kiếm ID + TT + quiescence tới DEPTH,
 *    lấy trung bình giá trị rồi hoàn tác (try/finally — mất quân là không thể).
 *  • 2 PHA: sơ khảo toàn bộ ở depth thấp → soi sâu top 6 nước ở depth tối đa
 *    (Đại sư tới 10 tầng, Tập sự 2-3 tầng) trong khung thời gian.
 *  • Mở cờ đa dạng: nước đầu của máy chọn ngẫu nhiên trong 5 nước tốt nhất.
 *  • RNG seed theo hash BỎ QUA loại quân úp → không bao giờ "nhìn trộm".
 *  • Chỉ ĐỌC bàn thật đúng 1 lần lúc vào rồi làm việc hết trên bản sao riêng —
 *    bàn thật không bao giờ bị đổi tạm thời trong lúc máy nghĩ (luồng UI vẽ được).
 */
object BanqiAI {
    val VALUE = intArrayOf(0, 10000, 170, 190, 280, 500, 300, 95) // theo type XqC: K,A,E,H,R,C,P
    private const val MATE = 1000000

    class BQ(val depth: Int, val samples: Int, val timeMs: Int, val blunder: Double)

    /** Sức mạnh riêng cờ úp suy từ strength s (0..9):
     *  Tập sự   ~1.5 → sâu 2-3 tầng, 1 mẫu, blunder cao (người thắng ~50%)
     *  Đại sư   ~6.5 → sâu tới 10 tầng, 2 mẫu, gần như không lỗi (người thắng ~5-10%) */
    fun params(diff: Int, bias: Float): BQ {
        val s = (Strength.base(diff) + bias.coerceIn(-Strength.biasRange(diff), Strength.biasRange(diff)))
            .coerceIn(0.0, Strength.MAX_S)
        val depth = if (diff == Strength.DAI_SU) (1 + s * 1.35).toInt().coerceIn(6, 10)
                    else (1 + s * 1.15).toInt().coerceIn(2, 3)
        val samples = if (depth <= 3) 1 else 2
        val timeMs = when {
            depth >= 9 -> 5000
            depth >= 8 -> 4200
            depth >= 6 -> 3500
            else -> 400
        }
        return BQ(depth, samples, timeMs, Strength.compute(diff, bias).blunder)
    }

    private fun capVal(pc: Int): Int = if (pc == 0) 0 else VALUE[BanqiC.typeOf(pc)]

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (6f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    private fun quickHeur(pos: BanqiXQ, m: Int): Int =
        capVal(pos.b[BanqiMV.to(m)]) + centerBonus(BanqiMV.to(m))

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

    private class TTE(val depth: Int, val score: Int, val flag: Int) // flag 0 exact, 1 lower, 2 upper

    /** Một phiên tìm kiếm giá trị (mỗi mẫu một phiên, TT riêng) */
    private class Search(val timeMs: Int) {
        val deadline = System.currentTimeMillis() + timeMs
        var nodes = 0
        val tt = HashMap<Long, TTE>()

        private fun tick() {
            if ((nodes and 1023) == 0 && System.currentTimeMillis() > deadline) throw TimeUp()
        }

        private fun childHash(h: Long, p: BanqiXQ, m: Int): Long {
            val f = BanqiMV.from(m); val t = BanqiMV.to(m)
            var nh = h xor Z[f][p.b[f]]
            val cap = p.b[t]
            if (cap != 0) nh = nh xor Z[t][cap]
            nh = nh xor Z[t][p.b[f]]
            return nh xor ZTURN
        }

        /** ID từ sâu 2 tới maxDepth, trả GIÁ TRỊ tốt nhất cho bên tới lượt.
         *  Hết giờ giữa chừng → giữ giá trị của tầng sâu hoàn chỉnh gần nhất. */
        fun idValue(p: BanqiXQ, maxDepth: Int): Int {
            var h = hashOf(p)
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - 1) else 0
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var bestV = -MATE * 2
            var have = false
            for (d in 2..maxDepth) {
                try {
                    var a = -MATE * 2
                    var itV = -MATE * 2
                    for (m in moves) {
                        val cap = p.b[BanqiMV.to(m)]
                        if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) { itV = MATE - d; break }
                        val nh = childHash(h, p, m)
                        p.make(m)
                        val v = -ab(p, d - 1, -MATE * 2, -a, nh, 1)
                        p.undoOne()
                        if (v > a) a = v
                        if (v > itV) itV = v
                    }
                    bestV = itV; have = true
                    if (itV > MATE / 2) break // đã thấy chiếu bí
                } catch (e: TimeUp) {
                    break // giữ giá trị tầng sâu hoàn chỉnh gần nhất
                }
            }
            return if (have) bestV else evalSide(p)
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
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var best = -MATE * 2
            for (m in moves) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) {
                    best = MATE - ply; break
                }
                val nh = childHash(h, p, m)
                p.make(m)
                val v = -ab(p, depth - 1, -beta, -alpha, nh, ply + 1)
                p.undoOne()
                if (v > best) best = v
                if (v > alpha) alpha = v
                if (alpha >= beta) break
            }
            val flag = when { best <= alpha0 -> 2; best >= beta0 -> 1; else -> 0 }
            if (tt.size < 300_000) tt[h] = TTE(depth, best, flag)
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

    /** Chọn nước cho `me`. Trả về 0 nếu không còn nước hợp lệ.
     *  TUYỆT ĐỐI không đổi `pos` của người gọi — kể cả tạm thời (make rồi undo):
     *  `pos` là bàn THẬT mà luồng UI vẽ, còn hàm này chạy luồng nền. Mượn bàn thật
     *  để make/undo trong lúc nghĩ → mỗi lần bàn vẽ lại hiện lẫn nước ĐANG CÂN NHẮC
     *  (quân nhảy sai ô, nhảy về, quân biến mất) — đó là lỗi "nhảy quân".
     *  Mọi thao tác chạy trên bản sao riêng `root`. */
    fun bestMove(pos: BanqiXQ, me: Int, diff: Int, bias: Float): Int {
        val ply = pos.undone.size
        val root = BanqiXQ()
        root.restore(pos.copyBoard(), pos.turn)
        val actions = root.legalActions()
        if (actions.isEmpty()) return 0
        val bq = params(diff, bias)
        val rnd = java.util.Random(
            (BanqiXQ.blindHash(root.b, root.turn).toLong() * 100003L) + diff * 131L + (bias * 1000).toLong()
        )
        val deadline = System.currentTimeMillis() + bq.timeMs

        /** Giá trị của 1 nước THẬT: áp nước lên bản sao, lấy trung bình ID qua các mẫu quân úp */
        fun valueOf(m: Int, depth: Int, samples: Int, dl: Long): Int {
            var sum = 0; var n = 0
            root.make(m)
            try {
                for (k in 1..samples) {
                    val s = sample(root, rnd)
                    val search = Search((dl - System.currentTimeMillis()).toInt().coerceAtLeast(150))
                    val v = try { search.idValue(s, depth) } catch (e: TimeUp) { evalSide(s) }
                    sum += v; n++
                    if (System.currentTimeMillis() > dl) break
                }
            } finally {
                root.undoOne() // tuyệt đối hoàn tác, kể cả khi có exception
            }
            return if (n > 0) sum / n else quickHeur(root, m)
        }

        // MỞ CỜ ĐA DẠNG: nước đầu của máy chọn ngẫu nhiên trong 5 nước tốt nhất
        if (ply <= 1) {
            val scored = ArrayList<Pair<Int, Int>>()
            for (m in actions) scored.add(m to valueOf(m, 3, 1, System.currentTimeMillis() + 800))
            scored.sortByDescending { it.second }
            val top = scored.take(5).map { it.first }
            return top[rnd.nextInt(top.size)]
        }

        // PHA 1 — sơ khảo toàn bộ nước thật, depth nhẹ
        val pass1Depth = minOf(4, bq.depth)
        val pass1Dl = minOf(deadline, System.currentTimeMillis() + bq.timeMs * 35 / 100)
        val scored = ArrayList<Pair<Int, Int>>()
        for (m in actions) {
            val remain = pass1Dl - System.currentTimeMillis()
            scored.add(m to if (remain >= 150) valueOf(m, pass1Depth, 1, System.currentTimeMillis() + remain)
                           else quickHeur(root, m))
        }
        scored.sortByDescending { it.second }

        // PHA 2 — soi sâu top 6 với depth tối đa + đủ mẫu
        val top = scored.take(6).map { it.first }
        val finalScores = ArrayList<Pair<Int, Int>>()
        for (m in top) {
            val remain = deadline - System.currentTimeMillis()
            finalScores.add(m to if (remain >= 250) valueOf(m, bq.depth, bq.samples, System.currentTimeMillis() + remain)
                                 else (scored.firstOrNull { it.first == m }?.second ?: 0))
        }
        finalScores.sortByDescending { it.second }

        var best = finalScores[0].first
        // blunder (chủ yếu cấp Tập sự): thi thoảng cố tình đi nước khác
        if (rnd.nextDouble() < bq.blunder) {
            val others = actions.filter { it != best }
            if (others.isNotEmpty()) return others[rnd.nextInt(others.size)]
        }
        return best
    }
}
