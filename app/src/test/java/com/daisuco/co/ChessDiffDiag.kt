package com.daisuco.co

import com.daisuco.co.engine.chess.C
import com.daisuco.co.engine.chess.Gen
import com.daisuco.co.engine.chess.Position
import org.junit.Test

/** So sánh sinh nước cờ vua với bộ sinh ngây thơ viết độc lập */
class ChessDiffDiag {

    private fun naiveMoves(p: Position): ArrayList<Int> {
        val out = ArrayList<Int>()
        val stm = p.stm
        for (s in 0 until 64) {
            val pc = p.b[s]
            if (pc == 0 || C.colorOf(pc) != stm) continue
            val r = C.rank(s); val f = C.file(s)
            val t = C.typeOf(pc)
            for (d in 0 until 64) {
                val tr = C.rank(d); val tf = C.file(d)
                val dest = p.b[d]
                if (dest != 0 && C.colorOf(dest) == stm) continue
                val dr = tr - r; val df = tf - f
                val adr = kotlin.math.abs(dr); val adf = kotlin.math.abs(df)
                val ok = when (t) {
                    C.P -> {
                        val fwd = if (stm == C.WHITE) 1 else -1
                        (df == 0 && dr == fwd && dest == 0) ||
                            (df == 0 && dr == 2 * fwd && r == (if (stm == C.WHITE) 1 else 6) && dest == 0 &&
                                p.b[(r + fwd) * 8 + f] == 0) ||
                            (adr == 1 && df == fwd && dest != 0 && C.colorOf(dest) != stm) ||
                            (adr == 1 && df == fwd && dest == 0 && d == p.ep)
                    }
                    C.N -> (adr == 2 && adf == 1) || (adr == 1 && adf == 2)
                    C.B -> adr == adf && adr >= 1 && clearDiag(p, s, d)
                    C.R -> ((dr == 0) != (df == 0)) && clearLine(p, s, d)
                    C.Q -> (adr == adf && adr >= 1 && clearDiag(p, s, d)) ||
                        ((dr == 0) != (df == 0) && clearLine(p, s, d))
                    C.K -> (adr <= 1 && adf <= 1 && (adr + adf >= 1))
                    else -> false
                }
                if (ok) out.add(C.mv(s, d, 0, if (df == 0 && kotlin.math.abs(C.rank(d) - r) == 2) C.FLAG_DOUBLE else if (dest == 0 && d == p.ep) C.FLAG_EP else 0))
            }
        }
        // Nhập thành (kiểm tra độc lập)
        val opp = 1 - stm
        if (stm == C.WHITE) {
            if ((p.castle and 1) != 0 && p.b[4] == C.K && p.b[7] == C.wp(C.R) &&
                p.b[5] == 0 && p.b[6] == 0 &&
                !Gen.isAttacked(p, 4, opp) && !Gen.isAttacked(p, 5, opp) && !Gen.isAttacked(p, 6, opp)
            ) out.add(C.mv(4, 6, 0, C.FLAG_CASTLE))
            if ((p.castle and 2) != 0 && p.b[4] == C.K && p.b[0] == C.wp(C.R) &&
                p.b[1] == 0 && p.b[2] == 0 && p.b[3] == 0 &&
                !Gen.isAttacked(p, 4, opp) && !Gen.isAttacked(p, 3, opp) && !Gen.isAttacked(p, 2, opp)
            ) out.add(C.mv(4, 2, 0, C.FLAG_CASTLE))
        } else {
            if ((p.castle and 4) != 0 && p.b[60] == C.bp(C.K) && p.b[63] == C.bp(C.R) &&
                p.b[61] == 0 && p.b[62] == 0 &&
                !Gen.isAttacked(p, 60, opp) && !Gen.isAttacked(p, 61, opp) && !Gen.isAttacked(p, 62, opp)
            ) out.add(C.mv(60, 62, 0, C.FLAG_CASTLE))
            if ((p.castle and 8) != 0 && p.b[60] == C.bp(C.K) && p.b[56] == C.bp(C.R) &&
                p.b[57] == 0 && p.b[58] == 0 && p.b[59] == 0 &&
                !Gen.isAttacked(p, 60, opp) && !Gen.isAttacked(p, 59, opp) && !Gen.isAttacked(p, 58, opp)
            ) out.add(C.mv(60, 58, 0, C.FLAG_CASTLE))
        }
        return out
    }

    private fun clearDiag(p: Position, a: Int, b: Int): Boolean {
        val rr = kotlin.math.sign((C.rank(b) - C.rank(a)).toFloat()).toInt()
        val rf = kotlin.math.sign((C.file(b) - C.file(a)).toFloat()).toInt()
        var r = C.rank(a) + rr; var f = C.file(a) + rf
        while (r != C.rank(b) || f != C.file(b)) {
            if (p.b[r * 8 + f] != 0) return false
            r += rr; f += rf
        }
        return true
    }

    private fun clearLine(p: Position, a: Int, b: Int): Boolean {
        val rr = kotlin.math.sign((C.rank(b) - C.rank(a)).toFloat()).toInt()
        val rf = kotlin.math.sign((C.file(b) - C.file(a)).toFloat()).toInt()
        var r = C.rank(a) + rr; var f = C.file(a) + rf
        while (r != C.rank(b) || f != C.file(b)) {
            if (p.b[r * 8 + f] != 0) return false
            r += rr; f += rf
        }
        return true
    }

    private fun legalNaive(p: Position): ArrayList<Int> {
        val out = ArrayList<Int>()
        val stm = p.stm
        for (m in naiveMoves(p)) {
            p.make(m)
            val ok = !Gen.isAttacked(p, p.kingSq[stm], 1 - stm)
            p.unmake()
            if (ok) out.add(m)
        }
        return out
    }

    private fun perftDiff(p: Position, depth: Int, path: String): Boolean {
        val engine = Gen.legalMoves(p).sorted()
        val naive = legalNaive(p).sorted()
        if (engine != naive) {
            println("MISMATCH tại $path stm=${p.stm} fen-ish")
            val engineSet = engine.toSet(); val naiveSet = naive.toSet()
            for (m in naive) if (m !in engineSet) println("  THIẾU (engine thiếu): ${C.moveName(m)}")
            for (m in engine) if (m !in naiveSet) println("  THỪA (engine thừa): ${C.moveName(m)}")
            return false
        }
        if (depth <= 1) return true
        for (m in engine) {
            p.make(m)
            val ok = perftDiff(p, depth - 1, "$path ${C.moveName(m)}")
            p.unmake()
            if (!ok) return false
        }
        return true
    }

    @Test
    fun diffKiwipete() {
        val ok = perftDiff(Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 1, "kiwi")
        println("diffKiwipete OK=$ok")
    }
}
