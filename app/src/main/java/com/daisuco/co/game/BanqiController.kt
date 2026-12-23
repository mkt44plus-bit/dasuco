package com.daisuco.co.game

import android.os.Handler
import android.os.Looper
import com.daisuco.co.adapt.Learning
import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.banqi.BanqiAI
import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.engine.banqi.BanqiPosition
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.util.CrashLog
import com.daisuco.co.util.Prefs

/** Điều phối ván CỜ ÚP: người vs máy (máy chơi với thông tin không đầy đủ) */
class BanqiController(
    val playerColor: Int,   // 0 Đỏ (đi trước), 1 Đen
    val difficulty: Int,
    val listener: Listener
) {
    interface Listener {
        fun onPositionChanged()
        fun onActionApplied(from: Int, to: Int, flip: Boolean, captured: Int, byPlayer: Boolean)
        fun onGameEnd(playerWon: Boolean?, reason: String)
        fun onAiThinking(thinking: Boolean)
    }

    val pos: BanqiPosition = BanqiPosition.fresh()
    val actions = ArrayList<Int>()
    var gameOver = false
    var thinking = false
        private set
    val capturedByPlayer = ArrayList<Int>()
    val capturedByAi = ArrayList<Int>()

    val playerTurn: Boolean get() = !gameOver && !thinking && pos.turn == playerColor

    private val main = Handler(Looper.getMainLooper())

    fun pieceAt(s: Int): Int = pos.b[s]

    fun legalFrom(sq: Int): List<Int> {
        if (!playerTurn) return emptyList()
        val pc = pos.b[sq]
        if (pc == 0 || BanqiC.isHidden(pc) || XqC.colorOf(pc) != playerColor) return emptyList()
        return pos.legalActions().filter { BanqiC.from(it) == sq }.map { BanqiC.to(it) }.distinct()
    }

    /** Chạm ô úp (không có selection) → lật */
    fun tryFlip(sq: Int): Boolean {
        if (!playerTurn) return false
        val pc = pos.b[sq]
        if (pc == 0 || !BanqiC.isHidden(pc)) return false
        val m = BanqiC.mv(sq, sq, flip = true)
        if (m !in pos.legalActions()) return false
        applyAction(m, byPlayer = true)
        if (!gameOver) scheduleAi()
        return true
    }

    fun tryMove(from: Int, to: Int): Boolean {
        if (!playerTurn) return false
        val m = pos.legalActions().firstOrNull {
            !BanqiC.isFlip(it) && BanqiC.from(it) == from && BanqiC.to(it) == to
        } ?: return false
        applyAction(m, byPlayer = true)
        if (!gameOver) scheduleAi()
        return true
    }

    fun kickAiIfOpponentTurn() {
        if (!gameOver && !thinking && pos.turn != playerColor) scheduleAi()
    }

    /** Đầu hàng: máy thắng */
    fun resign() {
        if (gameOver) return
        finish(false, "Bạn đã đầu hàng")
    }

    private fun scheduleAi() {
        thinking = true
        listener.onAiThinking(true)
        Thread {
            var mv: Int? = null
            try {
                val params = Strength.compute(difficulty, Prefs.bias(2, difficulty))
                mv = BanqiAI.bestMove(pos, 1 - playerColor, params.noise, params.blunder)
            } catch (e: Throwable) {
                android.util.Log.e("BanqiCtl", "AI error", e)
                CrashLog.log(e)
            }
            main.post {
                thinking = false
                listener.onAiThinking(false)
                if (!gameOver && mv != null) {
                    try {
                        applyAction(mv!!, byPlayer = false)
                    } catch (e: Throwable) {
                        CrashLog.log(e)
                    }
                }
            }
        }.start()
    }

    private fun applyAction(m: Int, byPlayer: Boolean) {
        val captured = pos.make(m)
        actions.add(m)
        val from = BanqiC.from(m); val to = BanqiC.to(m); val flip = BanqiC.isFlip(m)
        if (captured != 0) {
            if (byPlayer) capturedByPlayer.add(captured) else capturedByAi.add(captured)
        }
        listener.onPositionChanged()
        listener.onActionApplied(from, to, flip, captured, byPlayer)
        checkGameEnd(byPlayer)
    }

    private fun checkGameEnd(byPlayer: Boolean) {
        if (gameOver) return
        val legal = pos.legalActions()
        if (legal.isEmpty()) {
            // Người đến lượt hết nước → thua (hết quân lật + hết quân đi)
            val playerWon = pos.turn != playerColor
            finish(playerWon, if (playerWon) "Đối phương hết nước — bạn thắng!" else "Bạn hết nước đi — máy thắng")
        }
    }

    private fun finish(playerWon: Boolean?, reason: String) {
        gameOver = true
        Prefs.recordResult(2, difficulty, playerWon)
        listener.onPositionChanged()
        listener.onGameEnd(playerWon, reason)
    }

    fun undo(): Boolean {
        if (thinking || pos.undone.isEmpty()) return false
        // lùi đến lượt của người chơi (thường 2 nước)
        repeat(2) { if (!pos.undoOne()) return@repeat }
        actions.clear()
        gameOver = false
        listener.onPositionChanged()
        return true
    }

    fun moveName(m: Int): String {
        val f = BanqiC.from(m); val t = BanqiC.to(m)
        fun nm(s: Int) = "${'a' + BanqiC.col(s)}${8 - BanqiC.row(s)}"
        return if (BanqiC.isFlip(m)) "lật ${nm(f)}" else "${nm(f)}→${nm(t)}"
    }
}
