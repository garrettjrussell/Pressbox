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
        assertEquals("OSU -10  ·  O/U 37.5", detail.odds)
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

    @Test fun parsesBettingOdds() {
        val b = detail.betting!!
        assertEquals("DraftKings", b.provider)
        assertEquals(OddsLine("-10", "-118"), b.homeSpread)
        assertEquals("+10", b.awaySpread?.line)
        assertEquals("o37.5", b.over?.line)
        assertEquals("-440", b.homeMoneyline)
        assertEquals("+340", b.awayMoneyline)
        assertNotNull(b.openTotal)
    }

    @Test fun parsesPredictions() {
        val p = detail.predictions!!
        assertEquals(78.4f, p.matchupHome!!, 0.01f)
        assertEquals(21.6f, p.matchupAway!!, 0.01f)
        assertEquals(30, p.winProbability.size)
        assertEquals(67.28f, p.pregameHome!!, 0.01f)
        assertEquals("6-5-0", p.atsAway)
        assertEquals("8-3-0", p.atsHome)
    }

    @Test fun shortScoringText() {
        assertEquals("Pass TD", com.scorecheck.app.ui.screens.shortPlayType("Passing Touchdown"))
        assertEquals("FG", com.scorecheck.app.ui.screens.shortPlayType("Field Goal Good"))
        assertEquals("Jadan Baugh 3 Yd Run", com.scorecheck.app.ui.screens.shortPlayText("Jadan Baugh 3 Yd Run (Patrick Durkin Kick)"))
        assertEquals("Goal! Toronto 1, San Jose 0.", com.scorecheck.app.ui.screens.shortPlayText("Goal! Toronto 1, San Jose 0."))
    }

    @Test fun pausedLiveOddsFallBackToPregameLines() {
        // During this game DraftKings showed "OFF" for every live price.
        val root = espnJson.parseToJsonElement(javaClass.classLoader!!.getResource("summary.json")!!.readText()).obj!!
        val b = GameSummaryParser.parseBetting(root, live = true)!!
        assertEquals(false, b.live)
        assertEquals("-440", b.homeMoneyline)
        assertEquals(OddsLine("-10", "-118"), b.homeSpread)
    }

    @Test fun highlightClips() {
        val text = javaClass.classLoader!!.getResource("summary_videos.json")!!.readText()
        val clips = GameSummaryParser.parse("401", text)!!.videos
        assertEquals(1, clips.size)
        val c = clips.single()
        assertEquals("Crucial Rashee Rice catch on third down overturned after review", c.headline)
        assertEquals(23, c.durationSec)
        org.junit.Assert.assertTrue(c.url.startsWith("https://") && c.url.endsWith(".mp4"))
        org.junit.Assert.assertTrue(c.thumbnail!!.endsWith(".jpg"))
    }

    private fun players(file: String) = GameSummaryParser.parse("1", javaClass.classLoader!!.getResource(file)!!.readText())!!

    @Test fun playerStatsEverySport() {
        // NFL: a table per category, passing first.
        val nfl = players("players_nfl.json")
        assertEquals(2, nfl.playerStats.size)
        assertEquals(nfl.game.away.id, nfl.playerStats.first().teamId)
        val passing = nfl.playerStats.first().tables.first()
        assertEquals("Passing", passing.title)
        assertEquals("C/ATT", passing.labels.first())
        org.junit.Assert.assertTrue(nfl.playerStats.first().tables.any { it.title == "Kick returns" })
        // NBA: one box score with minutes and points.
        val nba = players("players_nba.json").playerStats.first().tables.single()
        assertEquals("Box score", nba.title)
        assertEquals(listOf("MIN", "PTS"), nba.labels.take(2))
        org.junit.Assert.assertTrue(nba.rows.first().starter)
        // Each player's id and headshot, for the photo and the player card.
        assertEquals("6583", nba.rows.first().athleteId)
        org.junit.Assert.assertTrue(nba.rows.first().headshot!!.startsWith("https://"))
        // MLB: batting and pitching.
        assertEquals(listOf("Batting", "Pitching"), players("players_mlb.json").playerStats.first().tables.map { it.title })
        // MLS: the roster, starters first, with goals, assists, shots, cards, saves.
        val mls = players("players_mls.json").playerStats.first().tables.single()
        assertEquals(listOf("G", "A", "SHOT", "SOG"), mls.labels.take(4))
        org.junit.Assert.assertTrue(mls.rows.first().starter)
        org.junit.Assert.assertTrue(mls.rows.size >= 11)
    }
}
