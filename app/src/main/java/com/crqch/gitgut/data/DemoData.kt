package com.crqch.gitgut.data

import java.time.LocalDate
import kotlin.math.abs

/**
 * Offline demo data used by the app's home-screen demo, config preview fallback, and screenshot
 * tests. The primary profile's counts are the public calendar of github.com/crqch (rolling
 * 12 months ending 2026-12-21, total 2,924); the dates are shifted to end today so the demo grid
 * always looks current. Extra users get deterministic synthetic calendars.
 */
object DemoData {
    const val PRIMARY_USER = "crqch"
    const val PRIMARY_TOTAL = 2924

    private val primaryCounts: IntArray by lazy {
        COUNTS.split(',').map { it.toInt() }.toIntArray()
    }

    private val primaryLevels: IntArray by lazy {
        LEVELS.map { it - '0' }.toIntArray()
    }

    fun demoCalendar(today: LocalDate, username: String = PRIMARY_USER): ContributionCalendar {
        if (ContributionMath.normalizeUsername(username) == PRIMARY_USER) {
            val start = today.minusDays((primaryCounts.size - 1).toLong())
            val days = primaryCounts.indices.map { i ->
                ContributionDay(
                    date = start.plusDays(i.toLong()),
                    count = primaryCounts[i],
                    level = primaryLevels.getOrElse(i) { 0 },
                )
            }
            return ContributionCalendar(PRIMARY_USER, days, fetchedAt = 0L)
        }
        return syntheticCalendar(today, username)
    }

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
            val count = if (roll > chance) 0 else {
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

    private val COUNTS =
        "7,0,10,0,0,9,0,14,8,22,10,0,7,8,16,11,0,0,0,0,0,0,1,1,0,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0,1,0,2,0,0,0,0," +
        "0,0,1,1,0,0,0,0,0,14,6,0,26,0,0,0,0,5,1,4,38,5,1,0,1,4,4,8,2,0,0,4,8,0,4,4,15,10,30,1,2,2,0,11,5,1,2" +
        ",6,1,6,0,3,4,13,0,0,2,0,0,0,0,0,17,4,7,2,6,11,2,1,2,31,17,9,17,7,15,2,7,11,15,5,10,8,41,11,1,11,8,10" +
        ",15,11,33,46,29,14,10,13,2,2,10,12,4,23,8,0,1,4,10,31,6,1,2,8,9,15,3,1,7,4,12,10,19,4,13,4,7,15,7,1," +
        "11,4,42,5,7,6,2,0,0,0,0,1,0,20,10,11,0,0,0,0,5,0,11,29,4,0,0,0,3,5,30,7,7,0,5,0,8,3,1,14,7,0,0,0,2,0" +
        ",9,23,32,6,17,28,0,0,2,32,7,0,1,10,37,9,0,0,0,0,16,0,0,0,19,1,0,0,0,0,0,0,0,0,0,0,0,8,16,9,7,5,0,11," +
        "3,16,19,23,10,0,7,26,7,2,0,1,2,2,0,3,3,23,3,1,2,1,1,3,7,2,27,51,2,2,2,7,26,12,0,2,1,1,0,2,29,11,4,1," +
        "2,31,6,3,1,6,1,13,6,2,1,5,0,3,122,153,13,8,0,1,0,0,15,20,24,9,3,12,0,5,0,0,0,7,2,0,2,1,3,3,3,7,5,0,3" +
        "5,0,1,15,28,38,107,41,88,53,11"

    private val LEVELS =
        "1010010111101111000000110000010000000000101000000110000011020000111211011111001101111211101111111011" +
        "1001000001111111112111111111111211111112321111111121011121111111111111111111111211110000101110000101" +
        "2100011211010111110001012211200121011210000100011000000000001111101111210121101110112111111112311112" +
        "101110121111211111111110144110100112111010001101111111020112242431"
}
