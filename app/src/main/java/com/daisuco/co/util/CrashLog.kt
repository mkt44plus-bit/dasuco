package com.daisuco.co.util

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Ghi lỗi runtime vào file để người dùng gửi lại khi báo lỗi */
object CrashLog {
    private const val MAX = 40_000
    @Volatile var appContext: Context? = null

    fun init(ctx: Context) { appContext = ctx.applicationContext }

    fun log(t: Throwable) {
        try {
            val ctx = appContext ?: return
            val sw = StringWriter()
            t.printStackTrace(PrintWriter(sw))
            val f = File(ctx.filesDir, "crash.txt")
            val prev = if (f.exists()) f.readText().takeLast(MAX / 2) else ""
            f.writeText(
                prev + "\n==== " + java.text.SimpleDateFormat("dd/MM HH:mm:ss").format(java.util.Date()) + " ====\n" + sw.toString()
            )
        } catch (_: Exception) {}
    }

    fun report(): String = try {
        val ctx = appContext ?: return "Không có file log."
        val f = File(ctx.filesDir, "crash.txt")
        if (f.exists()) f.readText().takeLast(MAX) else "Không có file log."
    } catch (e: Exception) { "Không đọc được log: ${e.message}" }

    fun clear() {
        try { appContext?.filesDir?.resolve("crash.txt")?.delete() } catch (_: Exception) {}
    }

    /** Bắt mọi exception chưa xử lý → ghi log trước khi thoát */
    fun installDefaultHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            log(e)
            prev?.uncaughtException(t, e)
        }
    }
}
