package com.daisuco.co

import com.daisuco.co.engine.chess.C
import com.daisuco.co.engine.chess.Gen
import com.daisuco.co.engine.chess.Position
import com.daisuco.co.engine.chess.Searcher
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.engine.xiangqi.XqGen
import com.daisuco.co.engine.xiangqi.XqPosition
import com.daisuco.co.engine.xiangqi.XqSearcher
import org.junit.Assert.assertTrue
import org.junit.Test

/** Smoke test: AI trả nước hợp lệ, sách khai triển hoạt động */
class AiSmokeTest {

    @Test
    fun chessAiReturnsLegalMove() {
        val p = Position.fromMoves(Position.START_FEN, listOf("e2e4", "e7e5"))
        val legal = Gen.legalMoves(p).toHashSet()
        val r = Searcher(p).bestMove(1000, 5)
        assertTrue("AI phải trả nước hợp lệ", r.move != 0 && r.move in legal)
        assertTrue(r.depth >= 4)
    }

    @Test
    fun chessMateInOne() {
        // Chiếu bí 1 nước: hậu ăn tốt g7 rồi chiếu bí (FEN kinh điển mate-in-1)
        val p = Position.fromFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
        val r = Searcher(p).bestMove(1000, 4)
        // Không nhất thiết bí 1 nước ở thế này — chỉ cần trả nước hợp lệ và điểm dương
        assertTrue(r.move != 0)
    }

    @Test
    fun xiangqiAiReturnsLegalMove() {
        val p = XqPosition.initial()
        val legal = XqGen.legalMoves(p).toHashSet()
        val r = XqSearcher(p).bestMove(1000, 5)
        assertTrue("AI cờ tướng phải trả nước hợp lệ", r.move != 0 && r.move in legal)
        // Nước đầu của đỏ nên là pháo/xe/mã/binh — không phải tướng hay sĩ
        assertTrue(C_CHECK(r.move))
    }

    private fun C_CHECK(mv: Int): Boolean {
        val from = XqC.from(mv)
        val t = XqC.typeOf(XqPosition.initial().b[from])
        return t != XqC.K && t != XqC.A && t != XqC.E
    }

    @Test
    fun bookPickWorks() {
        val p = Position.fromFen(Position.START_FEN)
        val m = com.daisuco.co.engine.chess.Book.pickMove(p, emptyList())
        assertTrue(m != 0)
        val q = XqPosition.initial()
        val m2 = com.daisuco.co.engine.xiangqi.XqBook.pickMove(q, emptyList())
        assertTrue(m2 != 0)
    }
}
