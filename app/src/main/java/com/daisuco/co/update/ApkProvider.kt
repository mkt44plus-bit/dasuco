package com.daisuco.co.update

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/**
 * Provider phục vụ file APK đã tải trong cacheDir/apk cho trình cài đặt hệ thống
 * (thay thế FileProvider — app không dùng thư viện ngoài).
 */
class ApkProvider : ContentProvider() {

    private fun fileFor(uri: Uri): File {
        val name = uri.lastPathSegment ?: ""
        // Chặn path traversal
        val safe = name.substringAfterLast('/').substringAfterLast('\\')
        return File(File(provCtx().cacheDir, "apk"), safe)
    }

    private fun provCtx(): android.content.Context = context ?: throw IllegalStateException("no context")

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val f = fileFor(uri)
        if (!f.exists()) return null
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val f = fileFor(uri)
        val cols = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val mc = MatrixCursor(cols)
        if (f.exists()) mc.addRow(arrayOf(f.name, f.length()))
        return mc
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
                        selectionArgs: Array<out String>?): Int = 0
}
