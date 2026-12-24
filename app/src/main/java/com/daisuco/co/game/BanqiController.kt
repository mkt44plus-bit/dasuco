package com.daisuco.co.game

import android.os.Handler
import android.os.Looper
import com.daisuco.co.adapt.Learning
import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.banqi.BanqiAI
import com.daisuco.co.engine.banqi.BanqiMV
import com.daisuco.co.engine.banqi.BanqiXQ
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.util.CrashLog
import com.daisuco.co.util.Prefs

/** Điều phối ván CỜ ÚP kiểu Ziga: tướng ngửa sẵn, đi mù hóa kiếp, có chiếu/bí */
class BanqiController(
    val playerColor: Int,   // 0 Đỏ (đi trước), 1 Đen
    val difficulty: Int,
    val listener: Listener
) {
    interface Listener {
        fun onPositionChanged()
        fun onActionApplied(from: Int, to: Int, blind: Boolean, captured: Int, byPlayer: Boolean)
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

    fun capturedByPlayer(): List<Int> = capturedOf(1 - playerColor)
    fun capturedByAi(): List<Int> = capturedOf(playerColor)

    val playerTurn: Boolean get() = !gameOver && !thinking && pos.turn == playerColor

    /** Tướng mình có đang bị chiếu không */
    fun inCheckPlayer(): Boolean = !gameOver && pos.inCheck(playerColor)

    private val main = Handler(Looper.getMainLooper())
    private val rnd = java.util.Random()

    /** Nhật ký nước đi (from,to) theo thứ tự — dùng để học thế sau ván */
    private val moveLog = ArrayList<Pair<Int, Int>>()

    fun pieceAt(s: Int): Int = pos.b[s]

    fun legalFrom(sq: Int): List<Int> {
        if (!playerTurn) return emptyList()
        val pc = pos.b[sq]
        if (pc == 0 || BanqiC.colorOf(pc) != playerColor) return emptyList()
        // Dùng đúng danh sách ĐÃ LỌC CHIẾU — chấm hiện ra bấm chắc chắn ăn
        val legal = pos.legalActions()
        return if (BanqiC.isHidden(pc)) {
            // Quân úp: các ô ĐI MÙ theo luật ô danh nghĩa (đến nơi hóa kiếp)
            val nt = BanqiXQ.nominalType(sq)
            if (nt > 0) legal.filter { BanqiMV.from(it) == sq && BanqiMV.to(it) != sq }.map { BanqiMV.to(it) }.distinct()
            else emptyList()
        } else {
            legal.filter { BanqiMV.from(it) == sq }.map { BanqiMV.to(it) }.distinct()
        }
    }

    fun tryMove(from: Int, to: Int): Boolean {
        if (!playerTurn) return false
        val m = pos.legalActions().firstOrNull {
            BanqiMV.from(it) == from && BanqiMV.to(it) == to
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

    /** Nhịp suy nghĩ tối thiểu ~5s/nước để người chơi có thời gian phân tích thế cờ */
    private val MIN_THINK_MS = 5000L

    /** Ván này đã bị bỏ (Ván mới / rời màn chơi): mọi việc máy còn treo phải chết,
     *  kể cả luồng AI đang tính dở — nếu không, nó tính xong sẽ post NỘI DUNG MỚI
     *  (không bị removeCallbacks chặn) rồi đi quân lên bàn ván MỚI qua chung listener */
    @Volatile private var cancelled = false

    /** Hủy mọi việc máy còn treo (gọi trước khi tạo ván mới) */
    fun cancelPending() {
        cancelled = true
        main.removeCallbacksAndMessages(null)
    }

    private fun scheduleAi() {
        thinking = true
        listener.onAiThinking(true)
        val t0 = System.currentTimeMillis()
        Thread {
            var mv: Int? = null
            try {
                val bias = Prefs.bias(2, difficulty)
                // 0) KHO THẾ ĐÃ HỌC (kể cả thế thắng của NGƯỜI CHƠI) — gặp lại thế cũ thì đi theo
                val legal = pos.legalActions()
                if (legal.isNotEmpty()) {
                    val hash = pos.b.contentHashCode() * 31 + pos.turn
                    val learned = Learning.candidatesAt(2, hash).mapNotNull { tk ->
                        val f = tk.substringBefore("-").toIntOrNull()
                        val t = tk.substringAfter("-").toIntOrNull()
                        if (f == null || t == null) null
                        else legal.firstOrNull { BanqiMV.from(it) == f && BanqiMV.to(it) == t }
                    }
                    val followProb = if (difficulty == Strength.DAI_SU) 0.9 else 0.35
                    mv = if (learned.isNotEmpty() && rnd.nextDouble() < followProb) {
                        learned[rnd.nextInt(learned.size)]
                    } else {
                        // 1) TÌM KIẾM lấy mẫu alpha-beta
                        BanqiAI.bestMove(pos, 1 - playerColor, difficulty, bias)
                    }
                }
            } catch (e: Throwable) {
                android.util.Log.e("BanqiCtl", "AI error", e)
                CrashLog.log(e)
            }
            if (cancelled) return@Thread // ván đã bị hủy trong lúc tính: bỏ kết quả
            main.post {
                if (cancelled) return@post
                if (gameOver) {
                    thinking = false
                    listener.onAiThinking(false)
                    return@post
                }
                // Giữ nhịp: máy luôn "suy nghĩ" đủ ~5s rồi mới đi
                val wait = (MIN_THINK_MS - (System.currentTimeMillis() - t0)).coerceAtLeast(0L)
                main.postDelayed({
                    if (cancelled) return@postDelayed
                    thinking = false
                    listener.onAiThinking(false)
                    if (gameOver) return@postDelayed
                    // Hàng rào cuối trước khi đổi bàn thật: nước máy chọn phải còn nằm trong
                    // danh sách hợp lệ của bàn HIỆN TẠI. Lệch thì đi 1 nước hợp lệ ngẫu nhiên —
                    // tuyệt đối không áp nước ngoài luật (quân nhảy sai ô), cũng không đứng máy
                    val legal = pos.legalActions()
                    val got = mv
                    val chosen = when {
                        got == null -> null            // AI lỗi: để nhịp thử lại bên dưới
                        got in legal -> got
                        else -> legal.randomOrNull()
                    }
                    if (chosen != null) {
                        aiRetries = 0
                        try { applyAction(chosen, byPlayer = false) } catch (e: Throwable) { CrashLog.log(e) }
                    } else if (pos.turn != playerColor && aiRetries < 5) {
                        // AI lỗi: gọi lại vài nhịp — tuyệt đối không đứng máy
                        aiRetries++
                        main.postDelayed({ if (!cancelled && !gameOver && !thinking && pos.turn != playerColor) scheduleAi() }, 250)
                    }
                }, wait)
            }
        }.start()
    }

    private fun applyAction(m: Int, byPlayer: Boolean) {
        val captured = pos.make(m)
        val from = BanqiMV.from(m); val to = BanqiMV.to(m); val blind = BanqiMV.isBlind(m)
        moveLog.add(from to to)
        listener.onPositionChanged()
        listener.onActionApplied(from, to, blind, captured, byPlayer)
        // ĂN TƯỚNG (quân úp đi mù trúng tướng) = THẮNG NGAY
        if (captured != 0 && XqC.typeOf(captured) == XqC.K) {
            finish(byPlayer, if (byPlayer) "Ăn Tướng — bạn thắng!" else "Tướng bị bắt — máy thắng")
            return
        }
        if (!gameOver && pos.legalActions().isEmpty()) {
            // Hết nước: đang bị chiếu = chiếu bí, không thì hết nước đi
            val mate = pos.inCheck(pos.turn)
            val playerWon = pos.turn != playerColor
            val reason = when {
                mate && playerWon -> "Chiếu bí — bạn thắng!"
                mate -> "Chiếu bí — máy thắng"
                playerWon -> "Máy hết nước đi — bạn thắng!"
                else -> "Bạn hết nước đi — máy thắng"
            }
            finish(playerWon, reason)
            return
        }
        // CHỐNG TREO: kết thúc hành động mà vẫn tới lượt máy → chắc chắn gọi máy
        if (!gameOver && pos.turn != playerColor && !thinking) scheduleAi()
    }

    private fun finish(playerWon: Boolean, reason: String) {
        if (gameOver) return
        gameOver = true
        Prefs.recordResult(2, difficulty, playerWon)
        // LUÔN LUÔN HỌC HỎI: nạp các thế (vị trí → nước) của bên THẮNG vào kho cờ úp.
        // Người thắng thì học chính nước đi của người chơi để ván sau máy đi giống.
        try {
            val winnerColor = if (playerWon) playerColor else 1 - playerColor
            val entries = ArrayList<Pair<Int, String>>()
            for (i in 0 until minOf(moveLog.size, pos.undone.size)) {
                val snap = pos.undone[i]
                if (snap.second != winnerColor) continue
                entries.add(snap.first.contentHashCode() * 31 + snap.second to "${moveLog[i].first}-${moveLog[i].second}")
            }
            Learning.learnPositions(2, entries.take(40))
        } catch (e: Throwable) { CrashLog.log(e) }
        listener.onPositionChanged()
        listener.onGameEnd(playerWon, reason)
    }

    /** Đi lại: lùi về đúng thời điểm người chơi chọn nước trước đó */
    fun undo(): Boolean {
        if (thinking || pos.undone.isEmpty()) return false
        var steps = 0
        while (pos.undoOne()) {
            steps++
            moveLog.removeLastOrNull()
            if (pos.turn == playerColor) break
        }
        if (steps == 0) return false
        gameOver = false
        listener.onPositionChanged()
        if (pos.turn != playerColor) scheduleAi()
        return true
    }
}
