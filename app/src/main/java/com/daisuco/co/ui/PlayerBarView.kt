package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/** Thanh thông tin người chơi: avatar quân cờ, tên, quân bị ăn, chỉ báo đang nghĩ */
class PlayerBarView(ctx: Context) : View(ctx) {

    var name = ""
    var avatarPiece = 0
    var gameType = 0
    var captured = intArrayOf() // mã quân bị ăn (của ĐỐI PHƯƠNG — hiển thị ở đây)
    var isThinking = false
    var active = false
    var sideText = ""

    private val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        color = Ui.TEXT_MAIN
    }
    private val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.GOLD
    }
    private val thinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.GOLD
        textSize = 32f
    }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (active) 0xFF223054.toInt() else Ui.CARD
    }
    private var anim = 0f
    private var attached = false

    fun bump() {
        if (!attached) {
            attached = true
            postInvalidateOnAnimation()
            pulse()
        }
        invalidate()
    }

    private fun pulse() {
        postDelayed({
            anim = if (anim >= 2.9f) 0f else anim + 1f
            if (isThinking) invalidate()
            pulse()
        }, 260)
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat(); val w = width.toFloat()
        // Nền thẻ bo góc
        val r = Ui.dp(context, 14)
        canvas.drawRoundRect(0f, 0f, w, h, r, r, cardPaint)

        val avSize = h * 0.62f
        val avCx = Ui.dp(context, 30); val avCy = h / 2f
        if (avatarPiece != 0) {
            PieceArt.drawMini(canvas, avCx, avCy, avSize, gameType, avatarPiece)
        }
        val tx = Ui.dp(context, 58)
        namePaint.textSize = h * 0.30f
        canvas.drawText(name, tx, h * 0.44f, namePaint)
        sidePaint.textSize = h * 0.22f
        canvas.drawText(sideText, tx, h * 0.74f, sidePaint)

        // Quân bị ăn (icon nhỏ)
        var x = tx + namePaint.measureText(name) + Ui.dp(context, 10)
        val capSize = h * 0.42f
        for (pc in captured) {
            if (x + capSize > w - Ui.dp(context, 46)) break
            PieceArt.drawMini(canvas, x + capSize / 2, h * 0.36f, capSize, gameType, pc)
            x += capSize * 0.86f
        }

        if (isThinking) {
            val dots = ".".repeat(1 + (anim.toInt() % 3))
            canvas.drawText("đang nghĩ$dots", w - Ui.dp(context, 16) - thinkPaint.measureText("đang nghĩ...") , h * 0.55f, thinkPaint.apply { textSize = h * 0.26f })
        }
    }
}
