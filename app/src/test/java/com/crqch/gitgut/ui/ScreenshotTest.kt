package com.crqch.gitgut.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crqch.gitgut.config.ColorSet
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.AvatarStore
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.DemoData
import com.crqch.gitgut.data.StatusStore
import com.crqch.gitgut.ui.config.WidgetConfigScreen
import com.crqch.gitgut.ui.config.WidgetConfigViewModel
import com.crqch.gitgut.ui.home.HomeScreen
import com.crqch.gitgut.ui.theme.GitgutTheme
import com.crqch.gitgut.ui.widgetpreview.PreviewBackdrop
import com.crqch.gitgut.ui.widgetpreview.WidgetPreviewFrame
import com.crqch.gitgut.widget.WidgetDataLoader
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        context = ApplicationProvider.getApplicationContext()
        seedPrimary(context)
    }

    @Test
    fun homeScreen() {
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) { HomeScreen() }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/home.png")
    }

    @Test
    fun configGraphTop() {
        WidgetConfigStore(context).save(
            101,
            WidgetConfig(type = WidgetType.GRAPH, users = listOf(DemoData.PRIMARY_USER)),
        )
        val viewModel = WidgetConfigViewModel(context as android.app.Application, 101, WidgetType.GRAPH)
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) { WidgetConfigScreen(viewModel = viewModel, onCancel = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/config-graph.png")
    }

    @Test
    fun configCustomColors() {
        WidgetConfigStore(context).save(
            102,
            WidgetConfig(type = WidgetType.GRAPH, users = listOf(DemoData.PRIMARY_USER)),
        )
        val viewModel = WidgetConfigViewModel(context as android.app.Application, 102, WidgetType.GRAPH)
        viewModel.selectTheme(ThemePreset.CUSTOM)
        viewModel.updateCustomColor(com.crqch.gitgut.ui.config.CustomColorField.LEVEL4, "#39D353")
        viewModel.updateCustomColor(com.crqch.gitgut.ui.config.CustomColorField.ACCENT, "#39D353")
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) { WidgetConfigScreen(viewModel = viewModel, onCancel = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("config-list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/config-custom.png")
    }

    @Test
    fun configFontsAndElements() {
        WidgetConfigStore(context).save(
            103,
            WidgetConfig(type = WidgetType.GRAPH, users = listOf(DemoData.PRIMARY_USER)),
        )
        val viewModel = WidgetConfigViewModel(context as android.app.Application, 103, WidgetType.GRAPH)
        viewModel.selectFont(WidgetFont.INTER_TIGHT)
        viewModel.updateConfig { it.copy(showMonthLabels = true) }
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) { WidgetConfigScreen(viewModel = viewModel, onCancel = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("config-list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/config-fonts.png")
    }

    @Test
    fun configNumberWidget() {
        val store = WidgetConfigStore(context)
        store.save(
            104,
            WidgetConfig(
                type = WidgetType.NUMBER,
                users = listOf(DemoData.PRIMARY_USER),
                theme = ThemePreset.GITHUB_LIGHT,
                font = WidgetFont.INTER,
                showCaption = true,
                paddingDp = 12,
                cornerRadiusDp = 24,
            ),
        )
        val viewModel = WidgetConfigViewModel(context as android.app.Application, 104, WidgetType.NUMBER)
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) { WidgetConfigScreen(viewModel = viewModel, onCancel = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/config-number.png")
    }

    @Test
    fun widgetShowcase() {
        val today = LocalDate.of(2026, 12, 21)
        val calendars = DemoData.demoCalendars(today, listOf(DemoData.PRIMARY_USER))
        val graphConfig = WidgetConfig(
            type = WidgetType.GRAPH,
            users = listOf(DemoData.PRIMARY_USER),
            theme = ThemePreset.GITHUB_DARK,
            font = WidgetFont.PLUS_JAKARTA_SANS,
            paddingDp = 12,
            cornerRadiusDp = 22,
        )
        val graphData = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = null,
            config = graphConfig,
            configured = true,
            calendars = calendars,
            today = today,
            usedDemoData = true,
            loadAvatar = true,
        )
        val lightGraphConfig = graphConfig.copy(theme = ThemePreset.GITHUB_LIGHT)
        val lightGraphData = graphData.copy(config = lightGraphConfig, theme = com.crqch.gitgut.config.ThemeResolver.resolve(context, lightGraphConfig, dark = false))
        val numberConfig = WidgetConfig(
            type = WidgetType.NUMBER,
            users = listOf(DemoData.PRIMARY_USER),
            theme = ThemePreset.GITHUB_DARK,
            font = WidgetFont.JETBRAINS_MONO,
            showCaption = true,
            paddingDp = 14,
            cornerRadiusDp = 24,
        )
        val numberData = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = null,
            config = numberConfig,
            configured = true,
            calendars = calendars,
            today = today,
            usedDemoData = true,
            loadAvatar = false,
        )
        val m3Config = graphConfig.copy(theme = ThemePreset.MATERIAL_YOU, showMonthLabels = true)
        val m3Data = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = null,
            config = m3Config,
            configured = true,
            calendars = calendars,
            today = today,
            usedDemoData = true,
            loadAvatar = true,
        )
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF22314E), Color(0xFF2E5E63), Color(0xFF1A2639))))
                        .padding(20.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WidgetPreviewFrame(
                            data = graphData,
                            widthDp = 320f,
                            heightDp = 86f,
                            maxWidthDp = 372.dp,
                            maxHeightDp = 130.dp,
                            backdrop = PreviewBackdrop.default,
                            framePadding = 12.dp,
                        )
                        WidgetPreviewFrame(
                            data = lightGraphData,
                            widthDp = 320f,
                            heightDp = 86f,
                            maxWidthDp = 372.dp,
                            maxHeightDp = 130.dp,
                            backdrop = PreviewBackdrop.default,
                            framePadding = 12.dp,
                        )
                        WidgetPreviewFrame(
                            data = m3Data,
                            widthDp = 320f,
                            heightDp = 150f,
                            maxWidthDp = 372.dp,
                            maxHeightDp = 190.dp,
                            backdrop = PreviewBackdrop.default,
                            framePadding = 12.dp,
                        )
                        WidgetPreviewFrame(
                            data = numberData,
                            widthDp = 162f,
                            heightDp = 162f,
                            maxWidthDp = 372.dp,
                            maxHeightDp = 190.dp,
                            backdrop = PreviewBackdrop.default,
                            framePadding = 12.dp,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/widget-showcase.png")
    }

    companion object {
        fun seedPrimary(context: Context, fetchedAt: Long = System.currentTimeMillis()) {
            val today = LocalDate.now()
            val user = DemoData.PRIMARY_USER
            val demo = DemoData.demoCalendar(today, user)
            CalendarCache.write(context, ContributionCalendar(user, demo.days, fetchedAt))
            StatusStore.delete(context, user)
            seedAvatar(context, user)
        }

        fun seedAvatar(context: Context, username: String) {
            val size = 128
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), 0xFF2563EB.toInt(), 0xFF14B8A6.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
            paint.shader = null
            paint.color = 0xFFFFFFFF.toInt()
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 68f
            val letter = username.firstOrNull()?.uppercaseChar()?.toString() ?: "G"
            val fm = paint.fontMetrics
            canvas.drawText(letter, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint)
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            AvatarStore.save(context, username, out.toByteArray())
        }
    }
}
