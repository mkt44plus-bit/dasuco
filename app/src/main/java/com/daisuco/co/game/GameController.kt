package com.daisuco.co.game

import android.os.Handler
import android.os.Looper
import com.daisuco.co.adapt.Learning
import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.chess.Book
import com.daisuco.co.engine.chess.C
import com.daisuco.co.engine.chess.Eval
import com.daisuco.co.engine.chess.Gen
import com.daisuco.co.engine.chess.Position
import com.daisuco.co.engine.chess.Searcher
import com.daisuco.co.engine.xiangqi.XqBook
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.engine.xiangqi.XqEval
import com.daisuco.co.engine.xiangqi.XqGen
import com.daisuco.co.engine.xiangqi.XqPosition
import com.daisuco.co.engine.xiangqi.XqSearcher
import com.daisuco.co.util.CrashLog
import com.daisuco.co.util.Prefs

/**
 * Điều phối ván đấu: giữ thế cờ, xử lý nước người chơi, chạy AI ở thread riêng
 * (sách khai triển → tìm kiếm), phát hiện kết thúc, thống kê + adaptive.
 */
class GameController(
    val gameType: Int,      // 0 = cờ vua, 1 = cờ tướng
    val playerColor: Int,   // 0 = Trắng/Đỏ, 1 = Đen
    val difficulty: Int,    // 0..5
    val listener: Listener
) {
    interface Listener {
        fun onPositionChanged()
        fun onMoveApplied(mv: Int, byPlayer: Boolean, captured: Boolean, check: Boolean)
        fun onGameEnd(playerWon: Boolean?, reason: String) // null = hòa
        fun onAiThinking(thinking: Boolean)
        fun onHint(mv: Int)
        fun onDrawDeclined()
    }

    val chessPos: Position = Position.fromFen(Position.START_FEN)
    val xqPos: XqPosition = XqPosition.initial()
    val moves = ArrayList<Int>()          // các nước đã đi
    var gameOver = false
    var thinking = false
        private set

    val playerTurn: Boolean get() = !gameOver && currentTurn == playerColor
    val currentTurn: Int
        get() = if (gameType == 0) chessPos.stm else xqPos.stm

    private val main = Handler(Looper.getMainLooper())
    private var aiThread: Thread? = null

    // ---------- Nước đi hợp lệ ----------
    fun legalMoves(): List<Int> =
        if (gameType == 0) Gen.legalMoves(chessPos) else XqGen.legalMoves(xqPos)

    fun legalFrom(sq: Int): List<Int> = legalMoves().filter { fromOf(it) == sq }.map { toOf(it) }.distinct()

    fun fromOf(mv: Int): Int = if (gameType == 0) C.from(mv) else XqC.from(mv)
    fun toOf(mv: Int): Int = if (gameType == 0) C.to(mv) else XqC.to(mv)
    fun pieceAt(sq: Int): Int = if (gameType == 0) chessPos.b[sq] else xqPos.b[sq]
    fun colorOfPiece(pc: Int): Int = pc shr 3

    fun inCheck(): Boolean =
        if (gameType == 0) Gen.inCheck(chessPos) else XqGen.inCheck(xqPos)

    // ---------- Người chơi đi ----------
    fun tryPlayerMove(from: Int, to: Int): Boolean {
        if (!playerTurn || thinking) return false
        val mv = legalMoves().firstOrNull { fromOf(it) == from && toOf(it) == to } ?: return false
        applyMove(mv, byPlayer = true)
        if (!gameOver) scheduleAi()
        return true
    }

    /** Phong cấp tốt — đơn giản: luôn phong Hậu (nếu cần dùng, UI không cần hỏi) */
    private fun normalizeChessPromo(mv: Int): Int {
        if (gameType != 0) return mv
        val p = C.promo(mv)
        return if (p != 0 && p != C.Q) (mv and 0x8FFF) or (C.Q shl 12) else mv
    }

    private fun applyMove(mv0: Int, byPlayer: Boolean) {
        val mv = normalizeChessPromo(mv0)
        val captured: Boolean
        val check: Boolean
        if (gameType == 0) {
            captured = chessPos.b[C.to(mv)] != 0 || C.flag(mv) == C.FLAG_EP
            chessPos.make(mv)
            check = Gen.inCheck(chessPos)
        } else {
            captured = xqPos.b[XqC.to(mv)] != 0
            xqPos.make(mv)
            check = XqGen.inCheck(xqPos)
        }
        moves.add(mv)
        markDominantIfAny()
        listener.onPositionChanged()
        listener.onMoveApplied(mv, byPlayer, captured, check)
        checkGameEnd()
    }

    /**
     * AI TỰ HỌC: nếu thế cờ của máy vượt ngưỡng ÁP ĐẢO (+300) trong khai cuộc/
     * trung cuộc thì đánh dấu vị trí — cuối ván chuỗi nước này được nạp vào kho.
     */
    private var dominantMark = -1

    private fun markDominantIfAny() {
        if (gameOver || dominantMark >= 0) return
        val n = moves.size
        if (n < 8 || n > 30) return
        val score = if (gameType == 0) {
            val aiWhite = (1 - playerColor) == C.WHITE
            Eval.evalPos(chessPos) * (if (aiWhite) 1 else -1)
        } else {
            val aiRed = (1 - playerColor) == XqC.RED
            XqEval.evalPos(xqPos) * (if (aiRed) 1 else -1)
        }
        if (score >= 300) dominantMark = n
    }

    // ---------- AI ----------
    /** Nếu đang là lượt máy (người cầm quân đi sau) thì kích hoạt máy đi ngay */
    fun kickAiIfOpponentTurn() {
        if (!gameOver && !thinking && currentTurn != playerColor) scheduleAi()
    }

    private fun scheduleAi() {
        thinking = true
        listener.onAiThinking(true)
        // Snapshot thế cờ để thread AI làm việc an toàn
        val snapshotMoves = ArrayList(moves)
        aiThread = Thread {
            var mv: Int? = null
            try {
                mv = aiCompute(snapshotMoves)
            } catch (e: Throwable) {
                android.util.Log.e("GameCtl", "AI compute error", e)
                CrashLog.log(e)
            }
            main.post {
                thinking = false
                listener.onAiThinking(false)
                if (!gameOver && mv != null && !isUndoState) {
                    try {
                        applyMove(mv!!, byPlayer = false)
                    } catch (e: Throwable) {
                        android.util.Log.e("GameCtl", "apply AI move error", e)
                        CrashLog.log(e)
                    }
                }
            }
        }.also { it.start() }
    }

    @Volatile private var isUndoState = false

    private fun aiCompute(playedMoves: List<Int>): Int? {
        val params = Strength.compute(difficulty, Prefs.bias(gameType, difficulty))
        val rnd = java.util.Random()

        // 0) KHO THẾ ÁP ĐẢO ĐÃ HỌC — ưu tiên cao nhất (AI tự học khi chơi)
        run {
            val history = playedMoves.map { moveName(it) }
            if (history.isNotEmpty() && history.size <= 30) {
                val cands: List<Int> = if (gameType == 0) {
                    val p = Position.fromMoves(Position.START_FEN, history)
                    Learning.candidates(0, history).mapNotNull { tk -> Position.parseMove(p, tk) }
                } else {
                    val p = XqPosition.fromMoves(playedMoves)
                    Learning.candidates(1, history).mapNotNull { tk -> XqBook.parseMove(p, tk) }
                }
                if (cands.isNotEmpty()) return cands[rnd.nextInt(cands.size)]
            }
        }

        // 1) Sách khai triển (cả sách tùy chỉnh của người chơi)
        if (playedMoves.size < 20) {
            val bookMove: Int = if (gameType == 0) {
                val p = Position.fromMoves(Position.START_FEN, playedMoves.map { C.moveName(it) })
                Book.pickMove(p, Prefs.customLines(0))
            } else {
                val p = XqPosition.fromMoves(playedMoves)
                XqBook.pickMove(p, Prefs.customLines(1))
            }
            if (bookMove != 0) return bookMove
        }

        // 2) Tìm kiếm
        return if (gameType == 0) {
            val p = Position.fromMoves(Position.START_FEN, playedMoves.map { C.moveName(it) })
            val s = Searcher(p).bestMove(params.timeMs, params.depth, params.noise, params.blunder)
            if (s.move == 0) null else s.move
        } else {
            val p = XqPosition.fromMoves(playedMoves)
            val s = XqSearcher(p).bestMove(params.timeMs, params.depth, params.noise, params.blunder)
            if (s.move == 0) null else s.move
        }
    }

    // ---------- Gợi ý ----------
    fun requestHint() {
        if (gameOver || thinking || !playerTurn) return
        val playedMoves = ArrayList(moves)
        thinking = true
        listener.onAiThinking(true)
        Thread {
            var mv = 0
            try {
                mv = if (gameType == 0) {
                    val p = Position.fromMoves(Position.START_FEN, playedMoves.map { C.moveName(it) })
                    Searcher(p).bestMove(1200, 7, 0, 0.0).move
                } else {
                    val p = XqPosition.fromMoves(playedMoves)
                    XqSearcher(p).bestMove(1200, 7, 0, 0.0).move
                }
            } catch (e: Throwable) {
                android.util.Log.e("GameCtl", "hint error", e)
                CrashLog.log(e)
            }
            main.post {
                thinking = false
                listener.onAiThinking(false)
                if (mv != 0 && !gameOver) listener.onHint(mv)
            }
        }.start()
    }

    // ---------- Đi lại ----------
    fun undo(): Boolean {
        if (thinking || moves.isEmpty()) return false
        isUndoState = true
        // lùi 2 ply (nước AI + nước người); nếu chỉ có 1 ply thì lùi 1
        val n = if (moves.size >= 2) 2 else 1
        repeat(n) {
            if (moves.isEmpty()) return@repeat
            moves.removeAt(moves.size - 1)
            if (gameType == 0) chessPos.unmake() else xqPos.unmake()
        }
        gameOver = false
        dominantMark = -1 // đi lại → thế áp đảo cũ không còn giá trị, đánh dấu lại nếu đạt ngưỡng
        main.postDelayed({ isUndoState = false }, 60)
        listener.onPositionChanged()
        return true
    }

    // ---------- Đầu hàng / xin hòa ----------
    fun resign() {
        if (gameOver) return
        finishGame(playerWon = false, "Bạn đã đầu hàng")
    }

    fun offerDraw() {
        if (gameOver || thinking) return
        // Máy chỉ chấp nhận hòa khi đang bất lợi
        val score = if (gameType == 0) {
            Eval.evalPos(chessPos) * (if (playerColor == C.WHITE) -1 else 1) // góc nhìn máy
        } else {
            XqEval.evalPos(xqPos) * (if (playerColor == XqC.RED) -1 else 1)
        }
        // score > 0 nghĩa là MÁY đang lợi → từ chối
        if (score < -120) finishGame(null, "Máy đồng ý hòa")
        else listener.onDrawDeclined()
    }

    // ---------- Kết thúc ván ----------
    private fun checkGameEnd() {
        if (gameOver) return
        val legal = legalMoves()
        if (gameType == 0) {
            if (legal.isEmpty()) {
                if (Gen.inCheck(chessPos)) {
                    // Người đến lượt bị chiếu bí
                    val playerWins = currentTurn != playerColor
                    finishGame(playerWins, if (playerWins) "Chiếu bí! Bạn thắng" else "Bạn bị chiếu bí")
                } else finishGame(null, "Hết nước đi — hòa (stalemate)")
                return
            }
            if (chessPos.half >= 100) { finishGame(null, "Hòa — luật 50 nước"); return }
            if (countRepetition() >= 3) { finishGame(null, "Hòa — lặp nước 3 lần"); return }
            if (Gen.insufficientMaterial(chessPos)) { finishGame(null, "Hòa — thiếu lực chiếu"); return }
        } else {
            if (legal.isEmpty()) {
                val playerWins = currentTurn != playerColor
                finishGame(playerWins, if (playerWins) "Hết nước! Bạn thắng" else "Bạn đã hết nước đi")
                return
            }
            if (countRepetition() >= 3) { finishGame(null, "Hòa — lặp nước 3 lần"); return }
            if (XqGen.insufficientMaterial(xqPos)) { finishGame(null, "Hòa — không đủ lực chiếu"); return }
        }
    }

    private fun countRepetition(): Int {
        val hashes = if (gameType == 0) chessPos.hashes else xqPos.hashes
        if (hashes.isEmpty()) return 1
        val cur = hashes.last()
        var c = 0
        for (h in hashes) if (h == cur) c++
        return c
    }

    private fun finishGame(playerWon: Boolean?, reason: String) {
        gameOver = true
        // ==== AI TỰ HỌC: nạp thế vào KHO THẾ ÁP ĐẢO (không thể xoá) ====
        var learned = false
        if (moves.size >= 8) {
            val names = moves.map { moveName(it) }
            if (playerWon == false) {
                // Máy thắng ván → học nguyên chuỗi nước thắng
                learned = Learning.learn(gameType, "W", names) || learned
            }
            if (dominantMark >= 8) {
                // Thế áp đảo bắt được giữa ván → học chuỗi dẫn đến thế đó
                learned = Learning.learn(gameType, "A", names.take(dominantMark)) || learned
            }
        }
        Prefs.recordResult(gameType, difficulty, playerWon)
        listener.onPositionChanged()
        listener.onGameEnd(playerWon, if (learned) "$reason  •  🧠 Máy vừa học thêm thế mới vào kho áp đảo!" else reason)
    }

    fun moveName(mv: Int): String =
        if (gameType == 0) C.moveName(mv) else xiangqiMoveName(mv)

    /** "h3-e3" theo hệ tọa độ quốc tế cờ tướng */
    private fun xiangqiMoveName(mv: Int): String {
        val f = XqC.from(mv); val t = XqC.to(mv)
        fun nm(s: Int) = "${'a' + XqC.col(s)}${10 - XqC.row(s)}"
        return "${nm(f)}-${nm(t)}"
    }
}
