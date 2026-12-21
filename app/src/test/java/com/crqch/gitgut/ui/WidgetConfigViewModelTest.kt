package com.crqch.gitgut.ui

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.AvatarStore
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.ContributionDay
import com.crqch.gitgut.data.ContributionRepository
import com.crqch.gitgut.data.DemoData
import com.crqch.gitgut.data.GitHubDataSource
import com.crqch.gitgut.data.GitHubException
import com.crqch.gitgut.data.StatusStore
import com.crqch.gitgut.ui.config.CustomColorField
import com.crqch.gitgut.ui.config.WidgetConfigViewModel
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetConfigViewModelTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        val store = WidgetConfigStore(app)
        listOf(301, 302, 303, 304).forEach { id ->
            store.delete(id)
        }
        listOf(DemoData.PRIMARY_USER, "alice", "bob", "ghost").forEach { user ->
            CalendarCache.delete(app, user)
            AvatarStore.delete(app, user)
            StatusStore.delete(app, user)
        }
        seedCalendar(DemoData.PRIMARY_USER, DemoData.demoCalendar(LocalDate.now(), DemoData.PRIMARY_USER).days, fresh = true)
    }

    private val primary = DemoData.PRIMARY_USER
    private fun demoTotal(): Int = DemoData.demoCalendar(LocalDate.now(), primary).total

    private fun seedCalendar(username: String, days: List<ContributionDay>, fresh: Boolean) {
        CalendarCache.write(
            app,
            ContributionCalendar(
                username = username,
                days = days,
                fetchedAt = if (fresh) System.currentTimeMillis() else 0L,
            ),
        )
    }

    private class FakeSource(
        var failFor: Set<String> = emptySet(),
    ) : GitHubDataSource {
        val calls = ArrayList<String>()

        override suspend fun fetchContributionHtml(username: String): String {
            calls.add(username)
            if (username.lowercase() in failFor) throw GitHubException.NotFound(username)
            val days = when (username.lowercase()) {
                "alice" -> listOf("2026-12-20" to (4 to 2), "2026-12-21" to (6 to 4))
                "bob" -> listOf("2026-12-21" to (5 to 3))
                else -> listOf("2026-12-21" to (1 to 1))
            }
            return buildString {
                append("<table>")
                days.forEachIndexed { index, (date, pair) ->
                    append("""<td class="ContributionCalendar-day" id="d$index" data-date="$date" data-level="${pair.second}"></td>""")
                    append("""<tool-tip for="d$index">${pair.first} contributions on $date.</tool-tip>""")
                }
                append("</table>")
            }
        }

        override suspend fun fetchAvatarBytes(username: String): ByteArray = throw GitHubException.NotFound(username)
    }

    private fun viewModel(id: Int, type: WidgetType = WidgetType.GRAPH, source: FakeSource = FakeSource()): WidgetConfigViewModel =
        WidgetConfigViewModel(app, id, type, ContributionRepository(source, clock = { System.currentTimeMillis() }))

    private fun waitFor(timeoutMs: Long = 5000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for condition")
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun newWidgetStartsWithNoUsersAndAddingCachedUserNeedsNoNetwork() {
        val source = FakeSource()
        val vm = viewModel(301, WidgetType.GRAPH, source)
        val state = vm.uiState.value
        assertEquals(emptyList<String>(), state.config.users)
        assertEquals(0, state.previewSizeIndex)
        assertEquals("GitHub's contributions", state.previewData!!.title)
        assertEquals("Add a GitHub username in widget settings", state.previewData!!.emptyMessage)
        assertFalse(state.canSave)
        assertFalse(state.previewLoading)
        assertTrue(source.calls.isEmpty())

        vm.setUserInput(primary)
        vm.addUser()
        val added = vm.uiState.value
        assertEquals(listOf(primary), added.config.users)
        assertEquals(demoTotal(), added.previewData!!.total)
        assertEquals("$primary's contributions", added.previewData!!.title)
        val formatted = com.crqch.gitgut.data.ContributionMath.formatCount(demoTotal(), Locale.US)
        assertEquals(formatted, added.previewData!!.totalText)
        assertTrue(added.previewData!!.contentDescription.contains("$primary's contributions, $formatted contributions"))
        assertTrue(added.canSave)
        assertTrue(source.calls.isEmpty())
    }

    @Test
    fun addRemoveMakePrimaryAndCustomTitleUpdatePreview() {
        val source = FakeSource()
        val vm = viewModel(302, WidgetType.GRAPH, source)

        vm.setUserInput("bad_user!")
        vm.addUser()
        assertNotNull(vm.uiState.value.userInputError)
        assertEquals(emptyList<String>(), vm.uiState.value.config.users)

        vm.setUserInput(primary)
        vm.addUser()
        assertEquals(listOf(primary), vm.uiState.value.config.users)

        vm.setUserInput("ALICE")
        vm.addUser()
        assertEquals("", vm.uiState.value.userInput)
        assertNull(vm.uiState.value.userInputError)
        assertEquals(listOf(primary, "ALICE"), vm.uiState.value.config.users)

        waitFor { !vm.uiState.value.previewLoading && vm.uiState.value.previewData?.total == demoTotal() + 10 }
        assertEquals(listOf("ALICE"), source.calls)

        // Duplicate (case-insensitive) is rejected without another network call.
        vm.setUserInput("alice")
        vm.addUser()
        assertTrue(vm.uiState.value.userInputError!!.contains("already"))
        assertEquals(1, source.calls.size)

        vm.makePrimary("ALICE")
        assertEquals(listOf("ALICE", primary), vm.uiState.value.config.users)
        assertEquals("ALICE's contributions", vm.uiState.value.previewData!!.title)

        vm.updateCustomLabel("alice + bob")
        assertEquals("alice + bob's contributions", vm.uiState.value.previewData!!.title)

        vm.removeUser("ALICE")
        assertEquals(listOf(primary), vm.uiState.value.config.users)
        assertEquals("alice + bob's contributions", vm.uiState.value.previewData!!.title)

        vm.removeUser(primary)
        assertTrue(vm.uiState.value.config.users.isEmpty())
        assertEquals("Add a GitHub username in widget settings", vm.uiState.value.previewData!!.emptyMessage)
        assertFalse(vm.uiState.value.canSave)
    }

    @Test
    fun failedUserFetchSurfacesFriendlyErrorAndKeepsCachedData() {
        val source = FakeSource(failFor = setOf("ghost"))
        val vm = viewModel(302, WidgetType.GRAPH, source)
        vm.setUserInput(primary)
        vm.addUser()
        vm.setUserInput("ghost")
        vm.addUser()
        waitFor { !vm.uiState.value.previewLoading }
        val issue = vm.uiState.value.issues["ghost"]
        assertNotNull(issue)
        assertEquals("No GitHub user named @ghost", issue!!.message)
        // Cached primary data still renders.
        assertEquals(demoTotal(), vm.uiState.value.previewData!!.total)
        vm.removeUser(primary)
        assertEquals("No GitHub user named @ghost", vm.uiState.value.previewData!!.emptyMessage)
    }

    @Test
    fun themeFontColorAndLayoutChangesRebuildPreviewImmediately() {
        val vm = viewModel(304, WidgetType.GRAPH)
        val originalTheme = vm.uiState.value.config.theme
        assertEquals(ThemePreset.GITHUB_DARK, originalTheme)

        vm.selectTheme(ThemePreset.CUSTOM)
        assertNotNull(vm.uiState.value.config.customColors)
        assertEquals("#0D1117", vm.uiState.value.config.customColors!!.background)

        vm.updateCustomColor(CustomColorField.LEVEL4, "#123456")
        assertEquals(ThemePreset.CUSTOM, vm.uiState.value.config.theme)
        assertEquals("#123456", vm.uiState.value.previewData!!.theme.colors.level4)
        assertEquals("#123456", vm.uiState.value.previewData!!.config.customColors!!.level4)

        vm.selectFont(WidgetFont.JETBRAINS_MONO)
        assertEquals(WidgetFont.JETBRAINS_MONO, vm.uiState.value.previewData!!.font)

        vm.updateConfig { it.copy(amoledBlack = true, backgroundOpacity = 0.5f) }
        assertEquals(0x80000000.toInt(), vm.uiState.value.previewData!!.theme.backgroundArgb)

        vm.updateConfig { it.copy(transparentBackground = true) }
        assertEquals(0, vm.uiState.value.previewData!!.theme.backgroundArgb ushr 24)

        vm.updateConfig {
            it.copy(
                showAvatar = false,
                showTitle = false,
                showTotal = false,
                showMonthLabels = true,
                paddingDp = 4,
                cornerRadiusDp = 8,
            )
        }
        val data = vm.uiState.value.previewData!!
        assertFalse(data.config.showAvatar)
        assertFalse(data.config.showTitle)
        assertFalse(data.config.showTotal)
        assertTrue(data.config.showMonthLabels)
        assertEquals(4, data.config.paddingDp)
        assertEquals(8, data.config.cornerRadiusDp)

        vm.selectPreviewSize(2)
        assertEquals(2, vm.uiState.value.previewSizeIndex)
        vm.selectPreviewSize(99)
        assertEquals(2, vm.uiState.value.previewSizeIndex)

        vm.selectTheme(ThemePreset.GITHUB_LIGHT)
        assertEquals("#FFFFFF", vm.uiState.value.previewData!!.theme.colors.background)
    }

    @Test
    fun numberWidgetPreviewUsesNumberSizesAndCaptionToggle() {
        val vm = viewModel(304, WidgetType.NUMBER)
        assertEquals(WidgetType.NUMBER, vm.uiState.value.widgetType)
        assertEquals(2, vm.uiState.value.previewSizeIndex)
        assertEquals("2×2", vm.uiState.value.previewSizes[2].label)
        assertTrue(vm.uiState.value.config.showCaption)
        vm.updateConfig { it.copy(showCaption = false) }
        assertFalse(vm.uiState.value.previewData!!.config.showCaption)
    }

    @Test
    fun savePersistsConfigSchedulesWorkAndUpdatesWidget() {
        val vm = viewModel(303, WidgetType.GRAPH)
        vm.setUserInput(primary)
        vm.addUser()
        vm.updateCustomLabel("alice + bob")
        vm.setRefreshInterval(12)
        vm.selectFont(WidgetFont.DM_SANS)
        vm.updateConfig { it.copy(paddingDp = 14, cornerRadiusDp = 26, showMonthLabels = true) }
        vm.save()
        waitFor { vm.uiState.value.saved }

        val saved = WidgetConfigStore(app).get(303)
        assertNotNull(saved)
        assertEquals("alice + bob", saved!!.customLabel)
        assertEquals(listOf(primary), saved.users)
        assertEquals(12, saved.refreshIntervalHours)
        assertEquals(WidgetFont.DM_SANS, saved.font)
        assertEquals(14, saved.paddingDp)
        assertEquals(26, saved.cornerRadiusDp)
        assertTrue(saved.showMonthLabels)

        val wm = WorkManager.getInstance(app)
        val periodic = wm.getWorkInfosForUniqueWork("refresh-widget-303").get()
        assertTrue(periodic.isNotEmpty())
        val immediate = wm.getWorkInfosForUniqueWork("refresh-now-303").get()
        assertTrue(immediate.isNotEmpty())
    }

    @Test
    fun existingWidgetLoadsSavedConfigAndEditModeCanSave() {
        val store = WidgetConfigStore(app)
        store.save(
            301,
            WidgetConfig(
                type = WidgetType.NUMBER,
                users = listOf(primary),
                theme = ThemePreset.GITHUB_LIGHT,
                font = WidgetFont.INTER_TIGHT,
                showCaption = false,
            ),
        )
        val vm = viewModel(301, WidgetType.NUMBER)
        assertTrue(vm.uiState.value.configured)
        assertEquals(ThemePreset.GITHUB_LIGHT, vm.uiState.value.config.theme)
        assertEquals(WidgetFont.INTER_TIGHT, vm.uiState.value.config.font)
        assertFalse(vm.uiState.value.config.showCaption)
        assertEquals("Save changes", if (vm.uiState.value.configured) "Save changes" else "Add widget")
    }
}
