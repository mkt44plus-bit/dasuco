package com.daisuco.co

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.daisuco.co.ui.SoundFx
import com.daisuco.co.ui.Ui
import com.daisuco.co.update.UpdateManager
import com.daisuco.co.util.Prefs

class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val dp = { v: Int -> Ui.dp(this, v) }
        val scroll = ScrollView(this)
        scroll.background = Ui.gradientBg()
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16).toInt(), dp(30).toInt(), dp(16).toInt(), dp(30).toInt())
        scroll.addView(col, LinearLayout.LayoutParams(-1, -2))

        val title = Ui.text(this, "Cài đặt", 26, Ui.GOLD, true)
        col.addView(title)

        // ---- Âm thanh ----
        val soundRow = rowContainer()
        val soundLabel = Ui.text(this, "🔊 Hiệu ứng âm thanh", 16, Ui.TEXT_MAIN)
        val sw = Switch(this)
        sw.isChecked = Prefs.soundOn
        sw.setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
            Prefs.soundOn = checked
            SoundFx.enabled = checked
            if (checked) SoundFx.play(SoundFx.SELECT)
        }
        soundRow.addView(soundLabel, LinearLayout.LayoutParams(0, -2, 1f))
        soundRow.addView(sw, LinearLayout.LayoutParams(-2, -2))
        col.addView(soundRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16).toInt() })

        // ---- Sách khai triển ----
        col.addView(sectionTitle("SÁCH KHAI TRIỂN (10–20 NƯỚC ĐỀ TÍNH)"), rowLp(dp))
        col.addView(actionRow("📘 Sách có sẵn — Cờ Vua", "21 thế khai triển kinh điển") {
            showBookInfo(0)
        }, rowLp(dp))
        col.addView(actionRow("📕 Sách có sẵn — Cờ Tướng", "Pháo đầu, bình phong mã, tiên chỉ cục…") {
            showBookInfo(1)
        }, rowLp(dp))
        col.addView(actionRow("✏️ Thêm thế tùy chỉnh — Cờ Vua", "Ví dụ: e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 e1g1 d7d6 c2c3 e8g8 h2h3 c5a7") {
            addCustomLine(0)
        }, rowLp(dp))
        col.addView(actionRow("✏️ Thêm thế tùy chỉnh — Cờ Tướng", "Ví dụ: h3e3 b10c8 h1g3 h10g8 a1a2 a10a9 b1c3 a9d9") {
            addCustomLine(1)
        }, rowLp(dp))
        col.addView(actionRow("🗑️ Xóa thế tùy chỉnh", "Xóa toàn bộ thế bạn đã thêm") {
            Prefs.setCustomLines(0, emptyList()); Prefs.setCustomLines(1, emptyList())
            Toast.makeText(this, "Đã xóa hết thế tùy chỉnh", Toast.LENGTH_SHORT).show()
        }, rowLp(dp))

        // ---- Thống kê ----
        col.addView(sectionTitle("THỐNG KÊ & ĐỘ KHÁNG THÍCH NGHI"), rowLp(dp))
        val statsText = TextView(this)
        statsText.tag = "stats"
        statsText.textSize = 13f
        statsText.setTextColor(Ui.TEXT_DIM)
        refreshStats(statsText)
        col.addView(card(statsText), rowLp(dp))
        col.addView(actionRow("🔄 Xóa toàn bộ thống kê", "Máy sẽ quay về sức mạnh cơ bản") {
            Prefs.resetStats(); refreshStats(statsText)
            Toast.makeText(this, "Đã reset thống kê & độ thích nghi", Toast.LENGTH_SHORT).show()
        }, rowLp(dp))

        // ---- Cập nhật ----
        col.addView(sectionTitle("ỨNG DỤNG"), rowLp(dp))
        col.addView(actionRow("⬇️ Kiểm tra cập nhật", "Tải bản mới trực tiếp từ GitHub") {
            Toast.makeText(this, "Đang kiểm tra…", Toast.LENGTH_SHORT).show()
            UpdateManager.checkAsync(this) { info ->
                runOnUiThread {
                    if (info == null) {
                        Toast.makeText(this, "Bạn đang dùng bản mới nhất ✅", Toast.LENGTH_SHORT).show()
                    } else {
                        UpdateManager.confirmInstall(this, info)
                    }
                }
            }
        }, rowLp(dp))
        col.addView(card(Ui.text(this,
            "Đại Sư Cờ v${BuildConfig.VERSION_NAME}\nAI: alpha-beta + sách khai triển thích nghi.\nCập nhật qua GitHub Releases.", 12, Ui.TEXT_DIM)),
            rowLp(dp))

        // Nút về trang chủ
        val back = Ui.goldButton(this, "←  Trang chủ")
        back.setOnClickListener { finish() }
        col.addView(back, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20).toInt() })

        setContentView(scroll)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
    }

    private fun rowLp(dp: (Int) -> Float) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10).toInt() }

    private fun rowContainer(): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.background = Ui.card(this, Ui.CARD, 16)
        r.setPadding(Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt(), Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt())
        return r
    }

    private fun card(v: View): View {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = Ui.card(this, Ui.CARD, 16)
        c.setPadding(Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt(), Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt())
        c.addView(v)
        return c
    }

    private fun sectionTitle(t: String): TextView {
        val v = Ui.text(this, t, 12, Ui.GOLD_DIM, true)
        v.setPadding(0, Ui.dp(this, 18).toInt(), 0, 0)
        return v
    }

    @SuppressLint("SetTextI18n")
    private fun refreshStats(tv: TextView) {
        val sb = StringBuilder()
        val names = arrayOf("Cờ Vua", "Cờ Tướng")
        for (g in 0..1) {
            sb.append("♟ ").append(names[g]).append(":\n")
            for (d in 0 until 6) {
                val st = Prefs.stats(g, d)
                val bias = Prefs.bias(g, d)
                sb.append("   • ").append(com.daisuco.co.adapt.Strength.diffName(d))
                    .append(": ${st.first}T-${st.second}H-${st.third}B")
                    .append(if (bias >= 0.05f) "  (máy +${"%.1f".format(bias)})" else if (bias <= -0.05f) "  (máy ${"%.1f".format(bias)})" else "")
                    .append("\n")
            }
        }
        tv.text = sb.toString()
    }

    private fun actionRow(title: String, subtitle: String, onClick: () -> Unit): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.VERTICAL
        r.background = Ui.card(this, Ui.CARD, 16)
        r.setPadding(Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt(), Ui.dp(this, 16).toInt(), Ui.dp(this, 12).toInt())
        r.isClickable = true
        r.isFocusable = true
        r.foreground = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x33EDC258),
            null, null
        )
        r.addView(Ui.text(this, title, 15, Ui.TEXT_MAIN, true))
        val s = Ui.text(this, subtitle, 11, Ui.TEXT_DIM)
        s.maxLines = 2
        r.addView(s, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@SettingsActivity, 2).toInt() })
        r.setOnClickListener { SoundFx.play(SoundFx.SELECT); onClick() }
        return r
    }

    private fun showBookInfo(gameType: Int) {
        val names = if (gameType == 0) {
            com.daisuco.co.engine.chess.Book.builtinLines().mapIndexed { i, l -> "${i + 1}. $l" }
        } else {
            listOf(
                "Pháo đầu vs Bình phong mã (2 biến)",
                "Pháo đầu vs Ún cung mã",
                "Pháo đầu vs Phản cung mã",
                "Tiên chỉ cục vs Hoàn yên mã",
                "Phi tướng cục",
                "Thủy lục pháo"
            )
        }
        val tv = TextView(this)
        tv.text = names.joinToString("\n")
        tv.textSize = 11f
        tv.setTextColor(Ui.TEXT_DIM)
        tv.typeface = Typeface.MONOSPACE
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 20).toInt(), Ui.dp(this, 16).toInt(), Ui.dp(this, 20).toInt(), Ui.dp(this, 16).toInt())
        box.addView(Ui.text(this, if (gameType == 0) "Sách Cờ Vua có sẵn" else "Sách Cờ Tướng có sẵn", 18, Ui.GOLD, true))
        val scroll = ScrollView(this)
        scroll.addView(tv)
        box.addView(scroll, LinearLayout.LayoutParams(-1, Ui.dp(this, 300).toInt()).apply {
            topMargin = Ui.dp(this@SettingsActivity, 10).toInt()
        })
        val d = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar).create()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.decorView?.background = Ui.card(this, Ui.CARD_LIGHT, 22)
        d.setView(box)
        d.show()
    }

    private fun addCustomLine(gameType: Int) {
        val input = EditText(this)
        input.hint = "Nhập các nước cách nhau bởi dấu cách"
        input.textSize = 13f
        input.setTextColor(Ui.TEXT_MAIN)
        input.setSingleLine(false)
        input.minLines = 2
        val existing = Prefs.customLines(gameType)
        if (existing.isNotEmpty()) input.setText(existing.joinToString("\n"))

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 20).toInt(), Ui.dp(this, 16).toInt(), Ui.dp(this, 20).toInt(), Ui.dp(this, 8).toInt())
        box.addView(Ui.text(this, if (gameType == 0) "Thế tùy chỉnh Cờ Vua" else "Thế tùy chỉnh Cờ Tướng", 18, Ui.GOLD, true))
        box.addView(Ui.text(this, "Mỗi dòng = 1 thế mở (máy sẽ đi theo thế này khi đối thủ theo đúng chuỗi nước).\nCờ vua: e2e4 e7e5… | Cờ tướng: h3e3 b10c8… (cột a–i, hàng 1–10)", 11, Ui.TEXT_DIM),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@SettingsActivity, 6).toInt() })
        box.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@SettingsActivity, 10).toInt() })

        val d = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar).create()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.decorView?.background = Ui.card(this, Ui.CARD_LIGHT, 22)
        d.setView(box)
        d.setButton(android.app.AlertDialog.BUTTON_POSITIVE, "Lưu") { _, _ ->
            val lines = input.text.toString().split("\n").map { it.trim() }.filter { it.isNotBlank() }
            Prefs.setCustomLines(gameType, lines)
            Toast.makeText(this, "Đã lưu ${lines.size} thế tùy chỉnh", Toast.LENGTH_SHORT).show()
        }
        d.setButton(android.app.AlertDialog.BUTTON_NEGATIVE, "Đóng") { _, _ -> d.dismiss() }
        d.show()
    }
}
