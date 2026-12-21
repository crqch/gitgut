package com.crqch.gitgut.widget

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pixel-exact geometry for the 7 × weeks contribution grid inside an available rectangle.
 * Cells are always square, every gap is equal, and the grid never exceeds the rectangle.
 *
 * The grid tries to keep all 53 week columns when square cells still fill most of the available
 * area (e.g. the default 4×1 widget). When a widget is resized taller, it keeps square cells,
 * fills the height, and shows fewer (most recent) week columns so the grid shrinks in width
 * instead of turning into tall bars or leaving large empty bands.
 */
data class GridGeometry(
    val columns: Int,
    val rows: Int,
    val cellWidthPx: Int,
    val cellHeightPx: Int,
    val extraWidthPx: Int,
    val extraHeightPx: Int,
    val gapPx: Int,
    val gridWidthPx: Int,
    val gridHeightPx: Int,
    val offsetXPx: Int = 0,
    val offsetYPx: Int = 0,
) {
    val maxCellWidthPx: Int get() = cellWidthPx + if (extraWidthPx > 0) 1 else 0
    val maxCellHeightPx: Int get() = cellHeightPx + if (extraHeightPx > 0) 1 else 0
    val pitchXPx: Int get() = cellWidthPx + gapPx
    val pitchYPx: Int get() = cellHeightPx + gapPx
    val isEmpty: Boolean get() = cellWidthPx <= 0 || cellHeightPx <= 0

    fun columnWidth(column: Int): Int = cellWidthPx + if (column < extraWidthPx) 1 else 0
    fun rowHeight(row: Int): Int = cellHeightPx + if (row < extraHeightPx) 1 else 0
    fun columnLeft(column: Int): Int = column * (cellWidthPx + gapPx) + min(column, extraWidthPx)
    fun rowTop(row: Int): Int = row * (cellHeightPx + gapPx) + min(row, extraHeightPx)
}

object GridGeometryCalculator {
    /** Gap as a fraction of the cell size; roughly matches scarf005/gc's tight packing. */
    const val GAP_RATIO = 0.22f

    /**
     * Minimum fraction of both available dimensions that all 53 week columns must fill with
     * square cells before we keep the full year visible. Below this, the grid keeps squares and
     * shows fewer recent weeks so it can fill the widget height instead of leaving dead space.
     */
    const val FULL_YEAR_FILL_THRESHOLD = 0.70

    /**
     * Fit square cells into [widthPx] × [heightPx] with uniform gaps, never overflowing.
     * [columns] is the number of week columns to render (most recent weeks are used).
     */
    fun compute(
        widthPx: Int,
        heightPx: Int,
        columns: Int = 53,
        rows: Int = 7,
        gapRatio: Float = GAP_RATIO,
    ): GridGeometry {
        require(columns > 0 && rows > 0) { "columns and rows must be positive" }
        val width = widthPx.coerceAtLeast(0)
        val height = heightPx.coerceAtLeast(0)
        if (width < 1 || height < 1) return empty(columns, rows)

        val full = fitColumns(width, height, columns, rows, gapRatio)
        if (full != null && full.second >= FULL_YEAR_FILL_THRESHOLD) return full.first

        // Taller/narrower widget: keep square cells, shrink the visible week columns until the
        // grid fills both dimensions as tightly as possible.
        var best: Pair<GridGeometry, Double>? = null
        for (candidateColumns in columns downTo 1) {
            val fit = fitColumns(width, height, candidateColumns, rows, gapRatio) ?: continue
            val (geometry, fill) = fit
            val current = best
            if (current == null || fill > current.second + 1e-6) {
                best = fit
            }
        }
        return best?.first ?: empty(columns, rows)
    }

    /** Returns geometry + how much of both dimensions it fills (0..1), or null if impossible. */
    private fun fitColumns(
        width: Int,
        height: Int,
        columns: Int,
        rows: Int,
        gapRatio: Float,
    ): Pair<GridGeometry, Double>? {
        if (width < columns || height < rows) return null
        val minPitch = min(width.toDouble() / columns, height.toDouble() / rows)
        var gap = if (minPitch < 2.5) {
            0
        } else {
            max(1, floor(minPitch * gapRatio / (1f + gapRatio)).toInt())
        }
        while (gap > 0 && ((width - (columns - 1) * gap) < columns || (height - (rows - 1) * gap) < rows)) {
            gap--
        }
        val availableWidth = width - (columns - 1) * gap
        val availableHeight = height - (rows - 1) * gap
        if (availableWidth < columns || availableHeight < rows) return null
        val cell = min(availableWidth / columns, availableHeight / rows)
        if (cell <= 0) return null
        val gridWidth = columns * cell + (columns - 1) * gap
        val gridHeight = rows * cell + (rows - 1) * gap
        val fill = min(gridWidth.toDouble() / width, gridHeight.toDouble() / height)
        return GridGeometry(
            columns = columns,
            rows = rows,
            cellWidthPx = cell,
            cellHeightPx = cell,
            extraWidthPx = 0,
            extraHeightPx = 0,
            gapPx = gap,
            gridWidthPx = gridWidth,
            gridHeightPx = gridHeight,
            offsetXPx = max(0, (width - gridWidth) / 2),
            offsetYPx = max(0, (height - gridHeight) / 2),
        ) to fill
    }

    private fun empty(columns: Int, rows: Int) = GridGeometry(
        columns = columns,
        rows = rows,
        cellWidthPx = 0,
        cellHeightPx = 0,
        extraWidthPx = 0,
        extraHeightPx = 0,
        gapPx = 0,
        gridWidthPx = 0,
        gridHeightPx = 0,
    )
}

/** Rect in integer pixels. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

data class TextMetrics(
    val widthPx: Float,
    val lineHeightPx: Float,
    /** Positive when the glyphs sit above the line-box centre and should move down. */
    val opticalShiftPx: Float,
)

/** Measured text at a given pixel size; implemented with android.graphics.Paint on device. */
fun interface TextMeasurer {
    fun measure(text: String, fontSizePx: Float, bold: Boolean): TextMetrics
}

data class GraphLayout(
    val widthPx: Int,
    val heightPx: Int,
    val paddingPx: Int,
    val content: PixelRect,
    val headerHeightPx: Int,
    val headerGapPx: Int,
    val showHeader: Boolean,
    val avatarSizePx: Int,
    val titleFontPx: Float,
    val totalFontPx: Float,
    val titleWidthPx: Int,
    val totalWidthPx: Int,
    val innerGapPx: Int,
    val monthLabelHeightPx: Int,
    val monthLabelGapPx: Int,
    val gridArea: PixelRect,
    val geometry: GridGeometry,
    /** Top-left of the rendered bitmap (grid + optional month labels), filling the grid area. */
    val gridBitmapLeftPx: Int,
    val gridBitmapTopPx: Int,
    val gridBitmapWidthPx: Int,
    val gridBitmapHeightPx: Int,
    val message: PixelRect,
)

data class NumberLayout(
    val widthPx: Int,
    val heightPx: Int,
    val paddingPx: Int,
    val content: PixelRect,
    val showCaption: Boolean,
    val captionFontPx: Float,
    val captionHeightPx: Int,
    val captionGapPx: Int,
    val numberArea: PixelRect,
    val numberFontPx: Float,
    val opticalShiftPx: Float,
)

object WidgetLayoutCalculator {

    fun computeGraphLayout(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        paddingDp: Int,
        showAvatar: Boolean,
        showTitle: Boolean,
        showTotal: Boolean,
        showMonthLabels: Boolean,
        titleText: String,
        totalText: String,
        measurer: TextMeasurer,
    ): GraphLayout {
        val width = widthPx.coerceAtLeast(0)
        val height = heightPx.coerceAtLeast(0)
        val densitySafe = density.coerceAtLeast(0.5f)
        val padding = (paddingDp.coerceIn(0, 24) * densitySafe).roundToInt()
            .coerceAtMost(min(width, height) / 2)
        val content = PixelRect(padding, padding, width - padding, height - padding)
        val cw = content.width
        val ch = content.height

        val showHeader = (showAvatar || showTitle || showTotal) && ch > 0 && cw > 0
        val headerHeight = if (showHeader) {
            (ch * 0.27f).roundToInt().coerceIn((16f * densitySafe).roundToInt(), (26f * densitySafe).roundToInt())
                .coerceAtMost((ch * 0.42f).roundToInt())
        } else {
            0
        }
        val headerGap = if (showHeader) {
            max((2f * densitySafe).roundToInt(), (headerHeight * 0.18f).roundToInt())
        } else {
            0
        }

        val avatarSize = if (showAvatar && showHeader) {
            (headerHeight * 0.86f).roundToInt().coerceAtLeast(1)
        } else {
            0
        }
        val innerGap = if (showHeader) (headerHeight * 0.22f).roundToInt().coerceAtLeast(1) else 0

        var titleFont = if (showHeader) (headerHeight * 0.56f).coerceAtLeast(8f * densitySafe) else 0f
        var totalFont = if (showHeader) (headerHeight * 0.58f).coerceAtLeast(8f * densitySafe) else 0f

        var totalWidth = 0
        if (showHeader && showTotal) {
            val measured = measurer.measure(totalText, totalFont, bold = true).widthPx
            val maxTotal = cw * 0.48f
            if (measured > maxTotal && measured > 0f) {
                totalFont = (totalFont * maxTotal / measured).coerceAtLeast(6f * densitySafe)
            }
            totalWidth = measurer.measure(totalText, totalFont, bold = true).widthPx.roundToInt()
                .coerceAtMost((cw * 0.62f).roundToInt())
        }

        var titleWidth = 0
        if (showHeader && showTitle) {
            val reserved = avatarSize + (if (avatarSize > 0) innerGap else 0) +
                totalWidth + (if (totalWidth > 0) innerGap else 0)
            titleWidth = (cw - reserved).coerceAtLeast(0)
            // If the total eats too much room, shrink the title font slightly rather than clip.
            if (titleWidth in 1 until (titleFont * 2f).roundToInt()) {
                titleFont = (titleWidth * 0.55f).coerceAtLeast(6f * densitySafe)
            }
            if (titleWidth == 0) {
                // No room for title: keep the total readable instead.
                titleFont = 0f
            }
        }
        // Avoid unused-parameter warnings while keeping the title text part of the layout contract.
        if (titleText.isEmpty() && showTitle) titleFont = titleFont.coerceAtLeast(1f)

        val monthLabelHeight = if (showMonthLabels && ch > 0) {
            (9f * densitySafe).roundToInt().coerceAtLeast(8)
        } else {
            0
        }
        val monthLabelGap = if (showMonthLabels && ch > 0) (2f * densitySafe).roundToInt().coerceAtLeast(1) else 0

        val gridAreaTop = content.top + headerHeight + headerGap
        val gridArea = PixelRect(
            left = content.left,
            top = gridAreaTop.coerceAtMost(content.bottom),
            right = content.right,
            bottom = content.bottom,
        )
        val gridAvailHeight = (gridArea.height - monthLabelHeight - monthLabelGap).coerceAtLeast(0)
        val geometry = GridGeometryCalculator.compute(
            widthPx = gridArea.width,
            heightPx = gridAvailHeight,
            columns = 53,
            rows = 7,
        )

        val bitmapWidth = if (geometry.isEmpty) 0 else geometry.gridWidthPx
        val bitmapHeight = if (geometry.isEmpty) 0 else geometry.gridHeightPx + monthLabelHeight + monthLabelGap
        val bitmapLeft = gridArea.left + geometry.offsetXPx
        val bitmapTop = if (geometry.isEmpty) {
            gridArea.top
        } else {
            gridArea.top + (gridArea.height - bitmapHeight) / 2
        }

        val message = PixelRect(
            left = gridArea.left,
            top = gridArea.top,
            right = gridArea.right,
            bottom = gridArea.bottom,
        )

        return GraphLayout(
            widthPx = width,
            heightPx = height,
            paddingPx = padding,
            content = content,
            headerHeightPx = headerHeight,
            headerGapPx = headerGap,
            showHeader = showHeader,
            avatarSizePx = avatarSize,
            titleFontPx = titleFont,
            totalFontPx = totalFont,
            titleWidthPx = titleWidth,
            totalWidthPx = totalWidth,
            innerGapPx = innerGap,
            monthLabelHeightPx = monthLabelHeight,
            monthLabelGapPx = monthLabelGap,
            gridArea = gridArea,
            geometry = geometry,
            gridBitmapLeftPx = bitmapLeft,
            gridBitmapTopPx = bitmapTop,
            gridBitmapWidthPx = bitmapWidth,
            gridBitmapHeightPx = bitmapHeight,
            message = message,
        )
    }

    fun computeNumberLayout(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        paddingDp: Int,
        showCaption: Boolean,
        numberText: String,
        captionText: String,
        measurer: TextMeasurer,
    ): NumberLayout {
        val width = widthPx.coerceAtLeast(0)
        val height = heightPx.coerceAtLeast(0)
        val densitySafe = density.coerceAtLeast(0.5f)
        val padding = (paddingDp.coerceIn(0, 24) * densitySafe).roundToInt()
            .coerceAtMost(min(width, height) / 2)
        val content = PixelRect(padding, padding, width - padding, height - padding)
        val cw = content.width
        val ch = content.height

        val captionVisible = showCaption && ch > 0 && cw > 0
        var captionFont = if (captionVisible) {
            (ch * 0.13f).coerceIn(8f * densitySafe, 12f * densitySafe)
        } else {
            0f
        }
        val captionMetrics = if (captionVisible) measurer.measure(captionText, captionFont, bold = false) else null
        if (captionMetrics != null && captionMetrics.widthPx > cw && captionMetrics.widthPx > 0f) {
            captionFont = (captionFont * cw / captionMetrics.widthPx).coerceAtLeast(6f * densitySafe)
        }
        val captionLine = if (captionVisible) {
            measurer.measure(captionText, captionFont, bold = false).lineHeightPx.roundToInt().coerceAtLeast(1)
        } else {
            0
        }
        val captionGap = if (captionVisible) max((2f * densitySafe).roundToInt(), (ch * 0.03f).roundToInt()) else 0
        val captionBlock = if (captionVisible) captionLine + captionGap else 0
        val numberArea = PixelRect(
            left = content.left,
            top = content.top,
            right = content.right,
            bottom = (content.bottom - captionBlock).coerceAtLeast(content.top),
        )
        val maxW = (numberArea.width * 0.96f).coerceAtLeast(1f)
        val maxH = (numberArea.height * 0.96f).coerceAtLeast(1f)

        var numberFont = 100f
        var opticalShift = 0f
        if (numberText.isNotEmpty() && numberArea.width > 0 && numberArea.height > 0) {
            val ref = measurer.measure(numberText, 100f, bold = true)
            val refW = ref.widthPx.coerceAtLeast(0.01f)
            val refH = ref.lineHeightPx.coerceAtLeast(0.01f)
            numberFont = 100f * min(maxW / refW, maxH / refH)
            // Ensure optical padding fits inside the number area.
            var metrics = measurer.measure(numberText, numberFont, bold = true)
            opticalShift = metrics.opticalShiftPx
            val needed = metrics.lineHeightPx + 2f * kotlin.math.abs(opticalShift)
            if (needed > maxH && needed > 0f) {
                numberFont *= maxH / needed
                metrics = measurer.measure(numberText, numberFont, bold = true)
                opticalShift = metrics.opticalShiftPx
            }
        }

        return NumberLayout(
            widthPx = width,
            heightPx = height,
            paddingPx = padding,
            content = content,
            showCaption = captionVisible,
            captionFontPx = captionFont,
            captionHeightPx = captionLine,
            captionGapPx = captionGap,
            numberArea = numberArea,
            numberFontPx = numberFont,
            opticalShiftPx = opticalShift,
        )
    }
}
