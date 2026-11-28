package com.scorecheck.app.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Parses PDGA's tournament search page (pdga.com/tour/search), which covers every year. Used for the
 * season list: Disc Golf Pro Tour (tier ES) and Majors (M, and XM for USDGC).
 */
object PdgaTourParser {
    data class Page(val events: List<DgEventSummary>, val hasNext: Boolean)

    private val rowRegex = Regex("""<tr[^>]*>(.*?)</tr>""", RegexOption.DOT_MATCHES_ALL)
    private val linkRegex = Regex("""href="/tour/event/(\d+)"[^>]*>([^<]+)</a>""")
    private fun cell(row: String, field: String): String? =
        Regex("""views-field-$field[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL).find(row)?.groupValues?.get(1)
            ?.replace(Regex("<[^>]+>"), "")?.let { decode(it).trim() }?.ifBlank { null }

    fun page(html: String): Page {
        val events = rowRegex.findAll(html).mapNotNull { m ->
            val row = m.groupValues[1]
            val link = linkRegex.find(row) ?: return@mapNotNull null
            val tier = cell(row, "Tier")?.uppercase()
            val (start, end) = cell(row, "StartDate")?.let(::parseDateRange) ?: (null to null)
            DgEventSummary(
                id = link.groupValues[1],
                name = cleanName(decode(link.groupValues[2])),
                startDate = start,
                endDate = end,
                tier = tier,
                tierLabel = when (tier) {
                    "ES" -> "Disc Golf Pro Tour"
                    "M", "XM" -> "Major"
                    else -> tier
                },
                location = cell(row, "Location")?.removeSuffix(", United States"),
                players = null,
            )
        }.toList()
        return Page(events, hasNext = html.contains("class=\"pager-next\""))
    }

    /** Drop sponsor tails ("... presented by X") so names fit on a card. */
    fun cleanName(name: String): String =
        name.replace(Regex("""\s+(presented|powered|sponsored|driven|supported)\s+by\s+.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private val fullDate = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)
    private fun full(s: String): LocalDate? = runCatching { LocalDate.parse(s.trim(), fullDate) }.getOrNull()

    /** "February 27 - March 1, 2026", "April 20 - 23, 2023", "June 9, 2023", "Dec 30, 2025 - Jan 2, 2026". */
    internal fun parseDateRange(raw: String): Pair<LocalDate?, LocalDate?> {
        val s = raw.replace(Regex("""\s+"""), " ").trim()
        val parts = s.split(" - ")
        if (parts.size == 1) return full(s).let { it to it }
        val left = parts[0].trim()
        val right = parts[1].trim()
        full(left)?.let { start -> return start to (full(right) ?: start) }
        val end = full(right) ?: run {
            // "April 20 - 23, 2023": the end has only the day and year.
            val month = left.substringBefore(' ')
            full("$month $right")
        } ?: return null to null
        var start = full("$left, ${end.year}") ?: return null to end
        if (start.isAfter(end)) start = start.minusYears(1)   // spans New Year
        return start to end
    }

    internal fun decode(s: String): String = s
        .replace("&amp;", "&").replace("&#039;", "'").replace("&#39;", "'").replace("&quot;", "\"")
        .replace("&#8217;", "’").replace("&#8211;", "–").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&nbsp;", " ")
}

/** One event on DGPT.com's schedule, matched to PDGA by event id. */
data class DgptScheduleItem(val pdgaId: String, val title: String, val logoUrl: String?)

/**
 * Parses DGPT.com's schedule (the HTML their schedule page loads per season) for event logos and
 * titles. DGPT.com has seasons from 2024 on.
 */
object DgptScheduleParser {
    fun items(html: String): Map<String, DgptScheduleItem> =
        html.split("class=\"vc-schedule__item ").drop(1).mapNotNull { item ->
            val id = Regex("""pdga\.com/tour/event/(\d+)|event-scores/\?id=(\d+)""").find(item)
                ?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() } ?: return@mapNotNull null
            val title = Regex("""vc-schedule__item-title"><a[^>]*>([^<]+)""").find(item)?.groupValues?.get(1)
                ?.let { PdgaTourParser.decode(it).trim() } ?: return@mapNotNull null
            val logo = Regex("""item-image-wrapper">\s*(?:<a[^>]*>\s*)?<img[^>]*src="([^"]+)"""").find(item)
                ?.groupValues?.get(1)?.let(::phoneSizedLogo)
            DgptScheduleItem(id, title, logo)
        }.associateBy { it.pdgaId }

    /** DGPT's originals can be 2560px wide; ask WordPress's image CDN for a phone-sized copy. */
    internal fun phoneSizedLogo(url: String): String {
        val clean = url.substringBefore('?')
        return if (clean.startsWith("https://www.dgpt.com/")) "https://i0.wp.com/${clean.removePrefix("https://")}?w=480&ssl=1" else clean
    }
}

/** Keep DGPT and pro-Major events, in date order, decorated with DGPT.com's titles and logos. */
internal fun buildSeason(events: List<DgEventSummary>, dgpt: Map<String, DgptScheduleItem>): List<DgEventSummary> =
    events.filter { (it.isDgpt || it.isProMajor) && !it.isCollegiate }
        .distinctBy { it.id }
        .sortedBy { it.startDate }
        .map { it.withDgpt(dgpt[it.id]) }

internal fun DgEventSummary.withDgpt(item: DgptScheduleItem?): DgEventSummary =
    if (item == null) this else copy(name = item.title, logoUrl = item.logoUrl ?: logoUrl)

internal fun pdgaTourSearchUrl(year: Int, page: Int): String =
    "https://www.pdga.com/tour/search?date_filter%5Bmin%5D%5Bdate%5D=$year-01-01" +
        "&date_filter%5Bmax%5D%5Bdate%5D=$year-12-31&Tier%5B%5D=ES&Tier%5B%5D=M&Tier%5B%5D=XM" +
        (if (page > 0) "&page=$page" else "")
