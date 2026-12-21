package com.crqch.gitgut.data

import java.time.LocalDate
import kotlin.math.abs

/**
 * Offline demo data used by the app's home-screen demo, config preview fallback, and screenshot
 * tests. Counts are deterministic synthetic values ending today, so the demo grid always looks
 * current and never embeds a real user's contribution history.
 */
object DemoData {
    const val PRIMARY_USER = "octocat"

    fun demoCalendar(today: LocalDate, username: String = PRIMARY_USER): ContributionCalendar =
        syntheticCalendar(today, username)

    fun demoCalendars(today: LocalDate, usernames: List<String>): List<ContributionCalendar> {
        val users = usernames.ifEmpty { listOf(PRIMARY_USER) }
        return users.map { demoCalendar(today, it) }
    }

    private fun syntheticCalendar(today: LocalDate, username: String): ContributionCalendar {
        val start = today.minusDays(365)
        val seed = abs(username.lowercase().hashCode())
        var state = if (seed == 0) 1 else seed
        val raw = ArrayList<Int>(366)
        for (i in 0 until 366) {
            state = (state * 1664525 + 1013904223) and 0x7FFFFFFF
            val weekday = start.plusDays(i.toLong()).dayOfWeek.value
            val weekend = weekday == 6 || weekday == 7
            val roll = (state ushr 8) % 100
            val chance = if (weekend) 62 else 82
            val count = if (roll > chance) {
                0
            } else {
                state = (state * 1664525 + 1013904223) and 0x7FFFFFFF
                val base = ((state ushr 10) % 14) + 1
                if (roll < 4) base * 4 else if (roll < 10) base * 2 else base
            }
            raw.add(count)
        }
        val max = raw.maxOrNull() ?: 1
        val days = raw.mapIndexed { i, count ->
            ContributionDay(
                date = start.plusDays(i.toLong()),
                count = count,
                level = ContributionMath.levelForCount(count, max),
            )
        }
        return ContributionCalendar(username, days, fetchedAt = 0L)
    }
}
