package com.daisuco.co.game

import android.os.Handler
import android.os.Looper
import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.banqi.BanqiAI
import com.daisuco.co.engine.banqi.BanqiMV
import com.daisuco.co.engine.banqi.BanqiXQ
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.util.CrashLog
import com.daisuco.co.util.Prefs

/** Điều phối ván CỜ ÚP (kiểu VN: quân đi như cờ tướng đầy đủ, ăn Tướng = thắng) */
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

    val pos: BanqiXQ = BanqiXQ.fresh()
    var gameOver = false
    var thinking = false
        private set

    /** Số quân mỗi loại lúc mở ván — để suy ra quân bị ăn từ bàn hiện tại */
    private val initialCounts = IntArray(16)

    init {
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0) initialCounts[BanqiC.colorOf(pc) * 8 + BanqiC.typeOf(pc)]++
        }
    }

    /** Quân màu `color` đã rời bàn (bị ăn) — tự động đúng cả sau Đi lại */
    private fun capturedOf(color: Int): List<Int> {
        val cur = IntArray(16)
        for (s in 0 until 90) {
            val pc = pos.b[s]
            if (pc != 0) cur[BanqiC.colorOf(pc) * 8 + BanqiC.typeOf(pc)]++
        }
        val out = ArrayList<Int>()
        for (t in 1..7) {
            val miss = initialCounts[color * 8 + t] - cur[color * 8 + t]
            repeat(miss.coerceAtLeast(0)) { out.add(BanqiC.openPiece(t, color)) }
        }
        return out
    }

    /** Quân BẠN đã ăn = quân màu đối phương bị mất khỏi bàn */
    fun capturedByPlayer(): List<Int> = capturedOf(1 - playerColor)

    /** Quân MÁY đã ăn = quân màu bạn bị mất khỏi bàn */
    fun capturedByAi(): List<Int> = capturedOf(playerColor)

    /** Lượt người chơi: tới lượt + không phải chờ máy */
    val playerTurn: Boolean get() = !gameOver && !thinking && pos.turn == playerColor

    private val main = Handler(Looper.getMainLooper())

    fun pieceAt(s: Int): Int = pos.b[s]

    /** Đang trong pha phải đi quân vừa lật? (ô quân đó) */
    fun pendingSq(): Int = if (pos.pending >= 0) pos.pending else -1

    fun legalFrom(sq: Int): List<Int> {
        if (!playerTurn) return emptyList()
        val pc = pos.b[sq]
        if (pc == 0 || BanqiC.colorOf(pc) != playerColor) return emptyList()
        if (pos.pending >= 0 && sq != pos.pending) return emptyList()
        return if (BanqiC.isHidden(pc)) {
            // Quân úp: hiện các ô ĐI MÙ theo luật ô danh nghĩa (đến nơi mở mặt ngẫu nhiên)
            val nt = BanqiXQ.nominalType(sq)
            if (nt > 0) pos.genPieceMoves(sq, nt).distinct() else emptyList()
        } else {
            pos.genPieceMoves(sq).distinct()
        }
    }

    /** Chạm quân úp của mình (pha chưa lật) → lật + pending */
    fun tryFlip(sq: Int): Boolean {
        if (!playerTurn || pos.pending >= 0) return false
        val pc = pos.b[sq]
        if (pc == 0 || !BanqiC.isHidden(pc) || BanqiC.colorOf(pc) != playerColor) return false
        val m = BanqiMV.mv(sq, sq, true)
        if (m !in pos.legalActions()) return false
        applyAction(m, byPlayer = true)
        return true
    }

    fun tryMove(from: Int, to: Int): Boolean {
        if (!playerTurn) return false
        val m = pos.legalActions().firstOrNull {
            !BanqiMV.isFlip(it) && BanqiMV.from(it) == from && BanqiMV.to(it) == to
        } ?: return false
        applyAction(m, byPlayer = true)
        return true
    }

    fun kickAiIfOpponentTurn() {
        if (!gameOver && !thinking && pos.turn != playerColor) scheduleAi()
    }

    fun resign() {
        if (gameOver) return
        finish(false, "Bạn đã đầu hàng")
    }

    private var aiRetries = 0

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
                if (gameOver) return@post
                if (mv != null) {
                    aiRetries = 0
                    try { applyAction(mv!!, byPlayer = false) } catch (e: Throwable) { CrashLog.log(e) }
                } else if (pos.turn != playerColor && aiRetries < 5) {
                    // AI lỗi: gọi lại vài nhịp — tuyệt đối không đứng máy
                    aiRetries++
                    main.postDelayed({ if (!gameOver && !thinking && pos.turn != playerColor) scheduleAi() }, 250)
                }
            }
        }.start()
    }

    private fun applyAction(m: Int, byPlayer: Boolean) {
        val captured = pos.make(m)
        val from = BanqiMV.from(m); val to = BanqiMV.to(m); val flip = BanqiMV.isFlip(m)
        listener.onPositionChanged()
        listener.onActionApplied(from, to, flip, captured, byPlayer)
        // ĂN TƯỚNG = THẮNG NGAY
        if (captured != 0 && XqC.typeOf(captured) == XqC.K) {
            finish(byPlayer, if (byPlayer) "Ăn Tướng — bạn thắng!" else "Tướng bị bắt — máy thắng")
            return
        }
        // Lật xong quân không đi được → mất lượt (đổi lượt)
        if (flip && !gameOver) pos.passIfStuck()
        if (!gameOver && pos.legalActions().isEmpty()) {
            val playerWon = pos.turn != playerColor
            finish(playerWon, if (playerWon) "Máy hết nước đi — bạn thắng!" else "Bạn hết nước đi — máy thắng")
            return
        }
        // CHỐNG TREO: kết thúc hành động mà vẫn tới lượt máy → chắc chắn gọi máy
        // (bao gồm cả trường hợp máy vừa lật xong phải đi tiếp quân vừa lật)
        if (!gameOver && pos.turn != playerColor && !thinking) scheduleAi()
    }

    private fun finish(playerWon: Boolean, reason: String) {
        if (gameOver) return
        gameOver = true
        pos.pending = -1
        Prefs.recordResult(2, difficulty, playerWon)
        listener.onPositionChanged()
        listener.onGameEnd(playerWon, reason)
    }

    /** Đi lại: lùi về đúng thời điểm người chơi chọn nước trước đó
     *  (hủy cả chuỗi lật+đi của máy sau nước đó). Nếu lùi ra tới lượt
     *  máy (vd. hủy cả nước mở ván của máy) → gọi máy đi lại, không treo. */
    fun undo(): Boolean {
        if (thinking || pos.undone.isEmpty()) return false
        var steps = 0
        while (pos.undoOne()) {
            steps++
            if (pos.turn == playerColor && pos.pending < 0) break
        }
        if (steps == 0) return false
        gameOver = false
        listener.onPositionChanged()
        if (pos.turn != playerColor) scheduleAi()
        return true
    }
}
