package com.crqch.gitgut.data

import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** A single square in the 7 × weeks contribution matrix. */
data class GridCell(
    val date: LocalDate,
    val count: Int,
    val level: Int,
    val hasData: Boolean,
)

/**
 * The rendered matrix, stored week-major: `cells[week * 7 + dayOfWeek]`, where day 0 is Sunday.
 * The most recent week is the last column (right edge), matching GitHub's graph.
 */
data class ContributionGrid(
    val weeks: Int,
    val cells: List<GridCell>,
    val endWeekStart: LocalDate,
) {
    fun cell(week: Int, dayOfWeek: Int): GridCell = cells[week * DAYS_PER_WEEK + dayOfWeek]

    companion object {
        const val DAYS_PER_WEEK = 7
        const val DEFAULT_WEEKS = 53
    }
}

/** Result of merging one or more users' calendars by date. */
data class MergedContributions(
    val countsByDate: Map<LocalDate, Int>,
    val levelsByDate: Map<LocalDate, Int>,
    val total: Int,
    val latestDate: LocalDate?,
    val merged: Boolean,
) {
    companion object {
        val EMPTY = MergedContributions(emptyMap(), emptyMap(), 0, null, false)
    }
}

object ContributionMath {

    /** Sunday-based week start for a date (GitHub's calendar columns run Sunday → Saturday). */
    fun weekStart(date: LocalDate): LocalDate {
        val daysSinceSunday = date.dayOfWeek.value % 7 // Monday=1 … Saturday=6, Sunday=7 → 0
        return date.minusDays(daysSinceSunday.toLong())
    }

    /**
     * Merge calendars by summing daily counts. A single calendar keeps GitHub's own levels; two or
     * more calendars get levels recomputed from the summed daily counts.
     */
    fun merge(calendars: List<ContributionCalendar>): MergedContributions {
        if (calendars.isEmpty()) return MergedContributions.EMPTY

        val counts = LinkedHashMap<LocalDate, Int>()
        val singleLevels = HashMap<LocalDate, Int>()
        var total = 0
        var latest: LocalDate? = null

        for (calendar in calendars) {
            for (day in calendar.days) {
                counts[day.date] = (counts[day.date] ?: 0) + day.count
                singleLevels[day.date] = day.level
                total += day.count
                if (latest == null || day.date > latest) latest = day.date
            }
        }

        val merged = calendars.size > 1
        val levels: Map<LocalDate, Int> = if (!merged) {
            counts.keys.associateWith { singleLevels[it] ?: levelForCount(counts.getValue(it), counts.values.maxOrNull() ?: 0) }
        } else {
            val max = counts.values.maxOrNull() ?: 0
            counts.mapValues { (_, count) -> levelForCount(count, max) }
        }

        return MergedContributions(
            countsByDate = counts,
            levelsByDate = levels,
            total = total,
            latestDate = latest,
            merged = merged,
        )
    }

    /**
     * Quartile-style level for a count relative to the busiest day. Thresholds are rounded so a
     * user whose maximum is a single contribution still gets level 1 rather than jumping to 4.
     */
    fun levelForCount(count: Int, maxCount: Int): Int {
        if (count <= 0) return 0
        if (maxCount <= 0) return 1
        val t1 = maxOf(1, (maxCount * 0.25).roundToInt())
        val t2 = maxOf(t1, (maxCount * 0.50).roundToInt())
        val t3 = maxOf(t2, (maxCount * 0.75).roundToInt())
        return when {
            count <= t1 -> 1
            count <= t2 -> 2
            count <= t3 -> 3
            else -> 4
        }
    }

    /**
     * Build the 53-week matrix ending with the week that contains the latest day in the data (or
     * [today] when there is no data). Days outside the data — including the missing slots of a
     * partial first or last week — become empty cells so the grid always fills its rectangle.
     */
    fun buildGrid(
        merged: MergedContributions,
        today: LocalDate,
        weeks: Int = ContributionGrid.DEFAULT_WEEKS,
    ): ContributionGrid {
        require(weeks > 0) { "weeks must be positive" }
        val anchor = merged.latestDate ?: today
        val endWeekStart = weekStart(anchor)
        val start = endWeekStart.minusWeeks((weeks - 1).toLong())
        val cells = ArrayList<GridCell>(weeks * ContributionGrid.DAYS_PER_WEEK)
        for (week in 0 until weeks) {
            for (day in 0 until ContributionGrid.DAYS_PER_WEEK) {
                val date = start.plusDays((week * 7 + day).toLong())
                val count = merged.countsByDate[date]
                if (count != null) {
                    val level = merged.levelsByDate[date] ?: levelForCount(count, merged.countsByDate.values.maxOrNull() ?: 0)
                    cells.add(GridCell(date = date, count = count, level = level, hasData = true))
                } else {
                    cells.add(GridCell(date = date, count = 0, level = 0, hasData = false))
                }
            }
        }
        return ContributionGrid(weeks = weeks, cells = cells, endWeekStart = endWeekStart)
    }

    /** Locale-aware integer formatting (e.g. 2,924 in en-US, 2.924 in de-DE). */
    fun formatCount(total: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(total.toLong())

    /** Validate a GitHub username without making a network request. */
    fun isValidUsername(raw: String): Boolean {
        val username = raw.trim()
        if (username.isEmpty() || username.length > 39) return false
        if (username.startsWith('-') || username.endsWith('-')) return false
        if ("--" in username) return false
        return username.all { it.isAsciiLetterOrDigit() || it == '-' }
    }

    fun normalizeUsername(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    private fun Char.isAsciiLetterOrDigit(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
}

/** Title / possessive formatting shared by the widget, preview and accessibility labels. */
object TitleFormatter {

    /** Default label is the primary (first) username; a custom label replaces it entirely. */
    fun baseLabel(users: List<String>, customLabel: String?): String {
        val custom = customLabel?.trim().orEmpty()
        if (custom.isNotEmpty()) return custom
        val primary = users.firstOrNull()?.trim().orEmpty()
        return primary.ifEmpty { "GitHub" }
    }

    /**
     * ASCII apostrophe, always. Labels that already carry a possessive suffix ("alice's", "chris'")
     * are not doubled; otherwise `'s` is appended — including to names ending in s ("chris's").
     */
    fun possessive(label: String): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.endsWith("'s") || lower.endsWith("\u2019s")) return trimmed
        if (lower.endsWith("'") || lower.endsWith("\u2019")) return trimmed
        return "$trimmed's"
    }

    fun contributionsTitle(users: List<String>, customLabel: String?): String {
        val base = baseLabel(users, customLabel)
        return "${possessive(base)} contributions"
    }
}
