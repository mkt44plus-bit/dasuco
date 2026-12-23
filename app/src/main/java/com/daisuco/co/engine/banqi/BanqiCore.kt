package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * CỜ ÚP (Banqi / 暗棋) — bàn 4×8 = 32 ô, 32 quân úp xáo trộn.
 *
 * Mã quân (Int): type 1..7 (Tướng,Sĩ,Tượng,Xe,Mã,Pháo,Chốt — dùng lại const của XqC)
 *   + màu << 3 (0 = Đỏ, 1 = Đen)
 *   + bit ẨN << 4 (0x10 = quân đang úp)
 * Ô trống = 0.
 *
 * Luật (chuẩn phổ biến):
 *  • Lượt đi: LẬT 1 quân úp (thành màu mình) HOẶC đi/ăn bằng quân đã lật
 *  • Mọi quân đi 1 ô ngang/dọc; riêng PHÁO đi ngang/dọc nhiều ô đường trống
 *  • Ăn: theo hạng Tướng>Sĩ>Tượng>Xe>Mã>Pháo>Chốt, cùng cấp ăn được,
 *    NGOẠI LỆ: Chốt ăn được Tướng; PHÁO ăn bằng ngòi (nhảy đúng 1 quân bất kỳ,
 *    kể quân úp) và PHÁO KHÔNG ăn được Chốt
 *  • Quân úp: không bị ăn, chặn đường, làm ngòi được
 *  • Thua: hết quân đã lật + hết quân úp để lật (không còn nước)
 */
object BanqiC {
    const val COLS = 4
    const val ROWS = 8
    const val SIZE = 32

    const val HIDDEN = 0x10
    const val RED = 0
    const val BLACK = 1

    fun colorOf(pc: Int) = (pc shr 3) and 1
    fun typeOf(pc: Int) = pc and 7
    fun isHidden(pc: Int) = (pc and HIDDEN) != 0
    fun hiddenPiece(type: Int, color: Int) = type or (color shl 3) or HIDDEN
    fun openPiece(type: Int, color: Int) = type or (color shl 3)

    fun mv(from: Int, to: Int, flip: Boolean): Int = from or (to shl 5) or (if (flip) (1 shl 10) else 0)
    fun from(m: Int) = m and 31
    fun to(m: Int) = (m shr 5) and 31
    fun isFlip(m: Int) = (m shr 10) and 1 == 1

    /** att/def là MÃ QUÂN ĐÃ LẬT. Lưu ý: code nhỏ = hạng LỚN (Tướng=1 … Chốt=7) */
    fun canCapture(att: Int, def: Int): Boolean {
        val ta = att and 7
        val td = def and 7
        if (ta == XqC.C && td == XqC.P) return false // pháo KHÔNG ăn chốt (kể cả kề nhau)
        if (ta == XqC.P && td == XqC.K) return true  // chốt ăn tướng (ngoại lệ)
        return RANK[ta] >= RANK[td]                  // hạng lớn/cùng hạng ăn được (R > H!)
    }

    /** PHÁO ăn bằng ngòi: được ăn MỌI quân ĐÃ LẬT (kể cả Tướng), chỉ KHÔNG ăn Chốt */
    // Thứ hạng ăn quân theo TYPE (Xe > Mã dù code Mã < code Xe!)
    val RANK = intArrayOf(0, 7, 6, 5, 3, 4, 2, 1) // index = type: K=7, A=6, E=5, H=3, R=4, C=2, P=1 (XE > MÃ!)

    fun cannonCanCapture(def: Int): Boolean {
        return (def and 7) != XqC.P
    }

    fun row(s: Int) = s / COLS
    fun col(s: Int) = s % COLS

    // Giá trị tương đối cho AI (Xe mạnh nhất thực chiến; Tướng hạng cao nhưng bị Chốt săn)
    val VALUE = intArrayOf(0, 430, 170, 190, 500, 300, 270, 95) // K,A,E,R,H,C,S
}

class BanqiPosition private constructor() {
    val b = IntArray(BanqiC.SIZE)
    var turn = BanqiC.RED
    val undone = ArrayList<Pair<IntArray, Int>>() // (bản sao bàn, lượt) cho Đi lại

    /** Bộ 32 quân úp xáo trộn */
    companion object {
        fun fresh(): BanqiPosition {
            val p = BanqiPosition()
            val pool = ArrayList<Int>()
            for (color in 0..1) {
                pool.add(BanqiC.hiddenPiece(XqC.K, color))
                repeat(2) { pool.add(BanqiC.hiddenPiece(XqC.A, color)) }
                repeat(2) { pool.add(BanqiC.hiddenPiece(XqC.E, color)) }
                repeat(2) { pool.add(BanqiC.hiddenPiece(XqC.R, color)) }
                repeat(2) { pool.add(BanqiC.hiddenPiece(XqC.H, color)) }
                repeat(2) { pool.add(BanqiC.hiddenPiece(XqC.C, color)) }
                repeat(5) { pool.add(BanqiC.hiddenPiece(XqC.P, color)) }
            }
            pool.shuffle(java.util.Random())
            for (s in 0 until BanqiC.SIZE) p.b[s] = pool[s]
            return p
        }
    }

    fun copyBoard(): IntArray = b.copyOf()

    fun restore(board: IntArray, turn: Int) {
        System.arraycopy(board, 0, b, 0, BanqiC.SIZE)
        this.turn = turn
    }

    /** 4 ô kề (ngang/dọc) trong bàn */
    fun neighbors(s: Int): IntArray {
        val out = ArrayList<Int>(4)
        val r = BanqiC.row(s); val c = BanqiC.col(s)
        if (r > 0) out.add(s - BanqiC.COLS)
        if (r < BanqiC.ROWS - 1) out.add(s + BanqiC.COLS)
        if (c > 0) out.add(s - 1)
        if (c < BanqiC.COLS - 1) out.add(s + 1)
        return out.toIntArray()
    }

    /** Toàn bộ nước đi hợp lệ cho `turn` (gồm cả LẬT) */
    fun legalActions(): ArrayList<Int> {
        val out = ArrayList<Int>()
        // Lật quân úp
        for (s in 0 until BanqiC.SIZE) {
            if (b[s] != 0 && BanqiC.isHidden(b[s])) out.add(BanqiC.mv(s, s, flip = true))
        }
        // Đi / ăn bằng quân mình đã lật
        for (s in 0 until BanqiC.SIZE) {
            val pc = b[s]
            if (pc == 0 || BanqiC.isHidden(pc) || XqC.colorOf(pc) != turn) continue
            if (XqC.typeOf(pc) == XqC.C) {
                // PHÁO: trượt nhiều ô; ăn bằng ngòi (đúng 1 quân chặn)
                for (d in intArrayOf(-BanqiC.COLS, BanqiC.COLS, -1, 1)) {
                    var t = s + d
                    var screen = false
                    while (t in 0 until BanqiC.SIZE) {
                        // cản biên ngang
                        if (d == -1 && BanqiC.col(t) == BanqiC.COLS - 1) break
                        if (d == 1 && BanqiC.col(t) == 0) break
                        val tp = b[t]
                        if (tp == 0) {
                            if (!screen) out.add(BanqiC.mv(s, t, flip = false))
                        } else if (!screen) {
                            screen = true // ngòi (bất kỳ quân nào, kể quân úp)
                        } else {
                            // quân sau ngòi: nếu quân địch ĐÃ LẬT và KHÔNG phải chốt → pháo ăn
                            if (!BanqiC.isHidden(tp) && XqC.colorOf(tp) != turn && BanqiC.cannonCanCapture(tp)) {
                                out.add(BanqiC.mv(s, t, flip = false))
                            }
                            break
                        }
                        t += d
                    }
                }
            } else {
                for (t in neighbors(s)) {
                    val tp = b[t]
                    if (tp == 0) out.add(BanqiC.mv(s, t, flip = false))
                    else if (!BanqiC.isHidden(tp) && XqC.colorOf(tp) != turn && BanqiC.canCapture(pc, tp)) {
                        out.add(BanqiC.mv(s, t, flip = false))
                    }
                }
            }
        }
        return out
    }

    /** Thực hiện nước (đã hợp lệ). Trả về quân bị ăn (0 nếu không ăn) */
    fun make(m: Int): Int {
        val from = BanqiC.from(m); val to = BanqiC.to(m)
        val captured = if (BanqiC.isFlip(m)) 0 else b[to]
        undone.add(Pair(copyBoard(), turn))
        if (BanqiC.isFlip(m)) {
            b[from] = b[from] and BanqiC.HIDDEN.inv() // lật mở
        } else {
            b[to] = b[from]
            b[from] = 0
        }
        turn = 1 - turn
        return captured
    }

    /** Đi lại 1 nước (lấy từ stack undone) */
    fun undoOne(): Boolean {
        val u = undone.removeLastOrNull() ?: return false
        restore(u.first, u.second)
        return true
    }

    /** Số quân ĐÃ LẬT còn trên bàn của mỗi màu */
    fun openCount(color: Int): Int {
        var n = 0
        for (s in 0 until BanqiC.SIZE) {
            val pc = b[s]
            if (pc != 0 && !BanqiC.isHidden(pc) && XqC.colorOf(pc) == color) n++
        }
        return n
    }

    /** Số quân úp còn trên bàn */
    fun hiddenCount(): Int {
        var n = 0
        for (s in 0 until BanqiC.SIZE) if (b[s] != 0 && BanqiC.isHidden(b[s])) n++
        return n
    }
}
