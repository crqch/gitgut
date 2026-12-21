package com.crqch.gitgut.widget

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridGeometryTest {

    private val fakeMeasurer = TextMeasurer { text, fontSizePx, _ ->
        TextMetrics(
            widthPx = text.length * fontSizePx * 0.56f,
            lineHeightPx = fontSizePx * 1.28f,
            opticalShiftPx = fontSizePx * 0.04f,
        )
    }

    private val widgetSizesDp = listOf(
        "4x1" to (320f to 80f),
        "4x1-min" to (250f to 50f),
        "4x2" to (320f to 150f),
        "4x3" to (320f to 225f),
        "4x4" to (320f to 300f),
        "4x5" to (320f to 375f),
        "wide-landscape" to (480f to 140f),
        "tall-narrow" to (180f to 320f),
        "compact-2x2" to (160f to 160f),
    )

    @Test
    fun gridFitsAndIsMaximalAcrossWidgetSizesAndDensities() {
        for (density in listOf(1f, 1.5f, 2f, 2.625f, 3f)) {
            for ((name, dims) in widgetSizesDp) {
                val widthPx = (dims.first * density).toInt()
                val heightPx = (dims.second * density).toInt()
                val layout = WidgetLayoutCalculator.computeGraphLayout(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    density = density,
                    paddingDp = 10,
                    showAvatar = true,
                    showTitle = true,
                    showTotal = true,
                    showMonthLabels = false,
                    titleText = "crqch's contributions",
                    totalText = "2,924",
                    measurer = fakeMeasurer,
                )
                val g = layout.geometry
                val ctx = "$name @${density}x (${widthPx}x$heightPx)"
                assertTrue("$ctx cell must be positive", g.cellPx > 0)
                assertEquals(53, g.columns)
                assertEquals(7, g.rows)

                // Full fit: grid and bitmap never exceed the allocated area.
                assertTrue("$ctx grid width", g.gridWidthPx <= layout.gridArea.width)
                assertTrue("$ctx grid height", g.gridHeightPx <= layout.gridArea.height)
                assertEquals(53 * g.cellPx + 52 * g.gapPx, g.gridWidthPx)
                assertEquals(7 * g.cellPx + 6 * g.gapPx, g.gridHeightPx)
                assertTrue(g.offsetXPx >= 0 && g.offsetYPx >= 0)
                assertTrue(layout.gridBitmapLeftPx >= layout.gridArea.left)
                assertTrue(layout.gridBitmapLeftPx + layout.gridBitmapWidthPx <= layout.gridArea.right)
                assertTrue(layout.gridBitmapTopPx >= layout.gridArea.top)
                assertTrue(layout.gridBitmapTopPx + layout.gridBitmapHeightPx <= layout.gridArea.bottom)
                assertTrue(layout.gridArea.top >= layout.content.top)

                // Header is above the grid and never overlaps it.
                if (layout.showHeader) {
                    assertTrue("$ctx header height", layout.headerHeightPx > 0)
                    assertTrue(layout.headerHeightPx <= (26f * density).toInt())
                    assertTrue(layout.headerHeightPx <= (layout.content.height * 0.43f).toInt() + 1)
                    assertTrue(layout.titleFontPx <= layout.headerHeightPx + 0.01f)
                    assertTrue(layout.totalFontPx <= layout.headerHeightPx + 0.01f)
                    assertTrue(layout.avatarSizePx <= layout.headerHeightPx)
                    assertTrue(
                        "$ctx header widths",
                        layout.avatarSizePx + layout.titleWidthPx + layout.totalWidthPx +
                            2 * layout.innerGapPx <= layout.content.width + 2,
                    )
                }

                // Maximality with the same gap: one more pixel of cell size must overflow.
                val wider = 53 * (g.cellPx + 1) + 52 * g.gapPx
                val taller = 7 * (g.cellPx + 1) + 6 * g.gapPx
                val availH = layout.gridArea.height - layout.monthLabelHeightPx - layout.monthLabelGapPx
                assertTrue("$ctx not maximal", wider > layout.gridArea.width || taller > availH)

                // The constraining dimension is filled up to centering/rounding leftovers, and
                // cells of a readable size always get a visible uniform gap.
                if (wider > layout.gridArea.width) {
                    // Width-limited: horizontal leftover is at most one pixel per column.
                    assertTrue(
                        "$ctx should fill width, leftover=${layout.gridArea.width - g.gridWidthPx}",
                        layout.gridArea.width - g.gridWidthPx <= 53,
                    )
                } else if (taller > availH) {
                    assertTrue(
                        "$ctx should fill height, leftover=${availH - g.gridHeightPx}",
                        availH - g.gridHeightPx <= 7,
                    )
                }
                if (g.cellPx >= 3) assertTrue("$ctx gap for readable cells", g.gapPx > 0)
            }
        }
    }

    @Test
    fun gapScalesUniformlyWithCellSize() {
        val small = GridGeometryCalculator.compute(widthPx = 300, heightPx = 40)
        val large = GridGeometryCalculator.compute(widthPx = 900, heightPx = 120)
        assertTrue(small.gapPx > 0)
        assertTrue(large.gapPx > small.gapPx)
        assertEquals(small.cellPx, small.gridHeightPx.let { (it - 6 * small.gapPx) / 7 })
        // Gap stays a modest fraction of the pitch for a tight, gc-like packing.
        val ratio = large.gapPx.toFloat() / (large.cellPx + large.gapPx)
        assertTrue("gap ratio $ratio", ratio in 0.10f..0.25f)
    }

    @Test
    fun monthLabelsReserveSpaceWithoutOverflow() {
        val density = 2.625f
        val withLabels = WidgetLayoutCalculator.computeGraphLayout(
            widthPx = (320f * density).toInt(),
            heightPx = (80f * density).toInt(),
            density = density,
            paddingDp = 8,
            showAvatar = true,
            showTitle = true,
            showTotal = true,
            showMonthLabels = true,
            titleText = "crqch's contributions",
            totalText = "2,924",
            measurer = fakeMeasurer,
        )
        assertTrue(withLabels.monthLabelHeightPx > 0)
        assertEquals(withLabels.gridBitmapHeightPx, withLabels.geometry.gridHeightPx + withLabels.monthLabelHeightPx + withLabels.monthLabelGapPx)
        assertTrue(withLabels.gridBitmapTopPx + withLabels.gridBitmapHeightPx <= withLabels.gridArea.bottom)
        assertTrue(withLabels.gridBitmapTopPx >= withLabels.gridArea.top)

        val without = WidgetLayoutCalculator.computeGraphLayout(
            widthPx = (320f * density).toInt(),
            heightPx = (80f * density).toInt(),
            density = density,
            paddingDp = 8,
            showAvatar = true,
            showTitle = true,
            showTotal = true,
            showMonthLabels = false,
            titleText = "crqch's contributions",
            totalText = "2,924",
            measurer = fakeMeasurer,
        )
        assertEquals(0, without.monthLabelHeightPx)
        assertTrue(withLabels.geometry.cellPx <= without.geometry.cellPx)
    }

    @Test
    fun tinyBoundsNeverOverflowOrClip() {
        val layout = WidgetLayoutCalculator.computeGraphLayout(
            widthPx = 40,
            heightPx = 12,
            density = 1f,
            paddingDp = 4,
            showAvatar = true,
            showTitle = true,
            showTotal = true,
            showMonthLabels = false,
            titleText = "crqch's contributions",
            totalText = "2,924",
            measurer = fakeMeasurer,
        )
        assertTrue(layout.geometry.gridWidthPx <= layout.gridArea.width)
        assertTrue(layout.geometry.gridHeightPx <= layout.gridArea.height)
        assertTrue(layout.gridBitmapLeftPx + layout.gridBitmapWidthPx <= layout.gridArea.right)
        assertTrue(layout.gridBitmapTopPx + layout.gridBitmapHeightPx <= layout.gridArea.bottom)

        val empty = GridGeometryCalculator.compute(widthPx = 10, heightPx = 10)
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.gridWidthPx)
        assertEquals(0, empty.gridHeightPx)
    }

    @Test
    fun numberLayoutAutoScalesAndFitsAcrossSizesAndCounts() {
        val sizes = listOf("1x1" to (76f to 76f), "1x2" to (76f to 160f), "2x1" to (160f to 76f), "2x2" to (160f to 160f))
        val counts = listOf("0", "42", "2,924", "123,456", "987,654,321")
        for (density in listOf(1f, 2.625f, 3f)) {
            for ((name, dims) in sizes) {
                for (count in counts) {
                    val layout = WidgetLayoutCalculator.computeNumberLayout(
                        widthPx = (dims.first * density).toInt(),
                        heightPx = (dims.second * density).toInt(),
                        density = density,
                        paddingDp = 8,
                        showCaption = true,
                        numberText = count,
                        captionText = "contributions",
                        measurer = fakeMeasurer,
                    )
                    val ctx = "$name @${density}x count=$count"
                    assertTrue("$ctx font", layout.numberFontPx > 0f)
                    val metrics = fakeMeasurer.measure(count, layout.numberFontPx, true)
                    assertTrue("$ctx width", metrics.widthPx <= layout.numberArea.width * 0.965f)
                    val neededHeight = metrics.lineHeightPx + 2f * abs(layout.opticalShiftPx)
                    assertTrue("$ctx height", neededHeight <= layout.numberArea.height * 0.965f)
                    assertTrue("$ctx caption fits", layout.numberArea.bottom + layout.captionGapPx + layout.captionHeightPx <= layout.content.bottom + 1)
                    assertTrue(layout.captionFontPx > 0f)
                }
            }
        }
    }

    @Test
    fun longerNumbersGetSmallerFontsAndCaptionToggleAddsSpace() {
        val density = 2f
        val short = WidgetLayoutCalculator.computeNumberLayout(
            widthPx = 300, heightPx = 300, density = density, paddingDp = 10,
            showCaption = true, numberText = "42", captionText = "contributions", measurer = fakeMeasurer,
        )
        val long = WidgetLayoutCalculator.computeNumberLayout(
            widthPx = 300, heightPx = 300, density = density, paddingDp = 10,
            showCaption = true, numberText = "123,456,789", captionText = "contributions", measurer = fakeMeasurer,
        )
        assertTrue(long.numberFontPx < short.numberFontPx)
        val noCaption = WidgetLayoutCalculator.computeNumberLayout(
            widthPx = 300, heightPx = 300, density = density, paddingDp = 10,
            showCaption = false, numberText = "123,456,789", captionText = "contributions", measurer = fakeMeasurer,
        )
        assertFalse(noCaption.showCaption)
        assertTrue(noCaption.numberArea.height > long.numberArea.height)
        assertTrue(noCaption.numberFontPx >= long.numberFontPx)
    }
}
