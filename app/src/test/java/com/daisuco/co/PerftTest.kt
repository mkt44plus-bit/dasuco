package com.daisuco.co

import com.daisuco.co.engine.chess.Gen
import com.daisuco.co.engine.chess.Position
import com.daisuco.co.engine.xiangqi.XqGen
import com.daisuco.co.engine.xiangqi.XqPosition
import org.junit.Assert.assertEquals
import org.junit.Test

/** Perft test chuẩn quốc tế — kiểm chứng 100% sinh nước của 2 engine */
class PerftTest {

    private fun perftChess(p: Position, depth: Int): Long {
        if (depth == 0) return 1
        var nodes = 0L
        for (m in Gen.legalMoves(p)) {
            p.make(m)
            nodes += perftChess(p, depth - 1)
            p.unmake()
        }
        return nodes
    }

    private fun perftXq(p: XqPosition, depth: Int): Long {
        if (depth == 0) return 1
        var nodes = 0L
        for (m in XqGen.legalMoves(p)) {
            p.make(m)
            nodes += perftXq(p, depth - 1)
            p.unmake()
        }
        return nodes
    }

    // ---------- Cờ vua ----------
    @Test
    fun chessStartpos() {
        val p = Position.fromFen(Position.START_FEN)
        assertEquals(20, perftChess(p, 1))
        assertEquals(400, perftChess(p, 2))
        assertEquals(8902, perftChess(p, 3))
        assertEquals(197281, perftChess(p, 4))
        assertEquals(4865609, perftChess(p, 5))
    }

    @Test
    fun chessKiwipete() {
        val p = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        assertEquals(48, perftChess(p, 1))
        assertEquals(2039, perftChess(p, 2))
        assertEquals(97862, perftChess(p, 3))
    }

    @Test
    fun chessEnPassantPromotion() {
        val p = Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14, perftChess(p, 1))
        assertEquals(191, perftChess(p, 2))
        assertEquals(2812, perftChess(p, 3))
        assertEquals(43238, perftChess(p, 4))
    }

    // ---------- Cờ tướng ----------
    // Số chuẩn từ Chess Programming Wiki — Chinese Chess Perft Results:
    // 44 / 1.920 / 79.666 / 3.290.240
    @Test
    fun xqStartpos() {
        val p = XqPosition.initial()
        assertEquals(44, perftXq(p, 1))
        assertEquals(1920, perftXq(p, 2))
        assertEquals(79666, perftXq(p, 3))
        assertEquals(3290240, perftXq(p, 4))
    }
}
