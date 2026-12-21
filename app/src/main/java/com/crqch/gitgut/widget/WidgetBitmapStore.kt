package com.crqch.gitgut.widget

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * Stores rendered widget bitmaps in `filesDir/widgets` and exposes them through a tiny read-only
 * ContentProvider. Serving the PNG via content URI keeps large 4×5 grids out of the binder
 * transaction (RemoteViews bitmaps are capped around 1 MB) and avoids launcher-side blank widgets.
 */
object WidgetBitmapStore {
    private const val DIR = "widgets"
    private const val AUTHORITY_SUFFIX = ".widgets"

    fun authority(context: Context): String = context.packageName + AUTHORITY_SUFFIX

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun save(
        context: Context,
        appWidgetId: Int,
        widthPx: Int,
        heightPx: Int,
        bitmap: Bitmap,
    ): Uri? {
        val name = "widget_${appWidgetId}_${widthPx}x${heightPx}.png"
        val file = File(dir(context), name)
        val tmp = File(file.parentFile, "$name.${System.nanoTime()}.tmp")
        return try {
            val ok = tmp.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            if (!ok) {
                tmp.delete()
                null
            } else {
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                }
                val version = "${file.length()}_${file.lastModified()}_${bitmap.generationIdCompat()}"
                Uri.Builder()
                    .scheme("content")
                    .authority(authority(context))
                    .appendPath("grid")
                    .appendPath(name)
                    .appendQueryParameter("v", version)
                    .build()
            }
        } catch (_: Exception) {
            tmp.delete()
            null
        }
    }

    fun deleteForWidget(context: Context, appWidgetId: Int) {
        val prefix = "widget_${appWidgetId}_"
        dir(context).listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) file.delete()
        }
    }

    fun pruneOlderThan(context: Context, maxAgeMs: Long = 21L * 24 * 60 * 60 * 1000) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        dir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) file.delete()
        }
    }

    private fun Bitmap.generationIdCompat(): Long = try {
        generationId.toLong()
    } catch (_: Throwable) {
        0L
    }
}

class WidgetImageProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/png"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException("No context")
        if (mode != "r") throw SecurityException("Read-only provider")
        val name = uri.lastPathSegment ?: throw FileNotFoundException("Missing file")
        if (!SAFE_NAME.matches(name)) throw FileNotFoundException("Invalid name")
        val file = File(File(context.filesDir, "widgets"), name)
        if (!file.isFile) throw FileNotFoundException(name)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val context = context ?: return null
        val name = uri.lastPathSegment ?: return null
        if (!SAFE_NAME.matches(name)) return null
        val file = File(File(context.filesDir, "widgets"), name)
        if (!file.isFile) return null
        val columns = projection?.takeIf { it.isNotEmpty() }
            ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(columns)
        cursor.addRow(
            columns.map { column ->
                when (column) {
                    OpenableColumns.DISPLAY_NAME -> file.name
                    OpenableColumns.SIZE -> file.length()
                    else -> null
                }
            }.toTypedArray(),
        )
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException()

    companion object {
        private val SAFE_NAME = Regex("""widget_\d+_\d+x\d+\.png""")
    }
}
