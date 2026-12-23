package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent

/**
 * Bàn cờ 9×10 cho CỜ ÚP kiểu Ziga (dùng lại bàn cờ tướng + vẽ quân úp mặt sau).
 * Chạm quân ÚP của mình = hiện các ô ĐI MÙ (quân đi theo luật ô danh nghĩa,
 * đến nơi mở mặt ngẫu nhiên); chạm quân đã lật = đi/ăn bình thường.
 */
class BanqiBoardView(ctx: Context) : XiangqiBoardView(ctx) {

    override fun drawPieceRaw(canvas: Canvas, piece: Int, x: Float, y: Float, scale: Float) {
        val r = pieceDrawSize() / 2f * scale
        if (com.daisuco.co.engine.banqi.BanqiC.isHidden(piece)) {
            PieceArt.drawBanqiBack(canvas, x, y, r)
        } else {
            PieceArt.drawXiangqiPiece(canvas, x, y, r, piece)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        return try {
            handleBanqiTouch(e)
        } catch (t: Throwable) {
            android.util.Log.e("BanqiBoard", "touch error", t)
            com.daisuco.co.util.CrashLog.log(t)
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
                // Quân CỦA MÌNH (úp hay ngửa): chọn — quân úp hiện ô đi mù
                if (pc != 0 && ad.isPlayerTurn() &&
                    (com.daisuco.co.engine.banqi.BanqiC.colorOf(pc)) == ad.playerColor()
                ) {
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

    /** Dọn/đặt selection từ ngoài (mặc định -1 = xóa) */
    fun selectPending(sq: Int) {
        if (sq < 0) { clearSel(); invalidate(); return }
        selected = sq
        targets = adapter?.legalFrom(sq) ?: emptyList()
        invalidate()
    }
}
