package com.crqch.gitgut.config

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.crqch.gitgut.data.ContributionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetConfigTest {

    private val sample = WidgetConfig(
        type = WidgetType.NUMBER,
        users = listOf("Alice", "bob", "ALICE", "bad_user", "chris"),
        customLabel = "  alice + bob  ",
        theme = ThemePreset.CUSTOM,
        customColors = ThemePresets.GitHubLight.copy(accent = "#ff8800"),
        backgroundOpacity = 0.65f,
        amoledBlack = true,
        transparentBackground = false,
        font = WidgetFont.JETBRAINS_MONO,
        showAvatar = false,
        showTitle = true,
        showTotal = true,
        showCaption = false,
        showMonthLabels = true,
        cornerRadiusDp = 28,
        paddingDp = 16,
        refreshIntervalHours = 12,
    )

    @Test
    fun codecRoundTripsEveryField() {
        val encoded = WidgetConfigCodec.encode(WidgetConfigCodec.sanitize(sample))
        val decoded = WidgetConfigCodec.decode(encoded)
        assertNotNull(decoded)
        decoded!!
        assertEquals(WidgetType.NUMBER, decoded.type)
        assertEquals(listOf("Alice", "bob", "chris"), decoded.users)
        assertEquals("alice + bob", decoded.customLabel)
        assertEquals(ThemePreset.CUSTOM, decoded.theme)
        assertEquals("#FF8800", decoded.customColors!!.accent)
        assertEquals(0.65f, decoded.backgroundOpacity, 0.0001f)
        assertTrue(decoded.amoledBlack)
        assertFalse(decoded.transparentBackground)
        assertEquals(WidgetFont.JETBRAINS_MONO, decoded.font)
        assertFalse(decoded.showAvatar)
        assertFalse(decoded.showCaption)
        assertTrue(decoded.showMonthLabels)
        assertEquals(28, decoded.cornerRadiusDp)
        assertEquals(16, decoded.paddingDp)
        assertEquals(12, decoded.refreshIntervalHours)
    }

    @Test
    fun defaultsAreSensible() {
        val defaults = WidgetConfig()
        assertEquals(WidgetType.GRAPH, defaults.type)
        assertEquals(emptyList<String>(), defaults.users)
        assertEquals(ThemePreset.GITHUB_DARK, defaults.theme)
        assertEquals(WidgetFont.PLUS_JAKARTA_SANS, defaults.font)
        assertEquals(6, defaults.refreshIntervalHours)
        assertTrue(defaults.showAvatar)
        assertTrue(defaults.showTitle)
        assertTrue(defaults.showTotal)
        assertFalse(defaults.showMonthLabels)
        assertEquals("GitHub's contributions", defaults.title())
    }

    @Test
    fun decodeRejectsCorruptJsonAndIgnoresUnknownKeys() {
        assertNull(WidgetConfigCodec.decode(null))
        assertNull(WidgetConfigCodec.decode(""))
        assertNull(WidgetConfigCodec.decode("{not json"))
        assertNull(WidgetConfigCodec.decode("""{"users": "not-an-array"}"""))

        val withExtras = """{"users":["alice"],"futureField":123,"theme":"GITHUB_LIGHT"}"""
        val decoded = WidgetConfigCodec.decode(withExtras)
        assertNotNull(decoded)
        assertEquals(listOf("alice"), decoded!!.users)
        assertEquals(ThemePreset.GITHUB_LIGHT, decoded.theme)
    }

    @Test
    fun sanitizeNormalizesRangesAndDropsInvalidUsers() {
        val wild = WidgetConfig(
            users = listOf("  alice ", "ALICE", "-bad", "bob-", "a--b", "valid-1", "", "x".repeat(40)),
            customLabel = "  " + "a".repeat(120) + "  ",
            backgroundOpacity = 3f,
            cornerRadiusDp = 99,
            paddingDp = -4,
            refreshIntervalHours = 7,
            customColors = ThemePresets.GitHubDark.copy(level1 = "not-a-color", level2 = "#abc"),
        )
        val clean = WidgetConfigCodec.sanitize(wild)
        assertEquals(listOf("alice", "valid-1"), clean.users)
        assertEquals(80, clean.customLabel.length)
        assertEquals(1f, clean.backgroundOpacity, 0.0001f)
        assertEquals(32, clean.cornerRadiusDp)
        assertEquals(0, clean.paddingDp)
        assertEquals(6, clean.refreshIntervalHours)
        assertEquals(ThemePresets.GitHubDark.level1, clean.customColors!!.level1)
        assertEquals("#AABBCC", clean.customColors!!.level2)
    }

    @Test
    fun sanitizeCapsUserCount() {
        val many = (1..20).map { "user$it" }
        val clean = WidgetConfigCodec.sanitize(WidgetConfig(users = many))
        assertEquals(WidgetConfigDefaults.MAX_USERS, clean.users.size)
        assertEquals("user1", clean.users.first())
    }

    @Test
    fun hexColorUtilities() {
        assertEquals("#AABBCC", normalizeHexColor("#abc"))
        assertEquals("#0D1117", normalizeHexColor(" 0d1117 "))
        assertNull(normalizeHexColor("#12345"))
        assertNull(normalizeHexColor("zzzzzz"))
        assertEquals(0xFF0D1117.toInt(), parseHexColor("#0D1117"))
        assertEquals("#0D1117", argbToHex(parseHexColor("#0D1117")))
        assertEquals(0x800D1117.toInt(), applyAlpha(0xFF0D1117.toInt(), 0.5f))
        assertEquals(0x000D1117, applyAlpha(0xFF0D1117.toInt(), 0f))
    }

    @Test
    fun storeIsKeyedByAppWidgetIdAndCleansUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetConfigStore(context)
        store.delete(101)
        store.delete(202)

        val first = store.save(101, WidgetConfig(users = listOf("alice"), font = WidgetFont.INTER))
        val second = store.save(202, WidgetConfig(users = listOf("bob"), font = WidgetFont.FIRA_CODE))
        assertEquals(listOf("alice"), first.users)
        assertEquals(listOf("bob"), second.users)

        assertEquals(listOf("alice"), store.get(101)!!.users)
        assertEquals(WidgetFont.INTER, store.get(101)!!.font)
        assertEquals(listOf("bob"), store.get(202)!!.users)
        assertEquals(WidgetFont.FIRA_CODE, store.get(202)!!.font)
        assertEquals(listOf(101, 202), store.allWidgetIds())
        assertTrue(store.exists(101))

        store.delete(101)
        assertNull(store.get(101))
        assertFalse(store.exists(101))
        assertEquals(listOf(202), store.allWidgetIds())
        store.delete(202)
    }

    @Test
    fun themePresetsResolveAndAmoledTransparencyOverrideBackground() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val light = ThemeResolver.resolve(context, WidgetConfig(theme = ThemePreset.GITHUB_LIGHT), dark = false)
        assertEquals(ThemePresets.GitHubLight, light.colors)
        assertEquals(0xFFFFFFFF.toInt(), light.backgroundArgb)

        val amoled = ThemeResolver.resolve(
            context,
            WidgetConfig(theme = ThemePreset.GITHUB_DARK, amoledBlack = true, backgroundOpacity = 0.5f),
            dark = true,
        )
        assertEquals(0x80000000.toInt(), amoled.backgroundArgb)

        val transparent = ThemeResolver.resolve(
            context,
            WidgetConfig(theme = ThemePreset.GITHUB_DARK, transparentBackground = true),
            dark = true,
        )
        assertEquals(0, transparent.backgroundArgb ushr 24)

        val custom = ThemeResolver.resolve(
            context,
            WidgetConfig(theme = ThemePreset.CUSTOM, customColors = ThemePresets.GitHubLight.copy(level4 = "#123456")),
            dark = false,
        )
        assertEquals("#123456", custom.colors.level4)
    }
}
