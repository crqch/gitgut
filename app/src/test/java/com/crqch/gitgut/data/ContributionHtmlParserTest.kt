package com.crqch.gitgut.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContributionHtmlParserTest {

    private inline fun <reified T : Throwable> assertFailsWith(block: () -> Unit): T {
        try {
            block()
        } catch (e: Throwable) {
            if (e is T) return e
            throw e
        }
        throw AssertionError("Expected ${T::class.java.simpleName}")
    }

    private fun td(id: String, date: String, level: Int, extra: String = "") =
        """<td tabindex="0" data-ix="0" aria-selected="false" aria-describedby="contribution-graph-legend-level-$level" style="width: 10px" data-date="$date" id="$id" data-level="$level" role="gridcell" class="ContributionCalendar-day"$extra></td>"""

    private fun tip(id: String, text: String) =
        """<tool-tip style="pointer-events: none;" id="tooltip-$id" for="$id" popover="manual" data-direction="n" data-type="label" class="sr-only position-absolute">$text</tool-tip>"""

    @Test
    fun parsesCurrentTableMarkupWithTooltips() {
        val html = buildString {
            append("""<html><body><table class="ContributionCalendar-grid">""")
            append(td("contribution-day-component-0-0", "2025-12-21", 1))
            append(tip("contribution-day-component-0-0", "7 contributions on December 21st."))
            append(td("contribution-day-component-1-0", "2025-12-22", 0))
            append(tip("contribution-day-component-1-0", "No contributions on December 22nd."))
            append(td("contribution-day-component-2-0", "2025-12-23", 4))
            append(tip("contribution-day-component-2-0", "1,234 contributions on December 23rd."))
            append(td("contribution-day-component-3-0", "2025-12-24", 2))
            append(tip("contribution-day-component-3-0", "1 contribution on December 24th."))
            append("</table></body></html>")
        }

        val calendar = ContributionHtmlParser.parse(html, "crqch", fetchedAt = 42L)

        assertEquals("crqch", calendar.username)
        assertEquals(42L, calendar.fetchedAt)
        assertEquals(4, calendar.days.size)
        assertEquals(LocalDate.of(2025, 12, 21), calendar.days[0].date)
        assertEquals(7, calendar.days[0].count)
        assertEquals(1, calendar.days[0].level)
        assertEquals(0, calendar.days[1].count)
        assertEquals(0, calendar.days[1].level)
        assertEquals(1234, calendar.days[2].count)
        assertEquals(4, calendar.days[2].level)
        assertEquals(1, calendar.days[3].count)
        assertEquals(2, calendar.days[3].level)
        assertEquals(1242, calendar.total)
    }

    @Test
    fun parsesLegacySvgRectMarkup() {
        val html = """
            <svg class="js-calendar-graph-svg">
              <g>
                <rect width="10" height="10" x="13" y="0" class="day" data-date="2024-01-07" data-level="0" data-count="0"></rect>
                <rect width="10" height="10" x="13" y="10" class="day" data-date="2024-01-08" data-level="2" data-count="5"></rect>
                <rect width="10" height="10" x="13" y="20" class="day" data-date="2024-01-09" data-level="4" data-count="19"></rect>
              </g>
            </svg>
        """.trimIndent()

        val calendar = ContributionHtmlParser.parse(html, "octocat")

        assertEquals(3, calendar.days.size)
        assertEquals(listOf(0, 5, 19), calendar.days.map { it.count })
        assertEquals(listOf(0, 2, 4), calendar.days.map { it.level })
        assertEquals(24, calendar.total)
    }

    @Test
    fun parsesEntitiesNestedTagsAndSingleQuotedAttributes() {
        val html = """
            <td class='ContributionCalendar-day' data-date='2025-01-01' data-level='3' id='d1'></td>
            <tool-tip for='d1'>12 contributions on January 1st &amp; <span>happy</span> new year</tool-tip>
        """.trimIndent()
        val calendar = ContributionHtmlParser.parse(html, "a")
        assertEquals(12, calendar.days.single().count)
        assertEquals(3, calendar.days.single().level)
    }

    @Test
    fun tooltipCountVariants() {
        assertEquals(0, ContributionHtmlParser.parseCountFromTooltip("No contributions on May 1st."))
        assertEquals(0, ContributionHtmlParser.parseCountFromTooltip("0 contributions on May 1st."))
        assertEquals(1, ContributionHtmlParser.parseCountFromTooltip("1 contribution on May 1st."))
        assertEquals(2924, ContributionHtmlParser.parseCountFromTooltip("2,924 contributions on May 1st."))
        assertEquals(1234, ContributionHtmlParser.parseCountFromTooltip("1&#8239;234 contributions on May 1st."))
        assertEquals(null, ContributionHtmlParser.parseCountFromTooltip("Less"))
    }

    @Test
    fun missingTooltipFailsInsteadOfShowingZero() {
        val html = td("contribution-day-component-0-0", "2025-12-21", 2)
        assertFailsWith<ContributionParseException> {
            ContributionHtmlParser.parse(html, "crqch")
        }
    }

    @Test
    fun markupChangeWithoutCellsFails() {
        val html = "<html><body><div class='new-calendar'>Nothing familiar here</div></body></html>"
        val error = assertFailsWith<ContributionParseException> {
            ContributionHtmlParser.parse(html, "crqch")
        }
        assertTrue(error.message!!.contains("markup", ignoreCase = true))
    }

    @Test
    fun emptyPageFails() {
        assertFailsWith<ContributionParseException> {
            ContributionHtmlParser.parse("   ", "crqch")
        }
    }

    @Test
    fun duplicateDatesKeepLastAndAreSorted() {
        val html = buildString {
            append(td("a", "2025-01-02", 1))
            append(tip("a", "1 contribution on January 2nd."))
            append(td("b", "2025-01-01", 1))
            append(tip("b", "2 contributions on January 1st."))
            append(td("c", "2025-01-02", 2))
            append(tip("c", "4 contributions on January 2nd."))
        }
        val calendar = ContributionHtmlParser.parse(html, "x")
        assertEquals(listOf(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2)), calendar.days.map { it.date })
        assertEquals(4, calendar.days[1].count)
    }

    @Test
    fun decodesNamedAndNumericEntities() {
        assertEquals("a & b < c > d \"e\" 'f' g", ContributionHtmlParser.decodeHtmlEntities("a &amp; b &lt; c &gt; d &quot;e&quot; &apos;f&apos; g"))
        assertEquals("caf\u00e9 \u2014", ContributionHtmlParser.decodeHtmlEntities("caf&#233; &#x2014;"))
    }
}
