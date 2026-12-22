package com.daisuco.co.engine.xiangqi

/**
 * Sách khai triển Cờ Tướng — các thế mở kinh điển (Pháo đầu, Phi tương cục,
 * Tiên chỉ cục, Bình phong mã…) 10–18 ply. Nước nào không hợp lệ sẽ bị bỏ qua.
 */
object XqBook {
    private val LINES: Array<Array<Int>> = arrayOf(
        // ============ PHÁO ĐẦU vs BÌNH PHONG MÃ (chủ tuyến) ============
        // 1. Pháo nhị bình ngũ / Mã 8 tấn 7 ...
        arrayOf(
            XqC.m('h', 3, 'e', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('h', 10, 'g', 8),
            XqC.m('a', 1, 'a', 2), XqC.m('a', 10, 'a', 9),
            XqC.m('b', 1, 'c', 3), XqC.m('a', 9, 'd', 9),
            XqC.m('a', 2, 'b', 2), XqC.m('d', 9, 'd', 7),
            XqC.m('c', 4, 'c', 5), XqC.m('h', 8, 'i', 8),
            XqC.m('e', 4, 'e', 5), XqC.m('e', 7, 'e', 6),
            XqC.m('b', 3, 'b', 5), XqC.m('c', 8, 'b', 6),
        ),
        // Pháo đầu vs Bình phong mã (biến xe 9 tấn 1)
        arrayOf(
            XqC.m('h', 3, 'e', 3), XqC.m('h', 10, 'g', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('c', 4, 'c', 5), XqC.m('a', 10, 'a', 9),
            XqC.m('b', 1, 'c', 3), XqC.m('a', 9, 'd', 9),
            XqC.m('a', 1, 'a', 2), XqC.m('d', 9, 'd', 7),
            XqC.m('a', 2, 'a', 3), XqC.m('b', 8, 'e', 8),
            XqC.m('e', 4, 'e', 5), XqC.m('e', 7, 'e', 6),
        ),
        // ============ PHÁO ĐẦU vs ÚN CUNG MÃ ============
        arrayOf(
            XqC.m('h', 3, 'e', 3), XqC.m('h', 0 + 10, 'g', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('b', 2, 'e', 5),
            XqC.m('c', 4, 'c', 5), XqC.m('e', 7, 'e', 6),
            XqC.m('b', 1, 'c', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('a', 1, 'b', 1), XqC.m('b', 8, 'c', 6),
            XqC.m('a', 1, 'a', 2), XqC.m('a', 10, 'a', 9),
        ),
        // ============ PHÁO ĐẦU vs PHẢN CUNG MÃ ============
        arrayOf(
            XqC.m('h', 3, 'e', 3), XqC.m('h', 10, 'g', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('c', 10, 'e', 8),
            XqC.m('c', 4, 'c', 5), XqC.m('b', 10, 'c', 8),
            XqC.m('b', 1, 'c', 3), XqC.m('a', 10, 'a', 9),
            XqC.m('a', 1, 'a', 2), XqC.m('a', 9, 'd', 9),
        ),
        // ============ TIÊN CHỈ CỤ (tiến binh) vs HOÀN YÊN MÃ ============
        arrayOf(
            XqC.m('g', 4, 'g', 5), XqC.m('h', 8, 'e', 8),
            XqC.m('h', 3, 'e', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('b', 8, 'e', 8),
            XqC.m('i', 1, 'h', 1), XqC.m('a', 10, 'a', 9),
            XqC.m('h', 1, 'h', 3), XqC.m('a', 9, 'd', 9),
            XqC.m('c', 4, 'c', 5), XqC.m('d', 9, 'd', 7),
            XqC.m('b', 1, 'c', 3), XqC.m('h', 10, 'g', 8),
            XqC.m('a', 2, 'a', 4), XqC.m('g', 10, 'e', 8),
            XqC.m('e', 4, 'e', 5), XqC.m('e', 7, 'e', 6),
            XqC.m('e', 5, 'e', 6), XqC.m('d', 7, 'f', 7),
        ),
        // ============ PHI TƯỚNG CỤ (tượng bay) ============
        arrayOf(
            XqC.m('c', 1, 'e', 3), XqC.m('h', 8, 'e', 8),
            XqC.m('h', 3, 'e', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('b', 1, 'c', 3), XqC.m('h', 10, 'g', 8),
            XqC.m('a', 1, 'a', 2), XqC.m('b', 8, 'e', 5),
            XqC.m('b', 3, 'e', 3), XqC.m('a', 10, 'a', 9),
        ),
        // ============ THỦY LỤC PHÁO ============
        arrayOf(
            XqC.m('b', 3, 'g', 3), XqC.m('h', 8, 'd', 8),
            XqC.m('h', 1, 'g', 3), XqC.m('b', 10, 'c', 8),
            XqC.m('c', 4, 'c', 5), XqC.m('h', 10, 'g', 8),
            XqC.m('b', 1, 'c', 3), XqC.m('a', 10, 'a', 9),
        ),
    )

    private var built = false
    private val book = HashMap<Long, ArrayList<Int>>()

    private fun build() {
        if (built) return
        built = true
        for (line in LINES) {
            val p = XqPosition.initial()
            val legal = XqGen.legalMoves(p).toHashSet()
            for (m in line) {
                if (m !in legal) break
                book.getOrPut(p.hash) { ArrayList() }.add(m)
                p.make(m)
                legal.clear(); legal.addAll(XqGen.legalMoves(p))
            }
        }
    }

    /** Chọn nước khai triển; extraLines là các ván tùy chỉnh (dạng chuỗi "h3e3 b10c8 …") */
    fun pickMove(pos: XqPosition, extraLines: List<String>): Int {
        build()
        val legal = XqGen.legalMoves(pos).toHashSet()
        val candidates = ArrayList(book[pos.hash] ?: emptyList())
        for (line in extraLines) {
            val p = XqPosition.initial()
            for (ms in line.trim().split(Regex("\\s+"))) {
                val m = parseMove(p, ms) ?: break
                if (p.hash == pos.hash && m in legal) candidates.add(m)
                if (m !in legal) break
                p.make(m)
                legal.clear(); legal.addAll(XqGen.legalMoves(p))
            }
        }
        val filtered = candidates.filter { it in legal }
        if (filtered.isEmpty()) return 0
        return filtered[java.util.Random().nextInt(filtered.size)]
    }

    /** Đổi "h3e3" / "b10c8" thành nước đi (cột a–i, hàng 1–10) */
    fun parseMove(p: XqPosition, ms: String): Int? {
        val m = Regex("^([a-i])(\\d{1,2})([a-i])(\\d{1,2})$").find(ms.trim()) ?: return null
        val (f1, r1, f2, r2) = m.destructured
        val from = XqC.sq(f1[0], r1.toInt())
        val to = XqC.sq(f2[0], r2.toInt())
        if (from < 0 || from >= 90 || to < 0 || to >= 90) return null
        if (XqC.mv(from, to) in XqGen.legalMoves(p).toHashSet()) return XqC.mv(from, to)
        return null
    }
}
