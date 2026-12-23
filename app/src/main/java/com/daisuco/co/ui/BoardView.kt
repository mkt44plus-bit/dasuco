package com.daisuco.co.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min

/**
 * View bàn cờ cơ sở: xử lý chạm chọn/kéo/quăng quân, highlight nước cuối,
 * các nước hợp lệ, chiếu nhấp nháy, mũi tên gợi ý, animation di chuyển/ăn quân.
 * Lớp con vẽ nền bàn + vẽ quân + quy đổi tọa độ ô ↔ pixel.
 */
abstract class BoardView(ctx: Context) : View(ctx) {

    interface Adapter {
        fun isPlayerTurn(): Boolean
        fun pieceAt(sq: Int): Int
        fun legalFrom(sq: Int): List<Int>
        fun tryMove(from: Int, to: Int): Boolean
        fun playerColor(): Int
    }

    var adapter: Adapter? = null
    var flipped = false
    var locked = false // đang trong dialog kết thúc

    // Trạng thái hiển thị
    var selected = -1
    var targets = emptyList<Int>()
    var lastMoveFrom = -1
    var lastMoveTo = -1
    var checkSquare = -1

    // Animation nước đi
    private var animPiece = 0
    private var animFromX = 0f; private var animFromY = 0f
    private var animToX = 0f; private var animToY = 0f
    private var animT = 1f
    private var animHideSq = -1 // ô đích bị ẩn quân trong khi animate
    private var animators = ArrayList<ValueAnimator>()

    // Hiệu ứng quân bị ăn mờ dần
    private var fadePiece = 0
    private var fadeX = 0f; private var fadeY = 0f
    private var fadeT = 0f

    // Kéo quân (protected để bàn cờ úp dùng logic chạm riêng)
    protected var dragging = false
    protected var dragSq = -1
    protected var dragX = 0f; protected var dragY = 0f

    protected val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    protected val lastMovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x55EDC258 }
    protected val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xAA4CAF7D.toInt()
    }

    // ---------- Hình học (lớp con cài đặt) ----------
    abstract fun squareCenter(sq: Int): FloatArray // [x, y] px
    abstract fun squareAt(x: Float, y: Float): Int // -1 nếu ngoài
    abstract fun cellSize(): Float
    abstract fun drawBoardSurface(canvas: Canvas)
    abstract fun drawPieceAt(canvas: Canvas, sq: Int, x: Float, y: Float, scale: Float = 1f)
    abstract fun drawStaticPieces(canvas: Canvas, hideSq: Int)
    abstract fun drawExtraDecor(canvas: Canvas)
    abstract fun drawSquareMark(canvas: Canvas, sq: Int, paint: Paint, inset: Float = 0f)
    abstract fun drawSquareGlow(canvas: Canvas, sq: Int, paint: Paint)
    abstract fun drawArrow(canvas: Canvas, from: Int, to: Int, paint: Paint)
    abstract fun pieceDrawSize(): Float

    override fun onDraw(canvas: Canvas) {
        drawBoardSurface(canvas)
        drawExtraDecor(canvas)

        // Nước cuối
        if (lastMoveFrom >= 0) drawSquareMark(canvas, lastMoveFrom, lastMovePaint, 0.06f)
        if (lastMoveTo >= 0) drawSquareMark(canvas, lastMoveTo, lastMovePaint, 0.06f)
        // Chiếu: hào quang đỏ
        if (checkSquare >= 0) {
            val c = squareCenter(checkSquare)
            val r = cellSize() * 0.8f
            checkPaint.shader = RadialGradient(c[0], c[1], r, 0x88E5534B, 0x00E5534B, Shader.TileMode.CLAMP)
            drawSquareGlow(canvas, checkSquare, checkPaint)
        }
        // Chọn + nước hợp lệ
        if (selected >= 0) {
            ringPaint.color = 0xFFEDC258.toInt()
            ringPaint.strokeWidth = cellSize() * 0.07f
            drawSquareMark(canvas, selected, ringPaint, 0.10f)
            dotPaint.color = 0x66333333
            for (t in targets) {
                val c = squareCenter(t)
                if ((adapter?.pieceAt(t) ?: 0) != 0) {
                    // ô có quân (ăn): vẽ vòng
                    ringPaint.color = 0x88E5534B.toInt()
                    ringPaint.strokeWidth = cellSize() * 0.08f
                    drawSquareMark(canvas, t, ringPaint, 0.12f)
                } else {
                    canvas.drawCircle(c[0], c[1], cellSize() * 0.12f, dotPaint)
                }
            }
        }
        // Mũi tên gợi ý
        if (hintFrom >= 0 && hintTo >= 0) {
            hintPaint.strokeWidth = cellSize() * 0.10f
            drawArrow(canvas, hintFrom, hintTo, hintPaint)
        }

        drawStaticPieces(canvas, animHideSq)

        // Quân bị ăn mờ dần
        if (fadePiece != 0 && fadeT < 1f) {
            val r = cellSize()
            val sc = canvas.saveLayerAlpha(
                fadeX - r, fadeY - r, fadeX + r, fadeY + r,
                ((1f - fadeT) * 255).toInt().coerceIn(0, 255)
            )
            drawPieceRaw(canvas, fadePiece, fadeX, fadeY, 1f + fadeT * 0.25f)
            canvas.restoreToCount(sc)
        }
        // Quân đang animate
        if (animPiece != 0 && animT < 1f) {
            val t = animT
            val x = animFromX + (animToX - animFromX) * t
            val y = animFromY + (animToY - animFromY) * t - (0.12f * cellSize() * kotlin.math.sin(Math.PI * t).toFloat())
            drawPieceRaw(canvas, animPiece, x, y, 1.08f)
        }
        // Quân đang kéo
        if (dragging && dragSq >= 0) {
            val pc = adapter?.pieceAt(dragSq) ?: 0
            if (pc != 0) drawPieceRaw(canvas, pc, dragX, dragY - cellSize() * 0.1f, 1.12f)
        }
    }

    // BoardView không biết cấu trúc nước đi (chess/xiangqi khác nhau) → hook:
    var hintFrom: Int = -1
    var hintTo: Int = -1

    protected abstract fun drawPieceRaw(canvas: Canvas, piece: Int, x: Float, y: Float, scale: Float)

    fun animateMove(piece: Int, from: Int, to: Int, captured: Boolean, capturedPiece: Int = piece) {
        cancelAnims()
        // Hủy animator giữa chừng KHÔNG chạy update-listener → state cũ phải
        // được zero-out, nếu không sẽ: quân ảo đóng băng vĩnh viễn trên bàn
        // (animPiece/animT treo) và ô đích bị che mất (animHideSq treo).
        animPiece = 0; animHideSq = -1; animT = 1f
        fadePiece = 0; fadeT = 1f
        val a = squareCenter(from); val b = squareCenter(to)
        animPiece = piece
        animFromX = a[0]; animFromY = a[1]
        animToX = b[0]; animToY = b[1]
        animHideSq = to
        if (captured) {
            fadePiece = capturedPiece
            fadeX = b[0]; fadeY = b[1]; fadeT = 0f
        }
        animT = 0f
        val va = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                animT = it.animatedValue as Float
                if (fadePiece != 0) fadeT = animT
                invalidate()
                if (animT >= 1f) { animPiece = 0; animHideSq = -1 }
            }
        }
        animators.add(va)
        va.start()
        // Xóa mũi tên gợi ý khi có nước mới
        hintFrom = -1; hintTo = -1
    }

    private fun cancelAnims() {
        for (a in animators) a.cancel()
        animators.clear()
    }

    fun showHint(from: Int, to: Int) {
        hintFrom = from; hintTo = to
        val va = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2600
            addUpdateListener {
                invalidate()
                if (it.animatedFraction >= 1f) { hintFrom = -1; hintTo = -1 }
            }
        }
        cancelAnims()
        animators.add(va)
        va.start()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        return try {
            handleTouch(e)
        } catch (t: Throwable) {
            android.util.Log.e("BoardView", "touch error", t)
            com.daisuco.co.util.CrashLog.log(t)
            true
        }
    }

    private fun handleTouch(e: MotionEvent): Boolean {
        if (locked) return false
        val ad = adapter ?: return false
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                val sq = squareAt(e.x, e.y)
                if (sq < 0) return false
                val pc = ad.pieceAt(sq)
                if (selected >= 0 && targets.contains(sq)) {
                    // tap vào ô đích
                    ad.tryMove(selected, sq)
                    clearSel()
                    return true
                }
                if (pc != 0 && ad.isPlayerTurn() && (pc shr 3) == ad.playerColor()) {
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
                if (dragging) {
                    dragX = e.x; dragY = e.y
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    val drop = squareAt(e.x, e.y)
                    // Kéo-quăng hoặc chạm vào ô đích → đi; nhấc tay ngay tại chỗ → GIỮ lựa chọn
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

    fun resetDisplay() {
        clearSel(); cancelAnims()
        animPiece = 0; animHideSq = -1; fadePiece = 0; fadeT = 1f
        lastMoveFrom = -1; lastMoveTo = -1; checkSquare = -1; hintFrom = -1; hintTo = -1
        invalidate()
    }
}
