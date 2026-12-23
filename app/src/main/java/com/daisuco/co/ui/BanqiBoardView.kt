package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.MotionEvent

/**
 * Bàn CỜ ÚP 4×8: khung gỗ + lưới mảnh; quân úp vẽ MẶT SAU (không lộ màu),
 * quân đã lật dùng bộ vẽ cờ tướng. Chạm quân úp = lật; chạm quân mình = chọn,
 * chạm ô đích = đi/ăn.
 */
class BanqiBoardView(ctx: Context) : BoardView(ctx) {

    companion object {
        const val COLS = 4
        const val ROWS = 8
    }

    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Ui.XQ_LINE
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val markFill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        val cell = minOf(w / 4.6f, h / 8.6f)
        setMeasuredDimension((cell * 4.6f).toInt(), (cell * 8.6f).toInt())
    }

    override fun cellSize(): Float =
        minOf(measuredWidth / (COLS + 0.6f), measuredHeight / (ROWS + 0.6f))

    private fun boardW(): Float = COLS * cellSize()
    private fun boardH(): Float = ROWS * cellSize()
    private fun originX(): Float = (measuredWidth - boardW()) / 2f
    private fun originY(): Float = (measuredHeight - boardH()) / 2f

    private fun dispRow(r: Int) = if (flipped) ROWS - 1 - r else r
    private fun dispCol(cc: Int) = if (flipped) COLS - 1 - cc else cc
    private fun invRow(R: Int) = if (flipped) ROWS - 1 - R else R
    private fun invCol(C: Int) = if (flipped) COLS - 1 - C else C

    override fun squareCenter(sq: Int): FloatArray {
        val col = dispCol(BanqiCoHelper.col(sq)); val row = dispRow(BanqiCoHelper.row(sq))
        return floatArrayOf(originX() + col * cellSize() + cellSize() / 2f,
            originY() + row * cellSize() + cellSize() / 2f)
    }

    override fun squareAt(x: Float, y: Float): Int {
        val cc = ((x - originX()) / cellSize()).toInt()
        val rr = ((y - originY()) / cellSize()).toInt()
        if (cc < 0 || cc >= COLS || rr < 0 || rr >= ROWS) return -1
        val col = invCol(cc); val row = invRow(rr)
        return BanqiCoHelper.idx(row, col)
    }

    override fun drawBoardSurface(canvas: Canvas) {
        val c = cellSize()
        val ox = originX(); val oy = originY()
        // Nền gỗ + vân
        woodPaint.shader = android.graphics.LinearGradient(
            0f, oy, 0f, oy + boardH(),
            0xFFF2D6A2.toInt(), 0xFFDFB57C.toInt(), android.graphics.Shader.TileMode.CLAMP
        )
        val panel = Path().apply {
            addRoundRect(ox - c * 0.3f, oy - c * 0.3f, ox + boardW() + c * 0.3f, oy + boardH() + c * 0.3f,
                c * 0.25f, c * 0.25f, Path.Direction.CW)
        }
        canvas.drawPath(panel, woodPaint)
        // Vân gỗ dọc
        canvas.save()
        canvas.clipPath(panel)
        val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x15925F2B.toInt() }
        for (i in 0 until 8) {
            val gx = ox - c * 0.3f + (boardW() + c * 0.6f) * ((i + 0.5f) / 8f)
            val gp = Path()
            gp.moveTo(gx, oy - c * 0.3f)
            val seg = (boardH() + c * 0.6f) / 4f
            for (k in 1..4) {
                val xm = gx + kotlin.math.sin(i * 2.1f + k) * c * 0.18f
                gp.quadTo(xm, oy - c * 0.3f + seg * (k - 0.5f),
                    gx + kotlin.math.sin(i * 1.4f + k * 0.8f) * c * 0.12f,
                    oy - c * 0.3f + seg * k)
            }
            grain.strokeWidth = c * (0.05f + 0.03f * (i % 2))
            canvas.drawPath(gp, grain)
        }
        canvas.restore()
        // Khung kép quanh lưới
        framePaint.strokeWidth = c * 0.09f
        framePaint.color = 0x8C6B4A26.toInt()
        val m = c * 0.1f
        canvas.drawRect(ox - m, oy - m, ox + boardW() + m, oy + boardH() + m, framePaint)
        framePaint.strokeWidth = c * 0.02f
        framePaint.color = 0xFFC79A55.toInt()
        val m2 = m - c * 0.04f
        canvas.drawRect(ox - m2, oy - m2, ox + boardW() + m2, oy + boardH() + m2, framePaint)
        // Lưới 4×8
        gridPaint.strokeWidth = c * 0.028f
        for (r in 0..ROWS) {
            val y = oy + r * c
            canvas.drawLine(ox, y, ox + boardW(), y, gridPaint)
        }
        for (cc in 0..COLS) {
            val x = ox + cc * c
            canvas.drawLine(x, oy, x, oy + boardH(), gridPaint)
        }
    }

    override fun drawExtraDecor(canvas: Canvas) {}

    override fun drawStaticPieces(canvas: Canvas, hideSq: Int) {
        val ad = adapter ?: return
        for (sq in 0 until BanqiCoHelper.SIZE) {
            if (sq == hideSq) continue
            val pc = ad.pieceAt(sq)
            if (pc != 0) {
                val ctr = squareCenter(sq)
                drawPieceRaw(canvas, pc, ctr[0], ctr[1], 1f)
            }
        }
    }

    override fun drawPieceAt(canvas: Canvas, sq: Int, x: Float, y: Float, scale: Float) {
        val ad = adapter ?: return
        val pc = ad.pieceAt(sq)
        if (pc != 0) drawPieceRaw(canvas, pc, x, y, scale)
    }

    override fun drawPieceRaw(canvas: Canvas, piece: Int, x: Float, y: Float, scale: Float) {
        val r = pieceDrawSize() / 2f * scale
        if (com.daisuco.co.engine.banqi.BanqiC.isHidden(piece)) {
            PieceArt.drawBanqiBack(canvas, x, y, r)
        } else {
            PieceArt.drawXiangqiPiece(canvas, x, y, r, piece)
        }
    }

    override fun pieceDrawSize(): Float = cellSize() * 0.9f

    override fun drawSquareMark(canvas: Canvas, sq: Int, paint: Paint, inset: Float) {
        val ctr = squareCenter(sq)
        val r = cellSize() * (0.5f - inset) * (if (paint.style == Paint.Style.STROKE) 0.92f else 1.1f)
        canvas.drawCircle(ctr[0], ctr[1], r, paint)
    }

    override fun drawSquareGlow(canvas: Canvas, sq: Int, paint: Paint) {
        val ctr = squareCenter(sq)
        canvas.drawCircle(ctr[0], ctr[1], cellSize() * 0.8f, paint)
    }

    override fun drawArrow(canvas: Canvas, from: Int, to: Int, paint: Paint) {
        val a = squareCenter(from); val b = squareCenter(to)
        canvas.drawLine(a[0], a[1], b[0], b[1], paint)
    }

    // ---------- Chạm riêng cho cờ úp ----------
    override fun onTouchEvent(e: MotionEvent): Boolean {
        return try {
            handleBanqiTouch(e)
        } catch (t: Throwable) {
            android.util.Log.e("BanqiBoard", "touch error", t)
            true
        }
    }

    private fun handleBanqiTouch(e: MotionEvent): Boolean {
        if (locked) return false
        val ad = adapter ?: return false
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                val sq = squareAt(e.x, e.y)
                if (sq < 0) return false
                val pc = ad.pieceAt(sq)
                // Ô đích khi đang chọn
                if (selected >= 0 && targets.contains(sq)) {
                    if (ad.tryMove(selected, sq)) { clearSel(); invalidate(); return true }
                }
                // Quân úp: chạm là LẬT (khi không có selection để tránh nhầm)
                if (pc != 0 && com.daisuco.co.engine.banqi.BanqiC.isHidden(pc)) {
                    clearSel()
                    if (ad is BanqiTap) {
                        if (ad.tryFlipTap(sq)) { invalidate(); return true }
                    }
                    invalidate()
                    return true
                }
                // Quân của mình đã lật: chọn
                if (pc != 0 && ad.isPlayerTurn() && (com.daisuco.co.engine.banqi.BanqiC.colorOf(pc)) == ad.playerColor()) {
                    select(sq)
                    dragging = true; dragSq = sq
                    dragX = e.x; dragY = e.y
                    invalidate()
                    return true
                }
                clearSel(); invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) { dragX = e.x; dragY = e.y; invalidate(); return true }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    val drop = squareAt(e.x, e.y)
                    val moved = drop >= 0 && drop != dragSq && targets.contains(drop) && ad.tryMove(dragSq, drop)
                    dragSq = -1
                    if (moved) clearSel()
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(e)
    }

    private fun select(sq: Int) {
        val ad = adapter ?: return
        selected = sq
        targets = ad.legalFrom(sq)
        SoundFx.play(SoundFx.SELECT)
        invalidate()
    }

    private fun clearSel() {
        selected = -1
        targets = emptyList()
    }

    /** Adapter cờ úp cần thêm lật quân */
    interface BanqiTap {
        fun tryFlipTap(sq: Int): Boolean
    }
}

/** Tiện ích tĩnh cho Banqi (tránh phụ thuộc lẫn nhau view/engine) */
object BanqiCoHelper {
    const val SIZE = 32
    fun idx(row: Int, col: Int) = row * 4 + col
    fun row(s: Int) = s / 4
    fun col(s: Int) = s % 4
}
