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
    fun freshShufflesTypesWithinEachSide() {
        val p = fresh()
        val redTypes = ArrayList<Int>(); val blackTypes = ArrayList<Int>()
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0) continue
            if (BanqiC.colorOf(pc) == XqC.RED) redTypes.add(BanqiC.typeOf(pc))
            else blackTypes.add(BanqiC.typeOf(pc))
        }
        val expected = listOf(
            XqC.K, XqC.A, XqC.A, XqC.E, XqC.E, XqC.H, XqC.H,
            XqC.R, XqC.R, XqC.C, XqC.C, XqC.P, XqC.P, XqC.P, XqC.P, XqC.P
        ).sorted()
        assertEquals(expected, redTypes.sorted())
        assertEquals(expected, blackTypes.sorted())
    }

    @Test
    fun blindMoveUsesNominalMovementThenReveals() {
        val p = pos({ t ->
            t.b[54] = hid(XqC.H, XqC.RED)   // ô TỐT đỏ (6,0) nhưng thật ra là MÃ
        }, turn = XqC.RED)
        // Đi mù theo luật ô tốt: tiến 1 bước (54→45); KHÔNG được đi chữ L của mã
        val blind = p.legalActions().firstOrNull {
            !BanqiMV.isFlip(it) && BanqiMV.isBlind(it) && BanqiMV.from(it) == 54 && BanqiMV.to(it) == 45
        }
        assertTrue(blind != null)
        for (lt in listOf(37, 47, 65, 73)) { // 4 nước chữ L của mã thật
            assertFalse(p.legalActions().contains(BanqiMV.mv(54, lt, false)))
        }
        val captured = p.make(blind!!)
        assertEquals(0, captured)
        assertFalse(BanqiC.isHidden(p.b[45]))        // đến nơi thì MỞ MẶT
        assertEquals(XqC.H, BanqiC.typeOf(p.b[45]))  // hiện ra MÃ (loại thật bất ngờ)
        assertEquals(XqC.BLACK, p.turn)
        assertEquals(-1, p.pending)
    }

    @Test
    fun blindMoveCanCaptureHiddenEnemy() {
        val p = pos({ t ->
            t.b[54] = hid(XqC.R, XqC.RED)     // ô tốt, thật ra là XE
            t.b[45] = hid(XqC.P, XqC.BLACK)   // quân ÚP đen ngay trước — đi mù vẫn ăn được
        }, turn = XqC.RED)
        val blind = p.legalActions().firstOrNull {
            BanqiMV.isBlind(it) && BanqiMV.from(it) == 54 && BanqiMV.to(it) == 45
        }
        assertTrue(blind != null)
        val captured = p.make(blind!!)
        assertEquals(hid(XqC.P, XqC.BLACK), captured)
        assertEquals(XqC.R, BanqiC.typeOf(p.b[45]))  // quân mình đến nơi mở mặt: xe đỏ
        assertFalse(BanqiC.isHidden(p.b[45]))
    }

    @Test
    fun eatingHiddenGeneralWinsImmediately() {
        val p = pos({ t ->
            t.b[45] = open(XqC.R, XqC.RED)
            t.b[36] = hid(XqC.K, XqC.BLACK)  // TƯỚNG đen còn ÚP — xe đỏ ăn trúng là thắng
        }, turn = XqC.RED)
        val m = p.legalActions().first { !BanqiMV.isFlip(it) && BanqiMV.to(it) == 36 }
        val captured = p.make(m)
        assertEquals(hid(XqC.K, XqC.BLACK), captured)
        assertEquals(XqC.K, BanqiC.typeOf(captured)) // controller sẽ kết thúc: ăn Tướng = thắng
    }

    @Test
    fun cannonCanCaptureHiddenPieceBehindScreen() {
        val p = pos({ t ->
            t.b[45] = open(XqC.C, XqC.RED)
            t.b[36] = open(XqC.P, XqC.BLACK)  // ngòi (đã lật)
            t.b[27] = hid(XqC.H, XqC.BLACK)   // quân úp đen sau ngòi — pháo vẫn ăn được
        }, turn = XqC.RED)
        assertTrue(movesOf(p, 45).contains(27))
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
    fun hiddenEnemyCanBeCapturedLikeNormal() {
        val p = pos({ t ->
            t.b[45] = open(XqC.R, XqC.RED)   // Xe đỏ (5,0)
            t.b[36] = hid(XqC.P, XqC.BLACK)  // quân úp đen ngay trước (4,0): ĂN ĐƯỢC như bình thường
            t.b[27] = open(XqC.K, XqC.BLACK) // Tướng đen sau quân úp
            t.b[46] = hid(XqC.P, XqC.RED)    // quân úp CỦA MÌNH: chỉ chặn, không tự ăn
        }, turn = XqC.RED)
        val tos = movesOf(p, 45)
        assertTrue(tos.contains(36))  // ăn quân địch CÒN ÚP
        assertFalse(tos.contains(46)) // quân nhà dù úp vẫn chỉ chặn
        assertFalse(tos.contains(27)) // bị quân úp chặn → không xuyên được
        val captured = p.make(BanqiMV.mv(45, 36, false))
        assertEquals(hid(XqC.P, XqC.BLACK), captured) // ăn xong mới lộ: tốt đen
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
            t.b[0] = hid(XqC.K, XqC.RED)    // quân úp TƯỚNG ở góc
            t.b[1] = open(XqC.P, XqC.RED)   // quân NHÀ chặn 2 hướng (quân địch thì tướng ăn được!)
            t.b[9] = open(XqC.P, XqC.RED)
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
    fun advisorMovesDiagonallyAnywhere() {
        val p = pos({ t ->
            t.b[40] = open(XqC.A, XqC.RED)  // sĩ đỏ ở giữa bàn (4,4)
        }, turn = XqC.RED)
        val tos = movesOf(p, 40)
        assertTrue(tos.contains(30)); assertTrue(tos.contains(32))  // chéo lên
        assertTrue(tos.contains(48)); assertTrue(tos.contains(50))  // chéo xuống — không bị nhốt cung
    }

    @Test
    fun elephantMovesDiagonallyAcrossRiver() {
        val p = pos({ t ->
            t.b[40] = open(XqC.E, XqC.RED)   // tượng đỏ (4,4)
            t.b[30] = hid(XqC.P, XqC.BLACK)  // cản mắt ở (3,3)
        }, turn = XqC.RED)
        val tos = movesOf(p, 40)
        assertTrue(tos.contains(24))  // (2,6) QUA SÔNG được
        assertTrue(tos.contains(56))  // (6,2)
        assertTrue(tos.contains(60))  // (6,6)
        assertFalse(tos.contains(20)) // (2,2) bị cản mắt → không đi được
    }

    @Test
    fun generalMovesAnywhereOneStep() {
        val p = pos({ t ->
            t.b[40] = open(XqC.K, XqC.RED)  // tướng đỏ giữa bàn
        }, turn = XqC.RED)
        val tos = movesOf(p, 40)
        assertTrue(tos.contains(31)); assertTrue(tos.contains(49))
        assertTrue(tos.contains(39)); assertTrue(tos.contains(41))
    }

    @Test
    fun randomGameSimulationNeverStalls() {
        val rnd = java.util.Random(2026)
        var endedGames = 0
        for (game in 0 until 30) {
            val p = BanqiXQ.fresh()
            var actions = 0
            var ended = false
            while (actions < 400) {
                val acts = p.legalActions()
                if (acts.isEmpty()) { ended = true; break } // hết nước thật sự = kết thúc
                val m = acts[rnd.nextInt(acts.size)]
                val captured = p.make(m)
                if (captured != 0 && XqC.typeOf(captured) == XqC.K) { ended = true; break }
                if (BanqiMV.isFlip(m)) p.passIfStuck()
                // BẤT BIẾN: pha pending thì BẮT BUỘC còn nước đi cho quân vừa lật
                if (p.pending >= 0) {
                    assertTrue(
                        "Ván $game nước $actions: pending tại ${p.pending} nhưng không còn nước hợp lệ",
                        p.legalActions().isNotEmpty()
                    )
                }
                actions++
            }
            if (ended) endedGames++
        }
        // Hòa kéo dài (đi qua đi lại lại) là hợp lệ; nhưng phải có ván kết thúc được
        assertTrue("30 ván random mà không ván nào kết thúc?", endedGames > 0)
    }

    @Test
    fun aiReturnsLegalActionAndDoesNotPeek() {
        val p = fresh(turn = XqC.RED)
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, XqC.RED, 0, 0.0)
        assertTrue(m != 0)
        assertTrue(m in p.legalActions())

        // Hai bản sao CÙNG MỘT bàn (xáo quân giữ nguyên), chỉ khác LOẠI quân úp
        // tại ô 0 của địch → AI phải ra CÙNG nước (không nhìn trộm quân úp)
        fun fixed(enemyTypeAt0: Int): BanqiXQ {
            val p2 = BanqiXQ()
            p2.restore(p.copyBoard(), p.pending, p.turn)
            p2.b[0] = BanqiC.hiddenPiece(enemyTypeAt0, XqC.BLACK)
            return p2
        }
        val a1 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.P), XqC.RED, 0, 0.0)
        val a2 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.R), XqC.RED, 0, 0.0)
        assertEquals("AI không được nhìn loại quân úp của đối phương", a1, a2)
    }
}
