package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreboardParserTest {
    private val board = ScoreboardParser.parse(
        javaClass.classLoader!!.getResource("scoreboard.json")!!.readText()
    )

    @Test fun parsesCalendarAndCurrentWeek() {
        assertEquals(3, board.weeks.size)
        assertEquals("Week 14", board.currentWeek?.label)
        assertEquals(3, board.weeks.last().seasonType)
        assertEquals(2026, board.season)
    }

    @Test fun parsesLiveGame() {
        val g = board.games.first { it.id == "401" }
        assertEquals(GameState.LIVE, g.state)
        assertEquals("Ohio State", g.home.shortName)
        assertEquals("21", g.home.score)
        assertEquals(2, g.home.rank)
        assertNull("rank 99 means unranked", g.away.rank)
        assertEquals("11-0", g.home.record)
        assertTrue(g.home.hasPossession)
        assertFalse(g.away.hasPossession)
        assertEquals("2nd & 7 at MICH 35", g.situation)
        assertEquals("FOX", g.broadcast)
        assertTrue(g.isRankedMatchup)
        assertEquals(listOf("7", "14", "0"), g.home.lineScores)
    }

    @Test fun parsesFinalAndPregame() {
        val final = board.games.first { it.id == "402" }
        assertEquals(GameState.FINAL, final.state)
        assertTrue(final.away.isWinner)
        assertEquals("Final/OT", final.statusDetail)

        assertEquals("full name falls back to the short name", "Away St", final.away.name)

        val pre = board.games.first { it.id == "403" }
        assertEquals(GameState.PRE, pre.state)
        assertNull("no score before kickoff", pre.home.score)
        assertFalse(pre.isRankedMatchup)
    }

    @Test fun toleratesGarbage() {
        assertTrue(ScoreboardParser.parse("{}").games.isEmpty())
        assertTrue(ScoreboardParser.parse("""{"events":[{"id":"1"}]}""").games.isEmpty())
    }

    @Test fun liveFootballFieldPosition() {
        val live = ScoreboardParser.parse(javaClass.classLoader!!.getResource("scoreboard.json")!!.readText()).games.first { it.state == GameState.LIVE }
        val f = live.field!!
        assertEquals(65, f.yardLine)                       // MICH 35 = 65 yards from Ohio State's (home) goal
        assertEquals(35, f.ballFromLeft)                   // Michigan's (away) end zone is on the left
        assertEquals(28, f.firstDownFromLeft(homeHasBall = true))   // OSU drives left: 7 yards to go
        assertEquals(75, f.driveStartFromLeft)             // drive began at the OSU 25
        assertEquals("2nd & 7", f.downText)
        assertEquals("194", f.possessionId)
        assertEquals("ffcb05", live.away.alternateColor)
    }
}
