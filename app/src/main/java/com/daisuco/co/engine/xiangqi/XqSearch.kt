package com.daisuco.co.engine.xiangqi

/**
 * Đánh giá + tìm kiếm cho Cờ Tướng (alpha-beta, TT, killer/history).
 * Bảng vị trí (PST) và hệ số tham khảo từ engine mã nguồn mở ElephantEye (bản rút gọn).
 */
object XqEval {
    val MATERIAL = intArrayOf(0, 6000, 160, 160, 460, 1000, 480, 100)
    // Tướng = 6000 chỉ để sorting; giá trị thực vô hạn

    // PST cho quân ĐỎ (row 9 = đá cuối). Đen dùng mirror (9-row).
    private fun tbl(rows: Array<String>): IntArray {
        // rows[0] = hàng 9 (đá Đỏ), rows[9] = hàng 0
        val out = IntArray(90)
        for (i in 0 until 10) {
            val cells = rows[i].trim().split(Regex("\\s+"))
            for (c in 0 until 9) out[(9 - i) * 9 + c] = cells[c].toInt()
        }
        return out
    }

    private val PST_P = tbl(arrayOf(
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 3 6 8 6 3 0 0",
        "2 4 8 12 14 12 8 4 2",
        "8 14 22 30 34 30 22 14 8",
        "10 16 26 34 38 34 26 16 10",
        "8 14 24 32 36 32 24 14 8",
        "10 16 28 38 42 38 28 16 10",
        "8 12 24 32 36 32 24 12 8",
    ))
    private val PST_H = tbl(arrayOf(
        "-20 -10 0 0 5 0 0 -10 -20",
        "-10 0 5 10 15 10 5 0 -10",
        "0 5 10 15 20 15 10 5 0",
        "5 15 25 30 35 30 25 15 5",
        "10 20 30 40 45 40 30 20 10",
        "10 25 35 45 45 45 35 25 10",
        "10 20 30 35 40 35 30 20 10",
        "0 10 15 20 25 20 15 10 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
    ))
    private val PST_C = tbl(arrayOf(
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "5 8 12 25 30 25 12 8 5",
        "3 5 10 22 28 22 10 5 3",
        "0 5 15 28 32 28 15 5 0",
        "0 5 15 26 30 26 15 5 0",
        "3 8 18 26 30 26 18 8 3",
        "8 12 22 30 35 30 22 12 8",
        "5 8 15 22 26 22 15 8 5",
        "0 3 8 15 18 15 8 3 0",
    ))
    private val PST_R = tbl(arrayOf(
        "0 0 0 2 4 2 0 0 0",
        "1 2 4 8 10 8 4 2 1",
        "3 5 8 12 15 12 8 5 3",
        "5 8 10 14 16 14 10 8 5",
        "8 12 15 18 20 18 15 12 8",
        "8 12 16 20 22 20 16 12 8",
        "8 12 16 20 22 20 16 12 8",
        "8 12 15 18 20 18 15 12 8",
        "6 10 13 16 18 16 13 10 6",
        "4 6 10 13 15 13 10 6 4",
    ))
    private val PST_A = tbl(arrayOf(
        "0 0 0 6 0 6 0 0 0",
        "0 0 0 0 8 0 0 0 0",
        "0 0 0 2 0 2 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
    ))
    private val PST_E = tbl(arrayOf(
        "0 0 8 0 0 0 8 0 0",
        "0 0 0 0 0 0 0 0 0",
        "4 0 0 0 10 0 0 0 4",
        "0 0 0 0 0 0 0 0 0",
        "0 0 6 0 0 0 6 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
    ))
    private val PST_K = tbl(arrayOf(
        "0 0 0 15 20 15 0 0 0",
        "0 0 0 8 12 8 0 0 0",
        "0 0 0 2 5 2 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
        "0 0 0 0 0 0 0 0 0",
    ))
    private val PST = arrayOf(
        IntArray(90), PST_K, PST_A, PST_E, PST_H, PST_R, PST_C, PST_P
    )

    /** Điểm theo góc nhìn ĐỎ */
    fun evalPos(p: XqPosition): Int {
        var score = 0
        val b = p.b
        var heavy = 0 // xe pháo mã (đo giai đoạn)
        for (s in 0 until 90) {
            val pc = b[s]
            if (pc == 0) continue
            val t = XqC.typeOf(pc)
            val red = XqC.colorOf(pc) == XqC.RED
            if (t >= XqC.H && t <= XqC.C) heavy++
            var v = MATERIAL[t]
            if (t != XqC.K) {
                v += if (red) PST[t][s] else PST[t][(9 - XqC.row(s)) * 9 + XqC.col(s)]
            }
            // Chốt qua sông tăng giá trị
            if (t == XqC.P && XqC.crossed(s, XqC.colorOf(pc))) v += 60
            score += if (red) v else -v
        }
        // Giai đoạn cuối: chốt tăng giá, mã tăng giá, pháo giảm
        val endgame = heavy <= 4
        if (endgame) {
            score += countType(p, XqC.RED, XqC.H) * 20 - countType(p, XqC.BLACK, XqC.H) * 20
            score -= countType(p, XqC.RED, XqC.C) * 15 - countType(p, XqC.BLACK, XqC.C) * 15
        }
        // Pháo áp sát tướng (cùng cột với tướng địch, có ngòi gần)
        score += cannonPressure(p, XqC.RED) - cannonPressure(p, XqC.BLACK)
        // Phạt tướng lộ sớm (giữa ván)
        if (heavy >= 6) score -= kingExposure(p, XqC.RED) * 8 - kingExposure(p, XqC.BLACK) * 8
        return score
    }

    private fun countType(p: XqPosition, color: Int, t: Int): Int {
        var n = 0
        val pc = if (color == XqC.RED) XqC.rp(t) else XqC.bp(t)
        for (s in 0 until 90) if (p.b[s] == pc) n++
        return n
    }

    private fun cannonPressure(p: XqPosition, color: Int): Int {
        val ek = p.findKing(1 - color)
        if (ek < 0) return 0
        val cannon = if (color == XqC.RED) XqC.rp(XqC.C) else XqC.bp(XqC.C)
        var bonus = 0
        val ec = XqC.col(ek)
        for (r in 0 until 10) {
            val s = r * 9 + ec
            if (p.b[s] == cannon) bonus += 15
        }
        return bonus
    }

    private fun kingExposure(p: XqPosition, color: Int): Int {
        val k = p.findKing(color)
        if (k < 0) return 0
        return 9 - XqC.row(if (color == XqC.RED) k else k) // đỏ nên ở row 9, đen row 0
    }

    /** Điểm theo góc nhìn người đến lượt */
    fun evalStm(p: XqPosition): Int {
        val s = evalPos(p)
        return if (p.stm == XqC.RED) s + 8 else -s + 8
    }
}

class XqSearcher(val pos: XqPosition) {
    private class TTEntry(val depth: Int, val score: Int, val flag: Int, val move: Int)
    private val tt = HashMap<Long, TTEntry>(1 shl 16)
    private val killers = Array(64) { IntArray(2) }
    private val history = Array(16) { IntArray(90) }

    private var nodes = 0L
    private var deadline = 0L
    private var stop = false

    class Result(val move: Int, val score: Int, val depth: Int, val nodes: Long)

    fun bestMove(timeMs: Int, maxDepth: Int, noise: Int = 0, blunderProb: Double = 0.0): Result {
        return if (noise == 0 && blunderProb <= 0.0) searchPruned(timeMs, maxDepth)
        else searchNoisy(timeMs, maxDepth, noise, blunderProb)
    }

    private fun searchPruned(timeMs: Int, maxDepth: Int): Result {
        nodes = 0; stop = false
        deadline = System.nanoTime() + timeMs * 1_000_000L
        tt.clear()
        for (k in killers) { k[0] = 0; k[1] = 0 }
        for (h in history) java.util.Arrays.fill(h, 0)

        val rootMoves = XqGen.legalMoves(pos)
        if (rootMoves.isEmpty()) return Result(0, 0, 0, nodes)
        var best = rootMoves[0]
        var bestScore = 0
        var finishedDepth = 0
        for (depth in 1..maxDepth) {
            var alpha = -XqC.INF
            var curBest = 0; var curScore = -XqC.INF
            rootMoves.sortByDescending { m ->
                var sc = 0
                val cap = pos.b[XqC.to(m)]
                if (cap != 0) sc += 100_000 + XqEval.MATERIAL[XqC.typeOf(cap)] / 10
                sc + history[pos.b[XqC.from(m)]][XqC.to(m)]
            }
            for (m in rootMoves) {
                pos.make(m)
                val sc = -negamax(depth - 1, -XqC.INF, -alpha, 1)
                pos.unmake()
                if (stop) break
                if (sc > curScore) { curScore = sc; curBest = m }
                if (sc > alpha) alpha = sc
            }
            if (!stop && curBest != 0) { best = curBest; bestScore = curScore; finishedDepth = depth }
            if (stop) break
            if (kotlin.math.abs(bestScore) > XqC.MATE - 100) break
        }
        return Result(best, bestScore, finishedDepth, nodes)
    }

    private fun searchNoisy(timeMs: Int, maxDepth: Int, noise: Int, blunderProb: Double): Result {
        nodes = 0; stop = false
        deadline = System.nanoTime() + timeMs * 1_000_000L
        tt.clear()
        val rootMoves = XqGen.legalMoves(pos)
        if (rootMoves.isEmpty()) return Result(0, 0, 0, nodes)
        val scores = IntArray(rootMoves.size)
        var finishedDepth = 0
        for (depth in 1..maxDepth) {
            for (i in rootMoves.indices) {
                pos.make(rootMoves[i])
                val sc = -negamax(depth - 1, -XqC.INF, XqC.INF, 1)
                pos.unmake()
                scores[i] = sc
                if (stop) break
            }
            if (!stop) {
                val idx = rootMoves.indices.sortedByDescending { scores[it] }
                val nm = ArrayList<Int>(rootMoves.size); val ns = IntArray(rootMoves.size)
                for ((j, i) in idx.withIndex()) { nm.add(rootMoves[i]); ns[j] = scores[i] }
                rootMoves.clear(); rootMoves.addAll(nm)
                System.arraycopy(ns, 0, scores, 0, ns.size)
                finishedDepth = depth
            }
            if (stop) break
            if (kotlin.math.abs(scores[0]) > XqC.MATE - 100) break
        }
        val rnd = java.util.Random()
        val noised = IntArray(scores.size) { scores[it] + if (noise > 0) (rnd.nextGaussian() * noise).toInt() else 0 }
        var bestIdx = 0
        for (i in noised.indices) if (noised[i] > noised[bestIdx]) bestIdx = i
        var chosen = bestIdx
        if (rnd.nextDouble() < blunderProb) {
            val pool = ArrayList<Int>()
            for (i in noised.indices) if (scores[i] >= scores[bestIdx] - 150 || i == bestIdx) pool.add(i)
            if (pool.size > 1) chosen = pool[rnd.nextInt(pool.size)]
        }
        return Result(rootMoves[chosen], scores[bestIdx], finishedDepth, nodes)
    }

    private fun timeUp(): Boolean {
        if (stop) return true
        if ((nodes and 1023L) == 0L && System.nanoTime() > deadline) stop = true
        return stop
    }

    private fun isRepetition(): Boolean {
        val h = pos.hashes
        val cur = pos.hash
        var i = h.size - 2
        val maxBack = h.size - 1 - (h.size - 1)
        while (i >= 0) {
            if (h[i] == cur) return true
            i -= 2
        }
        return false
    }

    private fun hasHeavy(color: Int): Boolean {
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0 && XqC.colorOf(pc) == color) {
                val t = XqC.typeOf(pc)
                if (t >= XqC.H && t <= XqC.C) return true
            }
        }
        return false
    }

    private fun negamax(depthIn: Int, alphaIn: Int, beta: Int, ply: Int): Int {
        var depth = depthIn
        var alpha = alphaIn
        if (timeUp()) return 0
        nodes++

        if (ply > 0 && (isRepetition() || XqGen.insufficientMaterial(pos))) return 0

        val inCheck = XqGen.inCheck(pos)
        if (inCheck && ply < 60) depth += 1

        if (depth <= 0) return qsearch(alpha, beta, ply)

        var ttMove = 0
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

        if (!inCheck && depth >= 3 && hasHeavy(pos.stm) && beta < XqC.MATE - 100) {
            // null move ảo: đảo lượt đi (cờ tướng đổi lượt là nước "đứng qua")
            val savedHash = pos.hash
            val savedStm = pos.stm
            pos.hash = pos.hash xor XqZ.stmKey
            pos.stm = 1 - pos.stm
            val sc = -negamax(depth - 3, -beta, -beta + 1, ply + 1)
            pos.stm = savedStm
            pos.hash = savedHash
            if (stop) return 0
            if (sc >= beta) return beta
        }

        val moves = XqGen.gen(pos)
        val scored = ArrayList<Pair<Int, Int>>(moves.size)
        val stm = pos.stm
        for (m in moves) {
            var sc = 0
            val cap = pos.b[XqC.to(m)]
            if (cap != 0) sc = 1_000_000 + XqEval.MATERIAL[XqC.typeOf(cap)] / 10
            else if (m == ttMove) sc = 10_000_000
            else if (killers[ply][0] == m) sc = 800_000
            else if (killers[ply][1] == m) sc = 799_000
            else sc = history[pos.b[XqC.from(m)]][XqC.to(m)]
            scored.add(Pair(m, sc))
        }
        scored.sortByDescending { it.second }

        var bestScore = -XqC.INF
        var bestMove = 0
        var legal = 0
        val oldAlpha = alpha
        for ((m, _) in scored) {
            pos.make(m)
            if (pos.kingsFacing() || XqGen.isAttacked(pos, pos.findKing(stm), 1 - stm)) {
                pos.unmake(); continue
            }
            legal++
            val sc: Int
            sc = if (legal == 1) {
                -negamax(depth - 1, -beta, -alpha, ply + 1)
            } else {
                var red = 0
                if (depth >= 3 && legal >= 4 && pos.b[XqC.to(m)] == 0 && !inCheck) red = 1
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
                        if (pos.b[XqC.to(m)] == 0) {
                            if (killers[ply][0] != m) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                            val pcIdx = pos.b[XqC.from(m)]
                            if (pcIdx in 1 until 16) history[pcIdx][XqC.to(m)] += depth * depth
                        }
                        break
                    }
                }
            }
        }
        if (legal == 0) {
            // Cờ tướng: hết nước (kể cả bị vây) là thua
            return if (inCheck) -XqC.MATE + ply else -XqC.MATE + ply + 1
        }

        val flag = when {
            bestScore >= beta -> 1
            bestScore > oldAlpha -> 0
            else -> 2
        }
        if (tt.size > 700_000) tt.clear()
        tt[pos.hash] = TTEntry(depth, bestScore, flag, bestMove)
        return bestScore
    }

    private fun qsearch(alphaIn: Int, beta: Int, ply: Int): Int {
        var alpha = alphaIn
        if (timeUp()) return 0
        nodes++
        val stand = XqEval.evalStm(pos)
        if (stand >= beta) return stand
        if (stand > alpha) alpha = stand

        val stm = pos.stm
        val moves = XqGen.gen(pos, capsOnly = true)
        val scored = ArrayList<Pair<Int, Int>>(moves.size)
        for (m in moves) {
            val cap = pos.b[XqC.to(m)]
            scored.add(Pair(m, XqEval.MATERIAL[XqC.typeOf(cap)] / 10))
        }
        scored.sortByDescending { it.second }
        for ((m, _) in scored) {
            pos.make(m)
            if (pos.kingsFacing() || XqGen.isAttacked(pos, pos.findKing(stm), 1 - stm)) {
                pos.unmake(); continue
            }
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
