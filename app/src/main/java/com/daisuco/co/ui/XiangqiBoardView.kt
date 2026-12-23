package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/**
 * Bàn cờ tướng 9×10: lưới giao điểm, sông chữ 楚河漢界, cung tướng có chéo,
 * quân tròn đặt trên giao điểm.
 */
open class XiangqiBoardView(ctx: Context) : BoardView(ctx) {

    companion object {
        const val COLS = 9
        const val ROWS = 10
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Ui.XQ_LINE; strokeWidth = 2f
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Ui.XQ_LINE; strokeWidth = 5f
    }
    private val riverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x995A3A1F.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.SERIF
    }
    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Ui.XQ_LINE; strokeWidth = 2f
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        // Bàn cao hơn ngang: 9 cột × 10 hàng + lề
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        setMeasuredDimension(w, ((w.toFloat() / COLS) * (ROWS + 1)).toInt().coerceAtMost(h))
    }

    override fun cellSize(): Float = measuredWidth.toFloat() / COLS

    private fun disp(row: Int, total: Int): Int = if (flipped) (total - 1 - row) else row

    /** tâm giao điểm của ô index row*9+col */
    override fun squareCenter(sq: Int): FloatArray {
        val col = disp(sq % 9, COLS); val row = disp(sq / 9, ROWS)
        val c = cellSize()
        return floatArrayOf(c / 2 + col * c, c / 2 + row * c + c * 0.5f)
    }

    override fun squareAt(x: Float, y: Float): Int {
        val c = cellSize()
        val dCol = kotlin.math.floor((x - c / 2) / c + 0.5f).toInt()
        val dRow = kotlin.math.floor((y - c / 2 - c * 0.5f) / c + 0.5f).toInt()
        if (dCol < 0 || dCol >= COLS || dRow < 0 || dRow >= ROWS) return -1
        val col = disp(dCol, COLS); val row = disp(dRow, ROWS)
        return row * 9 + col
    }

    private fun pt(col: Int, row: Int): FloatArray {
        val dCol = disp(col, COLS); val dRow = disp(row, ROWS)
        val c = cellSize()
        return floatArrayOf(c / 2 + dCol * c, c / 2 + dRow * c + c * 0.5f)
    }

    override fun drawBoardSurface(canvas: Canvas) {
        val c = cellSize()
        // Nền gỗ ấm
        woodPaint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, measuredHeight.toFloat(),
            0xFFF2D6A2.toInt(), 0xFFDFB57C.toInt(), android.graphics.Shader.TileMode.CLAMP
        )
        val panel = Path().apply {
            addRoundRect(c * 0.08f, c * 0.08f, measuredWidth - c * 0.08f, measuredHeight - c * 0.08f,
                c * 0.18f, c * 0.18f, Path.Direction.CW)
        }
        canvas.drawPath(panel, woodPaint)
        // VÂN GỖ DỌC: các sọc lượn nhẹ, sáng/tối xen kẽ (cố định, không nhấp nháy)
        canvas.save()
        canvas.clipPath(panel)
        val grainDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x15925F2B.toInt() }
        val grainLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x18FFFFFF.toInt() }
        val nGrain = 14
        for (i in 0 until nGrain) {
            val fx = (i + 0.5f) / nGrain
            val x0 = measuredWidth * fx + kotlin.math.sin(i * 1.7f) * c * 0.15f
            val gp = Path()
            gp.moveTo(x0, 0f)
            val seg = measuredHeight / 5f
            for (k in 1..5) {
                val xm = x0 + kotlin.math.sin(i * 2.3f + k * 1.1f) * c * 0.22f
                val ym = seg * (k - 0.5f)
                val xe = x0 + kotlin.math.sin(i * 1.7f + k * 0.9f) * c * 0.15f
                gp.quadTo(xm, ym, xe, seg * k)
            }
            grainDark.strokeWidth = c * (0.05f + 0.03f * (i % 3))
            if (i % 2 == 0) canvas.drawPath(gp, grainDark) else canvas.drawPath(gp, grainLight)
        }
        canvas.restore()
        // Bóng đổ nhẹ viền
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x33000000; strokeWidth = c * 0.05f }
        canvas.drawPath(panel, shadow)

        linePaint.strokeWidth = c * 0.03f
        // 9 đường ngang
        for (r in 0 until ROWS) {
            val a = pt(0, r); val b = pt(COLS - 1, r)
            canvas.drawLine(a[0], a[1], b[0], b[1], linePaint)
        }
        // 10 đường dọc (gián đoạn ở sông trừ 2 biên)
        for (col in 0 until COLS) {
            if (col == 0 || col == COLS - 1) {
                val a = pt(col, 0); val b = pt(col, ROWS - 1)
                canvas.drawLine(a[0], a[1], b[0], b[1], linePaint)
            } else {
                val a1 = pt(col, 0); val b1 = pt(col, 4)
                canvas.drawLine(a1[0], a1[1], b1[0], b1[1], linePaint)
                val a2 = pt(col, 5); val b2 = pt(col, ROWS - 1)
                canvas.drawLine(a2[0], a2[1], b2[0], b2[1], linePaint)
            }
        }
        // Khung viền kép: dải nâu đậm + đường vàng mảnh bên trong
        borderPaint.strokeWidth = c * 0.09f
        borderPaint.color = 0x8C6B4A26.toInt()
        val m = c * 0.09f
        val a = pt(0, 0); val b = pt(COLS - 1, ROWS - 1)
        canvas.drawRect(a[0] - m, a[1] - m, b[0] + m, b[1] + m, borderPaint)
        borderPaint.strokeWidth = c * 0.018f
        borderPaint.color = 0xFFC79A55.toInt()
        val m2 = m - c * 0.035f
        canvas.drawRect(a[0] - m2, a[1] - m2, b[0] + m2, b[1] + m2, borderPaint)
        // Chéo cung tướng
        for (side in intArrayOf(0, 7)) {
            val p1 = pt(3, side); val p2 = pt(5, side + 2)
            val p3 = pt(5, side); val p4 = pt(3, side + 2)
            canvas.drawLine(p1[0], p1[1], p2[0], p2[1], linePaint)
            canvas.drawLine(p3[0], p3[1], p4[0], p4[1], linePaint)
        }
        // Dấu vị trí pháo & chốt
        val marks = arrayOf(
            intArrayOf(1, 2), intArrayOf(7, 2), intArrayOf(1, 7), intArrayOf(7, 7),
            intArrayOf(0, 3), intArrayOf(2, 3), intArrayOf(4, 3), intArrayOf(6, 3), intArrayOf(8, 3),
            intArrayOf(0, 6), intArrayOf(2, 6), intArrayOf(4, 6), intArrayOf(6, 6), intArrayOf(8, 6)
        )
        val g = c * 0.09f
        for (mk in marks) {
            val p = pt(mk[0], mk[1])
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val cx = p[0] + sx * g; val cy = p[1] + sy * g
                if (mk[0] == 0 && sx < 0) continue
                if (mk[0] == COLS - 1 && sx > 0) continue
                canvas.drawLine(cx, cy, cx + sx * g, cy, markPaint)
                canvas.drawLine(cx, cy, cx, cy + sy * g, markPaint)
            }
        }
        // Dải sông: chỉ TINH — một lớp ấm cực mờ + 2 đường chỉ mảnh (không cắt bàn)
        val riverTop = pt(0, 4)[1] + c * 0.18f
        val riverBot = pt(0, 5)[1] - c * 0.18f
        val riverBand = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x14FFF2D0.toInt() }
        canvas.drawRect(a[0] + c * 0.05f, riverTop, b[0] - c * 0.05f, riverBot, riverBand)
        val riverLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = c * 0.018f; color = 0x42C79A55.toInt()
        }
        canvas.drawLine(a[0] + c * 0.05f, riverTop, b[0] - c * 0.05f, riverTop, riverLine)
        canvas.drawLine(a[0] + c * 0.05f, riverBot, b[0] - c * 0.05f, riverBot, riverLine)
        // Chữ sông + hoa văn ◆ hai bên
        riverPaint.textSize = c * 0.5f
        riverPaint.color = 0x8CB98A50.toInt()
        val riverY = (riverTop + riverBot) / 2f + c * 0.16f
        canvas.drawText("楚 河", measuredWidth * 0.28f, riverY, riverPaint)
        canvas.drawText("漢 界", measuredWidth * 0.72f, riverY, riverPaint)
        val diamond = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x55B98A50.toInt() }
        for (dx in floatArrayOf(measuredWidth * 0.44f, measuredWidth * 0.56f)) {
            val p = Path()
            val d = c * 0.08f
            val dy = (riverTop + riverBot) / 2f
            p.moveTo(dx, dy - d); p.lineTo(dx + d, dy); p.lineTo(dx, dy + d); p.lineTo(dx - d, dy)
            p.close()
            canvas.drawPath(p, diamond)
        }
    }

    override fun drawExtraDecor(canvas: Canvas) {}

    override fun drawStaticPieces(canvas: Canvas, hideSq: Int) {
        val ad = adapter ?: return
        for (sq in 0 until 90) {
            if (sq == hideSq) continue
            val pc = ad.pieceAt(sq)
            if (pc != 0) {
                val c = squareCenter(sq)
                drawPieceRaw(canvas, pc, c[0], c[1], 1f)
            }
        }
    }

    override fun drawPieceAt(canvas: Canvas, sq: Int, x: Float, y: Float, scale: Float) {
        val ad = adapter ?: return
        val pc = ad.pieceAt(sq)
        if (pc != 0) drawPieceRaw(canvas, pc, x, y, scale)
    }

    override fun drawPieceRaw(canvas: Canvas, piece: Int, x: Float, y: Float, scale: Float) {
        PieceArt.drawXiangqiPiece(canvas, x, y, pieceDrawSize() / 2f * scale, piece)
    }

    override fun pieceDrawSize(): Float = cellSize() * 0.94f

    override fun drawSquareMark(canvas: Canvas, sq: Int, paint: Paint, inset: Float) {
        val c = squareCenter(sq)
        val r = cellSize() * (0.5f - inset) * (if (paint.style == Paint.Style.STROKE) 0.9f else 1.1f)
        canvas.drawCircle(c[0], c[1], r, paint)
    }

    override fun drawSquareGlow(canvas: Canvas, sq: Int, paint: Paint) {
        val c = squareCenter(sq)
        canvas.drawCircle(c[0], c[1], cellSize() * 0.85f, paint)
    }

    override fun drawArrow(canvas: Canvas, from: Int, to: Int, paint: Paint) {
        val a = squareCenter(from); val b = squareCenter(to)
        val cs = cellSize()
        val dx = b[0] - a[0]; val dy = b[1] - a[1]
        val len = kotlin.math.sqrt(dx * dx + dy * dy)
        if (len < 1f) return
        val ux = dx / len; val uy = dy / len
        val startOff = cs * 0.34f
        val headLen = cs * 0.4f
        val shaftEnd = len - headLen
        canvas.drawLine(a[0] + ux * startOff, a[1] + uy * startOff,
            a[0] + ux * shaftEnd, a[1] + uy * shaftEnd, paint)
        val p = Path()
        p.moveTo(a[0] + ux * (len - startOff * 0.6f), a[1] + uy * (len - startOff * 0.6f))
        p.lineTo(a[0] + ux * shaftEnd - uy * cs * 0.17f, a[1] + uy * shaftEnd + ux * cs * 0.17f)
        p.lineTo(a[0] + ux * shaftEnd + uy * cs * 0.17f, a[1] + uy * shaftEnd - ux * cs * 0.17f)
        p.close()
        val fill = Paint(paint).apply { style = Paint.Style.FILL }
        canvas.drawPath(p, fill)
    }
}
