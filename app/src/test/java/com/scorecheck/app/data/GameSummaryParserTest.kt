package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameSummaryParserTest {
    private val detail = GameSummaryParser.parse(
        "401",
        javaClass.classLoader!!.getResource("summary.json")!!.readText(),
    )!!

    @Test fun parsesHeader() {
        val g = detail.game
        assertEquals(GameState.FINAL, g.state)
        assertEquals("Ohio State", g.home.shortName)
        assertEquals("https://example/osu.png", g.home.logoUrl)
        assertEquals(2, g.home.rank)
        assertEquals("12-0", g.home.record)
        assertEquals("8-4", g.away.record)
        assertEquals(listOf("3", "7", "7", "7"), g.away.lineScores)
        assertEquals("FOX", g.broadcast)
        assertEquals("Ohio Stadium", g.venue)
    }

    @Test fun parsesInfoAndOdds() {
        assertEquals("Columbus, OH", detail.location)
        assertEquals(105000, detail.attendance)
        assertEquals("OSU -7.5  ·  O/U 47.5", detail.odds)
    }

    @Test fun teamStatsMatchedByTeamAndBothSidesRequired() {
        assertEquals(3, detail.teamStats.size)
        val yards = detail.teamStats.first()
        assertEquals("Total Yards", yards.label)
        assertEquals("356", yards.away)
        assertEquals("448", yards.home)
    }

    @Test fun leadersPairedAcrossTeams() {
        val passing = detail.leaders.first { it.label == "Passing Yards" }
        assertEquals("Alex Jones", passing.away?.name)
        assertEquals("J. Smith", passing.home?.name)
        assertEquals("QB", passing.home?.position)
        val rushing = detail.leaders.first { it.label == "Rushing Yards" }
        assertNotNull(rushing.away)
        assertNull(rushing.home)
    }

    @Test fun parsesScoringPlays() {
        assertEquals(2, detail.scoringPlays.size)
        val fg = detail.scoringPlays[1]
        assertEquals("Field Goal", fg.type)
        assertEquals("3", fg.awayScore)
        assertEquals(1, fg.period)
        assertEquals("2:01", fg.clock)
    }

    @Test fun missingHeaderReturnsNull() {
        assertNull(GameSummaryParser.parse("1", "{}"))
    }
}
