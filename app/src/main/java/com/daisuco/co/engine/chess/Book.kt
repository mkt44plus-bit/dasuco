package com.daisuco.co.engine.chess

/**
 * Sách khai triển Cờ Vua — các ván khai triển kinh điển (10–18 ply).
 * Mỗi nước được kiểm tra tính hợp lệ khi dựng sách; nước sai bị bỏ qua tự động,
 * nếu hết sách máy chuyển sang tìm kiếm.
 */
object Book {
    // Chuỗi nước theo format "e2e4 e7e5 g1f3 ..."
    private val LINES = arrayOf(
        // ---- Italian Game ----
        "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 e1g1 d7d6 c2c3 e8g8 h2h3 c5a7",
        // ---- Ruy Lopez (Chigorin) ----
        "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8 h2h3 c6a5",
        // ---- Scotch ----
        "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 d4c6 b7c6 e4e5 d8e7 d1e2 f6d5 c2c4 d5b6",
        // ---- Four Knights ----
        "e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f1b5 f8b4 e1g1 e8g8 d2d3 d7d6 c1g5",
        // ---- Petrov ----
        "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 e4f6 f1d3 f8e7 e1g1 e8g8 c2c4",
        // ---- Vienna ----
        "e2e4 e7e5 b1c3 g8f6 f2f4 e5f4 g1f3 d7d5 e4d5 f6d5 f1c4 d5b6 c4b3",
        // ---- Sicilian Najdorf ----
        "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 f1e2 e7e5 d4b3 f8e7 e1g1 e8g8 c1e3 b8d7",
        // ---- Sicilian Dragon ----
        "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 g7g6 f1e2 f8g7 e1g1 e8g8 f3c4",
        // ---- Sicilian Sveshnikov ----
        "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 e7e6 d4c6 b7c6 e4e5 d6e5 d1a5? -",
        // ---- French Defence ----
        "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 e4e5 f6d7 f1d3 c7c5 d4c5 d8c5 g1f3 b8c6 f1e2",
        // ---- Caro-Kann Classical ----
        "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6 g1f3 b8d7 h4h5 g6h7",
        // ---- Queen's Gambit Declined ----
        "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 b8d7 f1d3 d5c4 d3c4 c7c5",
        // ---- Slav Defence ----
        "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5 e2e3 e7e6 f1c4 f8b4 e1g1 e8g8",
        // ---- London System ----
        "d2d4 d7d5 g1f3 g8f6 c1f4 e7e6 e2e3 f8e7 f1d3 e8g8 e1g1 c7c5 c2c3 b8c6 b1d2",
        // ---- King's Indian Defence ----
        "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5 e4e5 d6d5 c4c5? -",
        // ---- Nimzo-Indian ----
        "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5 g1f3 c7c5 e1g1 b4c3 b2c3 d5c4",
        // ---- Grünfeld ----
        "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3 b2c3 f8g7 f1c4 c7c5 g1e2 b8c6",
        // ---- English Opening ----
        "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d6 f1g2 g7g6 e1g1 f8g7 d2d3 e8g8 h2h3",
        // ---- Réti ----
        "g1f3 d7d5 c2c4 e7e6 g2g3 g8f6 f1g2 f8e7 e1g1 e8g8 d2d4 d5d4 f3e5? -",
        // ---- Queen's Gambit Accepted ----
        "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5 e1g1 a7a6 d4c5? -",
        // ---- King's Gambit ----
        "e2e4 e7e5 f2f4 e5f4 g1f3 g7g5 f1c4 g5g4 e1g1 g8f6 d2d4 d7d6? -",
        // ---- Pirc/Modern ----
        "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 g1f3 f8g7 f1e2 e8g8 e1g1 c7c6 a2a4 b8a6? -",
    )

    // Trie: hash thế cờ -> danh sách nước kế tiếp
    private val book = HashMap<Long, ArrayList<Int>>()
    private val lineStrings = ArrayList<String>()

    private fun build() {
        if (book.isNotEmpty()) return
        for (line in LINES) {
            if (line.endsWith("? -")) continue // đánh dấu dòng không dùng
            val p = Position.fromFen(Position.START_FEN)
            var ok = true
            for (ms in line.trim().split(Regex("\\s+"))) {
                val m = Position.parseMove(p, ms)
                if (m == null) { ok = false; break }
                book.getOrPut(p.hash) { ArrayList() }.add(m)
                p.make(m)
            }
            if (ok) lineStrings.add(line)
        }
    }

    /** Danh sách các khai triển mẫu (để hiển thị/tùy biến) */
    fun builtinLines(): List<String> {
        build()
        return lineStrings
    }

    /**
     * Chọn nước khai triển cho thế cờ hiện tại.
     * extraLines: các ván do người chơi tự thêm (được nạp thêm vào sách).
     * Trả về 0 nếu hết sách.
     */
    fun pickMove(pos: Position, extraLines: List<String>): Int {
        build()
        val legal = Gen.legalMoves(pos).toHashSet()
        // Kiểm tra vị trí hiện tại nằm trong sách?
        var candidates = ArrayList(book[pos.hash] ?: emptyList())
        // Nếu ván có đường tùy chỉnh, dựng trie tạm cho đường đó
        for (line in extraLines) {
            val p = Position.fromFen(Position.START_FEN)
            var inLine = false
            for (ms in line.trim().split(Regex("\\s+"))) {
                val m = Position.parseMove(p, ms) ?: break
                if (p.hash == pos.hash && !inLine) { inLine = true }
                if (inLine) candidates.add(m)
                if (inLine && !legal.contains(m)) { inLine = false; break }
                p.make(m)
            }
        }
        candidates = ArrayList(candidates.filter { it in legal })
        if (candidates.isEmpty()) return 0
        // Nhiều lựa chọn thì chọn ngẫu nhiên cho đa dạng
        val r = java.util.Random()
        return candidates[r.nextInt(candidates.size)]
    }
}
