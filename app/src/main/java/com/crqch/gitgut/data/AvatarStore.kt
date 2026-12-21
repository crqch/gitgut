package com.crqch.gitgut.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import java.io.File
import kotlin.math.min

/** Disk cache of circular-ready 128×128 avatar bitmaps under `filesDir/avatars/<username>.png`. */
object AvatarStore {
    private const val DIR = "avatars"
    private const val SIZE_PX = 128

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun fileFor(context: Context, username: String): File? {
        val key = CalendarCache.safeKey(username) ?: return null
        return File(dir(context), "$key.png")
    }

    /** Decode the GitHub avatar bytes, center-crop and downscale to 128×128, then cache as PNG. */
    fun save(context: Context, username: String, bytes: ByteArray): Boolean {
        val file = fileFor(context, username) ?: return false
        return try {
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
            val square = centerSquare(decoded)
            val scaled = if (square.width == SIZE_PX && square.height == SIZE_PX) {
                square
            } else {
                Bitmap.createScaledBitmap(square, SIZE_PX, SIZE_PX, true)
            }
            val tmp = File(file.parentFile, "${file.name}.${System.nanoTime()}.tmp")
            val ok = tmp.outputStream().use { out -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out) }
            if (square !== decoded) square.recycle()
            if (scaled !== square && scaled !== decoded) scaled.recycle()
            decoded.recycle()
            if (!ok) {
                tmp.delete()
                false
            } else {
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                } else {
                    true
                }
            }
        } catch (_: Exception) {
            false
        } catch (_: OutOfMemoryError) {
            false
        }
    }

    fun read(context: Context, username: String): Bitmap? {
        val file = fileFor(context, username) ?: return null
        if (!file.isFile) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /** Circular avatar (128×128 ARGB_8888, ~64 KB) for widgets and previews. */
    fun readCircular(context: Context, username: String): Bitmap? {
        val source = read(context, username) ?: return null
        val out = circular(source)
        if (out !== source) source.recycle()
        return out
    }

    fun circular(source: Bitmap): Bitmap {
        val size = min(source.width, source.height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        val path = android.graphics.Path().apply { addOval(rect, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        val left = (source.width - size) / 2f
        val top = (source.height - size) / 2f
        canvas.drawBitmap(source, -left, -top, paint)
        canvas.restore()
        return out
    }

    fun delete(context: Context, username: String) {
        fileFor(context, username)?.delete()
    }

    private fun centerSquare(source: Bitmap): Bitmap {
        val size = min(source.width, source.height)
        if (source.width == size && source.height == size) return source
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        return Bitmap.createBitmap(source, x, y, size, size)
    }
}
