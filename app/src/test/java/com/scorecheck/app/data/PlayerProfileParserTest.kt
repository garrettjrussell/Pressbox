package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerProfileParserTest {
    private fun text(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun nbaPlayer() {
        val p = PlayerProfileParser.parse(text("athlete_nba.json"), text("athlete_nba_overview.json"))!!
        assertEquals("Anthony Davis", p.name)
        assertEquals("#23 · Forward", p.subtitle)
        assertEquals("Washington Wizards", p.teamName)
        assertEquals("e31837", p.teamColor)
        assertTrue(p.headshot!!.startsWith("https://"))
        assertEquals("PPG", p.headline.first().first)
        assertTrue(p.bio.any { it.first == "Draft" })
        // Season stats: a row per split (regular season, career).
        val season = p.seasonStats!!
        assertEquals(listOf("GP", "MIN"), season.labels.take(2))
        assertEquals("Regular Season", season.rows.first().name)
        // Recent games: "@ TOR" with "W 103-99" style details.
        val recent = p.recentGames!!
        assertTrue(recent.rows.isNotEmpty() && recent.rows.size <= 5)
        assertTrue(recent.rows.first().name.matches(Regex("(@|vs) [A-Z]+")))
    }

    @Test fun nflPlayer() {
        val p = PlayerProfileParser.parse(text("athlete_nfl.json"), text("athlete_nfl_overview.json"))!!
        assertEquals("Jordan Love", p.name)
        assertTrue(p.seasonStats!!.rows.any { it.name == "Career" })
        // Without the overview, the card still has the bio.
        val bioOnly = PlayerProfileParser.parse(text("athlete_nfl.json"), null)!!
        assertEquals(null, bioOnly.seasonStats)
        assertTrue(bioOnly.bio.isNotEmpty())
    }
}
