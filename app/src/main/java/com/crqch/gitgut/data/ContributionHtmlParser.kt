package com.crqch.gitgut.data

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Parses the public contribution calendar HTML served at
 * `https://github.com/users/{username}/contributions`.
 *
 * GitHub has shipped two shapes over the years:
 *  - the current table markup: `<td class="ContributionCalendar-day" data-date data-level id>` with
 *    a sibling `<tool-tip for="{id}">7 contributions on December 21st.</tool-tip>`
 *  - the legacy SVG markup: `<rect data-date data-level data-count>`.
 *
 * Both are supported. Anything we cannot confidently read raises [ContributionParseException] so
 * callers keep cached data instead of rendering zeros when GitHub changes its markup.
 */
object ContributionHtmlParser {

    private val TAG_ATTRIBUTE = Regex("""([A-Za-z_:][-A-Za-z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val TD_TAG = Regex("""<td\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val RECT_TAG = Regex("""<rect\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val TOOLTIP = Regex(
        """<tool-tip\b([^>]*)>(.*?)</tool-tip>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val HTML_TAG = Regex("""<[^>]+>""")
    private val NUMBER_BEFORE_CONTRIBUTION = Regex(
        """([0-9][0-9,\u00a0\u202f ]*)\s+contributions?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val NO_CONTRIBUTIONS = Regex(
        """\b(no|zero)\s+contributions?\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(html: String, username: String, fetchedAt: Long = System.currentTimeMillis()): ContributionCalendar {
        if (html.isBlank()) throw ContributionParseException("GitHub returned an empty page")

        val tooltips = parseTooltips(html)
        val days = parseTableDays(html, tooltips).ifEmpty { parseLegacyRects(html) }
        if (days.isEmpty()) {
            throw ContributionParseException(
                "No contribution cells found; GitHub may have changed its calendar markup",
            )
        }

        val byDate = LinkedHashMap<LocalDate, ContributionDay>()
        for (day in days) {
            byDate[day.date] = day
        }
        val sorted = byDate.values.sortedBy { it.date }
        return ContributionCalendar(username = username, days = sorted, fetchedAt = fetchedAt)
    }

    private fun parseTooltips(html: String): Map<String, String> {
        val result = HashMap<String, String>()
        for (match in TOOLTIP.findAll(html)) {
            val attrs = parseAttributes(match.groupValues[1])
            val target = attrs["for"] ?: continue
            val text = cleanText(match.groupValues[2])
            if (text.isNotEmpty()) result[target] = text
        }
        return result
    }

    private fun parseTableDays(html: String, tooltips: Map<String, String>): List<ContributionDay> {
        val days = ArrayList<ContributionDay>()
        for (match in TD_TAG.findAll(html)) {
            val attrs = parseAttributes(match.groupValues[1])
            val classes = attrs["class"].orEmpty().split(' ')
            if ("ContributionCalendar-day" !in classes) continue

            val date = attrs["data-date"]?.let(::parseDate) ?: continue
            val level = attrs["data-level"]?.toIntOrNull()?.coerceIn(0, 4)
                ?: attrs["aria-describedby"]?.let(::levelFromLegend)
                ?: 0

            val id = attrs["id"]
            val tooltip = id?.let(tooltips::get)
            val count = attrs["data-count"]?.toIntOrNull()
                ?: tooltip?.let(::parseCountFromTooltip)
                ?: if (level == 0 && tooltip == null) 0 else null

            if (count == null) {
                throw ContributionParseException(
                    "Missing contribution count for $date; GitHub may have changed its tooltip markup",
                )
            }
            days.add(ContributionDay(date = date, count = count.coerceAtLeast(0), level = level))
        }
        return days
    }

    private fun parseLegacyRects(html: String): List<ContributionDay> {
        val days = ArrayList<ContributionDay>()
        for (match in RECT_TAG.findAll(html)) {
            val attrs = parseAttributes(match.groupValues[1])
            val date = attrs["data-date"]?.let(::parseDate) ?: continue
            val count = attrs["data-count"]?.toIntOrNull()?.coerceAtLeast(0) ?: continue
            val level = attrs["data-level"]?.toIntOrNull()?.coerceIn(0, 4)
                ?: if (count == 0) 0 else 1
            days.add(ContributionDay(date = date, count = count, level = level))
        }
        return days
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val attrs = HashMap<String, String>()
        for (match in TAG_ATTRIBUTE.findAll(raw)) {
            val name = match.groupValues[1].lowercase()
            val value = match.groups[2]?.value ?: match.groups[3]?.value.orEmpty()
            attrs[name] = value
        }
        return attrs
    }

    private fun parseDate(raw: String): LocalDate? =
        try {
            LocalDate.parse(raw.trim())
        } catch (_: DateTimeParseException) {
            null
        }

    private fun levelFromLegend(describedBy: String): Int? {
        val match = Regex("""legend-level-([0-4])""").find(describedBy) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    internal fun parseCountFromTooltip(raw: String): Int? {
        val text = cleanText(raw)
        if (text.isEmpty()) return null
        if (NO_CONTRIBUTIONS.containsMatchIn(text)) return 0
        val match = NUMBER_BEFORE_CONTRIBUTION.find(text) ?: return null
        val digits = match.groupValues[1].filter { it.isDigit() }
        return digits.toIntOrNull()
    }

    private fun cleanText(raw: String): String =
        decodeHtmlEntities(raw.replace(HTML_TAG, " "))
            .replace(Regex("""\s+"""), " ")
            .trim()

    internal fun decodeHtmlEntities(input: String): String {
        if ('&' !in input) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c != '&') {
                out.append(c)
                i++
                continue
            }
            val semi = input.indexOf(';', startIndex = i + 1)
            if (semi < 0 || semi - i > 12) {
                out.append(c)
                i++
                continue
            }
            val entity = input.substring(i + 1, semi)
            val decoded = when {
                entity == "amp" -> '&'
                entity == "lt" -> '<'
                entity == "gt" -> '>'
                entity == "quot" -> '"'
                entity == "apos" -> '\''
                entity == "nbsp" -> ' '
                entity.startsWith("#x") || entity.startsWith("#X") ->
                    entity.substring(2).toIntOrNull(16)?.takeIf { Character.isValidCodePoint(it) }
                        ?.let { cp -> String(Character.toChars(cp)) }
                entity.startsWith("#") ->
                    entity.substring(1).toIntOrNull()?.takeIf { Character.isValidCodePoint(it) }
                        ?.let { cp -> String(Character.toChars(cp)) }
                else -> null
            }
            if (decoded != null) {
                out.append(decoded)
                i = semi + 1
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
