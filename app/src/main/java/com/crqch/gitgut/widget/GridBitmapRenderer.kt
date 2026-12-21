package com.crqch.gitgut.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.crqch.gitgut.config.ResolvedTheme
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.applyAlpha
import com.crqch.gitgut.config.parseHexColor
import com.crqch.gitgut.data.ContributionGrid
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MonthLabel(val weekIndex: Int, val text: String)

/**
 * Draws the contribution grid (and optional month labels) into a bitmap at the exact pixel size
 * computed by [WidgetLayoutCalculator]. The same bitmap is used by the real widget and the
 * in-app preview so both stay pixel-identical.
 */
object GridBitmapRenderer {

    fun monthLabels(grid: ContributionGrid, locale: Locale): List<MonthLabel> {
        val labels = ArrayList<MonthLabel>()
        for (week in 0 until grid.weeks) {
            var firstOfMonth: Month? = null
            for (day in 0 until ContributionGrid.DAYS_PER_WEEK) {
                val date = grid.cell(week, day).date
                if (date.dayOfMonth == 1) {
                    firstOfMonth = date.month
                    break
                }
            }
            if (firstOfMonth != null) {
                labels.add(MonthLabel(week, firstOfMonth.getDisplayName(TextStyle.SHORT, locale)))
            }
        }
        return labels
    }

    fun renderGrid(
        context: Context,
        data: com.crqch.gitgut.widget.WidgetRenderData,
        layout: GraphLayout,
        locale: Locale = Locale.getDefault(),
    ): Bitmap? {
        val width = layout.gridBitmapWidthPx
        val height = layout.gridBitmapHeightPx
        if (width <= 0 || height <= 0 || layout.geometry.isEmpty) return null

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val geometry = layout.geometry
        val colors = data.theme.colors
        val textColor = parseHexColor(colors.text)

        if (data.config.showMonthLabels && layout.monthLabelHeightPx > 0) {
            val typeface = ResourcesCompat.getFont(context, data.font.regularRes) ?: Typeface.DEFAULT
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                this.typeface = typeface
                textSize = layout.monthLabelHeightPx * 0.80f
                color = applyAlpha(textColor, 0.72f)
            }
            val fm = paint.fontMetrics
            val baseline = (layout.monthLabelHeightPx - (fm.descent - fm.ascent)) / 2f - fm.ascent
            val firstVisibleWeek = (data.grid.weeks - geometry.columns).coerceAtLeast(0)
            var lastRight = -Float.MAX_VALUE
            for (label in monthLabels(data.grid, locale)) {
                val visibleColumn = label.weekIndex - firstVisibleWeek
                if (visibleColumn !in 0 until geometry.columns) continue
                val textWidth = paint.measureText(label.text)
                var x = geometry.columnLeft(visibleColumn).toFloat()
                if (x + textWidth > width) x = max(0f, width - textWidth)
                if (x < lastRight + 2f) continue
                canvas.drawText(label.text, x, baseline, paint)
                lastRight = x + textWidth
            }
        }

        val topOffset = layout.monthLabelHeightPx + layout.monthLabelGapPx
        val radius = min(min(geometry.cellWidthPx, geometry.cellHeightPx) * 0.22f, min(geometry.cellWidthPx, geometry.cellHeightPx) / 2f)
        val paints = Array(5) { level ->
            val hex = when (level) {
                1 -> colors.level1
                2 -> colors.level2
                3 -> colors.level3
                4 -> colors.level4
                else -> colors.empty
            }
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parseHexColor(hex) }
        }
        val rect = RectF()
        val firstVisibleWeek = (data.grid.weeks - geometry.columns).coerceAtLeast(0)
        for (column in 0 until geometry.columns) {
            val gridWeek = firstVisibleWeek + column
            val left = geometry.columnLeft(column).toFloat()
            val cellWidth = geometry.columnWidth(column).toFloat()
            for (day in 0 until geometry.rows) {
                val level = if (gridWeek in 0 until data.grid.weeks && day < ContributionGrid.DAYS_PER_WEEK) {
                    data.grid.cell(gridWeek, day).level.coerceIn(0, 4)
                } else {
                    0
                }
                val top = (topOffset + geometry.rowTop(day)).toFloat()
                val cellHeight = geometry.rowHeight(day).toFloat()
                rect.set(left, top, left + cellWidth, top + cellHeight)
                val cellRadius = min(radius, min(cellWidth, cellHeight) / 2f)
                if (cellRadius > 0.5f) {
                    canvas.drawRoundRect(rect, cellRadius, cellRadius, paints[level])
                } else {
                    canvas.drawRect(rect, paints[level])
                }
            }
        }
        return bitmap
    }

    fun renderMessage(
        context: Context,
        message: String,
        widthPx: Int,
        heightPx: Int,
        theme: ResolvedTheme,
        font: WidgetFont,
        density: Float,
    ): Bitmap? {
        if (widthPx <= 0 || heightPx <= 0) return null
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val typeface = ResourcesCompat.getFont(context, font.regularRes) ?: Typeface.DEFAULT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            color = applyAlpha(parseHexColor(theme.colors.text), 0.80f)
            textAlign = Paint.Align.CENTER
        }
        val maxWidth = (widthPx * 0.9f).coerceAtLeast(1f)
        val maxHeight = (heightPx * 0.9f).coerceAtLeast(1f)
        var textSize = min(14f * density, heightPx * 0.42f).coerceAtLeast(7f * density)
        var lines: List<String> = emptyList()
        var lineHeight = 1f
        repeat(8) {
            paint.textSize = textSize
            val fm = paint.fontMetrics
            lineHeight = (fm.descent - fm.ascent) * 1.15f
            lines = wrapText(message, paint, maxWidth)
            if (lines.size * lineHeight <= maxHeight || textSize <= 6f * density) return@repeat
            textSize *= 0.85f
        }
        val fm = paint.fontMetrics
        val blockHeight = lines.size * lineHeight
        var y = (heightPx - blockHeight) / 2f - fm.ascent + (lineHeight - (fm.descent - fm.ascent)) / 2f
        val centerX = widthPx / 2f
        for (line in lines) {
            canvas.drawText(line, centerX, y, paint)
            y += lineHeight
        }
        return bitmap
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    current = StringBuilder()
                }
                if (paint.measureText(word) <= maxWidth) {
                    current = StringBuilder(word)
                } else {
                    // Break a single long token (e.g. a long username) across lines.
                    var chunk = StringBuilder()
                    for (ch in word) {
                        if (paint.measureText("$chunk$ch") > maxWidth && chunk.isNotEmpty()) {
                            lines.add(chunk.toString())
                            chunk = StringBuilder()
                        }
                        chunk.append(ch)
                    }
                    current = chunk
                }
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return if (lines.size <= 4) lines else lines.take(3) + (lines.drop(3).joinToString(" "))
    }

    /** Circular fallback avatar with the primary user's initial. */
    fun fallbackAvatar(
        initial: String,
        sizePx: Int,
        backgroundArgb: Int,
        textArgb: Int,
        typeface: Typeface,
    ): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backgroundArgb }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, bg)
        val letter = initial.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
        if (letter.isNotEmpty()) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = textArgb
                this.typeface = typeface
                textSize = size * 0.56f
                textAlign = Paint.Align.CENTER
            }
            val fm = text.fontMetrics
            val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(letter, size / 2f, baseline, text)
        }
        return bitmap
    }
}
