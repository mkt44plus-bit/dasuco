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
    private val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x59000000 }
    private var shaderWhite: LinearGradient? = null
    private var shaderBlack: LinearGradient? = null
    private var sheenWhite: LinearGradient? = null
    private var sheenBlack: LinearGradient? = null
    private var shadeBlack: LinearGradient? = null

    // Rãnh khắc từng tầng theo từng loại quân (tọa độ y trong hộp 100)
    private val grooves = mapOf(
        1 to floatArrayOf(49f, 71.5f, 77.5f),
        2 to floatArrayOf(84.5f),
        3 to floatArrayOf(56.5f, 63f, 77f, 83.5f),
        4 to floatArrayOf(36.5f, 42f, 66f, 73.5f, 80.5f),
        5 to floatArrayOf(44.5f, 52f, 76.5f, 83.5f),
        6 to floatArrayOf(67f, 71f, 79f, 85f)
    )

    /** Vẽ quân cờ vua tâm (cx,cy), kích thước hộp = size — chi tiết khắc sâu */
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
        // Nền: gradient sáng→tối theo chiều cao
        if (white) {
            if (shaderWhite == null) {
                shaderWhite = LinearGradient(0f, 6f, 0f, 90f, 0xFFFFFFFF.toInt(), 0xFFBFB8A4.toInt(), Shader.TileMode.CLAMP)
            }
            fillWhite.shader = shaderWhite
            canvas.drawPath(path, fillWhite)
        } else {
            if (shaderBlack == null) {
                shaderBlack = LinearGradient(0f, 6f, 0f, 90f, 0xFF5D5544.toInt(), 0xFF17130D.toInt(), Shader.TileMode.CLAMP)
            }
            fillBlack.shader = shaderBlack
            canvas.drawPath(path, fillBlack)
        }
        // ===== CHI TIẾT khắc bên trong biên của quân =====
        canvas.save()
        canvas.clipPath(path)
        // Ánh trụ: dải sáng dọc bên trái (mặt trụ hứng sáng)
        if (white) {
            if (sheenWhite == null) sheenWhite = LinearGradient(16f, 0f, 46f, 0f,
                0xB8FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
            sheenPaint.shader = sheenWhite
        } else {
            if (sheenBlack == null) sheenBlack = LinearGradient(16f, 0f, 46f, 0f,
                0x4DF0D48A.toInt(), 0x00F0D48A, Shader.TileMode.CLAMP)
            sheenPaint.shader = sheenBlack
        }
        canvas.drawRect(16f, 0f, 46f, 100f, sheenPaint)
        // Bóng nghiêng bên phải (mặt trụ khuất)
        if (shadeBlack == null) shadeBlack = LinearGradient(68f, 0f, 100f, 0f,
            0x00000000, 0x33000000, Shader.TileMode.CLAMP)
        sheenPaint.shader = shadeBlack
        canvas.drawRect(68f, 0f, 100f, 100f, sheenPaint)
        // Rãnh khắc ngang từng tầng (bạn giấy nhám giữa các bậc đế)
        groovePaint.strokeWidth = 1.8f
        groovePaint.color = if (white) 0x594A3E28.toInt() else 0x59E8C258.toInt()
        for (y in grooves[t] ?: floatArrayOf()) {
            canvas.drawLine(0f, y, 100f, y, groovePaint)
            // đường sáng mảnh ngay dưới rãnh (mép gờ hứng sáng)
            groovePaint.color = if (white) 0x70FFFFFF.toInt() else 0x4DE8C258.toInt()
            canvas.drawLine(0f, y + 1.6f, 100f, y + 1.6f, groovePaint)
            groovePaint.color = if (white) 0x594A3E28.toInt() else 0x59E8C258.toInt()
        }
        // Bờm cho Mã: các vệt chéo vùng gáy
        if (t == 2) {
            detailPaint.strokeWidth = 2f
            detailPaint.color = if (white) 0x804A3E28.toInt() else 0x80E8C258.toInt()
            canvas.drawLine(40f, 60f, 46f, 52f, detailPaint)
            canvas.drawLine(38f, 52f, 44f, 45f, detailPaint)
            canvas.drawLine(37f, 45f, 42f, 39f, detailPaint)
        }
        canvas.restore()
        // Viền ngoài
        strokePaint.strokeWidth = if (white) 2.6f else 2.2f
        strokePaint.color = if (white) 0xFF4A3E28.toInt() else 0xFFE8C258.toInt()
        canvas.drawPath(path, strokePaint)
        // Chi tiết nổi phía trên (mắt, rãnh mũ đỏ)
        detailPaint.strokeWidth = 2.4f
        detailPaint.color = if (white) 0xFF4A3E28.toInt() else 0xFFE8C258.toInt()
        if (t == 2) {
            eyePaint.color = detailPaint.color
            canvas.drawCircle(56f, 27f, 2.8f, eyePaint)
            canvas.drawLine(64f, 18f, 70f, 16f, detailPaint) // sống tai
        }
        if (t == 3) {
            canvas.drawLine(45f, 31f, 57f, 44f, detailPaint) // rãnh mũ đỏ
            canvas.drawLine(45f, 31f, 45f, 40f, detailPaint)
        }
        if (t == 6) {
            // vành đính đá trên vòm vua
            eyePaint.color = if (white) 0x804A3E28.toInt() else 0x80E8C258.toInt()
            canvas.drawCircle(50f, 33f, 2.2f, eyePaint)
            canvas.drawCircle(40f, 38f, 1.8f, eyePaint)
            canvas.drawCircle(60f, 38f, 1.8f, eyePaint)
        }
        if (t == 5) {
            // đáy ngọc hậu
            eyePaint.color = if (white) 0x604A3E28.toInt() else 0x60E8C258.toInt()
            canvas.drawCircle(50f, 60f, 2f, eyePaint)
        }
        canvas.restore()
    }

    // ================= CỜ TƯỚNG =================
    private val xqCharsRed = arrayOf("帥", "仕", "相", "傌", "俥", "炮", "兵")
    private val xqCharsBlack = arrayOf("將", "士", "象", "馬", "車", "砲", "卒")

    private val xqShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x6E3E2A12.toInt() }
    private val xqBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xqFace = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xqEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqRingLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqRingDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val xqText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL_AND_STROKE
    }

    /**
     * Quân cờ tướng theo mẫu quân gỗ honey chuẩn game đẹp:
     * đĩa LỒI KHỐI (dome) — sáng bóng lệch trên-trái, tối dần mép,
     * viền nâu đậm, bóng đổ đậm về dưới-phải, chữ thư pháp dày khắc nổi.
     */
    fun drawXiangqiPiece(canvas: Canvas, cx: Float, cy: Float, r: Float, piece: Int, withShadow: Boolean = true) {
        val red = (piece shr 3) == 0
        // 1) Bóng đổ đậm về dưới-phải (quân như đặt trên bàn)
        if (withShadow) {
            canvas.drawCircle(cx + r * 0.16f, cy + r * 0.19f, r * 1.02f, xqShadow)
        }
        // 2) VÀNH ĐĨA (mép): sáng trên → nâu đậm dưới
        xqBody.shader = LinearGradient(0f, cy - r, 0f, cy + r,
            0xFFFFE2A6.toInt(), 0xFFB97F3E.toInt(), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, xqBody)
        // viền ngoài cùng rất đậm (định hình quân)
        xqEdge.strokeWidth = r * 0.055f
        xqEdge.color = 0xFF7A4A20.toInt()
        canvas.drawCircle(cx, cy, r - xqEdge.strokeWidth * 0.5f, xqEdge)
        // 3) MẶT LỒM (dome): ngà dịu, tâm sáng lệch trên-trái, mép trầm ấm
        xqFace.shader = RadialGradient(cx - r * 0.38f, cy - r * 0.42f, r * 0.95f,
            intArrayOf(0xFFFDF4DC.toInt(), 0xFFF6E2B4.toInt(), 0xFFE7C383.toInt(), 0xFFD3A15C.toInt()),
            floatArrayOf(0f, 0.42f, 0.78f, 1f),
            Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r * 0.93f, xqFace)
        // 4) Ánh viền: cung sáng mảnh trong mặt + vòng khắc mảnh
        xqRingLight.strokeWidth = r * 0.045f
        xqRingLight.color = 0x50FFFFFF.toInt()
        canvas.drawCircle(cx, cy, r * 0.80f, xqRingLight)
        xqRingDark.strokeWidth = r * 0.035f
        xqRingDark.color = 0x3E8A5A28.toInt()
        canvas.drawCircle(cx, cy, r * 0.72f, xqRingDark)
        // 5) CHỮ MẢNH: nét thanh (không tô stroke) — các nét trong chữ tách rời rõ
        val ti = piece and 7
        val ch = if (red) xqCharsRed[ti - 1] else xqCharsBlack[ti - 1]
        val textSize = r * 0.92f
        val baseline = cy - (xqText.descent() + xqText.ascent()) / 2f
        val mainColor = if (red) 0xFFB4281C.toInt() else 0xFF231C13.toInt()
        xqText.textSize = textSize
        xqText.strokeWidth = 0f
        // bóng sáng dưới chân nét (mảnh)
        xqText.color = 0x40FFFFFF.toInt()
        canvas.drawText(ch, cx, baseline + r * 0.04f, xqText)
        // chữ chính
        xqText.color = mainColor
        canvas.drawText(ch, cx, baseline, xqText)
    }

    /** Biểu tượng nhỏ (avatar trong thanh thông tin) */
    fun drawMini(canvas: Canvas, cx: Float, cy: Float, size: Float, gameType: Int, piece: Int) {
        if (gameType == 0) drawChessPiece(canvas, cx, cy, size, piece, false)
        else drawXiangqiPiece(canvas, cx, cy, size / 2f, piece, false)
    }

    // ================= CỜ ÚP =================
    private val backBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val backEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val backRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val backMark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    /** Mặt sau quân úp: đĩa gỗ trơn, hoa văn ◆ — KHÔNG lộ màu */
    fun drawBanqiBack(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.11f, r, xqShadow)
        backBody.shader = RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.35f,
            0xFFE9C186.toInt(), 0xFFB47F3E.toInt(), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, backBody)
        backEdge.strokeWidth = r * 0.06f
        backEdge.color = 0xFF6E4E28.toInt()
        canvas.drawCircle(cx, cy, r - backEdge.strokeWidth * 0.5f, backEdge)
        backRing.strokeWidth = r * 0.05f
        backRing.color = 0x597A4A20.toInt()
        canvas.drawCircle(cx, cy, r * 0.7f, backRing)
        // Hoa văn ◆ giữa quân úp
        val d = r * 0.3f
        val p = Path()
        p.moveTo(cx, cy - d); p.lineTo(cx + d, cy); p.lineTo(cx, cy + d); p.lineTo(cx - d, cy)
        p.close()
        backMark.color = 0x59805A28.toInt()
        canvas.drawPath(p, backMark)
    }
}
