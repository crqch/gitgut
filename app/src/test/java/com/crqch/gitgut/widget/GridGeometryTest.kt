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

    private fun layoutFor(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        paddingDp: Int = 10,
        showMonthLabels: Boolean = false,
    ) = WidgetLayoutCalculator.computeGraphLayout(
        widthPx = widthPx,
        heightPx = heightPx,
        density = density,
        paddingDp = paddingDp,
        showAvatar = true,
        showTitle = true,
        showTotal = true,
        showMonthLabels = showMonthLabels,
        titleText = "octocat's contributions",
        totalText = "2,924",
        measurer = fakeMeasurer,
    )

    @Test
    fun gridFillsAvailableRectangleExactlyAcrossSizesAndDensities() {
        for (density in listOf(1f, 1.5f, 2f, 2.625f, 3f)) {
            for ((name, dims) in widgetSizesDp) {
                val widthPx = (dims.first * density).toInt()
                val heightPx = (dims.second * density).toInt()
                val layout = layoutFor(widthPx, heightPx, density)
                val g = layout.geometry
                val ctx = "$name @${density}x (${widthPx}x$heightPx)"
                assertFalse("$ctx should fit", g.isEmpty)
                assertEquals(53, g.columns)
                assertEquals(7, g.rows)

                val availH = layout.gridArea.height - layout.monthLabelHeightPx - layout.monthLabelGapPx
                // Edge-to-edge fill: the grid and bitmap use the entire allocated rectangle.
                assertEquals("$ctx grid width", layout.gridArea.width, g.gridWidthPx)
                assertEquals("$ctx grid height", availH, g.gridHeightPx)
                assertEquals("$ctx bitmap left", layout.gridArea.left, layout.gridBitmapLeftPx)
                assertEquals("$ctx bitmap top", layout.gridArea.top, layout.gridBitmapTopPx)
                assertEquals("$ctx bitmap width", layout.gridArea.width, layout.gridBitmapWidthPx)
                assertEquals("$ctx bitmap height", layout.gridArea.height, layout.gridBitmapHeightPx)

                // Uniform cells (within 1 px) and uniform gaps; sums equal the available rectangle.
                val widths = (0 until g.columns).map(g::columnWidth)
                val heights = (0 until g.rows).map(g::rowHeight)
                assertTrue("$ctx cell widths", widths.min() > 0 && widths.max() - widths.min() <= 1)
                assertTrue("$ctx cell heights", heights.min() > 0 && heights.max() - heights.min() <= 1)
                assertEquals(g.columns * g.cellWidthPx + g.extraWidthPx, widths.sum())
                assertEquals(g.rows * g.cellHeightPx + g.extraHeightPx, heights.sum())
                assertEquals(widths.sum() + 52 * g.gapPx, layout.gridArea.width)
                assertEquals(heights.sum() + 6 * g.gapPx, availH)
                for (c in 0 until g.columns - 1) {
                    val gap = g.columnLeft(c + 1) - (g.columnLeft(c) + g.columnWidth(c))
                    assertEquals("$ctx horizontal gap at $c", g.gapPx, gap)
                }
                for (r in 0 until g.rows - 1) {
                    val gap = g.rowTop(r + 1) - (g.rowTop(r) + g.rowHeight(r))
                    assertEquals("$ctx vertical gap at $r", g.gapPx, gap)
                }
                assertEquals(0, g.columnLeft(0))
                assertEquals(0, g.rowTop(0))
                assertEquals(layout.gridArea.width, g.columnLeft(g.columns - 1) + g.columnWidth(g.columns - 1))
                assertEquals(availH, g.rowTop(g.rows - 1) + g.rowHeight(g.rows - 1))

                // Header stays above the grid and never overlaps it.
                if (layout.showHeader) {
                    assertTrue("$ctx header height", layout.headerHeightPx > 0)
                    assertTrue(layout.headerHeightPx <= (26f * density).toInt())
                    assertTrue(layout.titleFontPx <= layout.headerHeightPx + 0.01f)
                    assertTrue(layout.totalFontPx <= layout.headerHeightPx + 0.01f)
                    assertTrue(layout.avatarSizePx <= layout.headerHeightPx)
                    assertTrue(
                        "$ctx header widths",
                        layout.avatarSizePx + layout.titleWidthPx + layout.totalWidthPx +
                            2 * layout.innerGapPx <= layout.content.width + 2,
                    )
                    assertTrue(layout.gridArea.top >= layout.content.top + layout.headerHeightPx)
                }
                if (minOf(widths.min(), heights.min()) >= 3) assertTrue("$ctx gap for readable cells", g.gapPx > 0)
            }
        }
    }

    @Test
    fun tallerWidgetsStretchCellsToFillInsteadOfLeavingDeadSpace() {
        val density = 2.625f
        val wide = layoutFor((320f * density).toInt(), (80f * density).toInt(), density).geometry
        val tall = layoutFor((320f * density).toInt(), (375f * density).toInt(), density).geometry
        // 4×1 is close to the natural 53:7 aspect ratio, so cells are nearly square.
        assertTrue(abs(wide.cellWidthPx - wide.cellHeightPx) <= 2)
        // 4×5 must fill the height too: cells become tall rectangles rather than leaving white space.
        assertTrue(tall.cellHeightPx > tall.cellWidthPx * 3)
        assertEquals((320f * density).toInt() - 2 * (10f * density).toInt(), tall.gridWidthPx)
    }

    @Test
    fun gapScalesWithSmallerCellDimension() {
        val small = GridGeometryCalculator.compute(widthPx = 300, heightPx = 40)
        val large = GridGeometryCalculator.compute(widthPx = 900, heightPx = 120)
        assertTrue(small.gapPx > 0)
        assertTrue(large.gapPx > small.gapPx)
        assertEquals(300, small.gridWidthPx)
        assertEquals(40, small.gridHeightPx)
        assertEquals(900, large.gridWidthPx)
        assertEquals(120, large.gridHeightPx)
        val ratio = large.gapPx.toFloat() / (large.cellWidthPx + large.gapPx)
        assertTrue("gap ratio $ratio", ratio in 0.08f..0.25f)
    }

    @Test
    fun monthLabelsReserveSpaceAndGridStillFillsRemainder() {
        val density = 2.625f
        val withLabels = layoutFor((320f * density).toInt(), (80f * density).toInt(), density, paddingDp = 8, showMonthLabels = true)
        assertTrue(withLabels.monthLabelHeightPx > 0)
        assertEquals(withLabels.gridBitmapHeightPx, withLabels.geometry.gridHeightPx + withLabels.monthLabelHeightPx + withLabels.monthLabelGapPx)
        assertEquals(withLabels.gridArea.height, withLabels.gridBitmapHeightPx)
        assertEquals(withLabels.gridArea.top, withLabels.gridBitmapTopPx)

        val without = layoutFor((320f * density).toInt(), (80f * density).toInt(), density, paddingDp = 8, showMonthLabels = false)
        assertEquals(0, without.monthLabelHeightPx)
        assertTrue(withLabels.geometry.maxCellHeightPx <= without.geometry.maxCellHeightPx)
        assertEquals(without.gridArea.height, without.geometry.gridHeightPx)
    }

    @Test
    fun tinyBoundsNeverOverflowOrClip() {
        val layout = layoutFor(widthPx = 40, heightPx = 12, density = 1f, paddingDp = 4)
        assertTrue(layout.geometry.gridWidthPx <= layout.gridArea.width)
        assertTrue(layout.geometry.gridHeightPx <= layout.gridArea.height)
        assertTrue(layout.gridBitmapLeftPx + layout.gridBitmapWidthPx <= layout.gridArea.right)
        assertTrue(layout.gridBitmapTopPx + layout.gridBitmapHeightPx <= layout.gridArea.bottom)
        if (layout.geometry.isEmpty) {
            assertEquals(0, layout.gridBitmapWidthPx)
            assertEquals(0, layout.gridBitmapHeightPx)
        }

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
