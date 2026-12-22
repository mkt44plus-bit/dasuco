package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Bàn cờ vua 8×8 với khung gỗ + ký tự tọa độ */
class ChessBoardView(ctx: Context) : BoardView(ctx) {

    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD9CBA8.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val markFill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        val s = minOf(w, h)
        setMeasuredDimension(s, s)
    }

    private fun viewSize(): Float = measuredWidth.toFloat()
    private fun frame(): Float = viewSize() * 0.048f
    override fun cellSize(): Float = (viewSize() - 2 * frame()) / 8f

    // Quân Trắng (index rank 0) phải ở ĐÁY màn hình khi không lật bàn.
    // index rank r → screen row: không lật = 7-r (đúng hướng), lật = r
    private fun dispRow(r: Int): Int = if (flipped) r else (7 - r)
    private fun dispCol(c: Int): Int = if (flipped) (7 - c) else c
    private fun invRow(R: Int): Int = if (flipped) R else (7 - R)
    private fun invCol(C: Int): Int = if (flipped) (7 - C) else C

    override fun squareCenter(sq: Int): FloatArray {
        val col = dispCol(sq and 7); val row = dispRow(sq shr 3)
        val f = frame()
        return floatArrayOf(f + col * cellSize() + cellSize() / 2f, f + row * cellSize() + cellSize() / 2f)
    }

    override fun squareAt(x: Float, y: Float): Int {
        val f = frame(); val c = cellSize()
        if (x < f || y < f || x > f + 8 * c || y > f + 8 * c) return -1
        val dCol = ((x - f) / c).toInt().coerceIn(0, 7)
        val dRow = ((y - f) / c).toInt().coerceIn(0, 7)
        val col = invCol(dCol); val row = invRow(dRow)
        return row * 8 + col
    }

    override fun drawBoardSurface(canvas: Canvas) {
        val s = viewSize(); val f = frame()
        // Khung gỗ
        framePaint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, s, 0xFF7A5A38.toInt(), 0xFF55402A.toInt(), android.graphics.Shader.TileMode.CLAMP
        )
        val framePath = Path().apply {
            addRoundRect(0f, 0f, s, s, s * 0.035f, s * 0.035f, Path.Direction.CW)
        }
        canvas.drawPath(framePath, framePaint)
        // 64 ô
        val c = cellSize()
        for (row in 0 until 8) for (col in 0 until 8) {
            lightPaint.color = if ((row + col) % 2 == 0) Ui.SQ_LIGHT else Ui.SQ_DARK
            canvas.drawRect(f + col * c, f + row * c, f + (col + 1) * c, f + (row + 1) * c, lightPaint)
        }
        // Ký tự tọa độ trong khung (cột bên dưới, hàng bên trái)
        labelPaint.textSize = f * 0.62f
        for (i in 0 until 8) {
            val dCol = dispCol(i)
            canvas.drawText(('a' + dCol).toString(), f + i * c + c / 2f, s - f * 0.28f, labelPaint)
            val rank = (if (flipped) i + 1 else 8 - i).toString()
            canvas.drawText(rank, f * 0.5f, f + i * c + c / 2f + f * 0.22f, labelPaint)
        }
        // Viền trong mảnh
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = 0x44000000; strokeWidth = s * 0.004f
        }
        canvas.drawRect(f, f, f + 8 * c, f + 8 * c, inner)
    }

    override fun drawExtraDecor(canvas: Canvas) {}

    override fun drawStaticPieces(canvas: Canvas, hideSq: Int) {
        val ad = adapter ?: return
        for (sq in 0 until 64) {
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
        PieceArt.drawChessPiece(canvas, x, y, pieceDrawSize() * scale, piece)
    }

    override fun pieceDrawSize(): Float = cellSize() * 0.92f

    override fun drawSquareMark(canvas: Canvas, sq: Int, paint: Paint, inset: Float) {
        val c = squareCenter(sq); val cs = cellSize() * (1f - inset * 2f)
        val l = c[0] - cs / 2; val t = c[1] - cs / 2
        if (paint.style == Paint.Style.STROKE) {
            val rrect = Path().apply {
                addRoundRect(l, t, l + cs, t + cs, cs * 0.08f, cs * 0.08f, Path.Direction.CW)
            }
            canvas.drawPath(rrect, paint)
        } else {
            canvas.drawRect(l, t, l + cs, t + cs, paint)
        }
    }

    override fun drawSquareGlow(canvas: Canvas, sq: Int, paint: Paint) {
        val c = squareCenter(sq); val cs = cellSize()
        canvas.drawRect(c[0] - cs / 2, c[1] - cs / 2, c[0] + cs / 2, c[1] + cs / 2, paint)
    }

    override fun drawArrow(canvas: Canvas, from: Int, to: Int, paint: Paint) {
        val a = squareCenter(from); val b = squareCenter(to)
        val cs = cellSize()
        val dx = b[0] - a[0]; val dy = b[1] - a[1]
        val len = kotlin.math.sqrt(dx * dx + dy * dy)
        if (len < 1f) return
        val ux = dx / len; val uy = dy / len
        val startOff = cs * 0.32f
        val headLen = cs * 0.42f
        val shaftEnd = len - headLen
        canvas.drawLine(a[0] + ux * startOff, a[1] + uy * startOff,
            a[0] + ux * shaftEnd, a[1] + uy * shaftEnd, paint)
        // Đầu mũi tên
        val p = Path()
        p.moveTo(a[0] + ux * (len - startOff * 0.6f), a[1] + uy * (len - startOff * 0.6f))
        p.lineTo(a[0] + ux * shaftEnd - uy * cs * 0.18f, a[1] + uy * shaftEnd + ux * cs * 0.18f)
        p.lineTo(a[0] + ux * shaftEnd + uy * cs * 0.18f, a[1] + uy * shaftEnd - ux * cs * 0.18f)
        p.close()
        val fill = Paint(paint).apply { style = Paint.Style.FILL }
        canvas.drawPath(p, fill)
    }
}
