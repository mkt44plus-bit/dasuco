package com.daisuco.co

import android.app.Activity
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
import com.daisuco.co.adapt.Strength
import com.daisuco.co.engine.banqi.BanqiC
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.game.BanqiController
import com.daisuco.co.ui.BanqiBoardView
import com.daisuco.co.ui.PlayerBarView
import com.daisuco.co.ui.SoundFx
import com.daisuco.co.ui.Ui
import com.daisuco.co.util.Prefs

/** Màn chơi CỜ ÚP (bàn 9×10, quân xáo ngẫu nhiên, đi mù mở mặt — đấu với máy) */
class BanqiGameActivity : Activity(), BanqiController.Listener {

    private var difficulty = 0
    private var playerColor = 0

    private lateinit var root: FrameLayout
    private lateinit var board: BanqiBoardView
    private lateinit var topBar: PlayerBarView
    private lateinit var bottomBar: PlayerBarView
    private lateinit var statusText: TextView
    private lateinit var btnNew: Button
    private lateinit var btnUndo: Button
    private lateinit var btnResign: Button

    private var controller: BanqiController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        difficulty = intent.getIntExtra("diff", 0)
        // Random bên đi trước mỗi trận
        playerColor = intent.getIntExtra("color", (0..1).random())
        SoundFx.enabled = Prefs.soundOn
        buildUi()
        newGame()
    }

    private fun buildUi() {
        val dp = { v: Int -> Ui.dp(this, v) }
        root = FrameLayout(this)
        root.background = Ui.gradientBg()
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(10).toInt(), dp(8).toInt(), dp(10).toInt(), dp(8).toInt())
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        // Máy (đối thủ)
        topBar = PlayerBarView(this)
        topBar.gameType = 1 // vẽ icon kiểu quân cờ tướng
        col.addView(topBar, LinearLayout.LayoutParams(-1, dp(56).toInt()))

        // Bàn cờ úp
        val holder = FrameLayout(this)
        holder.setPadding(dp(4).toInt(), dp(6).toInt(), dp(4).toInt(), dp(6).toInt())
        board = BanqiBoardView(this)
        holder.addView(board, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        col.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))

        // Trạng thái
        statusText = Ui.text(this, "", 15, Ui.GOLD, true, serif = true)
        statusText.gravity = Gravity.CENTER
        col.addView(statusText, LinearLayout.LayoutParams(-1, -2))

        // Người chơi
        bottomBar = PlayerBarView(this)
        bottomBar.gameType = 1
        col.addView(bottomBar, LinearLayout.LayoutParams(-1, dp(56).toInt()).apply { topMargin = dp(6).toInt() })

        // Nút
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        btnNew = Ui.ghostButton(this, "Ván mới")
        btnUndo = Ui.ghostButton(this, "Đi lại")
        btnResign = Ui.ghostButton(this, "Đầu hàng")
        for (b in arrayOf(btnNew, btnUndo, btnResign)) {
            b.textSize = 12.5f
            b.setMinWidth(0); b.setMinimumWidth(0)
            b.includeFontPadding = false
            b.setPadding(0, dp(10).toInt(), 0, dp(10).toInt())
            b.gravity = Gravity.CENTER
            row.addView(b, LinearLayout.LayoutParams(0, dp(42).toInt(), 1f).apply { marginEnd = dp(7).toInt() })
        }
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8).toInt() })

        setContentView(root)
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }

        btnNew.setOnClickListener {
            android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Ván mới?").setMessage("Bỏ ván hiện tại?")
                .setPositiveButton("Bắt đầu") { _, _ -> newGame() }
                .setNegativeButton("Hủy", null).show()
        }
        btnUndo.setOnClickListener {
            if (controller?.undo() == true) {
                board.resetDisplay(); refreshBars(); updateStatus()
            } else Toast.makeText(this, "Không thể đi lại bây giờ", Toast.LENGTH_SHORT).show()
        }
        btnResign.setOnClickListener {
            android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Đầu hàng?").setMessage("Máy sẽ thắng ván này.")
                .setPositiveButton("Đầu hàng") { _, _ -> controller?.resign() }
                .setNegativeButton("Hủy", null).show()
        }
    }

    private fun newGame() {
        controller = BanqiController(playerColor, difficulty, this)
        board.adapter = object : com.daisuco.co.ui.BoardView.Adapter, BanqiBoardView.BanqiTap {
            override fun isPlayerTurn() = controller?.playerTurn ?: false
            override fun pieceAt(sq: Int) = controller?.pieceAt(sq) ?: 0
            override fun legalFrom(sq: Int) = controller?.legalFrom(sq) ?: emptyList()
            override fun tryMove(from: Int, to: Int) = controller?.tryMove(from, to) ?: false
            override fun playerColor() = playerColor
            override fun tryFlipTap(sq: Int) = controller?.tryFlip(sq) ?: false
            override fun pendingSq() = controller?.pendingSq() ?: -1
        }
        board.flipped = playerColor == 1
        board.resetDisplay()
        topBar.name = "${Strength.diffName(difficulty)}"
        topBar.sideText = if (playerColor == 0) "Quân Đen" else "Quân Đỏ"
        topBar.avatarPiece = if (playerColor == 0) XqC.bp(XqC.K) else XqC.rp(XqC.K)
        bottomBar.name = "Bạn"
        bottomBar.sideText = if (playerColor == 0) "Quân Đỏ" else "Quân Đen"
        bottomBar.avatarPiece = if (playerColor == 0) XqC.rp(XqC.K) else XqC.bp(XqC.K)
        refreshBars(); updateStatus()

        if (playerColor == 1) main.post { controller?.kickAiIfOpponentTurn() }
    }

    private val main = Handler(Looper.getMainLooper())

    // ---------------- Listener ----------------
    override fun onPositionChanged() { runOnUiThread { refreshBars(); updateStatus() } }

    override fun onActionApplied(from: Int, to: Int, flip: Boolean, captured: Int, byPlayer: Boolean) {
        runOnUiThread {
            SoundFx.play(when {
                captured != 0 -> SoundFx.CAPTURE
                flip -> SoundFx.SELECT
                else -> SoundFx.MOVE
            })
            board.animateMove(controller?.pieceAt(to) ?: return@runOnUiThread, from, to, captured != 0)
            if (flip && byPlayer) {
                // Người vừa lật: chọn sẵn quân vừa lật, hiện luôn các ô đi được
                board.selectPending(controller?.pendingSq() ?: -1)
            } else {
                board.selectPending(-1) // nước máy / nước thường: dọn selection cũ
            }
            refreshBars(); updateStatus()
            bumpActive()
        }
    }

    override fun onGameEnd(playerWon: Boolean?, reason: String) {
        runOnUiThread {
            SoundFx.play(if (playerWon == true) SoundFx.WIN else if (playerWon == false) SoundFx.LOSE else SoundFx.SELECT)
            updateStatus()
            showEndOverlay(playerWon, reason)
        }
    }

    override fun onAiThinking(t: Boolean) {
        runOnUiThread { topBar.isThinking = t; topBar.bump(); btnUndo.isEnabled = !t; updateStatus() }
    }

    // ---------------- Trợ giúp ----------------
    private fun updateStatus() {
        val c = controller ?: return
        statusText.text = when {
            c.gameOver -> "Kết thúc ván"
            c.thinking -> ""
            c.playerTurn -> ""
            else -> "Tới lượt máy"
        }
    }

    private fun bumpActive() {
        val c = controller ?: return
        bottomBar.active = c.playerTurn && !c.gameOver
        topBar.active = !c.playerTurn && !c.gameOver
        bottomBar.bump(); topBar.bump()
    }

    private fun refreshBars() {
        val c = controller ?: return
        topBar.captured = c.capturedByAi().toIntArray()
        bottomBar.captured = c.capturedByPlayer().toIntArray()
        bumpActive()
        topBar.bump(); bottomBar.bump()
    }

    // ---------------- Overlay kết thúc ----------------
    private var endOverlay: View? = null

    private fun showEndOverlay(playerWon: Boolean?, reason: String) {
        endOverlay?.let { root.removeView(it) }
        val dp = { v: Int -> Ui.dp(this, v) }
        val scrim = View(this).apply { setBackgroundColor(0xB8000000.toInt()) }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = Ui.card(this@BanqiGameActivity, Ui.CARD_LIGHT, 24)
            setPadding(dp(24).toInt(), dp(28).toInt(), dp(24).toInt(), dp(24).toInt())
        }
        val icon = Ui.text(this, when (playerWon) { true -> "🏆"; false -> "🤖"; null -> "🤝" }, 64, Ui.TEXT_MAIN)
        icon.gravity = Gravity.CENTER
        val title = Ui.text(this, when (playerWon) {
            true -> "Bạn thắng!"; false -> "Máy thắng"; null -> "Hòa"
        }, 28, if (playerWon == true) Ui.GOLD else Ui.TEXT_MAIN, true, serif = true)
        title.gravity = Gravity.CENTER
        val sub = Ui.text(this, reason, 14, Ui.TEXT_DIM); sub.gravity = Gravity.CENTER
        val st = Prefs.stats(2, difficulty)
        val stats = Ui.text(this,
            "Cờ úp ${Strength.diffName(difficulty)}: Thắng ${st.first} • Hòa ${st.second} • Thua ${st.third}",
            13, Ui.TEXT_DIM)
        stats.gravity = Gravity.CENTER
        card.addView(icon); card.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8).toInt() })
        card.addView(sub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })
        card.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14).toInt() })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val again = Ui.goldButton(this, "Chơi lại"); val home = Ui.ghostButton(this, "Trang chủ")
        row.addView(again, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(home, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10).toInt() })
        card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20).toInt() })

        val wrap = FrameLayout(this).apply { setPadding(dp(24).toInt(), 0, dp(24).toInt(), 0) }
        wrap.addView(card, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        val container = FrameLayout(this)
        container.addView(scrim, FrameLayout.LayoutParams(-1, -1))
        container.addView(wrap, FrameLayout.LayoutParams(-1, -1))
        root.addView(container, FrameLayout.LayoutParams(-1, -1))
        endOverlay = container
        board.locked = true
        card.scaleX = 0.7f; card.scaleY = 0.7f; card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260)
            .setInterpolator(OvershootInterpolator(1.3f)).start()
        again.setOnClickListener { board.locked = false; endOverlay?.let { root.removeView(it) }; endOverlay = null; newGame() }
        home.setOnClickListener { finish() }
    }

    override fun onDestroy() { super.onDestroy(); main.removeCallbacksAndMessages(null) }
}
