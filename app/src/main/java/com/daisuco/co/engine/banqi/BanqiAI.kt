package com.daisuco.co.engine.banqi

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.xiangqi.XqC

/**
 * AI CỜ ÚP kiểu Ziga — TÌM KIẾM NEGAMAX CHUẨN + LẤY MẪU QUÂN ÚP:
 *  • ROOT chỉ chọn trong các nước HỢP LỆ THẬT (legalActions đã lọc chiếu), áp qua
 *    make() trên BẢN SAO RIÊNG — bàn thật không bao giờ bị đổi lúc nghĩ.
 *  • Quân úp chưa biết loại → xáo ngẫu nhiên thành các thế đủ thông tin (sample),
 *    tìm negamax + quiescence từng mẫu rồi lấy trung bình — không "nhìn trộm".
 *  • Quy ước dấu THỐNG NHẤT: mọi hàm tìm kiếm trả giá trị cho BÊN ĐI LƯỢT tại node
 *    đó; ở root đổi dấu về phía máy nên "cao = tốt cho máy" (trước đây dấu bị lộn
 *   /ngược lại + mã nước sai nên bộ tìm kiếm làm việc vô ích → AI chơi rất mờ).
 *  • 2 PHA: sơ khảo toàn bộ (depth nhẹ) → soi sâu các nước đầu (depth tối đa) trong
 *    khung thời gian. Iterative deepening + cắt alpha-beta + sắp nước ăn trước.
 *  • Mở cờ đa dạng: nước đầu của máy chọn ngẫu nhiên trong 5 nước tốt nhất.
 */
object BanqiAI {
    // Giá trị quân theo thực lực cờ úp (quân đi tự do cả bàn): Xe mạnh nhất, kế Pháo/Mã
    val VALUE = intArrayOf(0, 10000, 200, 200, 430, 900, 460, 100) // K,A,E,H,R,C,P
    private const val MATE = 1_000_000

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
            else -> 500
        }
        return BQ(depth, samples, timeMs, Strength.compute(diff, bias).blunder)
    }

    private fun capVal(pc: Int): Int = if (pc == 0) 0 else VALUE[BanqiC.typeOf(pc)]

    private fun centerBonus(s: Int): Int {
        val dr = XqC.row(s) - 4.5f; val dc = XqC.col(s) - 4f
        return (6f - kotlin.math.sqrt(dr * dr + dc * dc) * 0.6f).toInt().coerceAtLeast(0)
    }

    /** Ước lượng nhanh 1 nước (dùng khi hết giờ): giá trị quân ăn được + độ trung tâm */
    private fun quickHeur(pos: BanqiXQ, m: Int): Int =
        capVal(pos.b[BanqiMV.to(m)]) + centerBonus(BanqiMV.to(m))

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

    /** Tất cả nước đi của bên `color` — trả về MÃ NƯỚC (from | to<<7 | blind<<15).
     *  Quân úp đi mù theo Ô danh nghĩa (bit blind để make() hóa kiếp đúng khi tới nơi).
     *  (Bản cũ trả Ô ĐÍCH THÔ mà nơi dùng giải mã như mã nước → mọi nước trong tìm
     *  kiếm kéo quân về ô 0, quân úp bị loại sạch → bộ tìm kiếm làm việc vô ích.) */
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

    /** Xáo ngẫu nhiên loại quân úp thành thế đủ thông tin (loại quân úp được gán theo
     *  đúng số còn lại của mỗi bên, trừ các quân đã ngửa) */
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

    private class TimeUp : Exception()

    /** Bộ tìm kiếm: negamax + quiescence + iterative deepening, giới hạn theo thời gian.
     *  MỌI hàm trả giá trị cho bên đang đi tại node đó (chuẩn negamax). */
    private class Searcher(timeMs: Long) {
        val deadline = System.currentTimeMillis() + timeMs.coerceAtLeast(120)
        var nodes = 0
        private fun tick() {
            if ((nodes and 2047) == 0 && System.currentTimeMillis() > deadline) throw TimeUp()
        }

        private fun negamax(p: BanqiXQ, depth: Int, alpha0: Int, beta0: Int, ply: Int): Int {
            var alpha = alpha0; var beta = beta0
            nodes++; tick()
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - ply) else 0
            if (depth <= 0) return quiesce(p, alpha, beta, ply)
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) } // ăn quân trước
            var best = -MATE * 2
            for (m in moves) {
                val cap = p.b[BanqiMV.to(m)]
                if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) return MATE - ply // ăn Tướng
                p.make(m)
                val v = -negamax(p, depth - 1, -beta, -alpha, ply + 1)
                p.undoOne()
                if (v > best) best = v
                if (best > alpha) alpha = best
                if (alpha >= beta) break
            }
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

        /** Iterative deepening sâu 1..maxDepth cho bên đang đi. Hết giờ giữa chừng →
         *  giữ giá trị của tầng sâu hoàn chỉnh gần nhất (nước tốt nhất tìm được đến giờ). */
        fun idValue(p: BanqiXQ, maxDepth: Int): Int {
            val moves = allMoves(p, p.turn)
            if (moves.isEmpty()) return if (p.inCheck(p.turn)) -(MATE - 1) else 0
            moves.sortByDescending { capVal(p.b[BanqiMV.to(it)]) }
            var best = evalSide(p)
            for (d in 1..maxDepth) {
                try {
                    var itV = -MATE * 2
                    var a = -MATE * 2
                    for (m in moves) {
                        val cap = p.b[BanqiMV.to(m)]
                        if (cap != 0 && BanqiC.typeOf(cap) == XqC.K) { itV = MATE - d; break }
                        p.make(m)
                        val v = -negamax(p, d - 1, -MATE * 2, -a, 1)
                        p.undoOne()
                        if (v > itV) itV = v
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

        /** Giá trị 1 nước THẬT theo góc nhìn MÁY (lớn = tốt cho máy): áp nước lên bản
         *  sao, xáo mẫu quân úp, tìm negamax (trả giá trị phía đối phương) rồi ĐỔI DẤU
         *  về phía máy. take/trung bình qua các mẫu; luôn hoàn tác (try/finally). */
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

        // PHA 2 — soi sâu các nước đầu với depth tối đa + đủ mẫu
        val top = scored.take(if (bq.depth >= 6) 6 else 4).map { it.first }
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