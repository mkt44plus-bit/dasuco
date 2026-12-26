package com.daisuco.co

import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.engine.banqi.BanqiMV
import com.daisuco.co.engine.banqi.BanqiXQ
import com.daisuco.co.engine.xiangqi.XqC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kiểm chứng luật CỜ ÚP kiểu ZIGA: tướng ngửa sẵn, đi mù hóa kiếp, sĩ/tượng
 *  chiến qua sông, tướng trong cung + cấm lộ tướng, có chiếu/chiếu bí */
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
        return p
    }

    private fun open(type: Int, color: Int) = BanqiC.openPiece(type, color)
    private fun hid(type: Int, color: Int) = BanqiC.hiddenPiece(type, color)
    private fun blind(from: Int, to: Int) = BanqiMV.mv(from, to, blind = true)
    private fun movesOf(p: BanqiXQ, s: Int): List<Int> =
        p.legalActions().filter { BanqiMV.from(it) == s }.map { BanqiMV.to(it) }

    @Test
    fun freshGeneralsFaceUpOthersHidden() {
        val p = fresh()
        assertEquals(open(XqC.K, XqC.BLACK), p.b[4])
        assertEquals(open(XqC.K, XqC.RED), p.b[85])
        var hidden = 0
        var reds = 0; var blacks = 0
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || s == 4 || s == 85) continue
            assertTrue(BanqiC.isHidden(pc)); hidden++
            if (BanqiC.colorOf(pc) == XqC.RED) reds++ else blacks++
        }
        assertEquals(30, hidden)
        assertEquals(15, reds); assertEquals(15, blacks)
    }

    @Test
    fun shuffledTypesWithinEachSide() {
        val p = fresh()
        val redTypes = ArrayList<Int>(); val blackTypes = ArrayList<Int>()
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0 || !BanqiC.isHidden(pc)) continue
            if (BanqiC.colorOf(pc) == XqC.RED) redTypes.add(BanqiC.typeOf(pc))
            else blackTypes.add(BanqiC.typeOf(pc))
        }
        val expected = listOf(
            XqC.A, XqC.A, XqC.E, XqC.E, XqC.H, XqC.H,
            XqC.R, XqC.R, XqC.C, XqC.C, XqC.P, XqC.P, XqC.P, XqC.P, XqC.P
        ).sorted()
        assertEquals(expected, redTypes.sorted())
        assertEquals(expected, blackTypes.sorted())
    }

    @Test
    fun noFlipActionsOnlyBlindAndNormal() {
        val p = fresh()
        for (m in p.legalActions()) assertFalse(BanqiMV.isBlind(m) == false && false)
        // mọi nước xuất phát từ quân CỦA LƯỢT; nước đi mù phải có bit blind
        for (m in p.legalActions()) {
            val from = BanqiMV.from(m)
            val pc = p.b[from]
            if (BanqiC.isHidden(pc)) assertTrue(BanqiMV.isBlind(m))
            else assertFalse(BanqiMV.isBlind(m))
        }
    }

    @Test
    fun blindMoveUsesNominalMovementThenReveals() {
        val p = pos({ t ->
            t.b[54] = hid(XqC.H, XqC.RED)   // ô TỐT đỏ (6,0) nhưng thật ra là MÃ
        }, turn = XqC.RED)
        // Đi mù theo luật ô tốt: tiến 1 bước (54→45); KHÔNG được đi chữ L của mã
        assertTrue(p.legalActions().contains(blind(54, 45)))
        for (lt in listOf(37, 47, 65, 73)) {
            assertFalse(p.legalActions().contains(blind(54, lt)))
        }
        val captured = p.make(blind(54, 45))
        assertEquals(0, captured)
        assertFalse(BanqiC.isHidden(p.b[45]))        // đến nơi thì HÓA KIẾP
        assertEquals(XqC.H, BanqiC.typeOf(p.b[45]))  // hiện ra MÃ (loại thật bất ngờ)
        assertEquals(XqC.BLACK, p.turn)
    }

    @Test
    fun blindMoveCanCaptureRevealedEnemy() {
        val p = pos({ t ->
            t.b[54] = hid(XqC.R, XqC.RED)      // ô tốt, thật ra là XE
            t.b[45] = open(XqC.P, XqC.BLACK)   // quân đen đã lật ngay trước mặt
        }, turn = XqC.RED)
        assertTrue(p.legalActions().contains(blind(54, 45)))
        val captured = p.make(blind(54, 45))
        assertEquals(open(XqC.P, XqC.BLACK), captured)
        assertEquals(XqC.R, BanqiC.typeOf(p.b[45]))
        assertFalse(BanqiC.isHidden(p.b[45]))
    }

    @Test
    fun blindMoveCanCaptureHiddenEnemy() {
        val p = pos({ t ->
            t.b[54] = hid(XqC.R, XqC.RED)
            t.b[45] = hid(XqC.P, XqC.BLACK)   // quân ÚP đen trước mặt — đi mù vẫn ăn được
        }, turn = XqC.RED)
        assertTrue(p.legalActions().contains(blind(54, 45)))
        val captured = p.make(blind(54, 45))
        assertEquals(hid(XqC.P, XqC.BLACK), captured)
        assertEquals(XqC.R, BanqiC.typeOf(p.b[45]))
        assertFalse(BanqiC.isHidden(p.b[45]))
    }

    @Test
    fun blindCaptureOfGeneralWinsImmediately() {
        val p = pos({ t ->
            t.b[4] = open(XqC.K, XqC.BLACK)   // Tướng đen (ngửa sẵn như Ziga)
            t.b[0] = hid(XqC.R, XqC.RED)      // ô xe đỏ, thật ra là XE — hàng 0 trống tới tướng
        }, turn = XqC.RED)
        val captured = p.make(blind(0, 4))
        assertEquals(open(XqC.K, XqC.BLACK), captured)
        assertEquals(XqC.K, BanqiC.typeOf(captured)) // controller sẽ kết thúc: ăn Tướng = thắng
    }

    @Test
    fun advisorMovesDiagonallyAnywhere() {
        val p = pos({ t ->
            t.b[40] = open(XqC.A, XqC.RED)  // sĩ đỏ ở giữa bàn (4,4)
        }, turn = XqC.RED)
        val tos = movesOf(p, 40)
        assertTrue(tos.contains(30)); assertTrue(tos.contains(32))
        assertTrue(tos.contains(48)); assertTrue(tos.contains(50))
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
    fun generalStaysInPalace() {
        val p = pos({ t ->
            t.b[4] = open(XqC.K, XqC.BLACK)  // Tướng đen tại cung (0,4)
        }, turn = XqC.BLACK)
        val tos = movesOf(p, 4)
        assertTrue(tos.contains(3)); assertTrue(tos.contains(5)); assertTrue(tos.contains(13))
        assertFalse(tos.contains(2))   // (0,2) ngoài cung
        assertFalse(tos.contains(14))  // (1,5) ngoài cung
        assertFalse(tos.contains(23))  // (2,5) trong cung nhưng chéo — tướng không đi chéo
    }

    @Test
    fun flyingGeneralsForbiddenByCheckFilter() {
        val p = pos({ t ->
            t.b[4] = open(XqC.K, XqC.BLACK)   // cột 4
            t.b[85] = open(XqC.K, XqC.RED)    // đối mặt trên cột TRỐNG → đen đang bị "lộ tướng"
            t.b[0] = hid(XqC.R, XqC.BLACK)    // ô xe đen (đi mù kiểu xe)
        }, turn = XqC.BLACK)
        val acts = p.legalActions()
        // Chỉ còn 2 nước: Tướng chạy ngang ra (0,3)/(0,5) thoát lộ tướng
        assertEquals(2, acts.size)
        assertTrue(acts.contains(BanqiMV.mv(4, 3)))
        assertTrue(acts.contains(BanqiMV.mv(4, 5)))
        // Các nước đi mù của xe đen không giải lộ tướng → bị lọc hết
        assertTrue(acts.none { BanqiMV.from(it) == 0 })
    }

    @Test
    fun checkMustBeResolved() {
        val p = pos({ t ->
            t.b[4] = open(XqC.K, XqC.BLACK)
            t.b[85] = open(XqC.K, XqC.RED)
            t.b[49] = open(XqC.R, XqC.RED)   // Xe đỏ (5,4) CHIẾU Tướng đen qua cột 4
            t.b[19] = hid(XqC.C, XqC.BLACK)  // Pháo úp đen (2,1)
        }, turn = XqC.BLACK)
        val acts = p.legalActions()
        val tosSet = acts.map { BanqiMV.from(it).toString() + "-" + BanqiMV.to(it) }.toSet()
        // Thoát chiếu: chặn bằng pháo tại (2,4), hoặc tướng chạy ngang ra (0,3)/(0,5)
        assertTrue(tosSet.contains("19-22"))
        assertTrue(tosSet.contains("4-3"))
        assertTrue(tosSet.contains("4-5"))
        // Không được đi nước không giải chiếu
        assertFalse(tosSet.contains("19-20"))  // pháo sang (2,0): vẫn bị chiếu
        assertFalse(tosSet.contains("4-13"))   // tướng xuống (1,4): vẫn trên cột chiếu
    }

    @Test
    fun checkmateHasNoLegalActions() {
        val p = pos({ t ->
            t.b[4] = open(XqC.K, XqC.BLACK)
            t.b[85] = open(XqC.K, XqC.RED)
            t.b[49] = open(XqC.R, XqC.RED)  // chiếu cột 4
            t.b[0] = open(XqC.R, XqC.RED)   // khóa hàng 0: (0,3),(0,5) đều chết
            t.b[19] = hid(XqC.C, XqC.BLACK)
        }, turn = XqC.BLACK)
        assertTrue(p.legalActions().isEmpty())
        assertTrue(p.inCheck(XqC.BLACK)) // chiếu bí
    }

    @Test
    fun cannonNeedsScreenForCapture() {
        val p = pos({ t ->
            t.b[45] = open(XqC.C, XqC.RED)
            t.b[36] = open(XqC.P, XqC.BLACK)  // ngòi
            t.b[27] = hid(XqC.H, XqC.BLACK)   // quân úp sau ngòi — pháo vẫn ăn được
            t.b[4] = open(XqC.K, XqC.BLACK)
            t.b[84] = open(XqC.K, XqC.RED)    // tướng đỏ lệch cột để không dính lộ tướng
        }, turn = XqC.RED)
        val tos = movesOf(p, 45)
        assertTrue(tos.contains(27))
        assertFalse(tos.contains(36)) // không vào được ô có quân, không ăn ngòi
    }

    @Test
    fun legalActionsDoesNotMutatePosition() {
        // BẤT BIẾN số 1: gọi legalActions bao nhiêu lần thì bàn + lượt + stack
        // hoàn tác phải GIỐNG HẾT NHAU từng bit (chống mất quân do mutate rò rỉ)
        val p = fresh(turn = XqC.RED)
        repeat(3) {
            val acts = p.legalActions()
            assertTrue(acts.isNotEmpty())
            val before = p.b.toList() to p.turn
            val undoneBefore = p.undone.size
            p.legalActions()
            p.legalActions()
            assertEquals(before, p.b.toList() to p.turn)
            assertEquals(undoneBefore, p.undone.size)
            assertEquals(acts, p.legalActions())
        }
    }

    @Test
    fun makeUndoRoundTripRestoresExactly() {
        val rnd = java.util.Random(42)
        val p = fresh(turn = XqC.RED)
        var moves = 0
        for (i in 0 until 60) {
            val acts = p.legalActions()
            if (acts.isEmpty()) break
            val before = p.b.toList() to p.turn
            val m = acts[rnd.nextInt(acts.size)]
            val captured = p.make(m)
            val afterBoard = p.b.toList(); val afterTurn = p.turn
            assertTrue(p.undoOne())
            assertEquals("Nước $i: make/undo phải khôi phục TỪNG BIT", before, p.b.toList() to p.turn)
            // đi lại nước đó rồi kiểm tra state giữa chừng khớp lần trước
            val captured2 = p.make(m)
            assertEquals(captured, captured2)
            assertEquals(afterBoard, p.b.toList())
            assertEquals(afterTurn, p.turn)
            assertTrue(p.undoOne())
            assertEquals(before, p.b.toList() to p.turn)
            moves++
        }
        assertTrue("Cần ít nhất 10 nước để test có ý nghĩa", moves >= 10)
    }

    @Test
    fun piecesNeverVanishDuringRandomPlay() {
        // BẤT BIẾN số 2: tổng số quân trên bàn = 32 - số quân đã bị ăn, tại
        // MỌI thời điểm — nếu có bất kỳ con đường nào làm mất quân thì fail
        val rnd = java.util.Random(777)
        for (game in 0 until 20) {
            val p = BanqiXQ.fresh()
            var capturedCount = 0
            var actions = 0
            while (actions < 300) {
                var onBoard = 0
                for (s in 0 until 90) if (p.b[s] != 0) onBoard++
                assertEquals("Ván $game nước $actions: mất quân! (còn $onBoard, đã ăn $capturedCount)",
                    32 - capturedCount, onBoard)
                val acts = p.legalActions()
                if (acts.isEmpty()) break
                val m = acts[rnd.nextInt(acts.size)]
                val captured = p.make(m)
                if (captured != 0) capturedCount++
                if (captured != 0 && XqC.typeOf(captured) == XqC.K) break
                actions++
            }
        }
    }

    @Test
    fun aiNeverEmitsIllegalMove() {
        // AI (cả Tập sự lẫn Đại sư) bắt buộc trả về nước nằm trong legalActions
        val rnd = java.util.Random(555)
        for (game in 0 until 6) {
            val p = BanqiXQ.fresh()
            var actions = 0
            while (actions < 60) {
                val acts = p.legalActions()
                if (acts.isEmpty()) break
                val me = p.turn
                val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, me, game % 2, 0f)
                assertTrue("Ván $game: AI ra nước KHÔNG hợp lệ ($m)", m in acts)
                val captured = p.make(m)
                if (captured != 0 && XqC.typeOf(captured) == XqC.K) break
                actions++
            }
        }
    }

    @Test
    fun daiSuAiRespondsWithinBudget() {
        // Ván giữa career: chơi 6 nước random rồi đo thời gian AI Đại sư suy nghĩ
        val p = fresh(turn = XqC.RED)
        val rnd = java.util.Random(7)
        repeat(6) {
            val acts = p.legalActions()
            if (acts.isNotEmpty()) p.make(acts[rnd.nextInt(acts.size)])
        }
        val t0 = System.currentTimeMillis()
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, XqC.BLACK, 1, 0f)
        val ms = System.currentTimeMillis() - t0
        assertTrue(m != 0)
        assertTrue("Đại sư suy nghĩ quá lâu: $ms ms", ms < 8000)
    }

    @Test
    fun aiNeverTouchesRealBoardWhileThinking() {
        // BẤT BIẾN số 3: trong lúc máy nghĩ, bàn THẬT phải đứng im TỪNG KHOẢNH KHẮC.
        // Luồng AI chạy nền song song với luồng vẽ: nếu AI mượn bàn thật để make/undo
        // thì mỗi lần bàn vẽ lại sẽ hiện lẫn nước máy ĐANG CÂN NHẮC → quân nhảy lung tung.
        // Test chỉ bắt được nếu đọc bàn LIÊN TỤC trong lúc máy nghĩ (không phải trước/sau).
        for (diff in intArrayOf(Strength.TAP_SU, Strength.DAI_SU)) {
            val p = fresh(turn = XqC.RED)
            val rnd = java.util.Random(11)
            repeat(6) {
                val acts = p.legalActions()
                if (acts.isNotEmpty()) p.make(acts[rnd.nextInt(acts.size)])
            }
            val before = p.b.toList() to p.turn
            val undoneBefore = p.undone.size
            val violations = java.util.concurrent.atomic.AtomicInteger()
            val reads = java.util.concurrent.atomic.AtomicLong()
            val stop = java.util.concurrent.atomic.AtomicBoolean()
            val ready = java.util.concurrent.atomic.AtomicBoolean()
            val ui = Thread { // mô phỏng luồng UI liên tục "vẽ" bàn trong lúc máy nghĩ
                while (!stop.get()) {
                    reads.incrementAndGet()
                    ready.set(true)
                    if (p.b.toList() != before.first || p.turn != before.second || p.undone.size != undoneBefore)
                        violations.incrementAndGet()
                }
            }
            ui.start()
            while (!ready.get()) Thread.yield() // đợi luồng "UI" chạy thật rồi mới cho máy nghĩ
            val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, p.turn, diff, 0f)
            stop.set(true); ui.join()
            assertTrue("Cấp $diff: luồng UI phải đọc được bàn trong lúc máy nghĩ", reads.get() > 100)
            assertEquals("Cấp $diff: máy nghĩ mà bàn thật lại đổi (${violations.get()}/${reads.get()} lần đọc) → vẽ ra quân nhảy sai ô",
                0, violations.get())
            assertEquals(before, p.b.toList() to p.turn)
            assertEquals(undoneBefore, p.undone.size)
            assertTrue(m != 0 && m in p.legalActions())
        }
    }

    @Test
    fun aiFindsTwoMoveForkWinningTheRook() {
        // Chiếu mã + ăn Xe — bắt BUỘC phải LOOKAHEAD 2 nước:
        //   Mã đỏ (2,4)→(1,6) KIỂM TIẾNG Tướng đen (0,4). Chiếu mã không chặn được,
        //   Xe đen không tới được (1,6), Tướng đen buộc phải chạy → Mã ăn Xe ở (3,5).
        // Bộ tìm kiếm sai (lẫn ô đích với mã nước) dịch quân bừa nên không thể thấy
        // chuỗi 2 nước này — đây là phép thử phân biệt AI "mờ" với AI thật sự tính.
        val p = pos({ t ->
            t.b[4]  = open(XqC.K, XqC.BLACK)   // Tướng đen (0,4)
            t.b[32] = open(XqC.R, XqC.BLACK)   // Xe đen (3,5) — mồi
            t.b[84] = open(XqC.K, XqC.RED)     // Tướng đỏ (9,3) — khác cột, không lộ tướng
            t.b[22] = open(XqC.H, XqC.RED)     // Mã đỏ (2,4)
        }, turn = XqC.RED)
        p.undone.add(p.copyBoard() to p.turn)  // đẩy ply > 1 để bỏ nhánh khai cuộc random
        p.undone.add(p.copyBoard() to p.turn)
        // bias 0.5 → blunder = 0: cô lập CHẤT LƯỢNG TÌM KIẾM (không để nước cố tình
        // sai ngẫu nhiên che mất), kiểm tra đúng năng lực tính toán của bộ negamax
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, XqC.RED, Strength.DAI_SU, 0.5f)
        assertEquals("Đại sư phải tìm ra mã (2,4)→(1,6) chiếu + ăn Xe",
            BanqiMV.mv(22, 15), m)
    }

    @Test
    fun aiReturnsLegalActionAndDoesNotPeek() {
        val p = fresh(turn = XqC.RED)
        val m = com.daisuco.co.engine.banqi.BanqiAI.bestMove(p, XqC.RED, 0, 0f)
        assertTrue(m != 0)
        assertTrue(m in p.legalActions())

        // Hai bản sao CÙNG MỘT bàn, chỉ khác LOẠI quân úp tại ô 0 của địch
        // → AI phải ra CÙNG nước (không nhìn trộm quân úp)
        fun fixed(enemyTypeAt0: Int): BanqiXQ {
            val p2 = BanqiXQ()
            p2.restore(p.copyBoard(), p.turn)
            p2.b[0] = BanqiC.hiddenPiece(enemyTypeAt0, XqC.BLACK)
            return p2
        }
        val a1 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.P), XqC.RED, 0, 0f)
        val a2 = com.daisuco.co.engine.banqi.BanqiAI.bestMove(fixed(XqC.R), XqC.RED, 0, 0f)
        assertEquals("AI không được nhìn loại quân úp của đối phương", a1, a2)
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
                if (acts.isEmpty()) { ended = true; break } // chiếu bí / hết nước
                val m = acts[rnd.nextInt(acts.size)]
                val captured = p.make(m)
                if (captured != 0 && XqC.typeOf(captured) == XqC.K) { ended = true; break }
                actions++
            }
            if (ended) endedGames++
        }
        assertTrue("30 ván random mà không ván nào kết thúc?", endedGames > 0)
    }
}
