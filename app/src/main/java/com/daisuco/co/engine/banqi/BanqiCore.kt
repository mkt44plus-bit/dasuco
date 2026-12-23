package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * CỜ ÚP kiểu VIỆT NAM — bàn 9×10 đầy đủ, quân đứng vị trí cờ tướng chuẩn,
 * TẤT CẢ úp mặt và LOẠI QUÂN được XÁO NGẪU NHIÊN trong mỗi bên:
 *  • LẬT 1 quân úp của mình → mở mặt LOẠI THẬT (bất ngờ) rồi ĐI NGAY quân đó
 *    (nếu không có nước đi hợp lệ cho quân vừa lật → mất lượt)
 *  • HOẶC ĐI MÙ 1 quân úp của mình: quân đi theo luật của Ô nó đang đứng
 *    (ô tốt tiến 1, ô mã đi chữ L, ô xe đi thẳng…); đến nơi quân MỞ MẶT ra
 *    loại thật ngẫu nhiên — đi ô tốt mà lộ ra MÃ!
 *  • HOẶC đi/ăn 1 quân ĐÃ LẬT của mình — đi TỰ DO khắp bàn theo hình nước
 *    của quân đó: sĩ chéo 1 ô không nhốt trong cung, tượng chéo 2 ô QUA SÔNG
 *    được (vẫn cản mắt), tướng 1 ô thẳng không còn bó trong cung
 *  • ĂN NHƯ CỜ TƯỚNG THƯỜNG: quân địch CÒN ÚP cũng ăn được (không biết ăn
 *    trúng gì — ăn trúng Tướng úp = thắng luôn!); quân nhà dù úp chỉ chặn
 *  • Quân úp vẫn làm ngòi pháo, cản chân mã, chắn mắt tượng bình thường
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

/** Mã nước cờ úp: from | to<<7 | flip<<14 | blind<<15 */
object BanqiMV {
    fun mv(from: Int, to: Int, flip: Boolean, blind: Boolean = false): Int =
        from or (to shl 7) or (if (flip) (1 shl 14) else 0) or (if (blind) (1 shl 15) else 0)
    fun from(m: Int) = m and 127
    fun to(m: Int) = (m shr 7) and 127
    fun isFlip(m: Int) = (m shr 14) and 1 == 1
    fun isBlind(m: Int) = (m shr 15) and 1 == 1
}

class BanqiXQ {
    val b = IntArray(90)
    var turn = XqC.RED
    var pending = -1          // ô quân vừa lật, phải đi quân đó (nếu có nước)
    val undone = ArrayList<Triple<IntArray, Int, Int>>() // (bàn, pending, turn)

    /** Setup chuẩn cờ tướng, tất cả úp mặt, XÁO LOẠI QUÂN ngẫu nhiên trong mỗi bên */
    companion object {
        private val BACK = intArrayOf(XqC.R, XqC.H, XqC.E, XqC.A, XqC.K, XqC.A, XqC.E, XqC.H, XqC.R)

        /** 32 ô xuất phát chuẩn, chia theo bên */
        private fun squaresOf(color: Int): ArrayList<Int> {
            val out = ArrayList<Int>()
            val backRow = if (color == XqC.BLACK) 0 else 9
            val cannonRow = if (color == XqC.BLACK) 2 else 7
            val pawnRow = if (color == XqC.BLACK) 3 else 6
            for (c in 0 until 9) out.add(backRow * 9 + c)
            out.add(cannonRow * 9 + 1); out.add(cannonRow * 9 + 7)
            for (c in 0 until 9 step 2) out.add(pawnRow * 9 + c)
            return out
        }

        /** Bộ 16 loại quân của một bên, xáo ngẫu nhiên */
        private fun shuffledTypes(): ArrayList<Int> {
            val set = ArrayList<Int>()
            BACK.forEach { set.add(it) }
            set.add(XqC.C); set.add(XqC.C)
            repeat(5) { set.add(XqC.P) }
            set.shuffle()
            return set
        }

        /** Loại quân DANH NGHĨA của ô s (theo thế cờ chuẩn) — dùng cho đi mù */
        fun nominalType(s: Int): Int {
            val r = XqC.row(s); val c = XqC.col(s)
            return when {
                r == 0 || r == 9 -> BACK[c]
                (r == 2 || r == 7) && (c == 1 || c == 7) -> XqC.C
                (r == 3 || r == 6) && c % 2 == 0 -> XqC.P
                else -> 0
            }
        }

        fun fresh(): BanqiXQ {
            val p = BanqiXQ()
            val redSq = squaresOf(XqC.RED); val blackSq = squaresOf(XqC.BLACK)
            val redT = shuffledTypes(); val blackT = shuffledTypes()
            for (i in 0 until 16) {
                p.b[redSq[i]] = BanqiC.hiddenPiece(redT[i], XqC.RED)
                p.b[blackSq[i]] = BanqiC.hiddenPiece(blackT[i], XqC.BLACK)
            }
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

    /** Nước đi của quân tại s (luật cờ tướng đầy đủ).
     *  Quân đã lật: đi theo LOẠI THẬT. Quân úp + assumeType>0: đi theo loại danh nghĩa (đi mù).
     *  Đích hợp lệ: ô trống HOẶC quân địch ĐÃ LẬT. Quân úp chỉ chặn. */
    fun genPieceMoves(s: Int, assumeType: Int = 0): ArrayList<Int> {
        val out = ArrayList<Int>()
        val pc = b[s]
        if (pc == 0) return out
        if (assumeType <= 0 && BanqiC.isHidden(pc)) return out
        val type = if (assumeType > 0) assumeType else BanqiC.typeOf(pc)
        val stm = BanqiC.colorOf(pc)
        val r = XqC.row(s); val c = XqC.col(s)
        fun push(t: Int) {
            val tp = b[t]
            if (tp == 0) { out.add(t); return }
            if (BanqiC.colorOf(tp) == stm) return     // quân nhà (kể cả úp): chỉ chặn
            out.add(t)                                 // quân địch: ăn được cả khi CÒN ÚP
        }
        when (type) {
            XqC.K -> for (d in intArrayOf(-1, 1, -9, 9)) {
                val t = s + d
                if (t < 0 || t >= 90) continue
                if (d == -1 && c == 0) continue
                if (d == 1 && c == 8) continue
                push(t) // tướng đi 1 ô thẳng khắp bàn, không còn bó trong cung
            }
            XqC.A -> for (d in intArrayOf(-10, -8, 8, 10)) {
                val t = s + d
                if (t < 0 || t >= 90) continue
                if (kotlin.math.abs(XqC.col(t) - c) != 1) continue
                push(t) // sĩ chéo 1 ô LIÊN TỤC khắp bàn, không nhốt trong cung
            }
            XqC.E -> {
                val eyes = intArrayOf(-10, -8, 8, 10)
                val dests = intArrayOf(-20, -16, 16, 20)
                for (i in 0 until 4) {
                    val eye = s + eyes[i]; val t = s + dests[i]
                    if (t < 0 || t >= 90) continue
                    if (kotlin.math.abs(XqC.col(t) - c) != 2) continue
                    if (b[eye] != 0) continue
                    push(t) // tượng chéo 2 ô QUÀ SÔNG được, chỉ còn luật cản mắt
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
                val isCannon = type == XqC.C
                for (d in intArrayOf(-9, 9, -1, 1)) {
                    var t = s + d
                    var screen = false
                    while (t in 0 until 90) {
                        if (d == -1 && XqC.col(t) == 8) break
                        if (d == 1 && XqC.col(t) == 0) break
                        val tp = b[t]
                        if (!isCannon) {
                            if (tp == 0) out.add(t)
                            else { if (BanqiC.colorOf(tp) != stm) out.add(t); break }
                        } else {
                            if (!screen) {
                                if (tp == 0) out.add(t) else screen = true
                            } else {
                                if (tp != 0) {
                                    if (BanqiC.colorOf(tp) != stm) out.add(t) // qua ngòi ăn được cả quân úp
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
     *  - Không: mọi nước đi quân đã lật + với mỗi quân úp của mình:
     *    LẬT tại chỗ, hoặc ĐI MÙ theo luật ô danh nghĩa (mở mặt khi đến nơi) */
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
                if (mine) {
                    out.add(BanqiMV.mv(s, s, true)) // lật tại chỗ
                    val nt = nominalType(s)
                    if (nt > 0) for (t in genPieceMoves(s, nt)) out.add(BanqiMV.mv(s, t, false, blind = true))
                }
            } else if (mine) {
                for (t in genPieceMoves(s)) out.add(BanqiMV.mv(s, t, false))
            }
        }
        return out
    }

    /** Thực hiện hành động. Trả về quân bị ăn (0 nếu không).
     *  Lật → đặt pending. Đi mù → quân đến nơi thì mở mặt. */
    fun make(m: Int): Int {
        val from = BanqiMV.from(m); val to = BanqiMV.to(m)
        val flip = BanqiMV.isFlip(m); val blind = BanqiMV.isBlind(m)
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
            if (blind) b[to] = b[to] and BanqiC.HIDDEN.inv() // đi xong mở mặt loại thật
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
