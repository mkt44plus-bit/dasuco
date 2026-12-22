package com.daisuco.co

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.daisuco.co.engine.chess.C
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.game.GameController
import com.daisuco.co.ui.BoardView
import com.daisuco.co.ui.ChessBoardView
import com.daisuco.co.ui.PlayerBarView
import com.daisuco.co.ui.SoundFx
import com.daisuco.co.ui.Ui
import com.daisuco.co.ui.XiangqiBoardView
import com.daisuco.co.adapt.Strength
import com.daisuco.co.util.Prefs

class GameActivity : Activity(), GameController.Listener {

    private var gameType = 0
    private var difficulty = 2
    private var playerColor = 0

    private lateinit var root: FrameLayout
    private lateinit var board: BoardView
    private lateinit var topBar: PlayerBarView
    private lateinit var bottomBar: PlayerBarView
    private lateinit var statusText: TextView
    private lateinit var moveText: TextView
    private lateinit var btnNew: Button; private lateinit var btnUndo: Button
    private lateinit var btnDraw: Button
    private lateinit var btnResign: Button

    private var controller: GameController? = null
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gameType = intent.getIntExtra("game", 0)
        difficulty = intent.getIntExtra("diff", 1)
        // Mỗi trận RANDOM quân Trắng/Đỏ hoặc Đen (Home không truyền màu)
        playerColor = if (intent.hasExtra("color")) intent.getIntExtra("color", 0)
                      else java.util.Random().nextInt(2)
        SoundFx.enabled = Prefs.soundOn

        buildUi()
        newGame()
    }

    // ---------------- UI ----------------
    private fun buildUi() {
        val dp = { v: Int -> Ui.dp(this, v) }

        root = FrameLayout(this)
        root.background = Ui.gradientBg()
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        val padTop = dp(8).toInt()
        col.setPadding(dp(10).toInt(), padTop, dp(10).toInt(), dp(8).toInt())

        // Thanh đối thủ (máy)
        topBar = PlayerBarView(this)
        topBar.gameType = gameType
        col.addView(topBar, LinearLayout.LayoutParams(-1, dp(56).toInt()))

        // Vùng bàn cờ
        val boardHolder = FrameLayout(this)
        boardHolder.setPadding(dp(4).toInt(), dp(6).toInt(), dp(4).toInt(), dp(6).toInt())
        board = if (gameType == 0) ChessBoardView(this) else XiangqiBoardView(this)
        boardHolder.addView(board, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        col.addView(boardHolder, LinearLayout.LayoutParams(-1, 0, 1f))

        // Trạng thái + nước đi
        statusText = Ui.text(this, "", 15, Ui.GOLD, true)
        statusText.gravity = Gravity.CENTER
        col.addView(statusText, LinearLayout.LayoutParams(-1, -2))
        moveText = Ui.text(this, "", 12, Ui.TEXT_DIM)
        moveText.gravity = Gravity.CENTER
        moveText.maxLines = 2
        col.addView(moveText, LinearLayout.LayoutParams(-1, -2))

        // Thanh người chơi
        bottomBar = PlayerBarView(this)
        bottomBar.gameType = gameType
        col.addView(bottomBar, LinearLayout.LayoutParams(-1, dp(56).toInt()).apply { topMargin = dp(6).toInt() })

        // Hàng nút — 4 nút đều nhau, cao độ + cỡ chữ đồng nhất
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        btnNew = Ui.ghostButton(this, "Ván mới")
        btnUndo = Ui.ghostButton(this, "Đi lại")
        btnDraw = Ui.ghostButton(this, "Hòa")
        btnResign = Ui.ghostButton(this, "Đầu hàng")
        val buttons = arrayOf(btnNew, btnUndo, btnDraw, btnResign)
        for (b in buttons) {
            b.textSize = 12.5f
            b.setMinWidth(0)
            b.setMinimumWidth(0)
            b.includeFontPadding = false
            b.setPadding(0, dp(10).toInt(), 0, dp(10).toInt())
            b.gravity = Gravity.CENTER
            row.addView(b, LinearLayout.LayoutParams(0, dp(42).toInt(), 1f).apply { marginEnd = dp(7).toInt() })
        }
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8).toInt() })

        setContentView(root)

        btnNew.setOnClickListener { confirmNewGame() }
        btnUndo.setOnClickListener { doUndo() }
        btnDraw.setOnClickListener { controller?.offerDraw() }
        btnResign.setOnClickListener { confirmResign() }

        // Tránh đè status bar / navigation bar (áp trên nội dung, chạy sau khi attach)
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, 0, 0, 0)
            insets
        }
    }

    // ---------------- Luồng ván ----------------
    private fun newGame() {
        controller?.let { }
        controller = GameController(gameType, playerColor, difficulty, this)
        board.adapter = object : BoardView.Adapter {
            override fun isPlayerTurn() = controller?.playerTurn ?: false
            override fun pieceAt(sq: Int) = controller?.pieceAt(sq) ?: 0
            override fun legalFrom(sq: Int) = controller?.legalFrom(sq) ?: emptyList()
            override fun tryMove(from: Int, to: Int): Boolean =
                controller?.tryPlayerMove(from, to) ?: false
            override fun playerColor() = playerColor
        }
        board.flipped = playerColor == 1
        board.resetDisplay()
        topBar.name = "🤖 Máy • ${Strength.diffName(difficulty)}"
        topBar.sideText = if (gameType == 0) (if (playerColor == 0) "Quân Đen" else "Quân Trắng") else (if (playerColor == 0) "Quân Đen" else "Quân Đỏ")
        topBar.avatarPiece = if (gameType == 0) C.bp(C.K) else XqC.bp(XqC.K)
        bottomBar.name = "Bạn"
        bottomBar.sideText = topBar.sideText.let { if (gameType == 0) (if (playerColor == 0) "Quân Trắng" else "Quân Đen") else (if (playerColor == 0) "Quân Đỏ" else "Quân Đen") }
        bottomBar.avatarPiece = if (gameType == 0) (if (playerColor == 0) C.K else C.bp(C.K)) else (if (playerColor == 0) XqC.K else XqC.bp(XqC.K))
        refreshBars()
        updateStatus()
        refreshEndOverlay(removeOnly = true)

        // Máy đi trước nếu người chơi cầm quân đen
        if (playerColor == 1) {
            main.post { controller?.kickAiIfOpponentTurn() }
        }
    }

    private fun doUndo() {
        if (controller?.undo() == true) {
            board.resetDisplay()
            syncAfterReset()
        } else {
            Toast.makeText(this, "Không thể đi lại bây giờ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmNewGame() {
        showDialog("Ván mới?", "Bỏ ván hiện tại và bắt đầu ván mới?", "Bắt đầu", {
            newGame()
        })
    }

    private fun confirmResign() {
        showDialog("Đầu hàng?", "Máy sẽ thắng ván này. Thật không?", "Đầu hàng", {
            controller?.resign()
        })
    }

    // ---------------- Listener ----------------
    override fun onPositionChanged() {
        runOnUiThread { refreshBars(); updateStatus() }
    }

    override fun onMoveApplied(mv: Int, byPlayer: Boolean, captured: Boolean, check: Boolean) {
        runOnUiThread {
            val c = controller ?: return@runOnUiThread
            val from = c.fromOf(mv); val to = c.toOf(mv)
            board.lastMoveFrom = from; board.lastMoveTo = to
            board.animateMove(c.pieceAt(to), from, to, captured)
            SoundFx.play(
                when {
                    check -> SoundFx.CHECK
                    captured -> SoundFx.CAPTURE
                    else -> SoundFx.MOVE
                }
            )
            if (byPlayer) android.os.Vibrator::class.java.let {
                try { getSystemService(android.os.Vibrator::class.java)?.vibrate(18) } catch (_: Exception) {}
            }
            updateCheckMark()
            refreshBars(); updateStatus(); updateMoveList()
            bumpActive()
        }
    }

    override fun onGameEnd(playerWon: Boolean?, reason: String) {
        runOnUiThread {
            SoundFx.play(if (playerWon == true) SoundFx.WIN else if (playerWon == false) SoundFx.LOSE else SoundFx.SELECT)
            updateCheckMark()
            refreshBars(); updateStatus(); updateMoveList()
            showEndOverlay(playerWon, reason)
        }
    }

    override fun onAiThinking(t: Boolean) {
        runOnUiThread {
            topBar.isThinking = t; topBar.bump()
            btnUndo.isEnabled = !t
            updateStatus()
        }
    }

    override fun onHint(mv: Int) {
        runOnUiThread {
            val c = controller ?: return@runOnUiThread
            board.showHint(c.fromOf(mv), c.toOf(mv))
            Toast.makeText(this, "Gợi ý: ${c.moveName(mv)}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDrawDeclined() {
        runOnUiThread {
            Toast.makeText(this, "Máy từ chối hòa — thế máy đang tốt! 😉", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------- Trợ giúp render ----------------
    private fun updateCheckMark() {
        val c = controller ?: return
        board.checkSquare = if (c.gameOver) -1 else if (c.inCheck()) {
            if (gameType == 0) c.chessPos.kingSq[c.currentTurn] else c.xqPos.findKing(c.currentTurn)
        } else -1
        board.invalidate()
    }

    private fun syncAfterReset() {
        val c = controller ?: return
        val last = c.moves.lastOrNull()
        if (last != null) {
            board.lastMoveFrom = c.fromOf(last); board.lastMoveTo = c.toOf(last)
        } else { board.lastMoveFrom = -1; board.lastMoveTo = -1 }
        updateCheckMark()
        refreshBars(); updateStatus(); updateMoveList()
    }

    private fun bumpActive() {
        val c = controller ?: return
        bottomBar.active = c.playerTurn && !c.gameOver
        topBar.active = !c.playerTurn && !c.gameOver
        bottomBar.bump(); topBar.bump()
    }

    private fun refreshBars() {
        val c = controller ?: return
        topBar.captured = capturedBy(1 - playerColor).toIntArray() // quân máy ăn
        bottomBar.captured = capturedBy(playerColor).toIntArray()
        bumpActive()
        topBar.bump(); bottomBar.bump()
    }

    /** Quân mà bên `color` đã ăn = quân của ĐỐI PHƯƠNG bị mất khỏi bàn */
    private fun capturedBy(color: Int): List<Int> {
        val c = controller ?: return emptyList()
        val enemy = 1 - color
        val out = ArrayList<Int>()
        val counts = HashMap<Int, Int>()
        if (gameType == 0) {
            for (sq in 0 until 64) {
                val pc = c.chessPos.b[sq]
                if (pc != 0 && C.colorOf(pc) == enemy) counts[pc] = (counts[pc] ?: 0) + 1
            }
            val types = intArrayOf(C.P, C.N, C.B, C.R, C.Q)
            val nums = intArrayOf(8, 2, 2, 2, 1)
            for (i in types.indices) {
                val code = if (enemy == C.WHITE) types[i] else (types[i] or 8)
                repeat(nums[i]) {
                    if ((counts[code] ?: 0) > 0) counts[code] = counts[code]!! - 1 else out.add(code)
                }
            }
        } else {
            for (sq in 0 until 90) {
                val pc = c.xqPos.b[sq]
                if (pc != 0 && XqC.colorOf(pc) == enemy) counts[pc] = (counts[pc] ?: 0) + 1
            }
            val types = intArrayOf(XqC.P, XqC.A, XqC.E, XqC.H, XqC.R, XqC.C)
            val nums = intArrayOf(5, 2, 2, 2, 2, 2)
            for (i in types.indices) {
                val code = if (enemy == XqC.RED) types[i] else (types[i] or 8)
                repeat(nums[i]) {
                    if ((counts[code] ?: 0) > 0) counts[code] = counts[code]!! - 1 else out.add(code)
                }
            }
        }
        return out
    }

    private fun updateStatus() {
        val c = controller ?: return
        statusText.text = when {
            c.gameOver -> "Kết thúc ván"
            c.thinking -> "Máy đang suy nghĩ…"
            c.inCheck() -> "Chiếu! Bạn cần thoát chiếu"
            c.playerTurn -> "Lượt của bạn"
            else -> "Tới lượt máy"
        }
    }

    private fun updateMoveList() {
        val c = controller ?: return
        val n = c.moves.size
        val tail = c.moves.takeLast(6).joinToString("  ") { c.moveName(it) }
        moveText.text = if (n == 0) "Chưa có nước đi nào" else "Nước $n:  $tail"
    }

    // ---------------- Overlay kết thúc ----------------
    private var endOverlay: View? = null

    private fun refreshEndOverlay(removeOnly: Boolean) {
        endOverlay?.let { root.removeView(it); endOverlay = null }
        if (!removeOnly) return
    }

    private fun showEndOverlay(playerWon: Boolean?, reason: String) {
        refreshEndOverlay(true)
        val dp = { v: Int -> Ui.dp(this, v) }
        val scrim = View(this)
        scrim.setBackgroundColor(0xB8000000.toInt())
        scrim.setOnClickListener { }

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER
        card.background = Ui.card(this, Ui.CARD_LIGHT, 24)
        card.setPadding(dp(24).toInt(), dp(28).toInt(), dp(24).toInt(), dp(24).toInt())

        val icon = Ui.text(this, when (playerWon) {
            true -> "🏆"; false -> "🤖"; null -> "🤝"
        }, 64, Ui.TEXT_MAIN)
        icon.gravity = Gravity.CENTER
        val title = Ui.text(this, when (playerWon) {
            true -> "Bạn thắng!"
            false -> "Máy thắng"
            null -> "Hòa"
        }, 28, if (playerWon == true) Ui.GOLD else Ui.TEXT_MAIN, true, serif = true)
        title.gravity = Gravity.CENTER
        val sub = Ui.text(this, reason, 14, Ui.TEXT_DIM)
        sub.gravity = Gravity.CENTER
        val st = Prefs.stats(gameType, difficulty)
        val stats = Ui.text(this, "Tỉ số mức ${Strength.diffName(difficulty)}:  Thắng ${st.first} • Hòa ${st.second} • Thua ${st.third}", 13, Ui.TEXT_DIM)
        stats.gravity = Gravity.CENTER

        card.addView(icon, LinearLayout.LayoutParams(-1, -2))
        card.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8).toInt() })
        card.addView(sub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })
        card.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14).toInt() })

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val again = Ui.goldButton(this, "Chơi lại")
        val home = Ui.ghostButton(this, "Trang chủ")
        row.addView(again, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(home, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10).toInt() })
        card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20).toInt() })

        val cardWrap = FrameLayout(this)
        cardWrap.setPadding(dp(24).toInt(), 0, dp(24).toInt(), 0)
        cardWrap.addView(card, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))

        val container = FrameLayout(this)
        container.addView(scrim, FrameLayout.LayoutParams(-1, -1))
        container.addView(cardWrap, FrameLayout.LayoutParams(-1, -1))

        root.addView(container, FrameLayout.LayoutParams(-1, -1))
        endOverlay = container
        board.locked = true

        card.scaleX = 0.7f; card.scaleY = 0.7f; card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260)
            .setInterpolator(OvershootInterpolator(1.3f)).start()

        again.setOnClickListener {
            board.locked = false
            refreshEndOverlay(true)
            newGame()
        }
        home.setOnClickListener { finish() }
    }

    // ---------------- Dialog đơn giản ----------------
    private fun showDialog(title: String, msg: String, positive: String, onOk: () -> Unit) {
        val d = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title).setMessage(msg)
            .setPositiveButton(positive) { _, _ -> onOk() }
            .setNegativeButton("Hủy", null)
            .create()
        d.show()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        try {
            d.window?.decorView?.background = Ui.card(this, Ui.CARD_LIGHT, 20)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        main.removeCallbacksAndMessages(null)
    }
}
