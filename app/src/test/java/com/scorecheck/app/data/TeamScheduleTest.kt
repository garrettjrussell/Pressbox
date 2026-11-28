package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Ohio State's 2026 schedule from ESPN's teams/194/schedule feed (game 12 in progress). */
class TeamScheduleTest {
    private val s = TeamScheduleParser.parse("194", javaClass.classLoader!!.getResource("team_schedule.json")!!.readText())!!

    @Test fun parsesResultsAndRecord() {
        assertEquals("Ohio State Buckeyes", s.teamName)
        assertEquals("7-4", s.record)
        assertEquals(12, s.games.size)
        val opener = s.games.first()
        assertEquals("BALL", opener.opponentAbbr)
        assertEquals(true, opener.isHome)
        assertEquals(true, opener.won)
        assertEquals("56", opener.teamScore)
        assertEquals("3", opener.opponentScore)
        assertNull(opener.opponentRank)                 // ESPN's 99 = unranked
        val texas = s.games[1]
        assertEquals(false, texas.won)
        assertEquals(false, texas.isHome)
        assertEquals(4, texas.opponentRank)
    }

    @Test fun opensOnTheGameInProgress() {
        assertEquals(GameState.LIVE, s.games[s.focusIndex].state)
        assertEquals("MICH", s.games[s.focusIndex].opponentAbbr)
    }
}
