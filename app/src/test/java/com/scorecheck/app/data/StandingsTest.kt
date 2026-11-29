package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ESPN standings and polls, from trimmed copies of real responses. */
class StandingsTest {
    private fun text(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun collegeConference() {
        val groups = StandingsParser.parse(text("standings_cfb.json"))
        assertEquals(1, groups.size)
        val big10 = groups.single()
        assertEquals("Big Ten Conference", big10.name)
        assertEquals(18, big10.rows.size)
        val first = big10.rows.first()
        assertEquals("IU", first.abbreviation)
        assertEquals(1, first.position)
        assertEquals("7-2", first.stats["vsconf"])
        assertEquals("10-2", first.stats["total"])
        assertTrue(big10.rows.map { it.position }.zipWithNext().all { (a, b) -> a!! <= b!! })
    }

    @Test fun nflDivisions() {
        val groups = StandingsParser.parse(text("standings_nfl.json"))
        assertEquals(8, groups.size)
        assertEquals("AFC East", groups.first().name)
        assertTrue(groups.all { it.rows.size == 4 })
        val cols = League.NFL.standingsColumns().map { it.label }
        assertEquals(listOf("W-L", "Pct", "Div", "Strk"), cols)
    }

    @Test fun mlsConferences() {
        val groups = StandingsParser.parse(text("standings_mls.json"))
        assertEquals(listOf("Eastern Conference", "Western Conference"), groups.map { it.name })
        assertNotNull(groups.first().rows.first().stats["points"])
    }

    @Test fun polls() {
        val polls = RankingsParser.parse(text("rankings_cfb.json"))
        assertEquals(listOf("Playoff Committee Rankings", "AP Top 25", "AFCA Coaches Poll"), polls.map { it.name })
        val top = polls.first().ranks.first()
        assertEquals(1, top.rank)
        assertEquals("Georgia", top.name)
        assertEquals("10-1", top.record)
    }

    @Test fun standingsUrls() {
        val base = "https://site.api.espn.com/apis/v2/sports"
        assertEquals("$base/football/college-football/standings?group=5", ScoresRepository(League.COLLEGE_FOOTBALL).standingsUrl("5"))
        assertEquals("$base/football/nfl/standings?level=3", ScoresRepository(League.NFL).standingsUrl(null))
        assertEquals("$base/basketball/nba/standings", ScoresRepository(League.NBA).standingsUrl(null))
    }

    @Test fun postseasonNotesAndLocations() {
        val games = ScoreboardParser.parse(text("postseason_cfb.json")).games
        assertTrue(games.count { it.note?.contains("College Football Playoff") == true } >= 5)
        assertTrue(games.all { it.location != null })
    }
}
