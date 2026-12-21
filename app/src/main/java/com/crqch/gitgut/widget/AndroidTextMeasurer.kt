package com.crqch.gitgut.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.crqch.gitgut.config.WidgetFont

/** [TextMeasurer] backed by android.graphics.Paint with the bundled widget font. */
class AndroidTextMeasurer(context: Context, private val font: WidgetFont) : TextMeasurer {
    private val regular: Typeface =
        ResourcesCompat.getFont(context, font.regularRes) ?: Typeface.DEFAULT
    private val bold: Typeface =
        ResourcesCompat.getFont(context, font.boldRes) ?: regular
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val bounds = Rect()

    fun typeface(bold: Boolean): Typeface = if (bold) this.bold else regular

    override fun measure(text: String, fontSizePx: Float, bold: Boolean): TextMetrics {
        paint.typeface = typeface(bold)
        paint.textSize = fontSizePx.coerceAtLeast(1f)
        val width = paint.measureText(text)
        val fm = paint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent).coerceAtLeast(1f)
        bounds.setEmpty()
        if (text.isNotEmpty()) paint.getTextBounds(text, 0, text.length, bounds)
        val lineCenter = (fm.ascent + fm.descent) / 2f
        val glyphCenter = (bounds.top + bounds.bottom) / 2f
        return TextMetrics(
            widthPx = width,
            lineHeightPx = lineHeight,
            opticalShiftPx = lineCenter - glyphCenter,
        )
    }
}
