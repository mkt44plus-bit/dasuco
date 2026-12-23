package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * CỜ ÚP kiểu VIỆT NAM — bàn 9×10 đầy đủ, quân đứng vị trí cờ tướng chuẩn,
 * TẤT CẢ úp mặt. Lượt đi:
 *  • LẬT 1 quân úp của mình (mở mặt) rồi ĐI NGAY quân đó theo luật cờ tướng
 *    đầy đủ (nếu không có nước đi hợp lệ cho quân vừa lật → mất lượt)
 *  • HOẶC đi/ăn 1 quân ĐÃ LẬT của mình như cờ tướng bình thường
 *  • Chỉ ăn được quân ĐÃ LẬT; quân úp chặn đường, làm ngòi pháo bình thường
 *  • ĂN TƯỚNG = THẮNG NGAY (không có chiếu/bí kiểu cờ thường)
 *  • Hết nước đi (không lật được, không đi được) = thua
 *
 * Mã quân: type 1..7 của XqC + màu<<3 + bit ẨN<<4 (0x10).
 */
object BanqiC {
    const val HIDDEN = 0x10
    const val RED = 0
    const val BLACK = 1

    fun colorOf(pc: Int) = (pc shr 3) and 1
    fun typeOf(pc: Int) = pc and 7
    fun isHidden(pc: Int) = (pc and HIDDEN) != 0
    fun hiddenPiece(type: Int, color: Int) = type or (color shl 3) or HIDDEN
    fun openPiece(type: Int, color: Int) = type or (color shl 3)
}

/** Mã nước cờ úp: from | to<<7 | flip<<14 */
object BanqiMV {
    fun mv(from: Int, to: Int, flip: Boolean): Int = from or (to shl 7) or (if (flip) (1 shl 14) else 0)
    fun from(m: Int) = m and 127
    fun to(m: Int) = (m shr 7) and 127
    fun isFlip(m: Int) = (m shr 14) and 1 == 1
}

class BanqiXQ {
    val b = IntArray(90)
    var turn = XqC.RED
    var pending = -1          // ô quân vừa lật, phải đi quân đó (nếu có nước)
    val undone = ArrayList<Triple<IntArray, Int, Int>>() // (bàn, pending, turn)

    /** Setup chuẩn cờ tướng, tất cả úp mặt */
    companion object {
        fun fresh(): BanqiXQ {
            val p = BanqiXQ()
            val back = intArrayOf(XqC.R, XqC.H, XqC.E, XqC.A, XqC.K, XqC.A, XqC.E, XqC.H, XqC.R)
            for (c in 0 until 9) p.b[0 * 9 + c] = BanqiC.hiddenPiece(back[c], XqC.BLACK)
            p.b[2 * 9 + 1] = BanqiC.hiddenPiece(XqC.C, XqC.BLACK); p.b[2 * 9 + 7] = BanqiC.hiddenPiece(XqC.C, XqC.BLACK)
            for (c in 0 until 9 step 2) p.b[3 * 9 + c] = BanqiC.hiddenPiece(XqC.P, XqC.BLACK)
            for (c in 0 until 9) p.b[9 * 9 + c] = BanqiC.hiddenPiece(back[c], XqC.RED)
            p.b[7 * 9 + 1] = BanqiC.hiddenPiece(XqC.C, XqC.RED); p.b[7 * 9 + 7] = BanqiC.hiddenPiece(XqC.C, XqC.RED)
            for (c in 0 until 9 step 2) p.b[6 * 9 + c] = BanqiC.hiddenPiece(XqC.P, XqC.RED)
            return p
        }
    }

    fun copyBoard(): IntArray = b.copyOf()

    fun restore(board: IntArray, pending: Int, turn: Int) {
        System.arraycopy(board, 0, b, 0, 90)
        this.pending = pending
        this.turn = turn
    }

    fun snapshot(): Triple<IntArray, Int, Int> = Triple(copyBoard(), pending, turn)

    /** Nước đi của QUÂN ĐÃ LẬT tại s (luật cờ tướng đầy đủ).
     *  Đích hợp lệ: ô trống HOẶC quân địch ĐÃ LẬT. Quân úp chỉ chặn. */
    fun genPieceMoves(s: Int): ArrayList<Int> {
        val out = ArrayList<Int>()
        val pc = b[s]
        if (pc == 0 || BanqiC.isHidden(pc)) return out
        val stm = XqC.colorOf(pc)
        val r = XqC.row(s); val c = XqC.col(s)
        fun push(t: Int) {
            val tp = b[t]
            if (tp == 0) { out.add(t); return }
            if (BanqiC.isHidden(tp)) return           // quân úp: chặn, không ăn được
            if (XqC.colorOf(tp) != stm) out.add(t)    // ăn quân địch đã lật
        }
        when (XqC.typeOf(pc)) {
            XqC.K -> for (d in intArrayOf(-1, 1, -9, 9)) {
                val t = s + d
                if (t < 0 || t >= 90) continue
                if (d == -1 && c == 0) continue
                if (d == 1 && c == 8) continue
                if (XqC.inPalace(t, stm)) push(t)
            }
            XqC.A -> for (d in intArrayOf(-10, -8, 8, 10)) {
                val t = s + d
                if (t < 0 || t >= 90) continue
                if (kotlin.math.abs(XqC.col(t) - c) != 1) continue
                if (XqC.inPalace(t, stm)) push(t)
            }
            XqC.E -> {
                val eyes = intArrayOf(-10, -8, 8, 10)
                val dests = intArrayOf(-20, -16, 16, 20)
                for (i in 0 until 4) {
                    val eye = s + eyes[i]; val t = s + dests[i]
                    if (t < 0 || t >= 90) continue
                    if (kotlin.math.abs(XqC.col(t) - c) != 2) continue
                    if (!XqC.ownHalf(t, stm)) continue
                    if (b[eye] != 0) continue
                    push(t)
                }
            }
            XqC.H -> {
                val moves = arrayOf(
                    intArrayOf(-2, -1, -1, 0), intArrayOf(-2, 1, -1, 0),
                    intArrayOf(2, -1, 1, 0), intArrayOf(2, 1, 1, 0),
                    intArrayOf(-1, -2, 0, -1), intArrayOf(1, -2, 0, -1),
                    intArrayOf(-1, 2, 0, 1), intArrayOf(1, 2, 0, 1)
                )
                for (mvv in moves) {
                    val tr = r + mvv[0]; val tc = c + mvv[1]
                    if (tr < 0 || tr > 9 || tc < 0 || tc > 8) continue
                    if (b[(r + mvv[2]) * 9 + (c + mvv[3])] != 0) continue // cản chân mã
                    push(tr * 9 + tc)
                }
            }
            XqC.R, XqC.C -> {
                val isCannon = XqC.typeOf(pc) == XqC.C
                for (d in intArrayOf(-9, 9, -1, 1)) {
                    var t = s + d
                    var screen = false
                    while (t in 0 until 90) {
                        if (d == -1 && XqC.col(t) == 8) break
                        if (d == 1 && XqC.col(t) == 0) break
                        val tp = b[t]
                        if (!isCannon) {
                            if (tp == 0) out.add(t)
                            else { if (!BanqiC.isHidden(tp) && XqC.colorOf(tp) != stm) out.add(t); break }
                        } else {
                            if (!screen) {
                                if (tp == 0) out.add(t) else screen = true
                            } else {
                                if (tp != 0) {
                                    if (!BanqiC.isHidden(tp) && XqC.colorOf(tp) != stm) out.add(t)
                                    break
                                }
                            }
                        }
                        t += d
                    }
                }
            }
            XqC.P -> {
                val fwd = if (stm == XqC.RED) -9 else 9
                val t = s + fwd
                if (t in 0 until 90) push(t)
                if (XqC.crossed(s, stm)) {
                    for (d in intArrayOf(-1, 1)) {
                        val tc = c + d
                        if (tc < 0 || tc > 8) continue
                        push(r * 9 + tc)
                    }
                }
            }
        }
        return out
    }

    /** Các hành động hợp lệ cho lượt `turn`:
     *  - Nếu đang pending (vừa lật): chỉ nước đi của quân đó
     *  - Không: mọi nước đi quân đã lật + LẬT mọi quân úp của mình */
    fun legalActions(): ArrayList<Int> {
        val out = ArrayList<Int>()
        if (pending >= 0) {
            for (t in genPieceMoves(pending)) out.add(BanqiMV.mv(pending, t, false))
            return out
        }
        for (s in 0 until 90) {
            val pc = b[s]
            if (pc == 0) continue
            val mine = BanqiC.colorOf(pc) == turn
            if (BanqiC.isHidden(pc)) {
                if (mine) out.add(BanqiMV.mv(s, s, true)) // lật
            } else if (mine) {
                for (t in genPieceMoves(s)) out.add(BanqiMV.mv(s, t, false))
            }
        }
        return out
    }

    /** Thực hiện hành động. Trả về quân bị ăn (0 nếu không). Lật → đặt pending. */
    fun make(m: Int): Int {
        val from = BanqiMV.from(m); val to = BanqiMV.to(m); val flip = BanqiMV.isFlip(m)
        undone.add(snapshot())
        val captured: Int
        if (flip) {
            captured = 0
            b[from] = b[from] and BanqiC.HIDDEN.inv()
            pending = from // phải đi quân vừa lật (nếu có nước; không thì mất lượt)
        } else {
            captured = b[to]
            b[to] = b[from]
            b[from] = 0
            pending = -1
            turn = 1 - turn
        }
        return captured
    }

    /** Sau khi lật: nếu quân vừa lật không có nước hợp lệ → mất lượt. Trả về true nếu đã pass */
    fun passIfStuck(): Boolean {
        if (pending < 0) return false
        if (genPieceMoves(pending).isEmpty()) {
            pending = -1
            turn = 1 - turn
            return true
        }
        return false
    }

    fun undoOne(): Boolean {
        val u = undone.removeLastOrNull() ?: return false
        restore(u.first, u.second, u.third)
        return true
    }
}
