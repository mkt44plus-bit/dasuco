package com.daisuco.co

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.daisuco.co.engine.chess.C
import com.daisuco.co.engine.xiangqi.XqC
import com.daisuco.co.adapt.Strength
import com.daisuco.co.ui.PieceArt
import com.daisuco.co.ui.SoundFx
import com.daisuco.co.ui.Ui
import com.daisuco.co.update.UpdateManager
import com.daisuco.co.util.Prefs

class HomeActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var updateBanner: LinearLayout
    private val main = Handler(Looper.getMainLooper())
    private var pendingUpdate: UpdateManager.Info? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundFx.enabled = Prefs.soundOn
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
        UpdateManager.resumePending(this)
        // Tự kiểm tra cập nhật (mở app, cách lần cuối > 12h)
        if (System.currentTimeMillis() - Prefs.lastUpdateCheck > 12 * 3600_000L) {
            Prefs.lastUpdateCheck = System.currentTimeMillis()
            checkUpdate(auto = true)
        }
    }

    // ---------------- UI ----------------
    private fun buildUi() {
        val dp = { v: Int -> Ui.dp(this, v) }
        root = FrameLayout(this)
        root.background = Ui.gradientBg()
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16).toInt(), 0, dp(16).toInt(), dp(24).toInt())
        scroll.addView(col, FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        // Logo
        val logo = LogoView(this)
        col.addView(logo, LinearLayout.LayoutParams(-1, dp(120).toInt()).apply { topMargin = dp(36).toInt() })

        // Banner cập nhật (ẩn mặc định)
        updateBanner = LinearLayout(this)
        updateBanner.orientation = LinearLayout.VERTICAL
        updateBanner.gravity = Gravity.CENTER
        updateBanner.background = Ui.card(this, 0xFF2A3A1E.toInt(), 14, Ui.GREEN, 1)
        updateBanner.setPadding(dp(14).toInt(), dp(10).toInt(), dp(14).toInt(), dp(10).toInt())
        updateBanner.visibility = View.GONE
        updateBanner.setOnClickListener {
            val info = pendingUpdate ?: return@setOnClickListener
            UpdateManager.confirmInstall(this, info)
        }
        val bannerText = Ui.text(this, "🎉 Có bản cập nhật mới! Chạm để nâng cấp", 13, Ui.GREEN, true)
        updateBanner.addView(bannerText)
        col.addView(updateBanner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10).toInt() })

        // Thẻ Cờ Vua
        col.addView(modeCard(
            0, "CỜ VUA", "Đấu trí với AI chuẩn quốc tế",
            C.K, C.bp(C.Q)
        ), LinearLayout.LayoutParams(-1, dp(132).toInt()).apply { topMargin = dp(16).toInt() })

        // Thẻ Cờ Tướng
        col.addView(modeCard(
            1, "CỜ TƯỚNG", "Pháo đầu, bình phong mã — AI thạo khai triển",
            XqC.rp(XqC.K), XqC.bp(XqC.K)
        ), LinearLayout.LayoutParams(-1, dp(132).toInt()).apply { topMargin = dp(14).toInt() })

        // Chân trang
        val foot = LinearLayout(this)
        foot.orientation = LinearLayout.HORIZONTAL
        foot.gravity = Gravity.CENTER_VERTICAL
        val settingsBtn = Ui.ghostButton(this, "⚙️ Cài đặt")
        settingsBtn.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        foot.addView(settingsBtn, LinearLayout.LayoutParams(0, -2, 1f))
        val ver = Ui.text(this, "v${BuildConfig.VERSION_NAME}", 12, Ui.TEXT_DIM)
        ver.gravity = Gravity.CENTER
        foot.addView(ver, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(foot, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20).toInt() })

        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
    }

    // ---------------- Thẻ chế độ ----------------
    private inner class PieceIcon(ctxC: android.content.Context, val piece: Int, val type: Int) :
        View(ctxC) {
        override fun onDraw(canvas: Canvas) {
            PieceArt.drawMini(canvas, width / 2f, height / 2f, width * 0.86f, type, piece)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun modeCard(type: Int, title: String, subtitle: String, icon1: Int, icon2: Int): View {
        val dp = { v: Int -> Ui.dp(this, v) }
        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(dp(16).toInt(), dp(12).toInt(), dp(16).toInt(), dp(12).toInt())
        val bg = Ui.card(this, Ui.CARD, 22, Ui.GOLD_DIM, 1)
        card.background = RippleDrawable(android.content.res.ColorStateList.valueOf(0x33EDC258), bg, null)
        card.isClickable = true
        card.isFocusable = true

        val icons = FrameLayout(this)
        val i1 = PieceIcon(this, icon1, type)
        val i2 = PieceIcon(this, icon2, type)
        icons.addView(i2, FrameLayout.LayoutParams(dp(64).toInt(), dp(64).toInt(), Gravity.CENTER).apply {
            marginStart = dp(18).toInt()
        })
        icons.addView(i1, FrameLayout.LayoutParams(dp(64).toInt(), dp(64).toInt(), Gravity.CENTER).apply {
            marginEnd = dp(18).toInt()
        })
        card.addView(icons, LinearLayout.LayoutParams(dp(100).toInt(), dp(84).toInt(), 0f))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val t = Ui.text(this, title, 24, Ui.TEXT_MAIN, true)
        val s = Ui.text(this, subtitle, 12, Ui.TEXT_DIM)
        val stats = Ui.text(this, "", 12, Ui.GOLD, true)
        stats.tag = "stats_$type"
        texts.addView(t); texts.addView(s, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2).toInt() })
        texts.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4).toInt() })
        card.addView(texts, LinearLayout.LayoutParams(-1, -2, 1f).apply { marginStart = dp(6).toInt() })

        card.setOnClickListener { SoundFx.play(SoundFx.SELECT); showSetupDialog(type, title) }
        return card
    }

    private fun refreshStats() {
        for (type in 0..1) {
            val v = root.findViewWithTag<View>("stats_$type") as? TextView ?: continue
            val st = Prefs.statsAll(type)
            v.text = "Thắng ${st.first}  •  Hòa ${st.second}  •  Thua ${st.third}"
        }
    }

    // ---------------- Dialog thiết lập ván ----------------
    private fun showSetupDialog(gameType: Int, title: String) {
        val dp = { v: Int -> Ui.dp(this, v) }
        var selectedDiff = 2
        var selectedSide = 0

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(22).toInt(), dp(18).toInt(), dp(22).toInt(), dp(18).toInt())

        val head = Ui.text(this, title, 22, Ui.GOLD, true)
        box.addView(head)

        box.addView(Ui.text(this, "TRÌNH ĐỘ MÁY", 12, Ui.TEXT_DIM, true),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14).toInt() })

        val chipRows = arrayOf(LinearLayout(this), LinearLayout(this))
        val chips = arrayOfNulls<Button>(6)
        for (i in 0 until 6) {
            val b = Button(this, null, 0)
            b.text = Strength.diffName(i)
            b.textSize = 12f
            b.setAllCaps(false)
            b.typeface = Typeface.DEFAULT_BOLD
            b.setPadding(dp(8).toInt(), dp(10).toInt(), dp(8).toInt(), dp(10).toInt())
            b.setOnClickListener {
                selectedDiff = i
                SoundFx.play(SoundFx.SELECT)
                for (j in 0 until 6) chips[j]?.background = chipBg(j == selectedDiff)
            }
            chips[i] = b
            chipRows[i / 3].addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6).toInt() })
        }
        for (j in 0 until 6) chips[j]?.background = chipBg(j == selectedDiff)
        box.addView(chipRows[0], LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })
        box.addView(chipRows[1], LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })

        box.addView(Ui.text(this, "BẠN CẦM QUÂN", 12, Ui.TEXT_DIM, true),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14).toInt() })
        val sideRow = LinearLayout(this)
        val sideButtons = arrayOfNulls<Button>(2)
        val sideNames = if (gameType == 0) arrayOf("⚪ Trắng (đi trước)", "⚫ Đen") else arrayOf("🔴 Đỏ (đi trước)", "⚫ Đen")
        for (i in 0..1) {
            val b = Button(this, null, 0)
            b.text = sideNames[i]
            b.textSize = 13f
            b.setAllCaps(false)
            b.typeface = Typeface.DEFAULT_BOLD
            b.setPadding(dp(8).toInt(), dp(10).toInt(), dp(8).toInt(), dp(10).toInt())
            b.setOnClickListener {
                selectedSide = i
                for (j in 0..1) sideButtons[j]?.background = chipBg(j == selectedSide)
            }
            sideButtons[i] = b
            sideRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6).toInt() })
        }
        sideButtons[0]?.background = chipBg(true)
        sideButtons[1]?.background = chipBg(false)
        box.addView(sideRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })

        val start = Ui.goldButton(this, "⚔️  BẮT ĐẦU")
        box.addView(start, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18).toInt() })

        val d = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar).create()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.decorView?.background = Ui.card(this, Ui.CARD_LIGHT, 22)
        d.setView(box)
        d.show()
        start.setOnClickListener {
            d.dismiss()
            val it = Intent(this, GameActivity::class.java)
                .putExtra("game", gameType)
                .putExtra("diff", selectedDiff)
                .putExtra("color", selectedSide)
            startActivity(it)
        }
    }

    private fun chipBg(selected: Boolean): android.graphics.drawable.GradientDrawable {
        val g = android.graphics.drawable.GradientDrawable()
        g.cornerRadius = Ui.dp(this, 12)
        if (selected) {
            g.setColor(Ui.GOLD)
            g.setStroke(0, 0)
        } else {
            g.setColor(0x22FFFFFF)
            g.setStroke(Ui.dp(this, 1).toInt(), 0x33FFFFFF)
        }
        return g
    }

    // ---------------- Cập nhật ----------------
    private fun checkUpdate(auto: Boolean) {
        UpdateManager.checkAsync(this) { info ->
            main.post {
                if (info != null) {
                    pendingUpdate = info
                    updateBanner.visibility = View.VISIBLE
                    updateBanner.getChildAt(0).let {
                        (it as TextView).text = "🎉 Có bản mới v${info.version}! Chạm để cập nhật"
                    }
                } else if (!auto) {
                    Toast.makeText(this, "Bạn đang dùng bản mới nhất ✅", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

/** Logo vẽ chữ gradient vàng */
class LogoView(ctx: android.content.Context) : View(ctx) {
    private val paint = android.text.TextPaint(PaintAnti()).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        color = Ui.GOLD
    }
    private val sub = android.text.TextPaint(PaintAnti()).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        color = Ui.TEXT_DIM
    }

    class PaintAnti : android.graphics.Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        paint.textSize = height * 0.42f
        sub.textSize = height * 0.15f
        val cy = height * 0.42f
        canvas.drawText("ĐẠI SƯ CỜ", width / 2f, cy, paint)
        canvas.drawText("Cờ Vua  •  Cờ Tướng  —  Đấu với AI", width / 2f, cy + height * 0.28f, sub)
        Ui.goldShader(this, paint)
    }
}
