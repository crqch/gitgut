package com.crqch.gitgut.ui

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.DemoData
import com.crqch.gitgut.ui.config.WidgetConfigScreen
import com.crqch.gitgut.ui.config.WidgetConfigViewModel
import com.crqch.gitgut.ui.theme.GitgutTheme
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class WidgetConfigScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        WidgetConfigStore(app).delete(501)
        val demo = DemoData.demoCalendar(LocalDate.now(), primary)
        CalendarCache.write(app, ContributionCalendar(primary, demo.days, System.currentTimeMillis()))
    }

    private val primary = DemoData.PRIMARY_USER
    private val formattedTotal: String by lazy {
        com.crqch.gitgut.data.ContributionMath.formatCount(
            DemoData.demoCalendar(LocalDate.now(), primary).total,
            Locale.US,
        )
    }

    private fun previewDescription(viewModel: WidgetConfigViewModel): String =
        viewModel.uiState.value.previewData!!.contentDescription

    @Test
    fun previewReflectsTitleAndElementEditsLive() {
        val viewModel = WidgetConfigViewModel(app, 501, WidgetType.GRAPH)
        var cancelled = false
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) {
                WidgetConfigScreen(viewModel = viewModel, onCancel = { cancelled = true })
            }
        }
        composeRule.waitForIdle()
        // New widgets start without any prefilled username.
        assertTrue(previewDescription(viewModel).contains("Add a GitHub username in widget settings"))
        composeRule.onNodeWithTag("save-widget").assertIsNotEnabled()

        composeRule.onNodeWithTag("username-input").performTextInput(primary)
        composeRule.onNodeWithTag("add-user").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(primary), viewModel.uiState.value.config.users)
        assertTrue(previewDescription(viewModel).contains("$primary's contributions, $formattedTotal contributions"))
        composeRule.onNodeWithTag("save-widget").assertIsEnabled()

        composeRule.onNodeWithTag("config-list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("title-label").performTextReplacement("alice + bob")
        composeRule.waitForIdle()
        assertTrue(previewDescription(viewModel).contains("alice + bob's contributions, $formattedTotal contributions"))
        composeRule.onNodeWithText("Shown as “alice + bob's contributions”").assertIsDisplayed()

        // Save persists the custom label.
        composeRule.onNodeWithTag("save-widget").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { viewModel.uiState.value.saved }
        val saved = WidgetConfigStore(app).get(501)
        assertNotNull(saved)
        assertEquals("alice + bob", saved!!.customLabel)
    }

    @Test
    fun addingInvalidUsernameShowsInlineErrorAndKeepsSaveDisabledWhenEmpty() {
        val viewModel = WidgetConfigViewModel(app, 501, WidgetType.GRAPH)
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) {
                WidgetConfigScreen(viewModel = viewModel, onCancel = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("username-input").performTextInput("bad_user")
        composeRule.onNodeWithTag("add-user").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Use letters, numbers and single hyphens (max 39 characters).").assertIsDisplayed()
        assertEquals(emptyList<String>(), viewModel.uiState.value.config.users)

        // Add a valid user, then remove it: preview shows the setup message and Save is disabled.
        composeRule.onNodeWithTag("username-input").performTextReplacement(primary)
        composeRule.onNodeWithTag("add-user").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(primary), viewModel.uiState.value.config.users)
        composeRule.onNodeWithTag("config-list").performScrollToIndex(0)
        composeRule.onNodeWithContentDescription("Remove $primary").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.config.users)
        composeRule.onNodeWithTag("save-widget").assertIsNotEnabled()
        assertTrue(previewDescription(viewModel).contains("Add a GitHub username in widget settings"))
    }

    @Test
    fun cancelButtonInvokesCallback() {
        val viewModel = WidgetConfigViewModel(app, 501, WidgetType.NUMBER)
        var cancelled = false
        composeRule.setContent {
            GitgutTheme(dynamicColor = false) {
                WidgetConfigScreen(viewModel = viewModel, onCancel = { cancelled = true })
            }
        }
        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
        composeRule.onNodeWithText("Number widget").assertIsDisplayed()
    }
}
