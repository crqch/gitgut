package com.crqch.gitgut.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.ui.ScreenshotTest
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the *actual* Glance RemoteViews (AndroidRemoteViews text with bundled fonts, and
 * ContentProvider-served grid bitmaps) through Robolectric native graphics. This catches real
 * widget translation bugs that the Compose preview cannot.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class GlanceWidgetRenderTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        context = ApplicationProvider.getApplicationContext()
        ScreenshotTest.seedPrimary(context)
    }

    private fun renderRemoteViews(view: View, widthPx: Int, heightPx: Int): Bitmap {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, widthPx, heightPx)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pixels(bitmap: Bitmap): IntArray =
        IntArray(bitmap.width * bitmap.height).also {
            bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }

    private fun isAccentGreen(argb: Int): Boolean =
        android.graphics.Color.alpha(argb) == 255 &&
            android.graphics.Color.green(argb) > 140 &&
            android.graphics.Color.green(argb) - android.graphics.Color.red(argb) > 60

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun graphWidgetGlanceRemoteViewsRendersTitleTotalAndGrid() = runBlocking {
        val id = 55
        WidgetConfigStore(context).save(
            id,
            WidgetConfig(
                type = WidgetType.GRAPH,
                users = listOf(com.crqch.gitgut.data.DemoData.PRIMARY_USER),
                font = WidgetFont.PLUS_JAKARTA_SANS,
                paddingDp = 10,
                cornerRadiusDp = 20,
            ),
        )
        val data = WidgetDataLoader.load(context, id, WidgetType.GRAPH, LocalDate.of(2026, 12, 21))
        assertTrue(data.hasData)
        val result = GlanceRemoteViews().compose(
            context = context,
            size = DpSize(320f.dp(), 86f.dp()),
            content = { GraphWidgetContent(data = data, appWidgetId = id, onClick = {}) },
        )
        val view = result.remoteViews.apply(context, FrameLayout(context))
        assertNotNull(view)
        val bitmap = renderRemoteViews(view, 640, 172)
        save(bitmap, "glance-graph-4x1")
        val px = pixels(bitmap)
        // Grid cells (accent green) and total text (accent green) both render.
        val accent = px.count(::isAccentGreen)
        assertTrue("expected grid + total pixels, got $accent", accent > 300)
        // Top-right region where the total lives must contain accent pixels.
        val totalRegion = (0 until 80).sumOf { dy ->
            (520 until 632).count { dx -> isAccentGreen(px[(30 + dy) * bitmap.width + dx]) }
        }
        assertTrue("expected total text pixels, got $totalRegion", totalRegion > 20)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun graphWidgetTallGlanceRemoteViewsRendersWithMonthLabels() = runBlocking {
        val id = 57
        WidgetConfigStore(context).save(
            id,
            WidgetConfig(
                type = WidgetType.GRAPH,
                users = listOf(com.crqch.gitgut.data.DemoData.PRIMARY_USER),
                font = WidgetFont.INTER,
                showMonthLabels = true,
                paddingDp = 12,
                cornerRadiusDp = 22,
            ),
        )
        val data = WidgetDataLoader.load(context, id, WidgetType.GRAPH, LocalDate.of(2026, 12, 21))
        val result = GlanceRemoteViews().compose(
            context = context,
            size = DpSize(320f.dp(), 150f.dp()),
            content = { GraphWidgetContent(data = data, appWidgetId = id, onClick = {}) },
        )
        val view = result.remoteViews.apply(context, FrameLayout(context))
        val bitmap = renderRemoteViews(view, 640, 300)
        save(bitmap, "glance-graph-4x2")
        val px = pixels(bitmap)
        // Month labels are light text pixels above the grid area.
        val labelPixels = (0 until 300).sumOf { y ->
            (40 until 600).count { x -> android.graphics.Color.red(px[y * bitmap.width + x]) > 100 }
        }
        assertTrue("expected month label pixels, got $labelPixels", labelPixels > 50)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun numberWidgetGlanceRemoteViewsRendersNumberAndCaption() = runBlocking {
        val id = 56
        WidgetConfigStore(context).save(
            id,
            WidgetConfig(
                type = WidgetType.NUMBER,
                users = listOf(com.crqch.gitgut.data.DemoData.PRIMARY_USER),
                font = WidgetFont.JETBRAINS_MONO,
                showCaption = true,
                paddingDp = 12,
                cornerRadiusDp = 22,
            ),
        )
        val data = WidgetDataLoader.load(context, id, WidgetType.NUMBER, LocalDate.of(2026, 12, 21))
        val result = GlanceRemoteViews().compose(
            context = context,
            size = DpSize(162f.dp(), 162f.dp()),
            content = { NumberWidgetContent(data = data, appWidgetId = id, onClick = {}) },
        )
        val view = result.remoteViews.apply(context, FrameLayout(context))
        val bitmap = renderRemoteViews(view, 324, 324)
        save(bitmap, "glance-number-2x2")
        val px = pixels(bitmap)
        val accent = px.count(::isAccentGreen)
        assertTrue("expected large number pixels, got $accent", accent > 1500)
        // Caption is translucent light text near the bottom.
        val caption = (250 until 300).sumOf { y ->
            (40 until 284).count { x -> android.graphics.Color.red(px[y * bitmap.width + x]) > 120 }
        }
        assertTrue("expected caption pixels, got $caption", caption > 50)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun emptyStateRendersMessageInsteadOfBlankWidget() = runBlocking {
        val id = 58
        WidgetConfigStore(context).save(
            id,
            WidgetConfig(type = WidgetType.GRAPH, users = listOf("ghost-user")),
        )
        val data = WidgetDataLoader.load(context, id, WidgetType.GRAPH, LocalDate.of(2026, 12, 21))
        assertTrue(data.emptyMessage != null)
        val result = GlanceRemoteViews().compose(
            context = context,
            size = DpSize(320f.dp(), 86f.dp()),
            content = { GraphWidgetContent(data = data, appWidgetId = id, onClick = {}) },
        )
        val view = result.remoteViews.apply(context, FrameLayout(context))
        val bitmap = renderRemoteViews(view, 640, 172)
        save(bitmap, "glance-graph-empty")
        val px = pixels(bitmap)
        val textPixels = px.count { android.graphics.Color.red(it) > 90 }
        assertTrue("expected message pixels, got $textPixels", textPixels > 50)
    }

@OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun numberWidgetEmptyStateShowsMessageInsteadOfZero() = runBlocking {
        val id = 59
        WidgetConfigStore(context).save(
            id,
            WidgetConfig(type = WidgetType.NUMBER, users = listOf("ghost-user")),
        )
        val data = WidgetDataLoader.load(context, id, WidgetType.NUMBER, LocalDate.of(2026, 12, 21))
        assertTrue(data.emptyMessage != null)
        val result = GlanceRemoteViews().compose(
            context = context,
            size = DpSize(162f.dp(), 162f.dp()),
            content = { NumberWidgetContent(data = data, appWidgetId = id, onClick = {}) },
        )
        val view = result.remoteViews.apply(context, FrameLayout(context))
        val bitmap = renderRemoteViews(view, 324, 324)
        save(bitmap, "glance-number-empty")
        val px = pixels(bitmap)
        val textPixels = px.count { android.graphics.Color.red(it) > 90 }
        assertTrue("expected message pixels, got $textPixels", textPixels > 50)
        // No accent-green number is rendered for the empty state.
        val accent = px.count(::isAccentGreen)
        assertEquals(0, accent)
    }

    private fun Float.dp() = Dp(this)
}

