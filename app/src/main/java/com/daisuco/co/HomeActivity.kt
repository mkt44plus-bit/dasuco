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
import com.daisuco.co.adapt.Learning
import com.daisuco.co.adapt.Strength
import com.daisuco.co.ui.OrnamentView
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
        col.setPadding(dp(18).toInt(), 0, dp(18).toInt(), dp(24).toInt())
        scroll.addView(col, FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        // Logo kiểu hội quán
        col.addView(logoBlock(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(30).toInt() })

        // Banner cập nhật (ẩn mặc định)
        updateBanner = LinearLayout(this)
        updateBanner.orientation = LinearLayout.VERTICAL
        updateBanner.gravity = Gravity.CENTER
        updateBanner.background = Ui.card(this, 0xFF3A2E18.toInt(), 12, Ui.GREEN, 1)
        updateBanner.setPadding(dp(14).toInt(), dp(10).toInt(), dp(14).toInt(), dp(10).toInt())
        updateBanner.visibility = View.GONE
        updateBanner.setOnClickListener {
            val info = pendingUpdate ?: return@setOnClickListener
            UpdateManager.confirmInstall(this, info)
        }
        val bannerText = Ui.text(this, "🎉 Có bản cập nhật mới! Chạm để nâng cấp", 13, Ui.TEXT_MAIN, true)
        updateBanner.addView(bannerText)
        col.addView(updateBanner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12).toInt() })

        // Hai thẻ trò chơi
        col.addView(modeCard(
            0, "CỜ  VUA", "Đấu trí với AI chuẩn quốc tế",
            C.K, C.bp(C.Q)
        ), LinearLayout.LayoutParams(-1, dp(138).toInt()).apply { topMargin = dp(18).toInt() })

        col.addView(modeCard(
            1, "CỜ  TƯỚNG", "Pháo đầu, bình phong mã — AI thạo khai triển",
            XqC.rp(XqC.K), XqC.bp(XqC.K)
        ), LinearLayout.LayoutParams(-1, dp(138).toInt()).apply { topMargin = dp(16).toInt() })

        // Dòng trạng thái kho học
        val learn = Ui.text(this, learnText(), 12, Ui.GOLD_DIM, serif = true)
        learn.gravity = Gravity.CENTER
        learn.tag = "learnline"
        col.addView(learn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16).toInt() })

        // Chân trang
        val foot = LinearLayout(this)
        foot.orientation = LinearLayout.HORIZONTAL
        foot.gravity = Gravity.CENTER_VERTICAL
        val settingsBtn = Ui.ghostButton(this, "⚙  Cài đặt")
        settingsBtn.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        foot.addView(settingsBtn, LinearLayout.LayoutParams(0, -2, 1f))
        val ver = Ui.text(this, "v${BuildConfig.VERSION_NAME}", 12, Ui.TEXT_DIM, serif = true)
        ver.gravity = Gravity.CENTER
        foot.addView(ver, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(foot, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18).toInt() })

        setContentView(root)
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
    }

    private fun learnText(): String {
        val n = Learning.count(0) + Learning.count(1)
        return if (n > 0) "— 🧠 Kho thế áp đảo: AI đã tự học $n thế, không thể xoá —"
        else "— 🧠 AI tự học thế cờ mới sau mỗi ván đấu —"
    }

    // ---------------- Khối logo ----------------
    private fun logoBlock(): View {
        val dp = { v: Int -> Ui.dp(this, v) }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.background = Ui.card(this, 0x18000000, 20, Ui.WOOD_STROKE, 1)
        box.setPadding(dp(12).toInt(), dp(16).toInt(), dp(12).toInt(), dp(12).toInt())
        val logo = LogoView(this)
        box.addView(logo, LinearLayout.LayoutParams(-1, dp(86).toInt()))
        box.addView(OrnamentView(this), LinearLayout.LayoutParams(-1, dp(16).toInt()))
        val sub = Ui.text(this, "H  Ộ  I      Q  U  Â  N      C  Ờ      X  Ư  A", 11, Ui.GOLD_DIM, serif = true)
        sub.gravity = Gravity.CENTER
        box.addView(sub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4).toInt() })
        return box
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
        // Khung gỗ đậm + lõi giấy dó = thẻ hai lớp sang trọng
        val outer = FrameLayout(this)
        outer.background = Ui.card(this, Ui.CARD, 20, Ui.WOOD_STROKE, 2)
        outer.clipToPadding = true

        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.HORIZONTAL
        inner.gravity = Gravity.CENTER_VERTICAL
        inner.setPadding(dp(10).toInt(), dp(10).toInt(), dp(10).toInt(), dp(10).toInt())
        val innerBg = Ui.parchmentCard(this, 15)
        inner.background = innerBg

        val icons = FrameLayout(this)
        val i1 = PieceIcon(this, icon1, type)
        val i2 = PieceIcon(this, icon2, type)
        icons.addView(i2, FrameLayout.LayoutParams(dp(62).toInt(), dp(62).toInt(), Gravity.CENTER).apply {
            marginStart = dp(16).toInt()
        })
        icons.addView(i1, FrameLayout.LayoutParams(dp(62).toInt(), dp(62).toInt(), Gravity.CENTER).apply {
            marginEnd = dp(16).toInt()
        })
        inner.addView(icons, LinearLayout.LayoutParams(dp(96).toInt(), dp(80).toInt(), 0f))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val t = Ui.text(this, title, 23, Ui.INK, true, serif = true)
        val s = Ui.text(this, subtitle, 12, Ui.INK_SOFT)
        val stats = Ui.text(this, "", 12, 0xFF8A6A28.toInt(), true, serif = true)
        stats.tag = "stats_$type"
        texts.addView(t)
        texts.addView(s, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2).toInt() })
        texts.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4).toInt() })
        inner.addView(texts, LinearLayout.LayoutParams(-1, -2, 1f).apply { marginStart = dp(4).toInt() })

        outer.addView(inner, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER).apply {
            marginStart = dp(4).toInt(); marginEnd = dp(4).toInt()
            topMargin = dp(4).toInt(); bottomMargin = dp(4).toInt()
        })

        val ripple = RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x33664411), null, null
        )
        outer.foreground = ripple
        outer.isClickable = true
        outer.isFocusable = true
        outer.setOnClickListener { SoundFx.play(SoundFx.SELECT); showSetupDialog(type, title) }
        return outer
    }

    private fun refreshStats() {
        for (type in 0..1) {
            val v = root.findViewWithTag<View>("stats_$type") as? TextView ?: continue
            val st = Prefs.statsAll(type)
            v.text = "Thắng ${st.first}  •  Hòa ${st.second}  •  Thua ${st.third}"
        }
        val learn = root.findViewWithTag<View>("learnline") as? TextView
        learn?.text = learnText()
    }

    // ---------------- Dialog thiết lập ván (2 cấp độ) ----------------
    private fun showSetupDialog(gameType: Int, title: String) {
        val dp = { v: Int -> Ui.dp(this, v) }
        var selectedDiff = 0
        var selectedSide = 0

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(24).toInt(), dp(20).toInt(), dp(24).toInt(), dp(18).toInt())
        box.background = Ui.parchmentCard(this, 18)

        val head = Ui.text(this, title, 22, Ui.INK, true, serif = true)
        box.addView(head)
        val orn = OrnamentView(this)
        box.addView(orn, LinearLayout.LayoutParams(-1, dp(14).toInt()).apply { topMargin = dp(2).toInt() })

        box.addView(Ui.text(this, "TRÌNH ĐỘ  MÁY", 11, Ui.INK_SOFT, true),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10).toInt() })

        val chips = arrayOfNulls<Button>(2)
        val descs = arrayOf(
            "Máy nhẹ tay — bạn thắng ~50%",
            "Máy thật lực — bạn chỉ thắng ~10–15%"
        )
        for (i in 0..1) {
            val b = Button(this, null, 0)
            b.text = "${Strength.diffName(i)}   —   ${descs[i]}"
            b.textSize = 13f
            b.setAllCaps(false)
            b.typeface = Typeface.create(Ui.SERIF, Typeface.BOLD)
            b.setTextColor(Ui.INK)
            b.setPadding(dp(14).toInt(), dp(12).toInt(), dp(14).toInt(), dp(12).toInt())
            b.setOnClickListener {
                selectedDiff = i
                SoundFx.play(SoundFx.SELECT)
                for (j in 0..1) chips[j]?.background = chipBg(j == selectedDiff)
            }
            chips[i] = b
            box.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })
        }
        chips[0]?.background = chipBg(true)
        chips[1]?.background = chipBg(false)

        box.addView(Ui.text(this, "BẠN  CẦM  QUÂN", 11, Ui.INK_SOFT, true),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14).toInt() })
        val sideRow = LinearLayout(this)
        val sideButtons = arrayOfNulls<Button>(2)
        val sideNames = if (gameType == 0) arrayOf("⚪ Trắng (đi trước)", "⚫ Đen") else arrayOf("🔴 Đỏ (đi trước)", "⚫ Đen")
        for (i in 0..1) {
            val b = Button(this, null, 0)
            b.text = sideNames[i]
            b.textSize = 13f
            b.setAllCaps(false)
            b.typeface = Typeface.create(Ui.SERIF, Typeface.BOLD)
            b.setPadding(dp(8).toInt(), dp(10).toInt(), dp(8).toInt(), dp(10).toInt())
            b.setTextColor(Ui.INK)
            b.setOnClickListener {
                selectedSide = i
                for (j in 0..1) sideButtons[j]?.background = sideBg(j == selectedSide)
            }
            sideButtons[i] = b
            sideRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6).toInt() })
        }
        sideButtons[0]?.background = sideBg(true)
        sideButtons[1]?.background = sideBg(false)
        box.addView(sideRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6).toInt() })

        val start = Ui.goldButton(this, "⚔   BẮT   ĐẦU")
        box.addView(start, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18).toInt() })

        val d = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar).create()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.decorView?.background = Ui.parchmentCard(this, 20)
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
            g.setStroke(Ui.dp(this@HomeActivity, 2).toInt(), 0xFF8A6A28.toInt())
        } else {
            g.setColor(0x18E4D2A8)
            g.setStroke(Ui.dp(this@HomeActivity, 1).toInt(), 0xFFA67C3B.toInt())
        }
        return g
    }

    private fun sideBg(selected: Boolean): android.graphics.drawable.GradientDrawable = chipBg(selected)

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

/** Logo chữ gradient vàng cổ, kiểu chữ khắc gỗ */
class LogoView(ctx: android.content.Context) : View(ctx) {
    private val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        color = Ui.GOLD
    }
    private val sub = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        color = Ui.TEXT_DIM
    }

    override fun onDraw(canvas: Canvas) {
        paint.textSize = height * 0.52f
        sub.textSize = height * 0.18f
        val cy = height * 0.52f
        canvas.drawText("ĐẠI SƯ CỜ", width / 2f, cy, paint)
        canvas.drawText("Cờ Vua  •  Cờ Tướng  —  Đấu với AI", width / 2f, cy + height * 0.30f, sub)
        Ui.goldShader(this, paint)
    }
}
