package com.daisuco.co.ui

import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.TextView

/** Bảng màu & tiện dụng chung cho giao diện tối + vàng gold */
object Ui {
    const val BG_TOP = 0xFF0A0E1A.toInt()
    const val BG_BOTTOM = 0xFF151D36.toInt()
    const val CARD = 0xFF18213B.toInt()
    const val CARD_LIGHT = 0xFF223054.toInt()
    const val GOLD = 0xFFEDC258.toInt()
    const val GOLD_DIM = 0xFF9A8340.toInt()
    const val TEXT_MAIN = 0xFFF2EEE2.toInt()
    const val TEXT_DIM = 0xFF9AA3BD.toInt()
    const val DANGER = 0xFFE5534B.toInt()
    const val GREEN = 0xFF4CAF7D.toInt()

    // Bàn cờ vua
    const val SQ_LIGHT = 0xFFEAD3A8.toInt()
    const val SQ_DARK = 0xFFA87E56.toInt()
    const val SQ_FRAME = 0xFF6E5133.toInt()

    // Bàn cờ tướng
    const val XQ_WOOD = 0xFFE9C99A.toInt()
    const val XQ_LINE = 0xFF5A3A1F.toInt()

    fun dp(ctx: Context, v: Int): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics)

    fun gradientBg(top: Int = BG_TOP, bottom: Int = BG_BOTTOM): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))

    fun card(ctx: Context, color: Int = CARD, cornerDp: Int = 18, strokeColor: Int = 0x00000000, strokeDp: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(ctx, cornerDp)
        if (strokeDp > 0) { g.setStroke(dp(ctx, strokeDp).toInt(), strokeColor) }
        return g
    }

    fun text(ctx: Context, text: String, sizeSp: Int, color: Int, bold: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = text
        t.textSize = sizeSp.toFloat()
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    /** Nút chính kiểu pill gradient vàng */
    fun goldButton(ctx: Context, label: String): Button {
        val b = Button(ctx, null, 0)
        b.text = label
        b.textSize = 14f
        b.typeface = Typeface.DEFAULT_BOLD
        b.setTextColor(0xFF14100A.toInt())
        b.setAllCaps(false)
        val g = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFFF2D27A.toInt(), 0xFFD9A93F.toInt()))
        g.cornerRadius = dp(ctx, 14)
        b.background = g
        b.setPadding(dp(ctx, 16).toInt(), dp(ctx, 10).toInt(), dp(ctx, 16).toInt(), dp(ctx, 10).toInt())
        return b
    }

    /** Nút phụ viền mảnh */
    fun ghostButton(ctx: Context, label: String): Button {
        val b = Button(ctx, null, 0)
        b.text = label
        b.textSize = 13f
        b.typeface = Typeface.DEFAULT_BOLD
        b.setTextColor(TEXT_MAIN)
        b.setAllCaps(false)
        val g = GradientDrawable()
        g.setColor(0x22FFFFFF)
        g.cornerRadius = dp(ctx, 14)
        g.setStroke(dp(ctx, 1).toInt(), 0x33FFFFFF)
        b.background = g
        b.setPadding(dp(ctx, 12).toInt(), dp(ctx, 9).toInt(), dp(ctx, 12).toInt(), dp(ctx, 9).toInt())
        return b
    }

    fun goldShader(v: View, textPaint: android.text.TextPaint) {
        v.post {
            textPaint.shader = LinearGradient(
                0f, 0f, 0f, v.height.toFloat(),
                intArrayOf(0xFFF7E08C.toInt(), 0xFFEDC258.toInt(), 0xFFC79A38.toInt()),
                null, Shader.TileMode.CLAMP
            )
            v.invalidate()
        }
    }
}

/** Ngắt dòng thông minh cho TextView trong code */
fun TextView.setPaddingDp(ctx: Context, l: Int, t: Int, r: Int, b: Int) {
    setPadding(Ui.dp(ctx, l).toInt(), Ui.dp(ctx, t).toInt(), Ui.dp(ctx, r).toInt(), Ui.dp(ctx, b).toInt())
}
