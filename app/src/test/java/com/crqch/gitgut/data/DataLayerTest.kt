package com.crqch.gitgut.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.widget.WidgetBitmapStore
import com.crqch.gitgut.widget.WidgetDataLoader
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DataLayerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        listOf("alice", "bob", "ghost", "stale").forEach { user ->
            CalendarCache.delete(context, user)
            AvatarStore.delete(context, user)
            StatusStore.delete(context, user)
        }
    }

    private fun htmlFor(username: String, vararg days: Pair<String, Pair<Int, Int>>): String = buildString {
        append("<html><body><table>")
        days.forEachIndexed { index, (date, pair) ->
            val id = "day-$index"
            append("""<td class="ContributionCalendar-day" id="$id" data-date="$date" data-level="${pair.second}"></td>""")
            val tip = if (pair.first == 0) "No contributions on $date." else "${pair.first} contributions on $date."
            append("""<tool-tip for="$id">$tip</tool-tip>""")
        }
        append("</table></body></html>")
    }

    private fun pngBytes(): ByteArray {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF14B8A6.toInt())
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private class FakeSource(
        var html: (String) -> String = { "" },
        var avatar: (String) -> ByteArray = { throw GitHubException.NotFound("avatar") },
    ) : GitHubDataSource {
        val htmlCalls = ArrayList<String>()
        val avatarCalls = ArrayList<String>()
        override suspend fun fetchContributionHtml(username: String): String {
            htmlCalls.add(username)
            return html(username)
        }

        override suspend fun fetchAvatarBytes(username: String): ByteArray {
            avatarCalls.add(username)
            return avatar(username)
        }
    }

    @Test
    fun refreshSuccessCachesCalendarAvatarAndClearsError() = runBlocking {
        val source = FakeSource(
            html = { user -> htmlFor(user, "2026-12-20" to (4 to 2), "2026-12-21" to (9 to 4)) },
            avatar = { pngBytes() },
        )
        val repo = ContributionRepository(source, clock = { 1234L })
        val result = repo.refreshUser(context, "alice")
        assertTrue(result is UserRefreshResult.Success)
        result as UserRefreshResult.Success
        assertEquals(13, result.calendar.total)
        assertTrue(result.avatarUpdated)
        assertEquals(1234L, result.calendar.fetchedAt)

        val cached = CalendarCache.read(context, "alice")
        assertNotNull(cached)
        assertEquals(13, cached!!.total)
        assertEquals(2, cached.days.size)
        assertNotNull(AvatarStore.readCircular(context, "alice"))
        val status = StatusStore.read(context, "alice")
        assertNotNull(status)
        assertFalse(status!!.hasError)
        assertEquals(1234L, status.lastSuccessAt)
        assertEquals(listOf("alice"), source.avatarCalls)
    }

    @Test
    fun failureKeepsCachedCalendarAndRecordsStatus() = runBlocking {
        val successSource = FakeSource(html = { user -> htmlFor(user, "2026-12-20" to (5 to 3)) })
        ContributionRepository(successSource).refreshUser(context, "alice")

        val failingSource = FakeSource(html = { throw GitHubException.NotFound("alice") })
        val result = ContributionRepository(failingSource, clock = { 9999L }).refreshUser(context, "alice")
        assertTrue(result is UserRefreshResult.Failure)
        result as UserRefreshResult.Failure
        assertEquals(ContributionRepository.KIND_NOT_FOUND, result.status.errorKind)
        assertEquals("No GitHub user named @alice", result.status.errorMessage)
        assertEquals(5, result.cached?.total)
        assertEquals(5, CalendarCache.read(context, "alice")?.total)

        val status = StatusStore.read(context, "alice")
        assertEquals(ContributionRepository.KIND_NOT_FOUND, status?.errorKind)
        assertNotNull(status?.lastSuccessAt)
    }

    @Test
    fun offlineWithoutCacheExplainsNoCachedData() = runBlocking {
        val source = FakeSource(html = { throw GitHubException.Network("offline") })
        val result = ContributionRepository(source).refreshUser(context, "ghost") as UserRefreshResult.Failure
        assertNull(result.cached)
        assertEquals("Offline — no cached data yet", result.status.errorMessage)
        assertEquals(ContributionRepository.KIND_NETWORK, result.status.errorKind)
    }

    @Test
    fun avatarFailureDoesNotFailCalendarRefresh() = runBlocking {
        val source = FakeSource(
            html = { user -> htmlFor(user, "2026-12-21" to (3 to 1)) },
            avatar = { throw GitHubException.Network("avatar timeout") },
        )
        val result = ContributionRepository(source).refreshUser(context, "alice")
        assertTrue(result is UserRefreshResult.Success)
        assertFalse((result as UserRefreshResult.Success).avatarUpdated)
        assertNull(AvatarStore.read(context, "alice"))
    }

    @Test
    fun markupChangeKeepsCacheAndReportsParseError() = runBlocking {
        val good = FakeSource(html = { user -> htmlFor(user, "2026-12-21" to (8 to 2)) })
        ContributionRepository(good).refreshUser(context, "alice")
        val changed = FakeSource(html = { "<html><body>brand new markup</body></html>" })
        val result = ContributionRepository(changed).refreshUser(context, "alice") as UserRefreshResult.Failure
        assertEquals(ContributionRepository.KIND_PARSE, result.status.errorKind)
        assertTrue(result.status.errorMessage!!.contains("cached", ignoreCase = true))
        assertEquals(8, CalendarCache.read(context, "alice")?.total)
    }

    @Test
    fun invalidUsernameNeverTouchesNetwork() = runBlocking {
        val source = FakeSource(html = { "unused" })
        val result = ContributionRepository(source).refreshUser(context, "bad_user!") as UserRefreshResult.Failure
        assertEquals(ContributionRepository.KIND_INVALID, result.status.errorKind)
        assertTrue(source.htmlCalls.isEmpty())
    }

    @Test
    fun rateLimitStopsSequentialRefresh() = runBlocking {
        val source = FakeSource(html = { throw GitHubException.RateLimited(retryAfterSeconds = 60) })
        val results = ContributionRepository(source).refreshUsers(context, listOf("alice", "bob"))
        assertEquals(1, results.size)
        assertEquals(listOf("alice"), source.htmlCalls)
        assertEquals(ContributionRepository.KIND_RATE_LIMITED, (results.single() as UserRefreshResult.Failure).status.errorKind)
    }

    @Test
    fun pruneRemovesOnlyUnusedUsers() = runBlocking {
        val source = FakeSource(html = { user -> htmlFor(user, "2026-12-21" to (2 to 1)) }, avatar = { pngBytes() })
        val repo = ContributionRepository(source)
        repo.refreshUser(context, "alice")
        repo.refreshUser(context, "bob")
        assertNotNull(CalendarCache.read(context, "bob"))
        repo.pruneUnusedUsers(context, setOf("alice"))
        assertNotNull(CalendarCache.read(context, "alice"))
        assertNull(CalendarCache.read(context, "bob"))
        assertNull(AvatarStore.read(context, "bob"))
        assertNull(StatusStore.read(context, "bob"))
    }

    @Test
    fun loaderBuildsGraphFromCacheAndSurfacesMissingUsers() {
        CalendarCache.write(
            context,
            ContributionCalendar(
                "alice",
                listOf(
                    ContributionDay(LocalDate.parse("2026-12-20"), 4, 2),
                    ContributionDay(LocalDate.parse("2026-12-21"), 11, 4),
                ),
                fetchedAt = 10L,
            ),
        )
        StatusStore.write(
            context,
            UserStatus("ghost", 20L, null, ContributionRepository.KIND_NOT_FOUND, "No GitHub user named @ghost"),
        )
        val config = WidgetConfig(
            type = WidgetType.GRAPH,
            users = listOf("alice", "ghost"),
            customLabel = "alice + bob",
            theme = ThemePreset.GITHUB_LIGHT,
            font = WidgetFont.INTER,
        )
        val data = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = 7,
            config = config,
            configured = true,
            calendars = listOf(CalendarCache.read(context, "alice")!!),
            missingUsers = listOf("ghost"),
            issues = listOf(com.crqch.gitgut.widget.UserIssue("ghost", ContributionRepository.KIND_NOT_FOUND, "No GitHub user named @ghost")),
            today = LocalDate.of(2026, 12, 21),
        )
        assertTrue(data.hasData)
        assertEquals(15, data.total)
        assertEquals("15", data.totalText)
        assertEquals("alice + bob's contributions", data.title)
        assertEquals(53, data.grid.weeks)
        assertNull(data.emptyMessage)
        assertTrue(data.contentDescription.contains("alice + bob's contributions"))
        assertTrue(data.contentDescription.contains("15 contributions"))
        assertTrue(data.contentDescription.contains("@ghost"))
    }

    @Test
    fun loaderEmptyAndErrorStates() {
        val emptyUsers = WidgetDataLoader.buildRenderData(
            context, 8, WidgetConfig(users = emptyList()), true, emptyList(),
        )
        assertEquals("Add a GitHub username in widget settings", emptyUsers.emptyMessage)
        assertEquals("GitHub's contributions", emptyUsers.title)

        val ghost = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = 9,
            config = WidgetConfig(users = listOf("ghost")),
            configured = true,
            calendars = emptyList(),
            missingUsers = listOf("ghost"),
            issues = listOf(com.crqch.gitgut.widget.UserIssue("ghost", ContributionRepository.KIND_NOT_FOUND, "No GitHub user named @ghost")),
        )
        assertEquals("No GitHub user named @ghost", ghost.emptyMessage)
        assertFalse(ghost.hasData)
        assertTrue(ghost.contentDescription.contains("No GitHub user named @ghost"))
    }

    @Test
    fun multiUserLoaderSumsTotalsAndMergesDailyCounts() {
        val alice = ContributionCalendar(
            "alice",
            listOf(ContributionDay(LocalDate.parse("2026-12-21"), 3, 1)),
            1L,
        )
        val bob = ContributionCalendar(
            "bob",
            listOf(
                ContributionDay(LocalDate.parse("2026-12-21"), 7, 3),
                ContributionDay(LocalDate.parse("2026-12-20"), 2, 1),
            ),
            1L,
        )
        val data = WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = 10,
            config = WidgetConfig(users = listOf("alice", "bob"), customLabel = ""),
            configured = true,
            calendars = listOf(alice, bob),
            today = LocalDate.of(2026, 12, 21),
        )
        assertEquals(12, data.total)
        assertEquals("alice's contributions", data.title)
        val mergedToday = data.grid.cells.first { it.date == LocalDate.parse("2026-12-21") }
        assertEquals(10, mergedToday.count)
        assertEquals(4, mergedToday.level)
    }

    @Test
    fun bitmapStoreServesPngThroughContentProviderAndCleansPerWidget() {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF39D353.toInt())
        val uri = WidgetBitmapStore.save(context, 42, 120, 60, bitmap)
        assertNotNull(uri)
        uri!!
        assertEquals("content", uri.scheme)
        assertEquals("com.crqch.gitgut.widgets", uri.authority)
        assertEquals("widget_42_120x60.png", uri.lastPathSegment)
        assertNotNull(uri.getQueryParameter("v"))

        val png = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        assertTrue(png.size > 50)
        assertEquals(0x89.toByte(), png[0])
        assertEquals('P'.code.toByte(), png[1])

        // A second widget with an overlapping id prefix must not be deleted by widget 42 cleanup.
        WidgetBitmapStore.save(context, 420, 10, 10, Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888))
        WidgetBitmapStore.deleteForWidget(context, 42)
        val stillThere = Uri.Builder().scheme("content").authority("com.crqch.gitgut.widgets")
            .appendPath("grid").appendPath("widget_420_10x10.png").build()
        assertNotNull(context.contentResolver.openInputStream(stillThere))

        // Invalid file names are rejected by the provider.
        val bad = Uri.Builder().scheme("content").authority("com.crqch.gitgut.widgets")
            .appendPath("grid").appendPath("../secrets.png").build()
        try {
            context.contentResolver.openInputStream(bad)
            fail("Expected FileNotFoundException")
        } catch (_: FileNotFoundException) {
        }
    }

    @Test
    fun localeFormattingUsedInRenderData() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val data = WidgetDataLoader.buildRenderData(
                context = context,
                appWidgetId = null,
                config = WidgetConfig(type = WidgetType.NUMBER, users = listOf("alice")),
                configured = true,
                calendars = listOf(
                    ContributionCalendar("alice", listOf(ContributionDay(LocalDate.parse("2026-12-21"), 2924, 4)), 1L),
                ),
                today = LocalDate.of(2026, 12, 21),
            )
            assertEquals("2.924", data.totalText)
            assertTrue(data.contentDescription.contains("2.924 contributions"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
