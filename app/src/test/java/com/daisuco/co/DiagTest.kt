package com.daisuco.co

import com.daisuco.co.engine.chess.Gen
import com.daisuco.co.engine.chess.Position
import com.daisuco.co.engine.xiangqi.XqGen
import com.daisuco.co.engine.xiangqi.XqPosition
import org.junit.Test

/** Test chẩn đoán: in số node perft từng tầng để so với số chuẩn */
class DiagTest {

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

    @Test
    fun diagChess() {
        val p = Position.fromFen(Position.START_FEN)
        println("CHESS start: d1=${perftChess(p, 1)} (20) d2=${perftChess(p, 2)} (400) d3=${perftChess(p, 3)} (8902)")
        val k = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        println("CHESS kiwi: d1=${perftChess(k, 1)} (48) d2=${perftChess(k, 2)} (2039)")
    }

    @Test
    fun diagXq() {
        val p = XqPosition.initial()
        println("XQ start: d1=${perftXq(p, 1)} (44) d2=${perftXq(p, 2)} (1920) d3=${perftXq(p, 3)} (79566)")
    }
}
