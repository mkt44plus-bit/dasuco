package com.daisuco.co.engine.banqi

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — NEGAMAX + TRANSPOSITION TABLE + LẤY MẪU QUÂN ÚP:
 *  • ROOT chỉ chọn trong các nước HỢP LỆ THẬT (legalActions đã lọc chiếu), áp qua
 *    make() trên BẢN SAO RIÊNG — bàn thật không bao giờ bị đổi lúc nghĩ.
 *  • Quân úp chưa biết loại → xáo ngẫu nhiên thành các thế đủ thông tin (sample),
 *    tìm negamax từng mẫu rồi lấy trung bình — không "nhìn trộm".
 *  • Quy ước dấu THỐNG NHẤT: mọi hàm tìm kiếm trả giá trị cho BÊN ĐI LƯỢT tại node
 *    đó; ở root đổi dấu về phía máy nên "cao = tốt cho máy".
 *  • SÂU HƠN trong cùng thời gian: transposition table (Zobrist) + killer moves +
 *    iterative deepening + quiescence + sắp nước ăn/killer/nước-từ-TT trước.
 *  • Đại sư: đào tới 11 tầng, blunder ép về ~0, tốt qua sông được thưởng vị trí.
 */
object BanqiAI {
    // Giá trị quân theo thực lực cờ úp (quân đi tự do cả bàn): Xe mạnh nhất, kế Pháo/Mã
    val VALUE = intArrayOf(0, 10000, 200, 200, 430, 900, 460, 100) // K,A,E,H,R,C,P
    private const val MATE = 1_000_000

    class BQ(val depth: Int, val samples: Int, val timeMs: Int, val blunder: Double)

    /** Sức mạnh riêng cờ úp suy từ strength s (0..9):
     *  Tập sự   ~1.5 → sâu 2-3 tầng, 1 mẫu, blunder cao (người thắng ~50%)
     *  Đại sư   MAX: sâu tới 12 tầng, 3 mẫu xáo, suy ~6s/nước, blunder = 0 */
    fun params(diff: Int, bias: Float): BQ {
        val s = (Strength.base(diff) + bias.coerceIn(-Strength.biasRange(diff), Strength.biasRange(diff)))
            .coerceIn(0.0, Strength.MAX_S)
        val depth = if (diff == Strength.DAI_SU) (1 + s * 1.6).toInt().coerceIn(8, 12)
                    else (1 + s * 1.15).toInt().coerceIn(2, 3)
        val samples = if (depth <= 3) 1 else if (diff == Strength.DAI_SU) 3 else 2
        val timeMs = when {
            depth >= 10 -> 6000
            depth >= 7 -> 5000
            else -> 500
        }
        // Đại sư: KHÔNG cố tình sai sót (blunder = 0); Tập sự giữ blunder tự nhiên
        val blunder = if (diff == Strength.DAI_SU) 0.0 else Strength.compute(diff, bias).blunder
        return BQ(depth, samples, timeMs, blunder)
    }

    private fun capVal(pc: Int): Int = if (pc == 0) 0 else VALUE[BanqiC.typeOf(pc)]

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (6f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    /** Ước lượng nhanh 1 nước (dùng khi hết giờ): giá trị quân ăn được + độ trung tâm */
    private fun quickHeur(pos: BanqiXQ, m: Int): Int =
        capVal(pos.b[BanqiMV.to(m)]) + centerBonus(BanqiMV.to(m))

    /** Điểm thế từ góc nhìn bên ĐI LƯỢT: vật chất + trung tâm + tốt qua sông giá trị hơn */
    private fun evalSide(p: BanqiXQ): Int {
        var v = 0
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0) continue
            val sign = if (BanqiC.colorOf(pc) == p.turn) 1 else -1
            val t = BanqiC.typeOf(pc)
            var bonus = centerBonus(s)
            if (t == XqC.P) { // tốt qua sông đi ngang được → tiến càng xa càng đáng giá
                val adv = if (BanqiC.colorOf(pc) == XqC.RED) 4 - XqC.row(s) else XqC.row(s) - 5
                if (adv >= 0) bonus += 25 + adv * 8
            }
            if (t == XqC.R || t == XqC.C) { // xe/pháo áp sát nửa sân đối phương càng active
                val enemyHalf = if (BanqiC.colorOf(pc) == XqC.RED) XqC.row(s) <= 4 else XqC.row(s) >= 5
                if (enemyHalf) bonus += 12
            }
            v += sign * (VALUE[t] + bonus)
        }
        return v
    }

    /** Tất cả nước đi của bên `color` — trả về MÃ NƯỚC (from | to<<7 | blind<<15).
     *  Quân úp đi mù theo Ô danh nghĩa (bit blind để make() hóa kiếp đúng khi tới nơi). */
    private fun allMoves(p: BanqiXQ, color: Int): ArrayList<Int> {
        val out = ArrayList<Int>()
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || BanqiC.colorOf(pc) != color) continue
            if (BanqiC.isHidden(pc)) {
                val nt = BanqiXQ.nominalType(s)
                if (nt > 0) for (t in p.genPieceMoves(s, nt)) out.add(BanqiMV.mv(s, t, blind = true))
            } else {
                for (t in p.genPieceMoves(s)) out.add(BanqiMV.mv(s, t))
            }
        }
        return out
    }

    /** Xáo ngẫu nhiên loại quân úp thành thế đủ thông tin */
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

    // ---------- Zobrist + transposition table ----------
    private val Z: Array<LongArray> = Array(90) { LongArray(32) }
    private val ZTURN: Long
    init {
        val zr = java.util.Random(20261224L)
        for (r in 0 until 90) for (c in 0 until 32) Z[r][c] = zr.nextLong()
        ZTURN = zr.nextLong()
    }

    private fun hashOf(p: BanqiXQ): Long {
        var h = 0L
        for (s in 0 until 90) { val pc = p.b[s]; if (pc != 0) h = h xor Z[s][pc] }
        if (p.turn == XqC.BLACK) h = h xor ZTURN
        return h
    }

    private fun childHash(h: Long, p: BanqiXQ, m: Int): Long {
        val f = BanqiMV.from(m); val t = BanqiMV.to(m)
        var piece = p.b[f]
        var nh = h xor Z[f][piece]
        val cap = p.b[t]
        if (cap != 0) nh = nh xor Z[t][cap]
        if (BanqiMV.isBlind(m)) piece = piece and BanqiC.HIDDEN.inv() // đi mù → tới nơi hóa kiếp
        nh = nh xor Z[t][piece]
        return nh xor ZTURN
    }

    private class TimeUp : Exception()
    private class TTEnt(val depth: Int, val score: Int, val flag: Int, val best: Int) // 0 exact 1 lower 2 upper

    /** Bộ tìm kiếm: negamax + TT + killer + quiescence + iterative deepening, giới hạn giờ.
     *  MỌI hàm trả giá trị cho bên đang đi tại node đó (chuẩn negamax). */
    private class Searcher(timeMs: Long) {
        val deadline = System.currentTimeMillis() + timeMs.coerceAtLeast(120)
        var nodes = 0
        private val tt = HashMap<Long, TTEnt>()
        private val killers = Array(96) { IntArray(2) }

        private fun tick() {
            if ((nodes and 2047) == 0 && System.currentTimeMillis() > deadline) throw TimeUp()
        }

        private fun negamax(p: BanqiXQ, depth: Int, alpha0: Int, beta0: Int, h: Long, ply: Int): Int {
            var alpha = alpha0; var beta = beta0
            nodes++; tick()
            var lead = 0
            val ttE = tt[h]
            if (ttE != null) {
                lead = ttE.best
                if (ttE.depth >= depth) {
                    when (ttE.flag) {
                        0 -> return ttE.score
                        1 -> if (ttE.score > alpha) alpha = ttE.score
                        2 -> if (ttE.score < beta) beta = ttE.score
                    }
                    if (alpha >= beta) return ttE.score
                }
            }
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - ply) else 0
            if (depth <= 0) return quiesce(p, alpha, beta, ply)
            // sắp nước: ăn quân giá trị cao → killer → nước tốt nhất từ TT/lần trước
            val k0 = killers[ply][0]; val k1 = killers[ply][1]
            moves.sortWith(compareByDescending<Int> { m ->
                val cap = p.b[BanqiMV.to(m)]
                when {
                    cap != 0 -> 2000 + capVal(cap)
                    m == k0 -> 900
                    m == k1 -> 800
                    m == lead -> 700
                    else -> 0
                }
            })
            var best = -MATE * 2
            var bestM = 0
            for (m in moves) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - ply // ăn Tướng
                val nh = childHash(h, p, m) // tính TRƯỚC khi make (make sẽ đổi b[f], b[t])
                p.make(m)
                val v = -negamax(p, depth - 1, -beta, -alpha, nh, ply + 1)
                p.undoOne()
                if (v > best) {
                    best = v; bestM = m
                    if (best > alpha) {
                        if (cap == 0) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                        alpha = best
                    }
                }
                if (alpha >= beta) break
            }
            // chỉ ghi điểm thường (không ghi điểm chiếu bí — điểm bí phụ thuộc ply)
            if (kotlin.math.abs(best) < MATE / 2 && tt.size < 400_000)
                tt[h] = TTEnt(depth, best, if (best <= alpha0) 2 else if (best >= beta0) 1 else 0, bestM)
            return best
        }

        /** Lá tìm kiếm: chỉ xét các nước ĂN QUÂN để tránh dao động giá trị */
        private fun quiesce(p: BanqiXQ, alpha0: Int, beta0: Int, ply: Int): Int {
            var alpha = alpha0
            nodes++; tick()
            var best = evalSide(p)
            if (best >= beta0) return best
            if (best > alpha) alpha = best
            val caps = allMoves(p, p.turn).filter { p.b[BanqiMV.to(it)] != 0 }
                .sortedByDescending { capVal(p.b[BanqiMV.to(it)]) }
            for (m in caps) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - ply
                p.make(m)
                val v = -quiesce(p, -beta0, -alpha, ply + 1)
                p.undoOne()
                if (v > best) best = v
                if (best > alpha) alpha = best
                if (alpha >= beta0) break
            }
            return best
        }

        /** Iterative deepening sâu 1..maxDepth cho bên đang đi. Hết giờ → giữ tầng gần nhất. */
        fun idValue(p: BanqiXQ, maxDepth: Int): Int {
            val h0 = hashOf(p)
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - 1) else 0
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var best = evalSide(p)
            var lead = 0
            for (d in 1..maxDepth) {
                try {
                    var itV = -MATE * 2
                    var a = -MATE * 2
                    if (lead != 0) { val i = moves.indexOf(lead); if (i > 0) { moves.removeAt(i); moves.add(0, lead) } }
                    for (m in moves) {
                        val cap = p.b[BanqiMV.to(m)]
                        if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) { itV = MATE - d; break }
                        val nh = childHash(h0, p, m) // tính TRƯỚC khi make
                        p.make(m)
                        val v = -negamax(p, d - 1, -MATE * 2, -a, nh, 1)
                        p.undoOne()
                        if (v > itV) { itV = v; lead = m }
                        if (v > a) a = v
                    }
                    best = itV
                    if (itV > MATE / 2) break // đã thấy chiếu bí
                } catch (e: TimeUp) { break }
            }
            return best
        }
    }

    /** Chọn nước cho `me`. Trả về 0 nếu không còn nước hợp lệ.
     *  TUYỆT ĐỐI không đổi `pos` của người gọi — mọi thao tác chạy trên bản sao riêng
     *  `root` (bàn thật là thứ luồng UI đang vẽ; đổi nó lúc nghĩ sẽ gây "nhảy quân"). */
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

        /** Giá trị 1 nước THẬT theo góc nhìn MÁY (lớn = tốt cho máy): áp nước lên bản
         *  sao, xáo mẫu quân úp, tìm negamax (trả giá trị phía đối phương) rồi ĐỔI DẤU. */
        fun valueOf(m: Int, depth: Int, samples: Int, dl: Long): Int {
            var sum = 0; var n = 0
            root.make(m)
            try {
                for (k in 1..samples) {
                    val s = sample(root, rnd)
                    val search = Searcher(dl - System.currentTimeMillis())
                    val v = try { -search.idValue(s, depth) } catch (e: TimeUp) { -evalSide(s) }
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

        // PHA 1 — sơ khảo toàn bộ nước thật, depth nhẹ (xếp hạng để pha 2 soi sâu)
        val pass1Depth = minOf(5, bq.depth)
        val pass1Dl = minOf(deadline, System.currentTimeMillis() + bq.timeMs * 35 / 100)
        val scored = ArrayList<Pair<Int, Int>>()
        for (m in actions) {
            val remain = pass1Dl - System.currentTimeMillis()
            scored.add(m to if (remain >= 150) valueOf(m, pass1Depth, 1, System.currentTimeMillis() + remain)
                           else quickHeur(root, m))
        }
        scored.sortByDescending { it.second }

        // PHA 2 — soi sâu các nước đầu với depth tối đa + đủ mẫu
        val top = scored.take(if (bq.depth >= 6) 8 else 4).map { it.first }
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