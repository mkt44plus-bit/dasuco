package com.daisuco.co.engine.banqi

import com.daisuco.co.engine.xiangqi.XqC

/**
 * CỜ ÚP kiểu ZIGA — bàn 9×10 chuẩn:
 *  • 2 quân TƯỚNG NGỬA MẶT sẵn đúng vị trí cung; 30 quân còn lại XÁO NGẪU
 *    NHIÊN và úp mặt trên các ô xuất phát còn lại (mỗi bên 15 quân).
 *  • Quân úp chỉ có một cách hành động: ĐI MÙ — nước đầu đi theo luật của Ô
 *    nó đang đứng (ô tốt tiến 1, ô mã chữ L, ô xe thẳng…); đến nơi quân MỞ
 *    MẶT ra loại thật (hóa kiếp) — đi ô tốt mà lộ ra MÃ!
 *  • Quân đã lật đi theo đúng hình nước của quân đó, nhưng TỰ DO VÙNG:
 *    sĩ chéo 1 ô khắp bàn (Sĩ chiến), tượng chéo 2 ô QUA SÔNG (vẫn cản mắt),
 *    mã chữ L, xe thẳng, pháo trượt + ăn qua ngòi, tốt tiến/ngang sau sông.
 *  • TƯỚNG vẫn 1 ô thẳng trong cung + cấm LỘ MẶT (2 tướng không được nhìn
 *    nhau trên cột trống).
 *  • Ăn quân: quân địch CÒN ÚP cũng ăn được; quân nhà dù úp chỉ chặn.
 *  • CÓ CHIẾU: sau mỗi nước, nếu Tướng mình bị quân ngửa của địch tấn công
 *    (gồm lộ tướng) thì bắt buộc thoát chiếu; không thoát được = CHIẾU BÍ thua.
 *    Ăn trúng Tướng bằng quân úp đi mù = thắng luôn.
 *  • Hết nước đi (không có nước hợp lệ nào) = thua.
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

/** Mã nước cờ úp: from | to<<7 | blind<<15 */
object BanqiMV {
    fun mv(from: Int, to: Int, blind: Boolean = false): Int =
        from or (to shl 7) or (if (blind) (1 shl 15) else 0)
    fun from(m: Int) = m and 127
    fun to(m: Int) = (m shr 7) and 127
    fun isBlind(m: Int) = (m shr 15) and 1 == 1
}

class BanqiXQ {
    val b = IntArray(90)
    var turn = XqC.RED
    val undone = ArrayList<Pair<IntArray, Int>>() // (bàn, lượt)

    companion object {
        private val BACK = intArrayOf(XqC.R, XqC.H, XqC.E, XqC.A, XqC.K, XqC.A, XqC.E, XqC.H, XqC.R)

        fun generalSquare(color: Int): Int = if (color == XqC.BLACK) 4 else 85

        /** 15 ô xuất phát KHÔNG phải ô tướng, chia theo bên */
        private fun squaresOf(color: Int): ArrayList<Int> {
            val out = ArrayList<Int>()
            val backRow = if (color == XqC.BLACK) 0 else 9
            val cannonRow = if (color == XqC.BLACK) 2 else 7
            val pawnRow = if (color == XqC.BLACK) 3 else 6
            for (c in 0 until 9) if (c != 4) out.add(backRow * 9 + c)
            out.add(cannonRow * 9 + 1); out.add(cannonRow * 9 + 7)
            for (c in 0 until 9 step 2) out.add(pawnRow * 9 + c)
            return out
        }

        /** 15 loại quân (không có tướng) xáo ngẫu nhiên */
        private fun shuffledTypes(): ArrayList<Int> {
            val set = ArrayList<Int>()
            for (i in BACK.indices) if (i != 4) set.add(BACK[i])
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
            // 2 tướng NGỬA MẶT đúng vị trí cung
            p.b[generalSquare(XqC.BLACK)] = BanqiC.openPiece(XqC.K, XqC.BLACK)
            p.b[generalSquare(XqC.RED)] = BanqiC.openPiece(XqC.K, XqC.RED)
            // 30 quân còn lại úp + xáo trong mỗi bên
            val redSq = squaresOf(XqC.RED); val blackSq = squaresOf(XqC.BLACK)
            val redT = shuffledTypes(); val blackT = shuffledTypes()
            for (i in 0 until 15) {
                p.b[redSq[i]] = BanqiC.hiddenPiece(redT[i], XqC.RED)
                p.b[blackSq[i]] = BanqiC.hiddenPiece(blackT[i], XqC.BLACK)
            }
            return p
        }

        /** Hash bỏ qua LOẠI quân úp (chỉ thấy ô úp + màu): dùng cho học thế
         *  và seed AI — ván xáo khác nhau nhưng thế ngửa giống nhau vẫn khớp */
        fun blindHash(board: IntArray, turn: Int): Int {
            var h = turn * 131 + 7
            for (sq in 0 until 90) {
                val pc = board[sq]
                h = h * 31 + when {
                    pc == 0 -> 1
                    BanqiC.isHidden(pc) -> sq * 5 + BanqiC.colorOf(pc) * 2 + 3
                    else -> pc * 31 + sq
                }
            }
            return h
        }
    }

    fun copyBoard(): IntArray = b.copyOf()

    fun restore(board: IntArray, turn: Int) {
        System.arraycopy(board, 0, b, 0, 90)
        this.turn = turn
    }

    /** Ô Tướng của màu color (-1 nếu tướng đã bị ăn) */
    fun generalOf(color: Int): Int {
        for (s in 0 until 90) if (b[s] == BanqiC.openPiece(XqC.K, color)) return s
        return -1
    }

    /** Nước đi của quân tại s (luật cờ úp kiểu Ziga).
     *  Quân đã lật: đi theo LOẠI THẬT. Quân úp + assumeType>0: đi theo loại danh nghĩa (đi mù).
     *  Sĩ chiến / tượng chiến qua sông; tướng 1 ô thẳng trong cung.
     *  Đích hợp lệ: ô trống HOẶC quân địch (úp hay ngửa đều ăn được). Quân nhà chỉ chặn. */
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
                if (XqC.inPalace(t, stm)) push(t)
            }
            XqC.A -> for (d in intArrayOf(-10, -8, 8, 10)) {
                val t = s + d
                if (t < 0 || t >= 90) continue
                if (kotlin.math.abs(XqC.col(t) - c) != 1) continue
                push(t) // Sĩ chiến: chéo 1 ô LIÊN TỤC khắp bàn
            }
            XqC.E -> {
                val eyes = intArrayOf(-10, -8, 8, 10)
                val dests = intArrayOf(-20, -16, 16, 20)
                for (i in 0 until 4) {
                    val eye = s + eyes[i]; val t = s + dests[i]
                    if (t < 0 || t >= 90) continue
                    if (kotlin.math.abs(XqC.col(t) - c) != 2) continue
                    if (b[eye] != 0) continue
                    push(t) // Tượng chiến: chéo 2 ô QUÀ SÔNG, chỉ còn luật cản mắt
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

    /** Tướng màu `color` có đang bị quân NGỬA của địch tấn công không?
     *  Gồm cả LỘ TƯỚNG (2 tướng nhìn nhau trên cột trống). Quân úp không tính
     *  vì không ai biết loại thật của nó. */
    fun inCheck(color: Int): Boolean {
        val g = generalOf(color)
        if (g < 0) return false
        val eg = generalOf(1 - color)
        // Lộ tướng: cùng cột, giữa hoàn toàn trống
        if (eg >= 0 && XqC.col(eg) == XqC.col(g)) {
            val step = if (eg > g) 9 else -9
            var t = g + step
            var blocked = false
            while (t != eg) {
                if (b[t] != 0) { blocked = true; break }
                t += step
            }
            if (!blocked) return true
        }
        for (t in 0 until 90) {
            val q = b[t]
            if (q == 0 || BanqiC.isHidden(q) || BanqiC.colorOf(q) == color) continue
            if (BanqiC.typeOf(q) == XqC.K) continue // tướng địch chỉ tính qua lộ tướng ở trên
            if (genPieceMoves(t).contains(g)) return true
        }
        return false
    }

    /** Các nước hợp lệ cho lượt `turn` — ĐÃ LỌC nước để tướng không bị chiếu:
     *  • Quân úp: ĐI MÙ theo luật ô danh nghĩa (đến nơi hóa kiếp)
     *  • Quân ngửa: đi/ăn theo loại thật
     *  Lọc chiếu diễn ra trên BẢN SAO — bàn thật không bao giờ bị xê dịch
     *  (an toàn khi AI thread và UI thread cùng gọi). */
    fun legalActions(): ArrayList<Int> {
        val out = ArrayList<Int>()
        val me = turn
        for (s in 0 until 90) {
            val pc = b[s]
            if (pc == 0 || BanqiC.colorOf(pc) != me) continue
            if (BanqiC.isHidden(pc)) {
                val nt = nominalType(s)
                if (nt > 0) for (t in genPieceMoves(s, nt)) out.add(BanqiMV.mv(s, t, blind = true))
            } else {
                for (t in genPieceMoves(s)) out.add(BanqiMV.mv(s, t))
            }
        }
        val probe = BanqiXQ()
        probe.restore(copyBoard(), turn)
        val it = out.iterator()
        while (it.hasNext()) {
            val m = it.next()
            probe.make(m)
            val bad = probe.inCheck(me)
            probe.undoOne()
            if (bad) it.remove()
        }
        return out
    }

    /** Thực hiện nước. Trả về quân bị ăn (0 nếu không). Quân úp đi mù → đến nơi mở mặt. */
    fun make(m: Int): Int {
        val from = BanqiMV.from(m); val to = BanqiMV.to(m)
        undone.add(Pair(copyBoard(), turn))
        val captured = b[to]
        b[to] = b[from]
        b[from] = 0
        if (BanqiMV.isBlind(m)) b[to] = b[to] and BanqiC.HIDDEN.inv() // hóa kiếp
        turn = 1 - turn
        return captured
    }

    fun undoOne(): Boolean {
        val u = undone.removeLastOrNull() ?: return false
        restore(u.first, u.second)
        return true
    }
}
