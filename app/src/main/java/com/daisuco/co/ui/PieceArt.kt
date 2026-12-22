package com.daisuco.co.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Bộ vẽ quân cờ chuẩn tham khảo theo quân GỖ TRUYỀN THỐNG:
 *  - Cờ tướng: đĩa gỗ/thạp ngà — vành biên 3D, vòng khắc đồng tâm, chữ khắc lõm
 *    có bóng sáng dưới (hiệu quả khắc sâu), Đỏ sơn son / Đen mực nho.
 *  - Cờ vua: Staunton kinh điển — tỷ lệ cao, đế 2 bậc, ngựa có tai + mắt + bờm.
 */
object PieceArt {

    // ================= CỜ VUA =================
    private val piecePaths = HashMap<Int, Path>()

    private fun circle(cx: Float, cy: Float, r: Float): Path {
        val p = Path(); p.addCircle(cx, cy, r, Path.Direction.CW); return p
    }
    private fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float): Path {
        val p = Path(); p.addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW); return p
    }

    private fun buildPath(t: Int): Path {
        val p = Path()
        when (t) {
            1 -> { // Tốt
                p.addPath(circle(50f, 30f, 11f))
                p.addPath(rrect(36f, 42f, 64f, 49f, 3f))
                val body = Path()
                body.moveTo(41f, 49f)
                body.cubicTo(40f, 57f, 36f, 65f, 31f, 72f)
                body.lineTo(69f, 72f)
                body.cubicTo(64f, 65f, 60f, 57f, 59f, 49f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(28f, 70f, 72f, 78f, 3f))
                p.addPath(rrect(23f, 76f, 77f, 86f, 4f))
            }
            2 -> { // Mã — đầu ngựa nhìn trái, tai + mắt + bờm
                val h = Path()
                h.moveTo(36f, 88f)
                h.lineTo(37f, 66f)
                h.cubicTo(37f, 56f, 40f, 48f, 47f, 42f)
                h.cubicTo(43f, 38f, 41f, 32f, 43f, 27f)
                h.cubicTo(45f, 21f, 50f, 18f, 55f, 18f)
                h.cubicTo(57f, 13f, 61f, 11f, 64f, 13f)
                h.cubicTo(66f, 10f, 70f, 10f, 71f, 14f)
                h.cubicTo(69f, 16f, 68f, 18f, 68f, 20f)
                h.cubicTo(76f, 26f, 81f, 36f, 82f, 46f)
                h.cubicTo(83f, 55f, 78f, 61f, 71f, 63f)
                h.lineTo(70f, 88f)
                h.close()
                p.addPath(h)
                p.addPath(rrect(26f, 82f, 74f, 88f, 4f))
            }
            3 -> { // Tượng
                p.addPath(circle(50f, 13f, 5f))
                val m = Path()
                m.moveTo(50f, 20f)
                m.cubicTo(57f, 25f, 62f, 33f, 62f, 42f)
                m.cubicTo(62f, 51f, 57f, 57f, 50f, 57f)
                m.cubicTo(43f, 57f, 38f, 51f, 38f, 42f)
                m.cubicTo(38f, 33f, 43f, 25f, 50f, 20f)
                m.close()
                p.addPath(m)
                p.addPath(rrect(37f, 56f, 63f, 63f, 3f))
                val body = Path()
                body.moveTo(42f, 63f)
                body.cubicTo(41f, 70f, 38f, 75f, 34f, 79f)
                body.lineTo(66f, 79f)
                body.cubicTo(62f, 75f, 59f, 70f, 58f, 63f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(27f, 77f, 73f, 84f, 3f))
                p.addPath(rrect(22f, 82f, 78f, 88f, 4f))
            }
            4 -> { // Xe
                val top = Path()
                top.moveTo(27f, 36f); top.lineTo(27f, 14f); top.lineTo(41f, 14f)
                top.lineTo(41f, 23f); top.lineTo(46f, 23f); top.lineTo(46f, 14f)
                top.lineTo(54f, 14f); top.lineTo(54f, 23f); top.lineTo(59f, 23f)
                top.lineTo(59f, 14f); top.lineTo(73f, 14f); top.lineTo(73f, 36f)
                top.close()
                p.addPath(top)
                p.addPath(rrect(30f, 35f, 70f, 42f, 3f))
                val body = Path()
                body.moveTo(37f, 42f); body.lineTo(63f, 42f)
                body.lineTo(59f, 66f); body.lineTo(41f, 66f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(29f, 64f, 71f, 73f, 3f))
                p.addPath(rrect(23f, 71f, 77f, 80f, 4f))
                p.addPath(rrect(20f, 78f, 80f, 87f, 4f))
            }
            5 -> { // Hậu — vương miện 5 nhánh + ngọc
                val crown = Path()
                crown.moveTo(27f, 46f); crown.lineTo(23f, 22f); crown.lineTo(38f, 38f)
                crown.lineTo(50f, 16f); crown.lineTo(62f, 38f); crown.lineTo(77f, 22f)
                crown.lineTo(73f, 46f); crown.close()
                p.addPath(crown)
                p.addPath(circle(23f, 18f, 3.4f))
                p.addPath(circle(38f, 34f, 3.4f))
                p.addPath(circle(50f, 12f, 3.4f))
                p.addPath(circle(62f, 34f, 3.4f))
                p.addPath(circle(77f, 18f, 3.4f))
                p.addPath(rrect(29f, 45f, 71f, 52f, 3f))
                val body = Path()
                body.moveTo(34f, 52f)
                body.cubicTo(35f, 62f, 33f, 72f, 30f, 79f)
                body.lineTo(70f, 79f)
                body.cubicTo(67f, 72f, 65f, 62f, 66f, 52f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(26f, 77f, 74f, 84f, 3f))
                p.addPath(rrect(21f, 82f, 79f, 88f, 4f))
            }
            6 -> { // Vua — chữ thập + vòm
                p.addPath(rrect(46.5f, 4f, 53.5f, 21f, 2f))
                p.addPath(rrect(42f, 9.5f, 58f, 16f, 2f))
                p.addPath(circle(50f, 26f, 4f))
                val body = Path()
                body.moveTo(31f, 49f)
                body.cubicTo(31f, 35f, 39f, 29f, 50f, 29f)
                body.cubicTo(61f, 29f, 69f, 35f, 69f, 49f)
                body.cubicTo(69f, 57f, 65f, 63f, 62f, 67f)
                body.lineTo(38f, 67f)
                body.cubicTo(35f, 63f, 31f, 57f, 31f, 49f)
                body.close()
                p.addPath(body)
                p.addPath(rrect(36f, 66f, 64f, 71f, 3f))
                val stem = Path()
                stem.moveTo(41f, 71f)
                stem.cubicTo(40f, 75f, 38f, 78f, 35f, 81f)
                stem.lineTo(65f, 81f)
                stem.cubicTo(62f, 78f, 60f, 75f, 59f, 71f)
                stem.close()
                p.addPath(stem)
                p.addPath(rrect(27f, 79f, 73f, 85f, 3f))
                p.addPath(rrect(22f, 83f, 78f, 89f, 4f))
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
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x59000000 }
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
            canvas.translate(1.5f, 3f)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
        }
        if (white) {
            if (shaderWhite == null) {
                shaderWhite = LinearGradient(0f, 6f, 0f, 90f, 0xFFFFFFFF.toInt(), 0xFFC6BFAB.toInt(), Shader.TileMode.CLAMP)
            }
            fillWhite.shader = shaderWhite
            canvas.drawPath(path, fillWhite)
            strokePaint.strokeWidth = 2.6f
            strokePaint.color = 0xFF4A3E28.toInt()
            canvas.drawPath(path, strokePaint)
            // Chi tiết riêng từng quân
            detailPaint.strokeWidth = 2f
            detailPaint.color = 0xFF4A3E28.toInt()
            if (t == 2) {
                eyePaint.color = 0xFF4A3E28.toInt()
                canvas.drawCircle(56f, 28f, 2.6f, eyePaint)
                canvas.drawLine(69f, 21f, 62f, 30f, detailPaint) // bờm
                canvas.drawLine(62f, 32f, 58f, 41f, detailPaint)
            }
            if (t == 3) canvas.drawLine(46f, 32f, 57f, 44f, detailPaint) // rãnh mitre
        } else {
            if (shaderBlack == null) {
                shaderBlack = LinearGradient(0f, 6f, 0f, 90f, 0xFF5D5544.toInt(), 0xFF17130D.toInt(), Shader.TileMode.CLAMP)
            }
            fillBlack.shader = shaderBlack
            canvas.drawPath(path, fillBlack)
            strokePaint.strokeWidth = 2.2f
            strokePaint.color = 0xFFE8C258.toInt()
            canvas.drawPath(path, strokePaint)
            detailPaint.strokeWidth = 2f
            detailPaint.color = 0xFFE8C258.toInt()
            if (t == 2) {
                eyePaint.color = 0xFFE8C258.toInt()
                canvas.drawCircle(56f, 28f, 2.6f, eyePaint)
                canvas.drawLine(69f, 21f, 62f, 30f, detailPaint)
                canvas.drawLine(62f, 32f, 58f, 41f, detailPaint)
            }
            if (t == 3) canvas.drawLine(46f, 32f, 57f, 44f, detailPaint)
        }
        canvas.restore()
    }

    // ================= CỜ TƯỚNG =================
    private val xqCharsRed = arrayOf("帥", "仕", "相", "傌", "俥", "炮", "兵")
    private val xqCharsBlack = arrayOf("將", "士", "象", "馬", "車", "砲", "卒")

    private val xqShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x66000000 }
    private val xqRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xqFace = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xqEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqRingDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqRingLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqTextShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL_AND_STROKE
    }
    private val xqText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL_AND_STROKE
    }

    /**
     * Đĩa quân cờ tướng như quân gỗ thật: THÂN ĐĨA dày (viền tối) → mặt ngà
     * chìm vào trong, bevel sáng mép dưới, vòng khắc đậm, chữ lớn khắc sâu.
     */
    fun drawXiangqiPiece(canvas: Canvas, cx: Float, cy: Float, r: Float, piece: Int, withShadow: Boolean = true) {
        val red = (piece shr 3) == 0
        // Bóng đổ
        if (withShadow) {
            canvas.drawCircle(cx + r * 0.05f, cy + r * 0.14f, r, xqShadow)
        }
        // 1) THÂN ĐĨA (mặt cắt bên): sáng trên → tối dưới đậm
        xqRim.shader = LinearGradient(0f, cy - r, 0f, cy + r,
            0xFFF3E3BE.toInt(), 0xFF8A6234.toInt(), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, xqRim)
        // viền ngoài cùng sắc nét
        xqEdge.strokeWidth = r * 0.06f
        xqEdge.color = 0xFF6E4E28.toInt()
        canvas.drawCircle(cx, cy, r - xqEdge.strokeWidth * 0.5f, xqEdge)
        // 2) MẶT TRÊN chìm vào trong (inset 18%): ngà sáng lệch trên-trái
        xqFace.shader = RadialGradient(cx - r * 0.30f, cy - r * 0.36f, r * 1.5f,
            0xFFFFF8E6.toInt(), 0xFFE6C791.toInt(), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r * 0.82f, xqFace)
        // 3) BEVEL: vành sáng mép dưới của mặt (mép khắc hứng sáng) + vành tối mép trên
        xqRingLight.strokeWidth = r * 0.06f
        xqRingLight.color = 0x66FFFFFF.toInt()
        canvas.drawCircle(cx, cy, r * 0.80f, xqRingLight)
        xqRingDark.strokeWidth = r * 0.045f
        xqRingDark.color = 0x40593F22.toInt()
        canvas.drawCircle(cx, cy, r * 0.86f, xqRingDark)
        // 4) VÒNG KHÉC đồng tâm đậm trên mặt
        xqRingDark.strokeWidth = r * 0.06f
        xqRingDark.color = 0x96A5713A.toInt()
        canvas.drawCircle(cx, cy, r * 0.68f, xqRingDark)
        xqRingLight.strokeWidth = r * 0.032f
        xqRingLight.color = 0x78FFFFFF.toInt()
        canvas.drawCircle(cx, cy, r * 0.615f, xqRingLight)

        // 5) CHỮ KHÉC SÂU: bóng tối trên-trái + sáng dưới-phải + chữ đậm chính
        val ti = piece and 7
        val ch = if (red) xqCharsRed[ti - 1] else xqCharsBlack[ti - 1]
        val textSize = r * 1.1f
        val baseline = cy - (xqText.descent() + xqText.ascent()) / 2f
        val mainColor = if (red) 0xFFA8231B.toInt() else 0xFF241E17.toInt()
        xqText.textSize = textSize
        xqText.strokeWidth = r * 0.055f
        xqTextShadow.textSize = textSize
        xqTextShadow.strokeWidth = r * 0.055f
        // bóng tối phía trên (mép khắc trên đổ tối)
        xqTextShadow.color = 0x4D5A4022.toInt()
        canvas.drawText(ch, cx - r * 0.03f, baseline - r * 0.08f, xqTextShadow)
        // sáng dưới (mép khắc dưới hứng sáng)
        xqTextShadow.color = 0x99FFFFFF.toInt()
        canvas.drawText(ch, cx + r * 0.03f, baseline + r * 0.08f, xqTextShadow)
        // chữ chính đậm
        xqText.color = mainColor
        canvas.drawText(ch, cx, baseline, xqText)
    }

    /** Biểu tượng nhỏ (avatar trong thanh thông tin) */
    fun drawMini(canvas: Canvas, cx: Float, cy: Float, size: Float, gameType: Int, piece: Int) {
        if (gameType == 0) drawChessPiece(canvas, cx, cy, size, piece, false)
        else drawXiangqiPiece(canvas, cx, cy, size / 2f, piece, false)
    }
}
