package com.daisuco.co.adapt

import java.io.File

/**
 * KHO THẾ ÁP ĐẢO — AI tự học trong quá trình chơi:
 *  • Khi thế cờ của máy vượt ngưỡng áp đảo (+300 điểm) ở giai đoạn khai cuộc/trung cuộc
 *    hoặc khi máy thắng ván, chuỗi nước dẫn đến thế đó được sinh và NẠP VÀO KHO.
 *  • Các ván sau: máy ƯU TIÊN đi theo các thế đã học (đã kiểm chứng hợp lệ từng nước).
 *  • KHO KHÔNG THỂ XOÁ: không có chức năng xoá trong app, không bị cắt bớt (giới hạn
 *    chỉ để chặn tràn bộ nhớ), và được lưu KÉP 2 BẢN (chính + dự phòng) — nếu mất
 *    bản chính, bản dự phòng sẽ tự khôi phục. Sống sót qua mọi lần cập nhật app.
 */
object Learning {
    private const val MAX_LINES = 4000
    private val stores = HashMap<Int, Store>()
    @Volatile var appDir: File? = null

    class Store internal constructor(val main: File, val backup: File) {
        val lines = ArrayList<String>()
        @Volatile var dirty = false

        fun load() {
            try {
                if (!main.exists() && backup.exists()) {
                    main.parentFile?.mkdirs()
                    backup.copyTo(main, overwrite = true) // tự khôi phục từ bản dự phòng
                }
                if (main.exists()) {
                    lines.clear()
                    lines.addAll(main.readLines().filter { it.length > 3 })
                }
            } catch (_: Exception) {}
        }

        @Synchronized fun add(line: String): Boolean {
            if (lines.size >= MAX_LINES) return false
            if (lines.contains(line)) return false
            lines.add(line)
            dirty = true
            save()
            return true
        }

        @Synchronized private fun save() {
            if (!dirty) return
            try {
                main.parentFile?.mkdirs()
                val text = lines.joinToString("\n")
                val tmp = File(main.absolutePath + ".tmp")
                tmp.writeText(text)
                tmp.renameTo(main)
                backup.writeText(text) // bản dự phòng song song
                dirty = false
            } catch (_: Exception) {}
        }
    }

    fun init(ctx: android.content.Context) {
        appDir = ctx.filesDir
    }

    private fun store(gameType: Int): Store = stores.getOrPut(gameType) {
        val dir = appDir ?: java.io.File(".")
        // Tên file ổn định theo loại cờ — KHÔNG có hàm xoá nào thao tác các file này
        val name = if (gameType == 0) "kho_the_ap_dao_covua.dat" else "kho_the_ap_dao_cotuong.dat"
        val main = java.io.File(dir, name)
        val backup = java.io.File(dir, "$name.bak")
        Store(main, backup).also { it.load() }
    }

    /** Số thế đã học (hiển thị trong Cài đặt) */
    fun count(gameType: Int): Int = store(gameType).lines.size

    /**
     * Nạp 1 thế mới: tag "A" = thế áp đảo bắt được trong ván, "W" = ván máy thắng.
     * moveNames dạng "e2e4 e7e5 …" (cờ vua) / "h3e3 b10c8 …" (cờ tướng).
     * Trả về true nếu đây là thế MỚI (để báo "máy vừa học thêm").
     */
    fun learn(gameType: Int, tag: String, moveNames: List<String>): Boolean {
        if (moveNames.size < 8) return false
        val trimmed = moveNames.take(30)
        return store(gameType).add("$tag|" + trimmed.joinToString(" "))
    }

    /**
     * Tìm nước kế tiếp trong kho khớp với chuỗi đã chơi (historyNames).
     * Chỉ trả các token thô — GameController sẽ tự kiểm tra tính hợp lệ bằng engine.
     */
    fun candidates(gameType: Int, historyNames: List<String>): List<String> {
        val st = store(gameType)
        if (st.lines.isEmpty() || historyNames.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        val snapshot = synchronized(st) { st.lines.toList() }
        for (line in snapshot) {
            val bar = line.indexOf('|')
            if (bar < 0) continue
            val tokens = line.substring(bar + 1).trim().split(Regex("\\s+"))
            if (historyNames.size >= tokens.size) continue
            var ok = true
            for (i in historyNames.indices) if (tokens[i] != historyNames[i]) { ok = false; break }
            if (ok) {
                val next = tokens[historyNames.size]
                if (!out.contains(next)) out.add(next)
            }
        }
        return out
    }
}
