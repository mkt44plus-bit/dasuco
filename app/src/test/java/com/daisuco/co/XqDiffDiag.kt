package com.daisuco.co

import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.engine.xiangqi.XqGen
import com.daisuco.co.engine.xiangqi.XqPosition
import org.junit.Test

/** So sánh sinh nước engine với bộ sinh "ngây thơ" viết độc lập để tìm bug perft d3 */
class XqDiffDiag {

    /** Bộ sinh độc lập: xét từng (quân, ô đích) theo luật cơ bản */
    private fun naiveMoves(p: XqPosition): ArrayList<Int> {
        val out = ArrayList<Int>()
        val stm = p.stm
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || XqC.colorOf(pc) != stm) continue
            val t = XqC.typeOf(pc)
            val r = XqC.row(s); val c = XqC.col(s)
            for (d in 0 until 90) {
                val tr = XqC.row(d); val tc = XqC.col(d)
                val dest = p.b[d]
                if (dest != 0 && XqC.colorOf(dest) == stm) continue
                val dr = tr - r; val dc = tc - c
                val ok = when (t) {
                    XqC.K -> XqC.inPalace(d, stm) && kotlin.math.abs(dr) + kotlin.math.abs(dc) == 1
                    XqC.A -> XqC.inPalace(d, stm) && kotlin.math.abs(dr) == 1 && kotlin.math.abs(dc) == 1
                    XqC.E -> XqC.ownHalf(d, stm) && kotlin.math.abs(dr) == 2 && kotlin.math.abs(dc) == 2 &&
                        p.b[(r + dr / 2) * 9 + (c + dc / 2)] == 0
                    XqC.H -> {
                        val ad = kotlin.math.abs(dr); val ac = kotlin.math.abs(dc)
                        ((ad == 2 && ac == 1) || (ad == 1 && ac == 2)) &&
                            (if (ad == 2) p.b[(r + dr / 2) * 9 + c] == 0 else p.b[r * 9 + (c + dc / 2)] == 0)
                    }
                    XqC.R -> {
                        if (dr != 0 && dc != 0) false
                        else {
                            var blocked = false
                            val stepR = dr.coerceIn(-1, 1); val stepC = dc.coerceIn(-1, 1)
                            var rr = r + stepR; var cc = c + stepC
                            while (rr != tr || cc != tc) {
                                if (p.b[rr * 9 + cc] != 0) { blocked = true; break }
                                rr += stepR; cc += stepC
                            }
                            !blocked
                        }
                    }
                    XqC.C -> {
                        if (dr != 0 && dc != 0) false
                        else {
                            var screens = 0
                            val stepR = dr.coerceIn(-1, 1); val stepC = dc.coerceIn(-1, 1)
                            var rr = r + stepR; var cc = c + stepC
                            while (rr != tr || cc != tc) {
                                if (p.b[rr * 9 + cc] != 0) screens++
                                rr += stepR; cc += stepC
                            }
                            if (dest == 0) screens == 0          // đi thường: đường trống
                            else screens == 1                     // ăn: đúng 1 ngòi
                        }
                    }
                    XqC.P -> {
                        val fwd = if (stm == XqC.RED) -1 else 1
                        (dc == 0 && dr == fwd) ||
                            (XqC.crossed(s, stm) && dr == 0 && kotlin.math.abs(dc) == 1)
                    }
                    else -> false
                }
                if (ok) out.add(XqC.mv(s, d))
            }
        }
        return out
    }

    private fun legalNaive(p: XqPosition): ArrayList<Int> {
        val out = ArrayList<Int>()
        val stm = p.stm
        for (m in naiveMoves(p)) {
            p.make(m)
            val ok = !p.kingsFacing() && !XqGen.isAttacked(p, p.findKing(stm), 1 - stm)
            p.unmake()
            if (ok) out.add(m)
        }
        return out
    }

    private fun perftDiff(p: XqPosition, depth: Int): Boolean {
        val engine = XqGen.legalMoves(p).sorted()
        val naive = legalNaive(p).sorted()
        if (engine != naive) {
            println("MISMATCH tại depth=$depth stm=${p.stm}")
            println(" pos=${p.b.toList().joinToString("") { if (it == 0) "." else Character.toString("KAEHRCPpcehr cp"[0]) }}")
            val engineSet = engine.toSet(); val naiveSet = naive.toSet()
            for (m in naive) if (m !in engineSet) println("  thiếu: ${XqC.from(m)}->${XqC.to(m)}")
            for (m in engine) if (m !in naiveSet) println("  thừa: ${XqC.from(m)}->${XqC.to(m)}")
            return false
        }
        if (depth <= 1) return true
        for (m in engine) {
            p.make(m)
            val ok = perftDiff(p, depth - 1)
            p.unmake()
            if (!ok) return false
        }
        return true
    }

    @Test
    fun diffDepth3() {
        val p = XqPosition.initial()
        val ok = perftDiff(p, 3)
        println("diffDepth3 OK=$ok")
    }
}
