package com.daisuco.co.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.daisuco.co.BuildConfig
import com.daisuco.co.ui.Ui
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tự cập nhật app qua GitHub Releases:
 *  - checkAsync: hỏi api.github.com/releases/latest, so versionCode
 *  - downloadAsync: tải APK vào cache, có % tiến độ
 *  - install: mở intent cài đặt (người dùng cho phép "cài ứng dụng không rõ nguồn" 1 lần)
 */
object UpdateManager {

    class Info(
        val version: Int,       // versionCode bản mới
        val versionName: String,
        val url: String,
        val notes: String,
        val size: Long
    )

    private const val APK_NAME = "DaSuCo-latest.apk"
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var pendingApk: File? = null

    fun currentVersionCode(ctx: Context): Int = try {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) (pi.longVersionCode and 0x7FFFFFFFL).toInt() else pi.versionCode
    } catch (e: Exception) { 1 }

    /** Trả về Info nếu có bản mới, null nếu đã là bản mới nhất / lỗi */
    fun checkAsync(ctx: Context, onResult: (Info?) -> Unit) {
        val appCtx = ctx.applicationContext
        Thread {
            var result: Info? = null
            try {
                val repo = BuildConfig.UPDATE_REPO
                val conn = URL("https://api.github.com/repos/$repo/releases/latest")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "DaSuCo-App")
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val json = JSONObject(body)
                    val relBody = json.optString("body", "")
                    // Version code nằm trong release body: "VERSION_CODE: 123"
                    var code = Regex("VERSION_CODE:\\s*(\\d+)").find(relBody)?.groupValues?.get(1)?.toIntOrNull()
                    if (code == null) {
                        code = Regex("(\\d+)").find(json.optString("tag_name", ""))?.groupValues?.get(1)?.toIntOrNull()
                    }
                    val assets = json.getJSONArray("assets")
                    var downloadUrl: String? = null
                    var size = 0L
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name") == APK_NAME) {
                            downloadUrl = a.optString("browser_download_url")
                            size = a.optLong("size", 0L)
                            break
                        }
                    }
                    if (code != null && downloadUrl != null && code > currentVersionCode(appCtx)) {
                        result = Info(code, json.optString("name", "v$code"), downloadUrl,
                            relBody.substringBefore("\n"), size)
                    }
                }
                conn.disconnect()
            } catch (e: Exception) {
                result = null
            }
            main.post { onResult(result) }
        }.start()
    }

    fun downloadAsync(ctx: Context, info: Info, onProgress: (Int) -> Unit, onDone: (File?) -> Unit) {
        val appCtx = ctx.applicationContext
        Thread {
            var out: File? = null
            try {
                val dir = File(appCtx.cacheDir, "apk").apply { mkdirs() }
                val f = File(dir, "update-${info.version}.apk")
                val conn = URL(info.url).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "DaSuCo-App")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
                conn.inputStream.use { ins ->
                    FileOutputStream(f).use { fos ->
                        val buf = ByteArray(32 * 1024)
                        var read = 0L
                        var lastPct = -1
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            fos.write(buf, 0, n)
                            read += n
                            if (total > 0) {
                                val pct = (read * 100 / total).toInt()
                                if (pct != lastPct) { lastPct = pct; main.post { onProgress(pct) } }
                            }
                        }
                    }
                }
                out = f
            } catch (e: Exception) {
                out = null
            }
            main.post { onDone(out) }
        }.start()
    }

    // ---------------- Cài đặt ----------------
    fun needsInstallPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(ctx: Activity) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                ctx.startActivity(Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}")
                ))
                Toast.makeText(ctx, "Cho phép \"Cài ứng dụng không rõ nguồn\" rồi thử lại nhé", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "Không mở được cài đặt: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Gọi trong onResume: nếu người chơi vừa cho phép cài đặt thì cài luôn APK đã tải */
    fun resumePending(activity: Activity) {
        val f = pendingApk ?: return
        if (!needsInstallPermission(activity)) {
            pendingApk = null
            install(activity, f)
        }
    }

    fun install(ctx: Context, apk: File) {
        val uri = Uri.parse("content://com.daisuco.co.fileprovider/apk/${apk.name}")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Lỗi mở trình cài đặt: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /** Dialog xác nhận cập nhật → tải → cài */
    fun confirmInstall(activity: Activity, info: Info) {
        val dp = { v: Int -> Ui.dp(activity, v) }
        val box = LinearLayout(activity)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(22).toInt(), dp(18).toInt(), dp(22).toInt(), dp(16).toInt())

        val title = TextView(activity).apply {
            text = "🎉 Bản cập nhật v${info.version}"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Ui.GOLD)
        }
        box.addView(title)
        val desc = TextView(activity).apply {
            text = "Nâng cấp lên VERSION_CODE ${info.version}\n${info.notes.substringAfter("\n").ifBlank { "Bản cập nhật mới với các cải tiến." }}"
            textSize = 13f
            setTextColor(Ui.TEXT_MAIN)
        }
        box.addView(desc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8).toInt() })
        val progress = TextView(activity).apply {
            text = ""
            textSize = 13f
            setTextColor(Ui.GOLD)
            visibility = View.GONE
        }
        box.addView(progress, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10).toInt() })

        val d = android.app.AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar).create()
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.decorView?.background = Ui.card(activity, Ui.CARD_LIGHT, 22)
        d.setView(box)
        d.setButton(android.app.AlertDialog.BUTTON_POSITIVE, "Tải & Cài đặt") { _, _ ->
            progress.visibility = View.VISIBLE
            progress.text = "Đang tải… 0%"
            downloadAsync(activity, info, { p ->
                progress.text = "Đang tải… $p%"
            }, { f ->
                if (f == null) {
                    Toast.makeText(activity, "Tải thất bại — kiểm tra mạng rồi thử lại", Toast.LENGTH_LONG).show()
                    return@downloadAsync
                }
                if (needsInstallPermission(activity)) {
                    pendingApk = f
                    requestInstallPermission(activity)
                } else {
                    install(activity, f)
                }
            })
        }
        d.setButton(android.app.AlertDialog.BUTTON_NEGATIVE, "Để sau") { _, _ -> d.dismiss() }
        d.show()
    }
}
