package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Fixtures are trimmed copies of the real PDGA tour search and DGPT.com schedule for 2026. */
class DiscGolfSeasonTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val p0 = PdgaTourParser.page(fixture("pdga_tour_p0.html"))
    private val p1 = PdgaTourParser.page(fixture("pdga_tour_p1.html"))
    private val dgpt = DgptScheduleParser.items(fixture("dgpt_schedule.html"))

    @Test fun tourSearchPagesAndPaging() {
        assertEquals(25, p0.events.size)
        assertTrue(p0.hasNext)
        assertEquals(2, p1.events.size)
        assertFalse(p1.hasNext)
        val first = p0.events.first()
        assertEquals("96401", first.id)
        assertEquals("ES", first.tier)
        assertEquals("Brooksville, Florida", first.location)
        assertEquals(LocalDate.of(2026, 2, 27), first.startDate)
        assertEquals(LocalDate.of(2026, 3, 1), first.endDate)
        assertTrue(p0.events.none { it.name.contains("presented by", ignoreCase = true) })
    }

    @Test fun dateRangesInEveryFormat() {
        fun d(s: String) = PdgaTourParser.parseDateRange(s)
        assertEquals(LocalDate.of(2026, 2, 27) to LocalDate.of(2026, 3, 1), d("February 27 - March 1, 2026"))
        assertEquals(LocalDate.of(2023, 4, 20) to LocalDate.of(2023, 4, 23), d("April 20 - 23, 2023"))
        assertEquals(LocalDate.of(2023, 6, 9) to LocalDate.of(2023, 6, 9), d("June 9, 2023"))
        assertEquals(LocalDate.of(2025, 12, 30) to LocalDate.of(2026, 1, 2), d("December 30 - January 2, 2026"))
        assertEquals(LocalDate.of(2025, 12, 30) to LocalDate.of(2026, 1, 2), d("December 30, 2025 - January 2, 2026"))
        assertEquals(null to null, d("TBD"))
    }

    @Test fun seasonIsTourEventsPlusProMajorsOnly() {
        val season = buildSeason(p0.events + p1.events, emptyMap())
        assertEquals(18, season.count { it.isDgpt })
        val majors = season.filter { it.isProMajor }.map { it.name }
        assertEquals(4, majors.size)    // Champions Cup, European Open, US Women's, Pro Worlds (USDGC is XM: page fixture has none)
        listOf("Amateur", "Junior", "Masters").forEach { no -> assertTrue(majors.none { it.contains(no) }) }
        assertEquals(season.sortedBy { it.startDate }, season)
    }

    @Test fun collegiateEventsAreRecognised() {
        fun e(name: String) = DgEventSummary("1", name, null, null, "A", null, null, null)
        assertTrue(e("2026 College Disc Golf National Championships").isCollegiate)
        assertTrue(e("NCDGA Collegiate Series - Fall Classic").isCollegiate)
        assertFalse(e("College Park Open").isCollegiate)            // a place, not a college event
        assertFalse(e("2026 PDGA Champions Cup").isCollegiate)
    }

    @Test fun collegiateEventsStayOutOfTheMainListButNotSearch() {
        val college = DgEventSummary("9", "2026 College Disc Golf National Championships", null, null, "M", "Major", null, null)
        assertTrue(buildSeason(listOf(college), emptyMap()).isEmpty())
        val search = """{"data":[{"TournID":9,"Name":"2026 College Disc Golf National Championships","Tier":"Major","StartDate":"2026-04-08","EndDate":"2026-04-11"}]}"""
        assertEquals(listOf("9"), PdgaParser.searchResults(search).map { it.id })
    }

    @Test fun usdgcTierXmCountsAsAMajor() {
        val usdgc = DgEventSummary("1", "2026 United States Disc Golf Championship", null, null, "XM", "Major", null, null)
        assertTrue(usdgc.isProMajor)
    }

    @Test fun dgptScheduleGivesLogosAndTitlesByPdgaId() {
        assertEquals(4, dgpt.size)
        val sfo = dgpt.getValue("96401")
        assertEquals("2026 Discraft’s Supreme Flight Open", sfo.title)
        assertTrue(sfo.logoUrl!!.startsWith("https://i0.wp.com/www.dgpt.com/wp-content/uploads/"))
        assertTrue(sfo.logoUrl!!.endsWith("?w=480&ssl=1"))
    }

    @Test fun seasonPicksUpDgptLogosAndTitles() {
        val season = buildSeason(p0.events + p1.events, dgpt)
        val sfo = season.first { it.id == "96401" }
        assertEquals("2026 Discraft’s Supreme Flight Open", sfo.name)
        assertTrue(sfo.logoUrl != null)
        assertNull(season.first { it.id !in dgpt }.logoUrl)
    }
}
