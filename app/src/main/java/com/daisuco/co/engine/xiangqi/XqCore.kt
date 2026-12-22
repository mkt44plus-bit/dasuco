package com.daisuco.co.engine.xiangqi

/**
 * Engine Cờ Tướng — bàn 9×10, index = row*9 + col. row 0 = đầu bảng phía Đen,
 * row 9 = phía Đỏ. Quân Đỏ đi trước (đá dưới, tiến theo chiều -row).
 * Quân: 1=Tướng 2=Sĩ 3=Tượng 4=Mã 5=Xe 6=Pháo 7=Chột/Tốt; Đỏ = loại+8.
 */
object XqC {
    const val EMPTY = 0
    const val K = 1; const val A = 2; const val E = 3; const val H = 4; const val R = 5; const val C = 6; const val P = 7
    const val RED = 0
    const val BLACK = 1

    fun colorOf(pc: Int) = pc shr 3
    fun typeOf(pc: Int) = pc and 7
    fun rp(t: Int) = t
    fun bp(t: Int) = t or 8

    fun mv(from: Int, to: Int): Int = from or (to shl 7)
    fun from(m: Int) = m and 127
    fun to(m: Int) = (m shr 7) and 127

    fun col(s: Int) = s % 9
    fun row(s: Int) = s / 9

    const val MATE = 100000
    const val INF = 1_000_000

    /** Tên ô kiểu cờ tướng quốc tế: cột a–i, hàng 1–10 (hàng 1 = đá Đỏ) */
    fun sq(file: Char, rank: Int): Int = (10 - rank) * 9 + (file - 'a')
    fun m(f: Char, r: Int, ft: Char, rt: Int): Int = mv(sq(f, r), sq(ft, rt))

    fun inPalace(s: Int, color: Int): Boolean {
        val c = col(s); val r = row(s)
        return c in 3..5 && if (color == RED) r in 7..9 else r in 0..2
    }

    fun ownHalf(s: Int, color: Int): Boolean =
        if (color == RED) row(s) >= 5 else row(s) <= 4

    /** Quân đã qua sông chưa */
    fun crossed(s: Int, color: Int): Boolean = !ownHalf(s, color)
}

object XqZ {
    val pc = Array(16) { LongArray(90) }
    val stmKey: Long

    init {
        val r = java.util.Random(20260202L)
        for (a in pc) for (i in a.indices) a[i] = r.nextLong()
        stmKey = r.nextLong()
    }
}

class XqPosition private constructor() {
    val b = IntArray(90)
    var stm = XqC.RED
    var hash = 0L
    val hashes = ArrayList<Long>()

    private class U(val mv: Int, val cap: Int, val hash: Long)
    private val undo = ArrayList<U>()
    val canUndo: Boolean get() = undo.isNotEmpty()

    fun computeHash(): Long {
        var h = 0L
        for (s in 0 until 90) if (b[s] != 0) h = h xor XqZ.pc[b[s]][s]
        if (stm == XqC.BLACK) h = h xor XqZ.stmKey
        return h
    }

    fun make(mv: Int) {
        val from = XqC.from(mv); val to = XqC.to(mv)
        val piece = b[from]; val cap = b[to]
        undo.add(U(mv, cap, hash))
        hash = hash xor XqZ.stmKey
        if (cap != 0) hash = hash xor XqZ.pc[cap][to]
        hash = hash xor XqZ.pc[piece][from]
        b[from] = 0
        b[to] = piece
        hash = hash xor XqZ.pc[piece][to]
        stm = 1 - stm
        hashes.add(hash)
    }

    fun unmake() {
        val u = undo.removeAt(undo.size - 1)
        hashes.removeAt(hashes.size - 1)
        stm = 1 - stm
        val from = XqC.from(u.mv); val to = XqC.to(u.mv)
        b[from] = b[to]
        b[to] = u.cap
        hash = u.hash
    }

    /** Hai tướng đối mặt trên cùng cột, không có quân chặn? */
    fun kingsFacing(): Boolean {
        val rk = findKing(XqC.RED); val bk = findKing(XqC.BLACK)
        if (rk < 0 || bk < 0) return false
        if (XqC.col(rk) != XqC.col(bk)) return false
        val c = XqC.col(rk)
        val top = kotlin.math.min(XqC.row(rk), XqC.row(bk))
        val bot = kotlin.math.max(XqC.row(rk), XqC.row(bk))
        for (r in top + 1 until bot) if (b[r * 9 + c] != 0) return false
        return true
    }

    fun findKing(color: Int): Int {
        val pc = if (color == XqC.RED) XqC.rp(XqC.K) else XqC.bp(XqC.K)
        for (s in 0 until 90) if (b[s] == pc) return s
        return -1
    }

    companion object {
        fun initial(): XqPosition {
            val p = XqPosition()
            // Đen (hàng 0–4)
            val back = intArrayOf(XqC.R, XqC.H, XqC.E, XqC.A, XqC.K, XqC.A, XqC.E, XqC.H, XqC.R)
            for (c in 0 until 9) p.b[0 * 9 + c] = XqC.bp(back[c])
            p.b[2 * 9 + 1] = XqC.bp(XqC.C); p.b[2 * 9 + 7] = XqC.bp(XqC.C)
            for (c in 0 until 9 step 2) p.b[3 * 9 + c] = XqC.bp(XqC.P)
            // Đỏ (hàng 5–9)
            for (c in 0 until 9) p.b[9 * 9 + c] = XqC.rp(back[c])
            p.b[7 * 9 + 1] = XqC.rp(XqC.C); p.b[7 * 9 + 7] = XqC.rp(XqC.C)
            for (c in 0 until 9 step 2) p.b[6 * 9 + c] = XqC.rp(XqC.P)
            p.hash = p.computeHash()
            p.hashes.add(p.hash)
            return p
        }

        fun fromMoves(moves: List<Int>): XqPosition {
            val p = initial()
            val legal = XqGen.legalMoves(p).toHashSet()
            for (m in moves) {
                if (m !in legal) break
                p.make(m)
                legal.clear(); legal.addAll(XqGen.legalMoves(p))
            }
            return p
        }
    }
}

object XqGen {
    private val HORSE_MOVES = arrayOf(
        // (dr, dc, legDr, legDc) cho 8 hướng đi mã
        intArrayOf(-2, -1, -1, 0), intArrayOf(-2, 1, -1, 0),
        intArrayOf(2, -1, 1, 0), intArrayOf(2, 1, 1, 0),
        intArrayOf(-1, -2, 0, -1), intArrayOf(1, -2, 0, -1),
        intArrayOf(-1, 2, 0, 1), intArrayOf(1, 2, 0, 1)
    )

    /** Ô sq có bị quân màu `by` tấn công? (Sĩ/Tượng không thể chiếu nên không xét) */
    fun isAttacked(p: XqPosition, sq: Int, by: Int): Boolean {
        val b = p.b
        val sr = XqC.row(sq); val sc = XqC.col(sq)
        // Xe & Pháo (quét 4 hướng ngang dọc)
        val rook = if (by == XqC.RED) XqC.rp(XqC.R) else XqC.bp(XqC.R)
        val cannon = if (by == XqC.RED) XqC.rp(XqC.C) else XqC.bp(XqC.C)
        val king = if (by == XqC.RED) XqC.rp(XqC.K) else XqC.bp(XqC.K)
        val dirs = intArrayOf(-9, 9, -1, 1)
        for (d in dirs) {
            var s = sq + d
            var screen = false
            while (s in 0 until 90) {
                // cản biên ngang
                if (d == -1 && XqC.col(s) == 8) break
                if (d == 1 && XqC.col(s) == 0) break
                val pc = b[s]
                if (pc != 0) {
                    if (!screen) {
                        if (pc == rook || pc == king) return true
                        screen = true
                    } else {
                        if (pc == cannon) return true
                        break
                    }
                }
                s += d
            }
        }
        // Mã (chú ý cản chân mã — tính từ phía quân mã)
        val horse = if (by == XqC.RED) XqC.rp(XqC.H) else XqC.bp(XqC.H)
        for (h in HORSE_MOVES) {
            // mã đứng tại (sr - h[0]*?, ...) — mã ở ô mà từ đó đi được tới sq
            val hr = sr - h[0]; val hc = sc - h[1]
            if (hr < 0 || hr > 9 || hc < 0 || hc > 8) continue
            val legR = hr + h[2]; val legC = hc + h[3]
            if (legR < 0 || legR > 9 || legC < 0 || legC > 8) continue
            if (b[hr * 9 + hc] == horse && b[legR * 9 + legC] == 0) return true
        }
        // Chốt: đỏ tấn công hướng -row, đen +row; chốt đã qua sông còn đánh ngang
        val pawn = if (by == XqC.RED) XqC.rp(XqC.P) else XqC.bp(XqC.P)
        val pr = if (by == XqC.RED) sr + 1 else sr - 1
        if (pr in 0..9 && b[pr * 9 + sc] == pawn) return true
        if (XqC.crossed(sq, by)) { // ô sq nằm nửa bên kia → chốt `by` tại đó có thể đánh ngang
            if (sc - 1 >= 0 && b[sr * 9 + sc - 1] == pawn) return true
            if (sc + 1 <= 8 && b[sr * 9 + sc + 1] == pawn) return true
        }
        return false
    }

    fun inCheck(p: XqPosition, color: Int = p.stm): Boolean =
        isAttacked(p, p.findKing(color), 1 - color)

    fun gen(p: XqPosition, capsOnly: Boolean = false): ArrayList<Int> {
        val out = ArrayList<Int>(44)
        val b = p.b; val stm = p.stm
        for (s in 0 until 90) {
            val pc = b[s]
            if (pc == 0 || XqC.colorOf(pc) != stm) continue
            val r = XqC.row(s); val c = XqC.col(s)
            when (XqC.typeOf(pc)) {
                XqC.K -> {
                    for (d in intArrayOf(-1, 1, -9, 9)) {
                        val t = s + d
                        if (t < 0 || t >= 90) continue
                        if (d == -1 && c == 0) continue
                        if (d == 1 && c == 8) continue
                        if (!XqC.inPalace(t, stm)) continue
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                        else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                    }
                }
                XqC.A -> {
                    for (d in intArrayOf(-10, -8, 8, 10)) {
                        val t = s + d
                        if (t < 0 || t >= 90) continue
                        if (kotlin.math.abs(XqC.col(t) - c) != 1) continue
                        if (!XqC.inPalace(t, stm)) continue
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                        else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                    }
                }
                XqC.E -> {
                    // Mắt tượng: ±1 hàng ±1 cột so với ô đứng (đúng hướng với ô đích ±2±2)
                    val eyes = intArrayOf(-10, -8, 8, 10)
                    val dests = intArrayOf(-20, -16, 16, 20)
                    for (i in 0 until 4) {
                        val eye = s + eyes[i]; val t = s + dests[i]
                        if (t < 0 || t >= 90) continue
                        if (kotlin.math.abs(XqC.col(t) - c) != 2) continue
                        if (!XqC.ownHalf(t, stm)) continue
                        if (b[eye] != 0) continue // cản mắt tượng
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                        else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                    }
                }
                XqC.H -> {
                    for (h in HORSE_MOVES) {
                        val tr = r + h[0]; val tc = c + h[1]
                        if (tr < 0 || tr > 9 || tc < 0 || tc > 8) continue
                        if (b[(r + h[2]) * 9 + (c + h[3])] != 0) continue // cản chân mã
                        val t = tr * 9 + tc
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                        else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                    }
                }
                XqC.R -> {
                    for (d in intArrayOf(-9, 9, -1, 1)) {
                        var t = s + d
                        while (t in 0 until 90) {
                            if (d == -1 && XqC.col(t) == 8) break
                            if (d == 1 && XqC.col(t) == 0) break
                            val tp = b[t]
                            if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                            else { if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t)); break }
                            t += d
                        }
                    }
                }
                XqC.C -> {
                    for (d in intArrayOf(-9, 9, -1, 1)) {
                        var t = s + d
                        var screen = false
                        while (t in 0 until 90) {
                            if (d == -1 && XqC.col(t) == 8) break
                            if (d == 1 && XqC.col(t) == 0) break
                            val tp = b[t]
                            if (!screen) {
                                if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                                else screen = true
                            } else {
                                if (tp != 0) {
                                    if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                                    break
                                }
                            }
                            t += d
                        }
                    }
                }
                XqC.P -> {
                    val fwd = if (stm == XqC.RED) -9 else 9
                    val t = s + fwd
                    if (t in 0 until 90) {
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t)) }
                        else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t))
                    }
                    if (XqC.crossed(s, stm)) {
                        for (d in intArrayOf(-1, 1)) {
                            val tc = c + d
                            if (tc < 0 || tc > 8) continue
                            val t2 = r * 9 + tc
                            val tp = b[t2]
                            if (tp == 0) { if (!capsOnly) out.add(XqC.mv(s, t2)) }
                            else if (XqC.colorOf(tp) != stm) out.add(XqC.mv(s, t2))
                        }
                    }
                }
            }
        }
        return out
    }

    fun legalMoves(p: XqPosition): ArrayList<Int> {
        val out = ArrayList<Int>(40)
        val stm = p.stm
        for (m in gen(p)) {
            p.make(m)
            val ok = !kingsFacingAfter(p) && !isAttacked(p, p.findKing(stm), 1 - stm)
            p.unmake()
            if (ok) out.add(m)
        }
        return out
    }

    private fun kingsFacingAfter(p: XqPosition): Boolean = p.kingsFacing()

    /** Ván hòa khi không đủ lực chiếu (cả hai chỉ còn tướng/sĩ/tượng) */
    fun insufficientMaterial(p: XqPosition): Boolean {
        var attackers = 0
        for (s in 0 until 90) {
            val pc = p.b[s]
            if (pc == 0) continue
            when (XqC.typeOf(pc)) {
                XqC.H, XqC.R, XqC.C, XqC.P -> attackers++
            }
        }
        return attackers == 0
    }
}
