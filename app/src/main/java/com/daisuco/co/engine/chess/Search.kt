package com.daisuco.co.engine.chess

/**
 * Tìm kiếm alpha-beta với iterative deepening, quiescence search,
 * transposition table (Zobrist), null-move pruning, killer/history moves.
 * Cùng kỹ thuật với các engine mã nguồn mở (Stockfish/Paw — bản rút gọn).
 */
class Searcher(val pos: Position) {
    private class TTEntry(val depth: Int, val score: Int, val flag: Int, val move: Int)
    private val tt = HashMap<Long, TTEntry>(1 shl 16)
    private val killers = Array(64) { IntArray(2) }
    private val history = Array(16) { IntArray(64) }

    private var nodes = 0L
    private var deadline = 0L
    private var stop = false
    private var useTT = true

    class Result(val move: Int, val score: Int, val depth: Int, val nodes: Long)

    /** Tìm nước đi tốt nhất trong thời gian cho phép */
    fun bestMove(
        timeMs: Int,
        maxDepth: Int,
        noise: Int = 0,
        blunderProb: Double = 0.0,
        ttEnabled: Boolean = true
    ): Result {
        useTT = ttEnabled
        if (noise == 0 && blunderProb <= 0.0) {
            // Chế độ "thật lực": alpha-beta chuẩn, cắt tỉa tối đa
            return searchPruned(timeMs, maxDepth)
        }
        // Chế độ yếu hơn: lấy điểm từng nước ở root rồi thêm "nhiễu người chơi"
        return searchNoisy(timeMs, maxDepth, noise, blunderProb)
    }

    // ------------------------------------------------------------------
    private fun searchPruned(timeMs: Int, maxDepth: Int): Result {
        nodes = 0; stop = false
        deadline = System.nanoTime() + timeMs * 1_000_000L
        tt.clear()
        for (k in killers) { k[0] = 0; k[1] = 0 }
        for (h in history) java.util.Arrays.fill(h, 0)

        var best = 0
        var bestScore = 0
        var finishedDepth = 0
        val rootMoves = Gen.legalMoves(pos)
        if (rootMoves.isEmpty()) return Result(0, 0, 0, nodes)
        best = rootMoves[0]
        for (depth in 1..maxDepth) {
            var alpha = -C.INF
            var curBest = 0
            var curScore = -C.INF
            // Xếp nước theo TT của vòng trước
            orderRoot(rootMoves, best)
            for (m in rootMoves) {
                pos.make(m)
                val sc = -negamax(depth - 1, -C.INF, -alpha, 1)
                pos.unmake()
                if (stop) break
                if (sc > curScore) { curScore = sc; curBest = m }
                if (sc > alpha) alpha = sc
            }
            if (!stop && curBest != 0) {
                best = curBest; bestScore = curScore; finishedDepth = depth
            }
            if (stop) break
            if (kotlin.math.abs(bestScore) > C.MATE - 100) break // đã thấy chiếu bí
        }
        return Result(best, bestScore, finishedDepth, nodes)
    }

    private fun orderRoot(moves: ArrayList<Int>, pv: Int) {
        moves.sortByDescending { m ->
            if (m == pv) 1 shl 30
            else {
                var sc = 0
                val cap = pos.b[C.to(m)]
                if (cap != 0) sc += 100_000 + Eval.MATERIAL[C.typeOf(cap)] * 10 - Eval.MATERIAL[C.typeOf(pos.b[C.from(m)])]
                sc + history[pos.b[C.from(m)]][C.to(m)]
            }
        }
    }

    private fun searchNoisy(timeMs: Int, maxDepth: Int, noise: Int, blunderProb: Double): Result {
        nodes = 0; stop = false
        deadline = System.nanoTime() + timeMs * 1_000_000L
        tt.clear()
        for (k in killers) { k[0] = 0; k[1] = 0 }

        val rootMoves = Gen.legalMoves(pos)
        if (rootMoves.isEmpty()) return Result(0, 0, 0, nodes)
        val scores = IntArray(rootMoves.size)
        var finishedDepth = 0
        for (depth in 1..maxDepth) {
            // vòng này: đánh giá đầy đủ từng nước (cửa sổ đầy đủ để có điểm thật)
            for (i in rootMoves.indices) {
                pos.make(rootMoves[i])
                val sc = -negamax(depth - 1, -C.INF, C.INF, 1)
                pos.unmake()
                scores[i] = sc
                if (stop) break
            }
            if (!stop) {
                // sắp rootMoves theo điểm để vòng sau xét nước tốt trước
                val idx = rootMoves.indices.sortedByDescending { scores[it] }
                val nm = ArrayList<Int>(rootMoves.size); val ns = IntArray(rootMoves.size)
                for ((j, i) in idx.withIndex()) { nm.add(rootMoves[i]); ns[j] = scores[i] }
                rootMoves.clear(); rootMoves.addAll(nm)
                System.arraycopy(ns, 0, scores, 0, ns.size)
                finishedDepth = depth
            }
            if (stop) break
            if (kotlin.math.abs(scores[0]) > C.MATE - 100) break
        }
        // Chọn nước: điểm + nhiễu ngẫu nhiên
        val rnd = java.util.Random()
        val noised = IntArray(scores.size) { scores[it] + if (noise > 0) (rnd.nextGaussian() * noise).toInt() else 0 }
        var bestIdx = 0
        for (i in noised.indices) if (noised[i] > noised[bestIdx]) bestIdx = i
        var chosen = bestIdx
        if (rnd.nextDouble() < blunderProb) {
            // "Lơ đãng": chọn ngẫu nhiên trong nhóm nước vẫn khá (không tệ hơn best - 150)
            val pool = ArrayList<Int>()
            for (i in noised.indices) if (scores[i] >= scores[bestIdx] - 150 || i == bestIdx) pool.add(i)
            if (pool.size > 1) chosen = pool[rnd.nextInt(pool.size)]
        }
        return Result(rootMoves[chosen], scores[bestIdx], finishedDepth, nodes)
    }

    // ------------------------------------------------------------------
    private fun timeUp(): Boolean {
        if (stop) return true
        if ((nodes and 1023L) == 0L && System.nanoTime() > deadline) stop = true
        return stop
    }

    private fun isRepetition(): Boolean {
        // Lặp thế cờ trong lịch sử ván/tìm kiếm → tính hòa
        val h = pos.hashes
        val cur = pos.hash
        val n = h.size
        if (n < 2) return false
        var count = 0
        var i = n - 2
        val maxBack = n - 1 - pos.half
        while (i >= maxBack && i >= 0) {
            if (h[i] == cur) { count++; if (count >= 1) return true }
            i -= 2
        }
        return false
    }

    private fun hasNonPawnMaterial(color: Int): Boolean {
        for (s in 0 until 64) {
            val pc = pos.b[s]
            if (pc != 0 && C.colorOf(pc) == color) {
                val t = C.typeOf(pc)
                if (t != C.P && t != C.K) return true
            }
        }
        return false
    }

    private fun negamax(depthIn: Int, alphaIn: Int, beta: Int, ply: Int): Int {
        var depth = depthIn
        var alpha = alphaIn
        if (timeUp()) return 0
        nodes++

        // Hòa các loại
        if (ply > 0 && (pos.half >= 100 || isRepetition() || Gen.insufficientMaterial(pos))) return 0

        val inCheck = Gen.inCheck(pos)
        if (inCheck && ply < 60) depth += 1 // mở rộng khi bị chiếu

        if (depth <= 0) return qsearch(alpha, beta, ply)

        // Probe TT
        var ttMove = 0
        if (useTT) {
            val e = tt[pos.hash]
            if (e != null) {
                ttMove = e.move
                if (e.depth >= depth && ply > 0) {
                    when (e.flag) {
                        0 -> return e.score
                        1 -> if (e.score >= beta) return e.score
                        2 -> if (e.score <= alpha) return e.score
                    }
                }
            }
        }

        // Null move pruning
        if (!inCheck && depth >= 3 && hasNonPawnMaterial(pos.stm) && beta < C.MATE - 100) {
            pos.makeNull()
            val sc = -negamax(depth - 3, -beta, -beta + 1, ply + 1)
            pos.unmakeNull()
            if (stop) return 0
            if (sc >= beta) return beta
        }

        val moves = Gen.gen(pos)
        // Sắp nước
        val scored = ArrayList<Pair<Int, Int>>(moves.size)
        val stm = pos.stm
        for (m in moves) {
            var sc = 0
            val cap = pos.b[C.to(m)]
            if (cap != 0) sc = 1_000_000 + Eval.MATERIAL[C.typeOf(cap)] * 10 - Eval.MATERIAL[C.typeOf(pos.b[C.from(m)])] / 10
            else if (C.promo(m) != 0) sc = 900_000
            else if (m == ttMove) sc = 10_000_000
            else if (killers[ply][0] == m) sc = 800_000
            else if (killers[ply][1] == m) sc = 799_000
            else sc = history[pos.b[C.from(m)]][C.to(m)]
            scored.add(Pair(m, sc))
        }
        scored.sortByDescending { it.second }

        var bestScore = -C.INF
        var bestMove = 0
        var legal = 0
        val oldAlpha = alpha
        for ((m, _) in scored) {
            pos.make(m)
            if (Gen.isAttacked(pos, pos.kingSq[stm], 1 - stm)) { pos.unmake(); continue }
            legal++
            val sc: Int
            sc = if (legal == 1) {
                -negamax(depth - 1, -beta, -alpha, ply + 1)
            } else {
                // Late move reduction cho nước yên tĩnh
                var red = 0
                if (depth >= 3 && legal >= 4 && pos.b[C.to(m)] == 0 && C.promo(m) == 0 && !inCheck) red = 1
                val z = -negamax(depth - 1 - red, -alpha - 1, -alpha, ply + 1)
                if (z > alpha) -negamax(depth - 1, -beta, -alpha, ply + 1) else z
            }
            pos.unmake()
            if (stop) return 0
            if (sc > bestScore) {
                bestScore = sc; bestMove = m
                if (sc > alpha) {
                    alpha = sc
                    if (sc >= beta) {
                        // Cắt beta: lưu killer/history
                        if (pos.b[C.to(m)] == 0) {
                            if (killers[ply][0] != m) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                            val pcIdx = pos.b[C.from(m)]
                            if (pcIdx in 1 until 16) history[pcIdx][C.to(m)] += depth * depth
                        }
                        break
                    }
                }
            }
        }
        if (legal == 0) return if (inCheck) -C.MATE + ply else 0 // hết nước = thua hoặc hòa hết nước

        if (useTT) {
            val flag = when {
                bestScore >= beta -> 1      // lower bound
                bestScore > oldAlpha -> 0   // exact
                else -> 2                   // upper bound
            }
            if (tt.size > 700_000) tt.clear()
            tt[pos.hash] = TTEntry(depth, bestScore, flag, bestMove)
        }
        return bestScore
    }

    /** Tìm kiếm tĩnh: chỉ tính nước ăn/phong cấp đến khi thế cờ yên tĩnh */
    private fun qsearch(alphaIn: Int, beta: Int, ply: Int): Int {
        var alpha = alphaIn
        if (timeUp()) return 0
        nodes++
        val stand = Eval.evalStm(pos)
        if (stand >= beta) return stand
        if (stand > alpha) alpha = stand

        val stm = pos.stm
        val moves = Gen.gen(pos, capsOnly = true)
        val scored = ArrayList<Pair<Int, Int>>(moves.size)
        for (m in moves) {
            val cap = pos.b[C.to(m)]
            val victim = if (C.flag(m) == C.FLAG_EP) Eval.MATERIAL[C.P] else Eval.MATERIAL[C.typeOf(cap)]
            scored.add(Pair(m, victim * 10 - Eval.MATERIAL[C.typeOf(pos.b[C.from(m)])] / 10))
        }
        scored.sortByDescending { it.second }
        for ((m, _) in scored) {
            // delta pruning
            val cap = pos.b[C.to(m)]
            val victim = if (C.flag(m) == C.FLAG_EP) Eval.MATERIAL[C.P] else Eval.MATERIAL[C.typeOf(cap)]
            if (stand + victim + 200 < alpha && C.promo(m) == 0) continue
            pos.make(m)
            if (Gen.isAttacked(pos, pos.kingSq[stm], 1 - stm)) { pos.unmake(); continue }
            val sc = -qsearch(-beta, -alpha, ply + 1)
            pos.unmake()
            if (stop) return 0
            if (sc > alpha) {
                alpha = sc
                if (sc >= beta) return sc
            }
        }
        return alpha
    }
}
