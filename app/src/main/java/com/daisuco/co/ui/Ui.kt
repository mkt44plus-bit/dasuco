package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Bảng màu HOÀI CỔ + SANG TRỌNG: nền gỗ mahogany tối, thẻ giấy dó (parchment),
 * viền vàng cổ, chữ serif. Phong cách like hội quán cờ xưa.
 */
object Ui {
    // Nền
    const val BG_TOP = 0xFF241609.toInt()
    const val BG_BOTTOM = 0xFF100A04.toInt()

    // Panel gỗ tối
    const val CARD = 0xFF2E1E0F.toInt()
    const val CARD_LIGHT = 0xFF3B2814.toInt()
    const val WOOD_STROKE = 0xFF5A3E1F.toInt()

    // Giấy dó
    const val PARCHMENT = 0xFFF1E4C3.toInt()
    const val PARCHMENT_DEEP = 0xFFE4D2A8.toInt()
    const val PARCHMENT_STROKE = 0xFFA67C3B.toInt()

    // Mực & vàng cổ
    const val INK = 0xFF3B2A15.toInt()
    const val INK_SOFT = 0xFF7A5B33.toInt()
    const val GOLD = 0xFFD9A93F.toInt()
    const val GOLD_HI = 0xFFF0D48A.toInt()
    const val GOLD_DIM = 0xFF9A7A38.toInt()
    const val TEXT_MAIN = 0xFFF3E9CF.toInt()
    const val TEXT_DIM = 0xFFC4B18D.toInt()
    const val DANGER = 0xFFC9503F.toInt()
    const val GREEN = 0xFF6D9A5B.toInt()

    // Bàn cờ vua (gỗ hoài cổ đậm hơn)
    const val SQ_LIGHT = 0xFFE8CFA0.toInt()
    const val SQ_DARK = 0xFF9C7146.toInt()
    const val SQ_FRAME = 0xFF4A3016.toInt()

    // Bàn cờ tướng (giấy dó)
    const val XQ_WOOD = 0xFFE4C693.toInt()
    const val XQ_LINE = 0xFF513418.toInt()

    val SERIF: Typeface = Typeface.SERIF

    fun dp(ctx: Context, v: Int): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics)

    fun gradientBg(top: Int = BG_TOP, bottom: Int = BG_BOTTOM): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))

    fun card(ctx: Context, color: Int = CARD, cornerDp: Int = 14, strokeColor: Int = WOOD_STROKE, strokeDp: Int = 1): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(ctx, cornerDp)
        if (strokeDp > 0) g.setStroke(dp(ctx, strokeDp).toInt(), strokeColor)
        return g
    }

    /** Thẻ giấy dó viền kép: nền sáng + viền nâu + viền vàng mảnh (khắc gỗ) */
    fun parchmentCard(ctx: Context, cornerDp: Int = 16): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(PARCHMENT)
        g.cornerRadius = dp(ctx, cornerDp)
        g.setStroke(dp(ctx, 2).toInt(), PARCHMENT_STROKE)
        return g
    }

    fun text(ctx: Context, text: String, sizeSp: Int, color: Int, bold: Boolean = false, serif: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = text
        t.textSize = sizeSp.toFloat()
        t.setTextColor(color)
        if (bold) t.typeface = if (serif) Typeface.create(SERIF, Typeface.BOLD) else Typeface.DEFAULT_BOLD
        else if (serif) t.typeface = SERIF
        return t
    }

    /** Nút chính: vàng cổ gradient, chữ mực serif */
    fun goldButton(ctx: Context, label: String): Button {
        val b = Button(ctx, null, 0)
        b.text = label
        b.textSize = 15f
        b.typeface = Typeface.create(SERIF, Typeface.BOLD)
        b.setTextColor(0xFF2A1B0C.toInt())
        b.setAllCaps(false)
        val g = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(GOLD_HI, GOLD))
        g.cornerRadius = dp(ctx, 12)
        g.setStroke(dp(ctx, 1).toInt(), 0xFF8A6A28.toInt())
        b.background = g
        b.setPadding(dp(ctx, 16).toInt(), dp(ctx, 10).toInt(), dp(ctx, 16).toInt(), dp(ctx, 10).toInt())
        return b
    }

    /** Nút phụ: giấy dó mờ, viền vàng cổ */
    fun ghostButton(ctx: Context, label: String): Button {
        val b = Button(ctx, null, 0)
        b.text = label
        b.textSize = 13f
        b.typeface = Typeface.create(SERIF, Typeface.BOLD)
        b.setTextColor(TEXT_MAIN)
        b.setAllCaps(false)
        val g = GradientDrawable()
        g.setColor(0x2AF1E4C3)
        g.cornerRadius = dp(ctx, 12)
        g.setStroke(dp(ctx, 1).toInt(), 0x66B98F4A)
        b.background = g
        b.setPadding(dp(ctx, 12).toInt(), dp(ctx, 9).toInt(), dp(ctx, 12).toInt(), dp(ctx, 9).toInt())
        return b
    }

    fun goldShader(v: View, textPaint: android.text.TextPaint) {
        v.post {
            textPaint.shader = LinearGradient(
                0f, 0f, 0f, v.height.toFloat(),
                intArrayOf(GOLD_HI, GOLD, 0xFFA87C2E.toInt()),
                null, Shader.TileMode.CLAMP
            )
            v.invalidate()
        }
    }
}

/** Hoa văn hoài cổ: ─────◆───── */
class OrnamentView(ctx: Context) : View(ctx) {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.GOLD_DIM
        strokeWidth = 2f
    }
    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        val gap = Ui.dp(context, 10)
        val diamond = 7f
        val cx = width / 2f
        canvas.drawLine(0f, cy, cx - gap - diamond, cy, paint)
        canvas.drawLine(cx + gap + diamond, cy, width.toFloat(), cy, paint)
        val p = android.graphics.Path()
        p.moveTo(cx, cy - diamond); p.lineTo(cx + diamond, cy)
        p.lineTo(cx, cy + diamond); p.lineTo(cx - diamond, cy); p.close()
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Ui.GOLD }
        canvas.drawPath(p, fill)
    }
}

/** Ngắt dòng thông minh cho TextView trong code */
fun TextView.setPaddingDp(ctx: Context, l: Int, t: Int, r: Int, b: Int) {
    setPadding(Ui.dp(ctx, l).toInt(), Ui.dp(ctx, t).toInt(), Ui.dp(ctx, r).toInt(), Ui.dp(ctx, b).toInt())
}
