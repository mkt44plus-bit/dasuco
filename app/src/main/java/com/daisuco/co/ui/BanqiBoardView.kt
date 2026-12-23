package com.daisuco.co.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent

/**
 * Bàn cờ 9×10 cho CỜ ÚP (dùng lại bàn cờ tướng + vẽ quân úp mặt sau).
 * Chạm quân ÚP của mình = chọn ô ĐI MÙ (quân đi theo luật ô danh nghĩa, đến
 * nơi mở mặt ngẫu nhiên); chạm LẠI quân đó = LẬT tại chỗ; chạm quân đã lật = đi/ăn.
 */
class BanqiBoardView(ctx: Context) : XiangqiBoardView(ctx) {

    /** Adapter thêm lật quân cho cờ úp */
    interface BanqiTap {
        fun tryFlipTap(sq: Int): Boolean
        /** Pha pending: ô quân vừa lật đang phải đi */
        fun pendingSq(): Int
    }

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
                val tap = ad as? BanqiTap
                // Quân úp CỦA MÌNH (chưa pending): chạm 1 = chọn ô ĐI MÙ; chạm LẠI = LẬT tại chỗ
                if (pc != 0 && com.daisuco.co.engine.banqi.BanqiC.isHidden(pc) && tap != null &&
                    (com.daisuco.co.engine.banqi.BanqiC.colorOf(pc)) == ad.playerColor() &&
                    tap.pendingSq() < 0 && ad.isPlayerTurn()
                ) {
                    if (selected == sq) {
                        // Lật xong: KHÔNG clearSel — selectPending (gọi trong callback)
                        // đã chọn sẵn quân vừa lật kèm các ô đi; xóa là mất chuẩn pending!
                        if (tap.tryFlipTap(sq)) { invalidate(); return true }
                        return true
                    }
                    select(sq)
                    dragging = true; dragSq = sq
                    dragX = e.x; dragY = e.y
                    invalidate()
                    return true
                }
                // Quân của mình đã lật → chọn (kể cả pha pending)
                if (pc != 0 && ad.isPlayerTurn() &&
                    (com.daisuco.co.engine.banqi.BanqiC.colorOf(pc)) == ad.playerColor() &&
                    !com.daisuco.co.engine.banqi.BanqiC.isHidden(pc)
                ) {
                    select(sq)
                    dragging = true; dragSq = sq
                    dragX = e.x; dragY = e.y
                    invalidate()
                    return true
                }
                clearSel()
                // Đang phải đi quân vừa lật (pending): bấm đâu cũng đưaSelection về quân đó
                val psq = tap?.pendingSq() ?: -1
                if (psq >= 0 && ad.isPlayerTurn()) select(psq) else invalidate()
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

    /** Pha pending: tự chọn quân vừa lật để người chơi thấy ngay quân đó phải đi */
    fun selectPending(sq: Int) {
        if (sq < 0) { clearSel(); invalidate(); return }
        selected = sq
        targets = adapter?.legalFrom(sq) ?: emptyList()
        invalidate()
    }
}
