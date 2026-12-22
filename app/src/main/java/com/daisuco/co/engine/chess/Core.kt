package com.daisuco.co.engine.chess

/**
 * Engine Cờ Vua — bảng 64 ô, index = rank*8 + file (a1 = 0, h8 = 63).
 * Mã quân: loại 1..6 (Tốt,Mã,Tượng,Xe,Hậu,Vua); trắng = loại, đen = loại + 8.
 * Kỹ thuật tham khảo từ các mã nguồn mở chessprogramming (alpha-beta, PST, MVV-LVA).
 */
object C {
    const val EMPTY = 0
    const val P = 1; const val N = 2; const val B = 3; const val R = 4; const val Q = 5; const val K = 6
    const val WHITE = 0
    const val BLACK = 1

    fun colorOf(pc: Int) = pc shr 3
    fun typeOf(pc: Int) = pc and 7
    fun wp(t: Int) = t          // mã quân trắng theo loại
    fun bp(t: Int) = t or 8     // mã quân đen theo loại

    const val FLAG_NORMAL = 0
    const val FLAG_CASTLE = 1
    const val FLAG_EP = 2
    const val FLAG_DOUBLE = 3

    // Nước đi gói trong 1 Int: from | to<<6 | promo<<12 | flag<<15
    fun mv(from: Int, to: Int, promo: Int = 0, flag: Int = 0): Int =
        from or (to shl 6) or (promo shl 12) or (flag shl 15)
    fun from(m: Int) = m and 63
    fun to(m: Int) = (m shr 6) and 63
    fun promo(m: Int) = (m shr 12) and 7
    fun flag(m: Int) = (m shr 15) and 3

    fun file(s: Int) = s and 7
    fun rank(s: Int) = s shr 3
    fun sqName(s: Int): String = "${'a' + file(s)}${rank(s) + 1}"
    fun sqOf(name: String): Int = (name[1] - '1') * 8 + (name[0] - 'a')

    const val MATE = 100000
    const val INF = 1_000_000

    fun moveName(m: Int): String {
        val p = promo(m)
        return sqName(from(m)) + sqName(to(m)) + if (p != 0) " pnbrqk"[p] else ""
    }
}

/** Bảng random cho Zobrist hashing */
object Z {
    val pc = Array(16) { LongArray(64) }
    val castleKeys = LongArray(16)
    val epKeys = LongArray(8)
    val stmKey: Long

    init {
        val r = java.util.Random(20260101L)
        for (a in pc) for (i in a.indices) a[i] = r.nextLong()
        for (i in 0 until 16) castleKeys[i] = r.nextLong()
        for (i in 0 until 8) epKeys[i] = r.nextLong()
        stmKey = r.nextLong()
    }
}

class Position private constructor() {
    val b = IntArray(64)
    var stm = C.WHITE
    var castle = 0           // bit: 1=Trắng nhập thành ngắn, 2=Trắng dài, 4=Đen ngắn, 8=Đen dài
    var ep = -1              // ô bắt tốt qua đường
    var half = 0
    var full = 1
    val kingSq = IntArray(2)
    var hash = 0L

    // Lịch sử hash toàn ván (phát hiện lặp nước / hòa)
    val hashes = ArrayList<Long>()

    private class U(val mv: Int, val cap: Int, val castle: Int, val ep: Int, val half: Int, val hash: Long)
    private val undo = ArrayList<U>()

    val canUndo: Boolean get() = undo.isNotEmpty()

    fun computeHash(): Long {
        var h = 0L
        for (s in 0 until 64) if (b[s] != 0) h = h xor Z.pc[b[s]][s]
        h = h xor Z.castleKeys[castle]
        if (ep >= 0) h = h xor Z.epKeys[C.file(ep)]
        if (stm == C.BLACK) h = h xor Z.stmKey
        return h
    }

    fun make(mv: Int) {
        val from = C.from(mv); val to = C.to(mv)
        val piece = b[from]; val flag = C.flag(mv)
        val cap = if (flag == C.FLAG_EP) (if (stm == C.WHITE) C.bp(C.P) else C.wp(C.P)) else b[to]
        undo.add(U(mv, cap, castle, ep, half, hash))

        hash = hash xor Z.stmKey
        if (ep >= 0) hash = hash xor Z.epKeys[C.file(ep)]

        when (flag) {
            C.FLAG_CASTLE -> {
                // Di chuyển vua + xe
                hash = hash xor Z.pc[piece][from]
                b[from] = 0
                b[to] = piece
                hash = hash xor Z.pc[piece][to]
                val rookFrom: Int; val rookTo: Int
                if (to == 6) { rookFrom = 7; rookTo = 5 }
                else if (to == 2) { rookFrom = 0; rookTo = 3 }
                else if (to == 62) { rookFrom = 63; rookTo = 61 }
                else { rookFrom = 56; rookTo = 59 }
                val rook = b[rookFrom]
                hash = hash xor Z.pc[rook][rookFrom]
                b[rookFrom] = 0
                b[rookTo] = rook
                hash = hash xor Z.pc[rook][rookTo]
            }
            C.FLAG_EP -> {
                val capSq = if (stm == C.WHITE) to - 8 else to + 8
                hash = hash xor Z.pc[b[capSq]][capSq]
                b[capSq] = 0
                hash = hash xor Z.pc[piece][from]
                b[from] = 0
                b[to] = piece
                hash = hash xor Z.pc[piece][to]
            }
            else -> {
                if (cap != 0) hash = hash xor Z.pc[cap][to]
                hash = hash xor Z.pc[piece][from]
                b[from] = 0
                val promo = C.promo(mv)
                val placed = if (promo != 0) (promo or (stm shl 3)) else piece
                b[to] = placed
                hash = hash xor Z.pc[placed][to]
            }
        }
        if (C.typeOf(piece) == C.K) kingSq[stm] = to

        // Cập nhật quyền nhập thành
        val oldCastle = castle
        if (from == 4 || to == 4) castle = castle and 3.inv()
        if (from == 7 || to == 7) castle = castle and 1.inv()
        if (from == 0 || to == 0) castle = castle and 2.inv()
        if (from == 60 || to == 60) castle = castle and 12.inv()
        if (from == 63 || to == 63) castle = castle and 4.inv()
        if (from == 56 || to == 56) castle = castle and 8.inv()
        hash = hash xor (Z.castleKeys[oldCastle] xor Z.castleKeys[castle])

        // Tốt đi 2 ô → đặt ô ep
        if (C.typeOf(piece) == C.P && kotlin.math.abs(to - from) == 16) {
            ep = (from + to) / 2
            hash = hash xor Z.epKeys[C.file(ep)]
        } else {
            ep = -1
        }

        half = if (C.typeOf(piece) == C.P || cap != 0) 0 else half + 1
        if (stm == C.BLACK) full++
        stm = 1 - stm
        hashes.add(hash)
    }

    fun unmake() {
        val u = undo.removeAt(undo.size - 1)
        hashes.removeAt(hashes.size - 1)
        stm = 1 - stm
        if (stm == C.BLACK) full--
        castle = u.castle; ep = u.ep; half = u.half; hash = u.hash

        val mv = u.mv; val from = C.from(mv); val to = C.to(mv); val flag = C.flag(mv)
        when (flag) {
            C.FLAG_CASTLE -> {
                val piece = b[to]; b[from] = piece; b[to] = 0
                if (C.typeOf(piece) == C.K) kingSq[stm] = from
                val rookFrom = if (to == 6) 7 else if (to == 2) 0 else if (to == 62) 63 else 56
                val rookTo = if (to == 6) 5 else if (to == 2) 3 else if (to == 62) 61 else 59
                b[rookFrom] = b[rookTo]; b[rookTo] = 0
            }
            C.FLAG_EP -> {
                val capSq = if (stm == C.WHITE) to - 8 else to + 8
                b[from] = b[to]; b[to] = 0
                b[capSq] = u.cap
                if (C.typeOf(b[from]) == C.K) kingSq[stm] = from
            }
            else -> {
                val promo = C.promo(mv)
                b[from] = if (promo != 0) (C.P or (stm shl 3)) else b[to]
                b[to] = u.cap
                if (C.typeOf(b[from]) == C.K) kingSq[stm] = from
            }
        }
    }

    /** Nước "null" cho null-move pruning */
    private var nullSaved = 0L
    private var nullEp = 0
    fun makeNull() {
        nullSaved = hash; nullEp = ep
        hash = hash xor Z.stmKey
        if (ep >= 0) hash = hash xor Z.epKeys[C.file(ep)]
        ep = -1
        stm = 1 - stm
        half++
    }
    fun unmakeNull() {
        stm = 1 - stm
        hash = nullSaved; ep = nullEp
        half--
    }

    companion object {
        const val START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun fromFen(fen: String): Position {
            val p = Position()
            val parts = fen.trim().split(Regex("\\s+"))
            var s = 0
            val boardPart = parts[0]
            for (ch in boardPart) {
                if (ch == '/') continue
                if (ch.isDigit()) s += ch - '0'
                else {
                    val t = when (ch.lowercaseChar()) {
                        'p' -> C.P; 'n' -> C.N; 'b' -> C.B; 'r' -> C.R; 'q' -> C.Q; 'k' -> C.K
                        else -> C.P
                    }
                    val pc = if (ch.isUpperCase()) t else (t or 8)
                    val sq = (7 - C.rank(s)) * 8 + C.file(s) // FEN ghi từ rank 8
                    p.b[sq] = pc
                    if (pc == C.K) p.kingSq[C.WHITE] = sq
                    if (pc == C.bp(C.K)) p.kingSq[C.BLACK] = sq
                    s++
                }
            }
            p.stm = if (parts.size > 1 && parts[1] == "b") C.BLACK else C.WHITE
            if (parts.size > 2 && parts[2] != "-") {
                for (ch in parts[2]) when (ch) {
                    'K' -> p.castle = p.castle or 1
                    'Q' -> p.castle = p.castle or 2
                    'k' -> p.castle = p.castle or 4
                    'q' -> p.castle = p.castle or 8
                }
            }
            if (parts.size > 3 && parts[3] != "-") p.ep = C.sqOf(parts[3])
            if (parts.size > 4) p.half = parts[4].toIntOrNull() ?: 0
            if (parts.size > 5) p.full = parts[5].toIntOrNull() ?: 1
            p.hash = p.computeHash()
            p.hashes.clear()
            p.hashes.add(p.hash)
            return p
        }

        /** Dựng thế cờ từ FEN + chuỗi nước đã đi (ví dụ "e2e4 e7e5 g1f3") */
        fun fromMoves(fen: String, moves: List<String>): Position {
            val p = fromFen(fen)
            val legal = Gen.legalMoves(p).toHashSet()
            for (ms in moves) {
                val m = parseMove(p, ms) ?: break
                if (m !in legal) break
                p.make(m)
                legal.clear(); legal.addAll(Gen.legalMoves(p))
            }
            return p
        }

        /** Đổi "e2e4"/"e7e8q" thành nước đi khớp thế cờ hiện tại (hoặc null) */
        fun parseMove(p: Position, ms: String): Int? {
            if (ms.length < 4) return null
            val from = C.sqOf(ms.substring(0, 2))
            val to = C.sqOf(ms.substring(2, 4))
            val promoChar = if (ms.length >= 5) ms[4] else ' '
            for (m in Gen.legalMoves(p)) {
                if (C.from(m) == from && C.to(m) == to) {
                    if (promoChar == ' ') {
                        if (C.promo(m) == 0 || C.promo(m) == C.Q) return m
                    } else if (C.promo(m) == when (promoChar) {
                            'q' -> C.Q; 'r' -> C.R; 'b' -> C.B; 'n' -> C.N; else -> 0
                        }) return m
                }
            }
            return null
        }
    }
}

/** Sinh nước đi + phát hiện ô bị tấn công */
object Gen {
    val KNIGHT = Array(64) { s ->
        val list = ArrayList<Int>()
        val f = C.file(s); val r = C.rank(s)
        val df = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)
        val dr = intArrayOf(2, 1, -1, -2, -2, -1, 1, 2)
        for (i in 0 until 8) {
            val nf = f + df[i]; val nr = r + dr[i]
            if (nf in 0..7 && nr in 0..7) list.add(nr * 8 + nf)
        }
        list.toIntArray()
    }
    val KING = Array(64) { s ->
        val list = ArrayList<Int>()
        val f = C.file(s); val r = C.rank(s)
        for (df in -1..1) for (dr in -1..1) {
            if (df == 0 && dr == 0) continue
            val nf = f + df; val nr = r + dr
            if (nf in 0..7 && nr in 0..7) list.add(nr * 8 + nf)
        }
        list.toIntArray()
    }
    // 8 hướng: 0-3 ngang dọc, 4-7 chéo
    val DIRS = intArrayOf(8, -8, 1, -1, 9, 7, -7, -9)
    val RAYS: Array<Array<IntArray>> = Array(8) { d ->
        Array(64) { s ->
            val list = ArrayList<Int>()
            // DIRS = {8,-8,1,-1, 9,7,-7,-9}: dr = hàng, df = cột đi kèm từng hướng
            val df = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)[d]
            val dr = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)[d]
            var f = C.file(s) + df; var r = C.rank(s) + dr
            while (f in 0..7 && r in 0..7) { list.add(r * 8 + f); f += df; r += dr }
            list.toIntArray()
        }
    }

    /** Ô sq có bị tấn công bởi quân của màu `by` không? */
    fun isAttacked(p: Position, sq: Int, by: Int): Boolean {
        val b = p.b
        // Tốt
        if (by == C.WHITE) {
            if (sq >= 7 && C.file(sq) != 7 && b[sq - 7] == C.wp(C.P)) return true
            if (sq >= 9 && C.file(sq) != 0 && b[sq - 9] == C.wp(C.P)) return true
        } else {
            if (sq + 7 < 64 && C.file(sq) != 0 && b[sq + 7] == C.bp(C.P)) return true
            if (sq + 9 < 64 && C.file(sq) != 7 && b[sq + 9] == C.bp(C.P)) return true
        }
        // Mã
        val kn = if (by == C.WHITE) C.wp(C.N) else C.bp(C.N)
        for (t in KNIGHT[sq]) if (b[t] == kn) return true
        // Vua
        val kg = if (by == C.WHITE) C.wp(C.K) else C.bp(C.K)
        for (t in KING[sq]) if (b[t] == kg) return true
        // Xe/Hậu (4 hướng ngang dọc), Tượng/Hậu (4 hướng chéo)
        val queen = if (by == C.WHITE) C.wp(C.Q) else C.bp(C.Q)
        val rook = if (by == C.WHITE) C.wp(C.R) else C.bp(C.R)
        val bishop = if (by == C.WHITE) C.wp(C.B) else C.bp(C.B)
        for (d in 0 until 4) {
            for (t in RAYS[d][sq]) {
                val pc = b[t]
                if (pc != 0) { if (pc == rook || pc == queen) return true; break }
            }
        }
        for (d in 4 until 8) {
            for (t in RAYS[d][sq]) {
                val pc = b[t]
                if (pc != 0) { if (pc == bishop || pc == queen) return true; break }
            }
        }
        return false
    }

    fun inCheck(p: Position, color: Int = p.stm): Boolean =
        isAttacked(p, p.kingSq[color], 1 - color)

    /** Sinh nước đi pseudo-legal (chưa lọc chiếu vua mình). capsOnly: chỉ nước ăn/phong cấp */
    fun gen(p: Position, capsOnly: Boolean = false): ArrayList<Int> {
        val out = ArrayList<Int>(48)
        val b = p.b; val stm = p.stm
        val own = if (stm == C.WHITE) { t: Int -> t in 1..6 } else { t: Int -> t >= 9 }
        for (s in 0 until 64) {
            val pc = b[s]
            if (pc == 0 || C.colorOf(pc) != stm) continue
            when (C.typeOf(pc)) {
                C.P -> {
                    val fwd = if (stm == C.WHITE) 8 else -8
                    val startRank = if (stm == C.WHITE) 1 else 6
                    val promoRank = if (stm == C.WHITE) 7 else 0
                    val one = s + fwd
                    if (one in 0 until 64 && b[one] == 0) {
                        if (C.rank(one) == promoRank) {
                            out.add(C.mv(s, one, C.Q)); if (!capsOnly)
                                for (t in intArrayOf(C.R, C.B, C.N)) out.add(C.mv(s, one, t))
                        } else if (!capsOnly) {
                            out.add(C.mv(s, one))
                            val two = s + 2 * fwd
                            if (C.rank(s) == startRank && b[two] == 0) out.add(C.mv(s, two, 0, C.FLAG_DOUBLE))
                        }
                    }
                    val capDirs = if (stm == C.WHITE) intArrayOf(7, 9) else intArrayOf(-7, -9)
                    for (d in capDirs) {
                        val t = s + d
                        if (t < 0 || t >= 64) continue
                        val df = C.file(t) - C.file(s)
                        if (kotlin.math.abs(df) != 1) continue
                        val tp = b[t]
                        if (tp != 0 && C.colorOf(tp) != stm) {
                            if (C.rank(t) == promoRank) {
                                out.add(C.mv(s, t, C.Q))
                                if (!capsOnly) for (pr in intArrayOf(C.R, C.B, C.N)) out.add(C.mv(s, t, pr))
                            } else out.add(C.mv(s, t))
                        } else if (tp == 0 && t == p.ep) {
                            out.add(C.mv(s, t, 0, C.FLAG_EP))
                        }
                    }
                }
                C.N -> for (t in KNIGHT[s]) {
                    val tp = b[t]
                    if (tp == 0) { if (!capsOnly) out.add(C.mv(s, t)) }
                    else if (C.colorOf(tp) != stm) out.add(C.mv(s, t))
                }
                C.B, C.R, C.Q -> {
                    val dStart = if (C.typeOf(pc) == C.B) 4 else 0
                    val dEnd = if (C.typeOf(pc) == C.R) 4 else 8
                    for (d in dStart until dEnd) {
                        for (t in RAYS[d][s]) {
                            val tp = b[t]
                            if (tp == 0) { if (!capsOnly) out.add(C.mv(s, t)) }
                            else { if (C.colorOf(tp) != stm) out.add(C.mv(s, t)); break }
                        }
                    }
                }
                C.K -> {
                    for (t in KING[s]) {
                        val tp = b[t]
                        if (tp == 0) { if (!capsOnly) out.add(C.mv(s, t)) }
                        else if (C.colorOf(tp) != stm) out.add(C.mv(s, t))
                    }
                    if (!capsOnly) {
                        val opp = 1 - stm
                        if (stm == C.WHITE) {
                            if ((p.castle and 1) != 0 && b[5] == 0 && b[6] == 0 && b[7] == C.wp(C.R) &&
                                !isAttacked(p, 4, opp) && !isAttacked(p, 5, opp) && !isAttacked(p, 6, opp)
                            ) out.add(C.mv(4, 6, 0, C.FLAG_CASTLE))
                            if ((p.castle and 2) != 0 && b[3] == 0 && b[2] == 0 && b[1] == 0 && b[0] == C.wp(C.R) &&
                                !isAttacked(p, 4, opp) && !isAttacked(p, 3, opp) && !isAttacked(p, 2, opp)
                            ) out.add(C.mv(4, 2, 0, C.FLAG_CASTLE))
                        } else {
                            if ((p.castle and 4) != 0 && b[61] == 0 && b[62] == 0 && b[63] == C.bp(C.R) &&
                                !isAttacked(p, 60, opp) && !isAttacked(p, 61, opp) && !isAttacked(p, 62, opp)
                            ) out.add(C.mv(60, 62, 0, C.FLAG_CASTLE))
                            if ((p.castle and 8) != 0 && b[59] == 0 && b[58] == 0 && b[57] == 0 && b[56] == C.bp(C.R) &&
                                !isAttacked(p, 60, opp) && !isAttacked(p, 59, opp) && !isAttacked(p, 58, opp)
                            ) out.add(C.mv(60, 58, 0, C.FLAG_CASTLE))
                        }
                    }
                }
            }
        }
        return out
    }

    /** Nước đi hợp lệ hoàn toàn */
    fun legalMoves(p: Position): ArrayList<Int> {
        val out = ArrayList<Int>(40)
        val stm = p.stm
        for (m in gen(p)) {
            p.make(m)
            val ok = !isAttacked(p, p.kingSq[stm], 1 - stm)
            p.unmake()
            if (ok) out.add(m)
        }
        return out
    }

    /** Hòa do thiếu quân chặt quân? (chênh lệch knights/bishops nhỏ, không Tốt/Xe/Hậu) */
    fun insufficientMaterial(p: Position): Boolean {
        var minors = 0; var minorsDiff = 0; var other = 0
        for (s in 0 until 64) {
            val pc = p.b[s]
            if (pc == 0) continue
            when (C.typeOf(pc)) {
                C.P, C.R, C.Q -> other++
                C.N, C.B -> { minors++; if (C.colorOf(pc) == C.WHITE) minorsDiff++ else minorsDiff-- }
            }
        }
        return other == 0 && (minors <= 1 || (minors == 2 && kotlin.math.abs(minorsDiff) == 0))
    }
}
