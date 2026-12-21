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
    fun squareGridFillsWidgetByShrinkingColumnsOnTallResizes() {
        for (density in listOf(1f, 1.5f, 2f, 2.625f, 3f)) {
            for ((name, dims) in widgetSizesDp) {
                val widthPx = (dims.first * density).toInt()
                val heightPx = (dims.second * density).toInt()
                val layout = layoutFor(widthPx, heightPx, density)
                val g = layout.geometry
                val ctx = "$name @${density}x (${widthPx}x$heightPx)"
                assertFalse("$ctx should fit", g.isEmpty)
                assertEquals(7, g.rows)
                assertTrue("$ctx columns", g.columns in 1..53)
                val availW = layout.gridArea.width
                val availH = layout.gridArea.height - layout.monthLabelHeightPx - layout.monthLabelGapPx

                // Square, uniform cells with uniform gaps; never overflow the grid area.
                assertEquals("$ctx cells must be square", g.cellWidthPx, g.cellHeightPx)
                assertTrue("$ctx cell positive", g.cellWidthPx > 0)
                assertEquals(0, g.extraWidthPx)
                assertEquals(0, g.extraHeightPx)
                assertEquals(g.columns * g.cellWidthPx + (g.columns - 1) * g.gapPx, g.gridWidthPx)
                assertEquals(7 * g.cellHeightPx + 6 * g.gapPx, g.gridHeightPx)
                assertTrue("$ctx grid width", g.gridWidthPx <= availW)
                assertTrue("$ctx grid height", g.gridHeightPx <= availH)
                assertTrue(g.offsetXPx >= 0 && g.offsetYPx >= 0)
                assertTrue(g.gridWidthPx + 2 * g.offsetXPx <= availW)
                assertTrue(g.gridHeightPx + 2 * g.offsetYPx <= availH)
                assertTrue(layout.gridBitmapLeftPx >= layout.gridArea.left)
                assertTrue(layout.gridBitmapLeftPx + layout.gridBitmapWidthPx <= layout.gridArea.right)
                assertTrue(layout.gridBitmapTopPx >= layout.gridArea.top)
                assertTrue(layout.gridBitmapTopPx + layout.gridBitmapHeightPx <= layout.gridArea.bottom)
                for (c in 0 until g.columns - 1) {
                    val gap = g.columnLeft(c + 1) - (g.columnLeft(c) + g.columnWidth(c))
                    assertEquals("$ctx horizontal gap at $c", g.gapPx, gap)
                }
                for (r in 0 until g.rows - 1) {
                    val gap = g.rowTop(r + 1) - (g.rowTop(r) + g.rowHeight(r))
                    assertEquals("$ctx vertical gap at $r", g.gapPx, gap)
                }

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
                if (g.cellWidthPx >= 3) assertTrue("$ctx gap for readable cells", g.gapPx > 0)

                // Once cells are readable, square cells must still fill most of the widget in both
                // dimensions (no tall bars, no large dead bands).
                if (availW >= 159 && availH >= 28) {
                    val fillW = g.gridWidthPx.toDouble() / availW
                    val fillH = g.gridHeightPx.toDouble() / availH
                    assertTrue("$ctx fill height $fillH", fillH >= 0.75)
                    // Width can only be filled with 53 columns when the widget is not wider than
                    // the grid's natural 53:7 aspect ratio.
                    if (availW.toDouble() / availH <= 7.6) {
                        assertTrue("$ctx fill width $fillW", fillW >= 0.75)
                    }
                }
            }
        }
    }

    @Test
    fun defaultWideWidgetKeepsAllWeeksAndTallResizeShrinksColumns() {
        val density = 2.625f
        val wide = layoutFor((320f * density).toInt(), (80f * density).toInt(), density).geometry
        val tall = layoutFor((320f * density).toInt(), (375f * density).toInt(), density).geometry
        // 4×1 is close to the natural 53:7 aspect ratio: keep the full year with square cells.
        assertEquals(53, wide.columns)
        assertEquals(wide.cellWidthPx, wide.cellHeightPx)
        assertTrue(wide.gridHeightPx.toDouble() / layoutFor((320f * density).toInt(), (80f * density).toInt(), density).gridArea.height >= 0.75)
        // 4×5 must stay square: shrink the visible week columns instead of stretching cells.
        assertTrue(tall.columns < 53)
        assertEquals(tall.cellWidthPx, tall.cellHeightPx)
        assertTrue(tall.cellHeightPx > 20)
        val tallLayout = layoutFor((320f * density).toInt(), (375f * density).toInt(), density)
        assertTrue(tall.gridHeightPx.toDouble() / tallLayout.gridArea.height >= 0.90)
        assertTrue(tall.gridWidthPx.toDouble() / tallLayout.gridArea.width >= 0.85)
    }

    @Test
    fun gapScalesWithCellSize() {
        val small = GridGeometryCalculator.compute(widthPx = 300, heightPx = 40)
        val large = GridGeometryCalculator.compute(widthPx = 900, heightPx = 120)
        assertTrue(small.gapPx > 0)
        assertTrue(large.gapPx > small.gapPx)
        assertTrue(small.gridWidthPx <= 300 && small.gridHeightPx <= 40)
        assertTrue(large.gridWidthPx <= 900 && large.gridHeightPx <= 120)
        assertEquals(small.cellWidthPx, small.cellHeightPx)
        assertEquals(large.cellWidthPx, large.cellHeightPx)
        val ratio = large.gapPx.toFloat() / (large.cellWidthPx + large.gapPx)
        assertTrue("gap ratio $ratio", ratio in 0.08f..0.25f)
    }

    @Test
    fun monthLabelsReserveSpaceAndGridStillFillsRemainder() {
        val density = 2.625f
        val withLabels = layoutFor((320f * density).toInt(), (80f * density).toInt(), density, paddingDp = 8, showMonthLabels = true)
        assertTrue(withLabels.monthLabelHeightPx > 0)
        assertEquals(withLabels.gridBitmapHeightPx, withLabels.geometry.gridHeightPx + withLabels.monthLabelHeightPx + withLabels.monthLabelGapPx)
        assertTrue(withLabels.gridBitmapHeightPx <= withLabels.gridArea.height)
        assertTrue(withLabels.gridBitmapTopPx >= withLabels.gridArea.top)
        assertTrue(withLabels.gridBitmapTopPx + withLabels.gridBitmapHeightPx <= withLabels.gridArea.bottom)

        val without = layoutFor((320f * density).toInt(), (80f * density).toInt(), density, paddingDp = 8, showMonthLabels = false)
        assertEquals(0, without.monthLabelHeightPx)
        assertTrue(withLabels.geometry.gridHeightPx <= without.geometry.gridHeightPx)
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

        val empty = GridGeometryCalculator.compute(widthPx = 10, heightPx = 6)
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
