package com.daisuco.co

import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.engine.banqi.BanqiPosition
import com.daisuco.co.engine.xiangqi.XqC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kiểm chứng luật CỜ ÚP */
class BanqiRulesTest {

    private fun pos(setup: (BanqiPosition) -> Unit, turn: Int = BanqiC.RED): BanqiPosition {
        val p = BanqiPosition.fresh()
        java.util.Arrays.fill(p.b, 0)
        setup(p)
        p.turn = turn
        p.undone.clear()
        return p
    }

    @Test
    fun freshHas32Hidden() {
        val p = BanqiPosition.fresh()
        assertEquals(32, p.hiddenCount())
        val counts = IntArray(8)
        for (s in 0 until BanqiC.SIZE) counts[XqC.typeOf(p.b[s])]++
        assertEquals(2, counts[XqC.K])
        assertEquals(4, counts[XqC.A])
        assertEquals(4, counts[XqC.E])
        assertEquals(4, counts[XqC.R])
        assertEquals(4, counts[XqC.H])
        assertEquals(4, counts[XqC.C])
        assertEquals(10, counts[XqC.P])
    }

    @Test
    fun rankRules() {
        val p = BanqiPosition.fresh()
        val k = BanqiC.openPiece(XqC.K, BanqiC.RED)
        val a = BanqiC.openPiece(XqC.A, BanqiC.BLACK)
        val r = BanqiC.openPiece(XqC.R, BanqiC.RED)
        val s = BanqiC.openPiece(XqC.P, BanqiC.RED)
        assertTrue(BanqiC.canCapture(k, a))   // tướng ăn sĩ
        assertFalse(BanqiC.canCapture(a, k))  // sĩ không ăn tướng
        assertTrue(BanqiC.canCapture(r, r))   // cùng cấp ăn nhau
        assertTrue(BanqiC.canCapture(s, k))   // CHỐT ĂN ĐƯỢC TƯỚNG (ngoại lệ)
        assertFalse(BanqiC.canCapture(s, a))  // chốt không ăn sĩ
        assertTrue(BanqiC.canCapture(a, r))   // sĩ hạng 2 ăn được xe hạng 4
    }

    @Test
    fun cannonRules() {
        val p = BanqiPosition.fresh()
        val c = BanqiC.openPiece(XqC.C, BanqiC.RED)
        val k = BanqiC.openPiece(XqC.K, BanqiC.BLACK)
        val s = BanqiC.openPiece(XqC.P, BanqiC.BLACK)
        val a = BanqiC.openPiece(XqC.A, BanqiC.BLACK)
        // Pháo ăn bằng ngòi: MỌI quân đã lật (kể cả Tướng) TRỪ Chốt
        assertTrue(BanqiC.cannonCanCapture(k))
        assertTrue(BanqiC.cannonCanCapture(a))
        assertTrue(BanqiC.cannonCanCapture(c)) // pháo ăn pháo
        assertFalse(BanqiC.cannonCanCapture(s))
        // Chốt không ăn Tướng là chuyện khác: pháo kề chốt vẫn KHÔNG ăn (hạng)
        assertFalse(BanqiC.canCapture(c, s))
    }

    @Test
    fun flipActionBecomesYours() {
        val p = pos({ p ->
            p.b[0] = BanqiC.hiddenPiece(XqC.R, BanqiC.RED)
        }, turn = BanqiC.RED)
        val flip = p.legalActions().firstOrNull { BanqiC.isFlip(it) && BanqiC.from(it) == 0 }
        assertTrue(flip != null)
        p.make(flip!!)
        assertFalse(BanqiC.isHidden(p.b[0]))
        assertEquals(BanqiC.RED, XqC.colorOf(p.b[0])) // thành màu người lật
        assertEquals(BanqiC.BLACK, p.turn)
    }

    @Test
    fun cannonNeedsScreenAndCannotEatSoldier() {
        val p = pos({ p ->
            p.b[0] = BanqiC.openPiece(XqC.C, BanqiC.RED)
            p.b[4] = BanqiC.openPiece(XqC.A, BanqiC.RED)   // ngòi (quân mình — vẫn làm ngòi)
            p.b[8] = BanqiC.openPiece(XqC.P, BanqiC.BLACK) // chốt đen sau ngòi
        })
        val actions = p.legalActions()
        val eatSoldier = actions.any { !BanqiC.isFlip(it) && BanqiC.from(it) == 0 && BanqiC.to(it) == 8 }
        assertFalse("Pháo không được ăn Chốt", eatSoldier)

        // Đổi chốt thành TƯỚNG đen → pháo vẫn ăn được (ngòi không xét hạng)
        p.b[8] = BanqiC.openPiece(XqC.K, BanqiC.BLACK)
        val actions2 = p.legalActions()
        val eatKing = actions2.any { !BanqiC.isFlip(it) && BanqiC.from(it) == 0 && BanqiC.to(it) == 8 }
        assertTrue("Pháo ăn Tướng qua ngòi (không xét hạng)", eatKing)
    }

    @Test
    fun cannonScreenCanBeHidden() {
        val p = pos({ p ->
            p.b[0] = BanqiC.openPiece(XqC.C, BanqiC.RED)
            p.b[4] = BanqiC.hiddenPiece(XqC.R, BanqiC.BLACK) // NGÌI LÀ QUÂN ÚP — vẫn làm ngòi
            p.b[8] = BanqiC.openPiece(XqC.H, BanqiC.BLACK)   // mã đen sau ngòi → bị ăn
        })
        val actions = p.legalActions()
        assertTrue(actions.any { !BanqiC.isFlip(it) && BanqiC.from(it) == 0 && BanqiC.to(it) == 8 })
    }

    @Test
    fun hiddenBlocksMovementAndCannotBeCaptured() {
        val p = pos({ p ->
            p.b[0] = BanqiC.openPiece(XqC.K, BanqiC.RED)
            p.b[1] = BanqiC.hiddenPiece(XqC.R, BanqiC.BLACK) // quân úp chặn
        }, turn = BanqiC.RED)
        val actions = p.legalActions()
        assertFalse(actions.any { !BanqiC.isFlip(it) && BanqiC.to(it) == 1 })
    }

    @Test
    fun soldierEatsKingAdjacent() {
        val p = pos({ p ->
            p.b[0] = BanqiC.openPiece(XqC.P, BanqiC.BLACK)
            p.b[1] = BanqiC.openPiece(XqC.K, BanqiC.RED)
        }, turn = BanqiC.BLACK)
        val actions = p.legalActions().filter { !BanqiC.isFlip(it) }
        assertTrue(actions.any { BanqiC.from(it) == 0 && BanqiC.to(it) == 1 })
    }

    @Test
    fun makeCaptureAndUndo() {
        val p = pos({ p ->
            p.b[0] = BanqiC.openPiece(XqC.R, BanqiC.RED)
            p.b[1] = BanqiC.openPiece(XqC.H, BanqiC.BLACK)
        }, turn = BanqiC.RED)
        val before = p.copyBoard()
        val m = p.legalActions().first { !BanqiC.isFlip(it) && BanqiC.to(it) == 1 }
        val captured = p.make(m)
        assertEquals(BanqiC.openPiece(XqC.H, BanqiC.BLACK), captured)
        assertEquals(BanqiC.openPiece(XqC.R, BanqiC.RED), p.b[1])
        assertEquals(BanqiC.BLACK, p.turn)
        p.undoOne()
        assertEquals(before.toList(), p.b.toList())
        assertEquals(BanqiC.RED, p.turn)
    }

    @Test
    fun aiReturnsLegalAction() {
        val p = BanqiPosition.fresh()
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, BanqiC.RED, 0, 0.0)
        assertTrue(m != 0)
        assertTrue(m in p.legalActions())
    }

    @Test
    fun aiDoesNotPeekHiddenColors() {
        // 2 thế cờ chỉ khác MÀU của quân úp → AI (không nhìn màu ẩn) phải ra cùng nước
        val base = BanqiPosition.fresh(); for (i in 0 until BanqiC.SIZE) base.b[i] = BanqiC.hiddenPiece(XqC.P, i % 2); base.turn = BanqiC.RED; base.undone.clear()
        val p1 = BanqiPosition.fresh(); p1.restore(base.copyBoard(), BanqiC.RED); p1.b[5] = BanqiC.hiddenPiece(XqC.K, BanqiC.BLACK); p1.undone.clear()
        val p2 = BanqiPosition.fresh(); p2.restore(base.copyBoard(), BanqiC.RED); p2.b[5] = BanqiC.hiddenPiece(XqC.K, BanqiC.RED); p2.undone.clear()
        val m1 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p1, BanqiC.RED, 0, 0.0)
        val m2 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p2, BanqiC.RED, 0, 0.0)
        assertEquals("AI không được nhìn màu quân úp", m1, m2)
    }
}
