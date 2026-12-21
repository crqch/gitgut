package com.crqch.gitgut.data

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContributionMathTest {

    private fun calendar(username: String, vararg days: Pair<String, Pair<Int, Int>>) = ContributionCalendar(
        username = username,
        days = days.map { (date, countLevel) ->
            ContributionDay(LocalDate.parse(date), countLevel.first, countLevel.second)
        }.sortedBy { it.date },
        fetchedAt = 1L,
    )

    @Test
    fun weekStartIsSunday() {
        // 2026-12-21 is a Monday; Sunday of that week is 2026-12-20.
        assertEquals(LocalDate.of(2026, 12, 20), ContributionMath.weekStart(LocalDate.of(2026, 12, 21)))
        assertEquals(LocalDate.of(2026, 12, 20), ContributionMath.weekStart(LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2026, 12, 20), ContributionMath.weekStart(LocalDate.of(2026, 12, 26)))
        assertEquals(LocalDate.of(2026, 12, 27), ContributionMath.weekStart(LocalDate.of(2026, 12, 27)))
    }

    @Test
    fun singleCalendarKeepsGitHubLevelsAndSumsTotal() {
        val a = calendar(
            "alice",
            "2025-01-01" to (3 to 2),
            "2025-01-02" to (0 to 0),
            "2025-01-03" to (10 to 4),
        )
        val merged = ContributionMath.merge(listOf(a))
        assertEquals(13, merged.total)
        assertEquals(4, merged.levelsByDate[LocalDate.parse("2025-01-03")])
        assertEquals(2, merged.levelsByDate[LocalDate.parse("2025-01-01")])
        assertFalse(merged.merged)
    }

    @Test
    fun multiUserMergeSumsCountsByDateAndTotals() {
        val alice = calendar(
            "alice",
            "2025-01-01" to (3 to 1),
            "2025-01-02" to (5 to 2),
        )
        val bob = calendar(
            "bob",
            "2025-01-02" to (7 to 3),
            "2025-01-03" to (1 to 1),
        )
        val merged = ContributionMath.merge(listOf(alice, bob))

        assertEquals(3, merged.countsByDate[LocalDate.parse("2025-01-01")])
        assertEquals(12, merged.countsByDate[LocalDate.parse("2025-01-02")])
        assertEquals(1, merged.countsByDate[LocalDate.parse("2025-01-03")])
        assertEquals(3 + 5 + 7 + 1, merged.total)
        assertEquals(16, alice.total + bob.total)
        assertTrue(merged.merged)
        assertEquals(LocalDate.parse("2025-01-03"), merged.latestDate)

        // Max merged day is 12 → thresholds 3 / 6 / 9.
        assertEquals(1, merged.levelsByDate[LocalDate.parse("2025-01-01")])
        assertEquals(4, merged.levelsByDate[LocalDate.parse("2025-01-02")])
        assertEquals(1, merged.levelsByDate[LocalDate.parse("2025-01-03")])
    }

    @Test
    fun levelForCountHandlesSmallAndLargeMaxima() {
        assertEquals(0, ContributionMath.levelForCount(0, 0))
        assertEquals(1, ContributionMath.levelForCount(1, 1))
        assertEquals(1, ContributionMath.levelForCount(1, 100))
        assertEquals(1, ContributionMath.levelForCount(25, 100))
        assertEquals(2, ContributionMath.levelForCount(26, 100))
        assertEquals(3, ContributionMath.levelForCount(51, 100))
        assertEquals(4, ContributionMath.levelForCount(76, 100))
        assertEquals(4, ContributionMath.levelForCount(153, 153))
    }

    @Test
    fun emptyMergeAndGridAreSafe() {
        val merged = ContributionMath.merge(emptyList())
        assertEquals(0, merged.total)
        val today = LocalDate.of(2026, 12, 21)
        val grid = ContributionMath.buildGrid(merged, today)
        assertEquals(53, grid.weeks)
        assertEquals(53 * 7, grid.cells.size)
        assertTrue(grid.cells.all { it.count == 0 && it.level == 0 && !it.hasData })
        assertEquals(LocalDate.of(2026, 12, 20), grid.endWeekStart)
    }

    @Test
    fun gridPlacesMostRecentWeekOnRightAndFillsPartialWeeksWithEmptyCells() {
        // Monday 2026-12-21: the last week (starting Sunday 2026-12-20) has only 2 days of data.
        val merged = ContributionMath.merge(
            listOf(
                calendar(
                    "alice",
                    "2025-12-21" to (7 to 1),
                    "2026-12-20" to (4 to 2),
                    "2026-12-21" to (11 to 3),
                ),
            ),
        )
        val grid = ContributionMath.buildGrid(merged, LocalDate.of(2026, 12, 21))
        assertEquals(LocalDate.of(2026, 12, 20), grid.endWeekStart)

        val first = grid.cell(0, 0)
        assertEquals(LocalDate.of(2025, 12, 21), first.date)
        assertTrue(first.hasData)
        assertEquals(7, first.count)

        // Sunday and Monday of the last column carry data, Tue–Sat are empty future slots.
        assertEquals(LocalDate.of(2026, 12, 20), grid.cell(52, 0).date)
        assertEquals(4, grid.cell(52, 0).count)
        assertEquals(11, grid.cell(52, 1).count)
        assertFalse(grid.cell(52, 2).hasData)
        assertFalse(grid.cell(52, 6).hasData)
        assertEquals(0, grid.cell(52, 6).level)
        assertEquals(LocalDate.of(2026, 12, 26), grid.cell(52, 6).date)
    }

    @Test
    fun gridPartialFirstWeekIsAlsoFilled() {
        // Latest day is Wednesday 2026-12-23; the 53-week window starts Sunday 2025-12-21.
        val merged = ContributionMath.merge(
            listOf(calendar("alice", "2026-12-23" to (2 to 1))),
        )
        val grid = ContributionMath.buildGrid(merged, LocalDate.of(2026, 12, 23))
        assertEquals(LocalDate.of(2025, 12, 21), grid.cell(0, 0).date)
        assertEquals(LocalDate.of(2026, 12, 23), grid.cell(52, 3).date)
        assertEquals(2, grid.cell(52, 3).count)
        assertFalse(grid.cell(52, 4).hasData)
        assertEquals(53 * 7, grid.cells.size)
    }

    @Test
    fun localeAwareNumberFormatting() {
        assertEquals("2,924", ContributionMath.formatCount(2924, Locale.US))
        assertEquals("2.924", ContributionMath.formatCount(2924, Locale.GERMANY))
        assertEquals("1,234,567", ContributionMath.formatCount(1234567, Locale.US))
    }

    @Test
    fun usernameValidation() {
        assertTrue(ContributionMath.isValidUsername("crqch"))
        assertTrue(ContributionMath.isValidUsername("a"))
        assertTrue(ContributionMath.isValidUsername("alice-123"))
        assertTrue(ContributionMath.isValidUsername("  octocat  "))
        assertFalse(ContributionMath.isValidUsername(""))
        assertFalse(ContributionMath.isValidUsername("-alice"))
        assertFalse(ContributionMath.isValidUsername("alice-"))
        assertFalse(ContributionMath.isValidUsername("alice--bob"))
        assertFalse(ContributionMath.isValidUsername("alice_bob"))
        assertFalse(ContributionMath.isValidUsername("alice/bob"))
        assertFalse(ContributionMath.isValidUsername("a".repeat(40)))
        assertTrue(ContributionMath.isValidUsername("a".repeat(39)))
    }

    @Test
    fun titlePossessives() {
        assertEquals("crqch's contributions", TitleFormatter.contributionsTitle(listOf("crqch"), null))
        assertEquals("crqch's contributions", TitleFormatter.contributionsTitle(listOf("crqch"), "  "))
        assertEquals("chris's contributions", TitleFormatter.contributionsTitle(listOf("chris"), ""))
        assertEquals("alice + bob's contributions", TitleFormatter.contributionsTitle(listOf("alice", "bob"), "alice + bob"))
        assertEquals("alice's contributions", TitleFormatter.contributionsTitle(listOf("alice", "bob"), null))
        assertEquals("alice's contributions", TitleFormatter.contributionsTitle(listOf("alice"), "alice's"))
        assertEquals("chris' contributions", TitleFormatter.contributionsTitle(listOf("chris"), "chris'"))
        assertEquals("GitHub's contributions", TitleFormatter.contributionsTitle(emptyList(), null))
        assertEquals("Jos\u00e9's contributions", TitleFormatter.contributionsTitle(listOf("Jos\u00e9"), null))
    }
}
