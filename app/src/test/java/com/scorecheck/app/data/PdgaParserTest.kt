package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Fixtures are trimmed copies of real PDGA Live responses. */
class PdgaParserTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun recentEventsSkipLeaguesAndParseDates() {
        val events = PdgaParser.recentEvents(fixture("pdga_recent.json"))
        assertEquals(5, events.size)
        val e = events.first()
        assertTrue(e.name.isNotBlank())
        assertTrue(e.startDate != null && e.endDate != null)
        assertTrue(events.all { it.tier != "L" })
    }

    @Test fun liveMeansTodayIsWithinTheEventDates() {
        val e = DgEventSummary("1", "X", LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 29), "B", "B-Tier", null, 10)
        assertTrue(e.isLive(LocalDate.of(2026, 11, 29)))
        assertFalse(e.isLive(LocalDate.of(2026, 11, 30)))
        assertFalse(e.isLive(LocalDate.of(2026, 11, 27)))
    }

    @Test fun biggerTiersSortFirst() {
        fun t(tier: String) = DgEventSummary("1", "X", null, null, tier, null, null, null).tierRank
        assertTrue(t("M") < t("ES"))
        assertTrue(t("ES") < t("A"))
        assertTrue(t("A") < t("B"))
        assertTrue(t("B") < t("C"))
    }

    @Test fun searchResultsAreDeduplicatedNewestFirst() {
        val r = PdgaParser.searchResults(fixture("pdga_search.json"))
        assertEquals(r.map { it.id }.distinct(), r.map { it.id })
        assertEquals(r.sortedByDescending { it.startDate }, r)
    }

    @Test fun dgptSeasonKeepsOnlyOfficialTourEventsForTheYear() {
        val season = PdgaParser.dgptSeason(fixture("pdga_dgpt.json"), 2026)
        assertEquals(6, season.size)                                  // duplicates and lookalikes removed
        assertTrue(season.all { it.isDgpt })                          // no Q-Series, qualifiers, etc.
        assertTrue(season.none { it.name.contains("Last Season") })   // other years left out
        assertEquals(season.sortedBy { it.startDate }, season)        // in date order
        assertTrue(PdgaParser.dgptSeason(fixture("pdga_dgpt.json"), 2025).single().name.contains("Last Season"))
    }

    @Test fun proMajorsAreTheFivePlayerMajorsNotAmateurOrJunior() {
        val majors = PdgaParser.proMajors(fixture("pdga_year.json"), 2026)
        val names = majors.map { it.name }
        assertEquals(5, majors.size)
        listOf("Champions Cup", "European Open", "Women's", "Professional Disc Golf World", "United States Disc Golf Championship")
            .forEach { want -> assertTrue("missing $want in $names", names.any { it.contains(want) }) }
        listOf("Amateur", "Junior", "College", "Masters").forEach { no -> assertTrue(names.none { it.contains(no) }) }
    }

    @Test fun winnersFromTopPlayersMpoFirst() {
        val w = PdgaParser.winners(fixture("pdga_top_players.json"))
        assertEquals(listOf("MPO", "FPO"), w.map { it.division })
        assertEquals("Gannon Buhr", w[0].name)
        assertEquals("G. Buhr", w[0].shortName)
        assertEquals(-11, w[0].toPar)
        assertEquals("H. Handley", w[1].shortName)
    }

    @Test fun eventHasDivisionsAndRoundsIncludingPlayoff() {
        val ev = PdgaParser.event("96402", fixture("pdga_event.json"))!!
        assertEquals("DGPT - MVP Big Easy Open", ev.name)
        assertEquals(listOf("MPO", "FPO"), ev.divisions.map { it.code })
        assertEquals(listOf(1, 2, 3, 13), ev.rounds.map { it.number })
        assertEquals("Playoff", ev.rounds.last().label)
        assertEquals(99, ev.divisions.first().players)
    }

    @Test fun roundLeaderboard() {
        val rd = PdgaParser.round(fixture("pdga_round.json"), "MPO", 1)!!
        assertEquals(18, rd.holes.size)
        assertEquals(4, rd.holes.first().par)
        val leader = rd.players.first()
        assertEquals("Ty Love", leader.name)
        assertEquals(1, leader.place)
        assertEquals(-6, leader.toPar)          // running total after this round (round 1)
        assertEquals(-6, leader.roundToPar)
        assertEquals(63, leader.roundScore)
        assertTrue(leader.completed)
        assertEquals(18, leader.holeScores.count { it != null })
        assertEquals(3, leader.holeScores.first())
    }

    @Test fun finalRoundFlagsThePlayoffWinner() {
        val rd = PdgaParser.round(fixture("pdga_round_final.json"), "MPO", 3)!!
        val gannon = rd.players.first()
        assertEquals("Gannon Buhr", gannon.name)
        assertTrue(gannon.wonPlayoff)
        assertEquals(-11, gannon.toPar)
        assertFalse(rd.players[1].wonPlayoff)     // Wysocki: tied on strokes, lost the playoff
    }

    @Test fun playerStillOnCourseShowsHolesPlayed() {
        val rd = PdgaParser.round(fixture("pdga_round.json"), "MPO", 1)!!
        val mid = rd.players.first { !it.completed }
        assertEquals(12, mid.played)
        assertEquals(12, mid.holeScores.count { it != null })
        assertNull(mid.holeScores.last())
    }
}
