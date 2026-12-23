package com.daisuco.co

import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.engine.banqi.BanqiMV
import com.daisuco.co.engine.banqi.BanqiXQ
import com.daisuco.co.engine.xiangqi.XqC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kiểm chứng luật CỜ ÚP kiểu VN (quân đi như cờ tướng đầy đủ, ăn Tướng = thắng) */
class BanqiRulesTest {

    private fun fresh(turn: Int = XqC.RED): BanqiXQ {
        val p = BanqiXQ.fresh()
        p.turn = turn
        return p
    }

    private fun pos(setup: (BanqiXQ) -> Unit, turn: Int = XqC.RED): BanqiXQ {
        val p = BanqiXQ.fresh()
        java.util.Arrays.fill(p.b, 0)
        setup(p)
        p.turn = turn
        p.undone.clear()
        return p
    }

    private fun open(type: Int, color: Int) = BanqiC.openPiece(type, color)
    private fun hid(type: Int, color: Int) = BanqiC.hiddenPiece(type, color)

    private fun movesOf(p: BanqiXQ, s: Int): List<Int> =
        p.legalActions().filter { !BanqiMV.isFlip(it) && BanqiMV.from(it) == s }.map { BanqiMV.to(it) }

    @Test
    fun freshAllHiddenAtStandardPositions() {
        val p = fresh()
        var hidden = 0
        var reds = 0; var blacks = 0
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc != 0) {
                assertTrue(BanqiC.isHidden(pc)); hidden++
                if (BanqiC.colorOf(pc) == XqC.RED) reds++ else blacks++
            }
        }
        assertEquals(32, hidden)
        assertEquals(16, reds); assertEquals(16, blacks)
    }

    @Test
    fun flipRevealsAndWaitsForMove() {
        val p = pos({ t ->
            t.b[44] = hid(XqC.R, XqC.RED)
        }, turn = XqC.RED)
        val flip = p.legalActions().firstOrNull { BanqiMV.isFlip(it) && BanqiMV.from(it) == 44 }
        assertTrue(flip != null)
        p.make(flip!!)
        assertFalse(BanqiC.isHidden(p.b[44]))
        assertEquals(44, p.pending)     // phải đi quân vừa lật
        assertEquals(XqC.RED, p.turn)   // vẫn lượt đỏ
        assertTrue(p.legalActions().all { BanqiMV.from(it) == 44 && !BanqiMV.isFlip(it) })
    }

    @Test
    fun hiddenEnemyBlocksAndCannotBeCaptured() {
        val p = pos({ t ->
            t.b[45] = open(XqC.R, XqC.RED)   // Xe đỏ (5,0)
            t.b[36] = hid(XqC.P, XqC.BLACK)  // quân úp đen ngay trước (4,0): chặn, không bị ăn
            t.b[27] = open(XqC.K, XqC.BLACK) // Tướng đen sau quân úp — Xe không xuyên được
        }, turn = XqC.RED)
        val tos = movesOf(p, 45)
        assertFalse(tos.contains(36)) // không ăn được quân úp
        assertFalse(tos.contains(27)) // không xuyên qua quân úp
        assertTrue(tos.contains(46))   // vẫn trượt ngang tự do
    }

    @Test
    fun revealedEnemyCanBeCaptured() {
        val p = pos({ t ->
            t.b[45] = open(XqC.R, XqC.RED)
            t.b[36] = open(XqC.P, XqC.BLACK) // đã lật → ăn được
        }, turn = XqC.RED)
        assertTrue(movesOf(p, 45).contains(36))
        val captured = p.make(BanqiMV.mv(45, 36, false))
        assertEquals(open(XqC.P, XqC.BLACK), captured)
    }

    @Test
    fun knightMovesLikeXiangqiWithLegBlock() {
        val p = pos({ t ->
            t.b[40] = open(XqC.H, XqC.RED)  // mã (4,4)
            t.b[31] = hid(XqC.P, XqC.BLACK) // quân úp ngay chân mã (3,4) → chặn cả 2 nước lên
        }, turn = XqC.RED)
        val tos = movesOf(p, 40)
        assertFalse(tos.contains(21)) // (2,3) bị chặn chân
        assertFalse(tos.contains(23)) // (2,5) bị chặn chân
        assertTrue(tos.contains(29))   // (3,2) chân (4,3) trống
        assertTrue(tos.contains(57))   // (6,3) chân (5,4) trống
    }

    @Test
    fun cannonNeedsScreenForCaptureButSlidesFree() {
        val p = pos({ t ->
            t.b[45] = open(XqC.C, XqC.RED)   // pháo (5,0)
            t.b[36] = open(XqC.P, XqC.BLACK)  // ngòi (4,0)
            t.b[27] = open(XqC.K, XqC.BLACK)  // Tướng đen sau ngòi (3,0)
        }, turn = XqC.RED)
        val tos = movesOf(p, 45)
        assertFalse(tos.contains(36)) // không vào được ô có quân, không ăn ngòi
        assertTrue(tos.contains(27))   // ăn Tướng đen qua ngòi
        assertTrue(tos.contains(46))   // trượt ngang tự do
    }

    @Test
    fun eatingKingWinsFlagThroughController() {
        val p = pos({ t ->
            t.b[45] = open(XqC.R, XqC.RED)
            t.b[36] = open(XqC.K, XqC.BLACK)
        }, turn = XqC.RED)
        val m = p.legalActions().first { !BanqiMV.isFlip(it) && BanqiMV.to(it) == 36 }
        val captured = p.make(m)
        assertEquals(open(XqC.K, XqC.BLACK), captured)
    }

    @Test
    fun flipWithNoLegalMovesPassesTurn() {
        val p = pos({ t ->
            t.b[0] = hid(XqC.K, XqC.RED)     // quân úp TƯỚNG ở góc
            t.b[1] = open(XqC.P, XqC.BLACK)  // bị chặn cả 2 hướng
            t.b[9] = open(XqC.P, XqC.BLACK)
            t.b[88] = open(XqC.R, XqC.BLACK) // đen có nước đi khác
        }, turn = XqC.RED)
        val flip = p.legalActions().firstOrNull { BanqiMV.isFlip(it) && BanqiMV.from(it) == 0 }
        assertTrue(flip != null)
        p.make(flip!!)
        assertEquals(XqC.RED, p.turn) // chưa đổi lượt
        assertTrue(p.passIfStuck())   // tướng vừa lật không đi được → mất lượt
        assertEquals(XqC.BLACK, p.turn)
    }

    @Test
    fun aiReturnsLegalActionAndDoesNotPeek() {
        val p = fresh(turn = XqC.RED)
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, XqC.RED, 0, 0.0)
        assertTrue(m != 0)
        assertTrue(m in p.legalActions())

        // Hai bàn GIỐNG HẾT NHAU, chỉ khác LOẠI quân úp của địch → AI ra cùng nước
        fun fixed(enemyTypeAt0: Int): BanqiXQ {
            val p2 = fresh(turn = XqC.RED)
            p2.b[0] = BanqiC.hiddenPiece(enemyTypeAt0, XqC.BLACK)
            return p2
        }
        val a1 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.P), XqC.RED, 0, 0.0)
        val a2 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.R), XqC.RED, 0, 0.0)
        assertEquals("AI không được nhìn loại quân úp của đối phương", a1, a2)
    }
}
