package com.daisuco.co.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Bộ vẽ quân cờ:
 *  - Cờ vua: quân Staunton cách điệu vẽ bằng Path (hộp chuẩn 100×100, y xuống)
 *  - Cờ tướng: quân tròn gỗ, khắc chữ Hán (Đỏ: 帥仕相傌俥炮兵, Đen: 將士象馬車砲卒)
 */
object PieceArt {
    // ---------- Cờ vua ----------
    // Quân mã hóa như engine: 1..6 trắng, 9..14 đen
    private val piecePaths = HashMap<Int, Path>()

    private fun circle(cx: Float, cy: Float, r: Float): Path {
        val p = Path()
        p.addCircle(cx, cy, r, Path.Direction.CW)
        return p
    }
    private fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float): Path {
        val p = Path()
        p.addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW)
        return p
    }

    private fun buildPath(t: Int): Path {
        val p = Path()
        when (t) {
            1 -> { // Tốt
                p.addPath(circle(50f, 27f, 12f))
                p.addPath(rrect(32f, 42f, 68f, 49f, 3.5f))
                val body = Path()
                body.moveTo(38f, 47f)
                body.cubicTo(38f, 58f, 32f, 68f, 28f, 79f)
                body.lineTo(72f, 79f)
                body.cubicTo(68f, 68f, 62f, 58f, 62f, 47f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(24f, 76f, 76f, 86f, 4f))
            }
            2 -> { // Mã (ngựa nhìn sang phải)
                val h = Path()
                h.moveTo(30f, 86f)
                h.cubicTo(30f, 64f, 34f, 52f, 44f, 44f)
                h.cubicTo(49f, 40f, 51f, 36f, 50f, 31f)
                h.cubicTo(49f, 26f, 46f, 23f, 47f, 19f)
                h.cubicTo(48f, 15f, 53f, 13f, 57f, 15f)
                h.cubicTo(60f, 11f, 65f, 10f, 67f, 13f)
                h.cubicTo(68f, 15f, 66f, 17f, 65f, 19f)
                h.cubicTo(74f, 26f, 78f, 36f, 78f, 46f)
                h.cubicTo(78f, 55f, 74f, 61f, 67f, 63f)
                h.lineTo(66f, 86f)
                h.close()
                p.addPath(h)
                p.addPath(rrect(24f, 82f, 76f, 88f, 3f))
            }
            3 -> { // Tượng
                val m = Path()
                m.moveTo(50f, 17f)
                m.cubicTo(59f, 26f, 63f, 34f, 63f, 44f)
                m.cubicTo(63f, 54f, 57f, 60f, 50f, 60f)
                m.cubicTo(43f, 60f, 37f, 54f, 37f, 44f)
                m.cubicTo(37f, 34f, 41f, 26f, 50f, 17f)
                m.close()
                p.addPath(m)
                p.addPath(circle(50f, 12f, 5.5f))
                p.addPath(rrect(34f, 57f, 66f, 64f, 3f))
                val body = Path()
                body.moveTo(40f, 64f)
                body.cubicTo(38f, 70f, 36f, 74f, 33f, 79f)
                body.lineTo(67f, 79f)
                body.cubicTo(64f, 74f, 62f, 70f, 60f, 64f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(25f, 76f, 75f, 86f, 4f))
            }
            4 -> { // Xe
                val top = Path()
                top.moveTo(28f, 16f); top.lineTo(38f, 16f); top.lineTo(38f, 24f)
                top.lineTo(46f, 24f); top.lineTo(46f, 16f); top.lineTo(54f, 16f)
                top.lineTo(54f, 24f); top.lineTo(62f, 24f); top.lineTo(62f, 16f)
                top.lineTo(72f, 16f); top.lineTo(72f, 34f); top.lineTo(28f, 34f)
                top.close()
                p.addPath(top)
                val body = Path()
                body.moveTo(35f, 34f); body.lineTo(65f, 34f)
                body.lineTo(62f, 72f); body.lineTo(38f, 72f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(28f, 70f, 72f, 79f, 3f))
                p.addPath(rrect(24f, 77f, 76f, 86f, 4f))
            }
            5 -> { // Hậu
                val crown = Path()
                crown.moveTo(26f, 44f); crown.lineTo(33f, 21f); crown.lineTo(43f, 38f)
                crown.lineTo(50f, 16f); crown.lineTo(57f, 38f); crown.lineTo(67f, 21f)
                crown.lineTo(74f, 44f); crown.close()
                p.addPath(crown)
                p.addPath(circle(33f, 18f, 4f))
                p.addPath(circle(50f, 13f, 4f))
                p.addPath(circle(67f, 18f, 4f))
                p.addPath(rrect(30f, 43f, 70f, 50f, 3f))
                val body = Path()
                body.moveTo(35f, 50f)
                body.cubicTo(36f, 62f, 34f, 72f, 31f, 79f)
                body.lineTo(69f, 79f)
                body.cubicTo(66f, 72f, 64f, 62f, 65f, 50f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(25f, 76f, 75f, 86f, 4f))
            }
            6 -> { // Vua
                val cross = Path()
                cross.moveTo(46f, 6f); cross.lineTo(54f, 6f); cross.lineTo(54f, 12f)
                cross.lineTo(60f, 12f); cross.lineTo(60f, 20f); cross.lineTo(54f, 20f)
                cross.lineTo(54f, 26f); cross.lineTo(46f, 26f); cross.lineTo(46f, 20f)
                cross.lineTo(40f, 20f); cross.lineTo(40f, 12f); cross.lineTo(46f, 12f)
                cross.close()
                p.addPath(cross)
                val body = Path()
                body.moveTo(28f, 48f)
                body.cubicTo(28f, 36f, 38f, 30f, 50f, 30f)
                body.cubicTo(62f, 30f, 72f, 36f, 72f, 48f)
                body.cubicTo(72f, 56f, 68f, 62f, 66f, 68f)
                body.lineTo(34f, 68f)
                body.cubicTo(32f, 62f, 28f, 56f, 28f, 48f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(28f, 66f, 72f, 76f, 3f))
                p.addPath(rrect(24f, 74f, 76f, 86f, 4f))
            }
        }
        return p
    }

    private val fillWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillBlack = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x66000000 }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var shaderWhite: LinearGradient? = null
    private var shaderBlack: LinearGradient? = null

    /** Vẽ quân cờ vua tâm (cx,cy), kích thước hộp = size */
    fun drawChessPiece(canvas: Canvas, cx: Float, cy: Float, size: Float, piece: Int, withShadow: Boolean = true) {
        val t = piece and 7
        val white = (piece shr 3) == 0
        val path = piecePaths.getOrPut(piece) { buildPath(t) }
        val scale = size / 100f

        canvas.save()
        canvas.translate(cx - 50f * scale, cy - 50f * scale)
        canvas.scale(scale, scale)
        if (withShadow) {
            canvas.save()
            canvas.translate(0f, 2.5f)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
        }
        val l = 50f - 26f * scale / (size / 100f) // khoảng gradient theo hộp 100
        if (white) {
            if (shaderWhite == null || shaderWhiteDirty) {
                shaderWhite = LinearGradient(0f, 8f, 0f, 88f, 0xFFFFFFFF.toInt(), 0xFFC9C2AE.toInt(), Shader.TileMode.CLAMP)
                shaderWhiteDirty = false
            }
            fillWhite.shader = shaderWhite
            canvas.drawPath(path, fillWhite)
            strokePaint.strokeWidth = 2.6f
            strokePaint.color = 0xFF54482F.toInt()
            canvas.drawPath(path, strokePaint)
            if (t == 2) { eyePaint.color = 0xFF54482F.toInt(); canvas.drawCircle(60f, 25f, 2.4f, eyePaint) }
        } else {
            if (shaderBlack == null || shaderBlackDirty) {
                shaderBlack = LinearGradient(0f, 8f, 0f, 88f, 0xFF57503F.toInt(), 0xFF191510.toInt(), Shader.TileMode.CLAMP)
                shaderBlackDirty = false
            }
            fillBlack.shader = shaderBlack
            canvas.drawPath(path, fillBlack)
            strokePaint.strokeWidth = 2.2f
            strokePaint.color = 0xFFEDC258.toInt()
            canvas.drawPath(path, strokePaint)
            if (t == 2) { eyePaint.color = 0xFFEDC258.toInt(); canvas.drawCircle(60f, 25f, 2.4f, eyePaint) }
        }
        canvas.restore()
    }

    internal var shaderWhiteDirty = false
    internal var shaderBlackDirty = false

    // ---------- Cờ tướng ----------
    private val xqCharsRed = arrayOf("帥", "仕", "相", "傌", "俥", "炮", "兵")
    private val xqCharsBlack = arrayOf("將", "士", "象", "馬", "車", "砲", "卒")

    private val xqBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xqRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.SERIF
        textAlign = Paint.Align.CENTER
    }
    private val xqShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x55000000 }

    fun drawXiangqiPiece(canvas: Canvas, cx: Float, cy: Float, r: Float, piece: Int, withShadow: Boolean = true) {
        val red = (piece shr 3) == 0
        if (withShadow) {
            canvas.drawCircle(cx + r * 0.06f, cy + r * 0.10f, r, xqShadow)
        }
        xqBody.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.4f,
            0xFFFBF0D8.toInt(), 0xFFDFBC84.toInt(), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, xqBody)
        xqRim.strokeWidth = r * 0.10f
        xqRim.color = 0xFFA87E4E.toInt()
        canvas.drawCircle(cx, cy, r - xqRim.strokeWidth * 0.5f, xqRim)
        xqRing.strokeWidth = r * 0.05f
        xqRing.color = 0xC0A87E4E.toInt()
        canvas.drawCircle(cx, cy, r * 0.80f, xqRing)
        // Chữ khắc nổi
        val t = piece and 7
        xqText.textSize = r * 1.15f
        xqText.color = if (red) 0xFFB3261E.toInt() else 0xFF2B2118.toInt()
        val ch = if (red) xqCharsRed[t - 1] else xqCharsBlack[t - 1]
        val baseline = cy - (xqText.descent() + xqText.ascent()) / 2f
        canvas.drawText(ch, cx, baseline + r * 0.04f, xqText)
    }

    /** Biểu tượng nhỏ (avatar trong thanh thông tin) */
    fun drawMini(canvas: Canvas, cx: Float, cy: Float, size: Float, gameType: Int, piece: Int) {
        if (gameType == 0) drawChessPiece(canvas, cx, cy, size, piece, false)
        else drawXiangqiPiece(canvas, cx, cy, size / 2f, piece, false)
    }
}
