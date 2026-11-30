package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Upsets and matchup labels (excitement has its own test). */
class GameRulesTest {
    private fun team(id: String, score: Int, home: Boolean, rank: Int? = null, record: String? = null, lines: List<Int> = emptyList()) =
        TeamScore(id, "Team $id", "Team $id", id, null, null, "$score", rank, record, home, false, false, lines.map { "$it" })

    private fun game(
        away: Int, home: Int, period: Int, clock: Double,
        state: GameState = GameState.LIVE,
        awayRank: Int? = null, homeRank: Int? = null,
        awayRecord: String? = null, homeRecord: String? = null,
        awayLines: List<Int> = emptyList(), homeLines: List<Int> = emptyList(),
        conference: Boolean = false,
    ) = Game(
        id = "g", startTime = null, state = state, statusDetail = "Q$period", away = team("A", away, false, awayRank, awayRecord, awayLines),
        home = team("H", home, true, homeRank, homeRecord, homeLines), broadcast = null, venue = null, situation = null,
        period = period, clockSeconds = clock, conferenceGame = conference,
    )

    private val nfl = League.NFL
    private val sameDivision = mapOf("A" to "AFC East", "H" to "AFC East")
    private val otherDivisions = mapOf("A" to "AFC East", "H" to "NFC West")

    @Test fun matchupLabels() {
        // Pros name the division; MLS the conference; college the conference by its short name.
        assertEquals("AFC East", GameRules.matchupLabel(game(0, 0, 1, 900.0, state = GameState.FINAL), nfl, sameDivision))
        assertNull(GameRules.matchupLabel(game(0, 0, 1, 900.0), nfl, otherDivisions))
        assertEquals("East", GameRules.matchupLabel(game(0, 0, 1, 900.0), League.MLS, mapOf("A" to "Eastern Conference", "H" to "Eastern Conference")))
        val conf = game(0, 0, 1, 900.0, conference = true)
        assertEquals("Conference", GameRules.matchupLabel(conf, League.COLLEGE_FOOTBALL, emptyMap()))
        assertEquals("B1G", GameRules.matchupLabel(conf.copy(away = conf.away.copy(conferenceId = "5")), League.COLLEGE_FOOTBALL, emptyMap()))
        assertEquals("SEC", GameRules.matchupLabel(conf.copy(home = conf.home.copy(conferenceId = "8")), League.COLLEGE_FOOTBALL, emptyMap()))
    }

    @Test fun conferenceChampionshipLabels() {
        val cfb = League.COLLEGE_FOOTBALL
        val g = game(0, 0, 0, 0.0, state = GameState.PRE, conference = true)
        assertEquals("SEC Champ", GameRules.matchupLabel(g.copy(note = "SEC Championship"), cfb, emptyMap()))
        assertEquals("Big 12 Champ", GameRules.matchupLabel(g.copy(note = "Dr Pepper Big 12 Championship"), cfb, emptyMap()))
        assertEquals("MAC Champ", GameRules.matchupLabel(g.copy(note = "Mid-American Championship"), cfb, emptyMap()))
        assertEquals("C-USA Champ", GameRules.matchupLabel(g.copy(note = "Conference USA Championship"), cfb, emptyMap()))
        assertEquals("Conference", GameRules.matchupLabel(g.copy(note = "Rivalry Week"), cfb, emptyMap()))
        assertEquals("Conference", GameRules.matchupLabel(g.copy(note = "CFP National Championship"), cfb, emptyMap()))
    }

    @Test fun upsetAlertFromLateFirstHalf() {
        // Seahawks (6-4) up 14-3 on the 49ers (9-1) with 2:00 left in the 2nd: upset alert.
        val g = game(14, 3, 2, 120.0, awayRecord = "2-8", homeRecord = "9-1")
        assertTrue(GameRules.upsetAlert(g, nfl))
        // Early in the game: too soon to call.
        assertFalse(GameRules.upsetAlert(game(7, 0, 1, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl))
        // The favorite leading: no upset.
        assertFalse(GameRules.upsetAlert(game(3, 14, 3, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl))
    }

    @Test fun finishedUpsets() {
        // The 2-8 team beat the 9-1 team: an upset. The favorite winning isn't.
        assertTrue(GameRules.upsetResult(game(24, 20, 4, 0.0, state = GameState.FINAL, awayRecord = "3-8", homeRecord = "9-2"), nfl))
        assertFalse(GameRules.upsetResult(game(20, 24, 4, 0.0, state = GameState.FINAL, awayRecord = "3-8", homeRecord = "10-1"), nfl))
        // Unranked beat #5 in college.
        assertTrue(GameRules.upsetResult(game(31, 28, 4, 0.0, state = GameState.FINAL, homeRank = 5), League.COLLEGE_FOOTBALL))
        assertFalse(GameRules.upsetAlert(game(31, 28, 4, 0.0, state = GameState.FINAL, homeRank = 5), League.COLLEGE_FOOTBALL))
        // #15 beat #9: any lower-ranked winner is an upset; #9 beating #15 isn't.
        assertTrue(GameRules.upsetResult(game(45, 10, 4, 0.0, state = GameState.FINAL, awayRank = 15, homeRank = 9), League.COLLEGE_FOOTBALL))
        assertFalse(GameRules.upsetResult(game(10, 45, 4, 0.0, state = GameState.FINAL, awayRank = 15, homeRank = 9), League.COLLEGE_FOOTBALL))
    }

    @Test fun tiedFavoriteIsUpsetAlert() {
        // 6-4 tied with 9-1 in the 3rd: upset alert. A tie early on isn't, nor a finished tie.
        assertTrue(GameRules.upsetAlert(game(17, 17, 3, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl))
        assertFalse(GameRules.upsetAlert(game(3, 3, 1, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl))
        assertFalse(GameRules.upsetResult(game(17, 17, 5, 0.0, state = GameState.FINAL, awayRecord = "2-8", homeRecord = "9-1"), nfl))
        // Unranked tied with #3 in college.
        assertTrue(GameRules.upsetAlert(game(21, 21, 3, 300.0, homeRank = 3), League.COLLEGE_FOOTBALL))
        // Evenly matched and tied: nothing.
        assertFalse(GameRules.upsetAlert(game(17, 17, 3, 300.0, awayRecord = "8-2", homeRecord = "9-1"), nfl))
    }

    @Test fun collegeUpsetRules() {
        val cfb = League.COLLEGE_FOOTBALL
        fun final(a: Int, h: Int, ar: Int?, hr: Int?) = game(a, h, 4, 0.0, state = GameState.FINAL, awayRank = ar, homeRank = hr)
        // Ranked teams need 4 spots between them: #12 over #9 isn't an upset, #13 over #9 is.
        assertFalse(GameRules.upsetResult(final(30, 20, 12, 9), cfb))
        assertTrue(GameRules.upsetResult(final(30, 20, 13, 9), cfb))
        // #1 losing is always an upset, even to #2.
        assertTrue(GameRules.upsetResult(final(30, 20, 2, 1), cfb))
        assertFalse(GameRules.upsetResult(final(20, 30, 2, 1), cfb))
        // Unranked beating anyone ranked still counts.
        assertTrue(GameRules.upsetResult(final(30, 20, null, 25), cfb))
        // Other sports keep any rank gap (none use rankings except college basketball).
        assertTrue(GameRules.upsetResult(final(30, 20, 12, 9), League.COLLEGE_BASKETBALL))
    }

    @Test fun collegeUpsetColors() {
        val cfb = League.COLLEGE_FOOTBALL
        // Unranked vs #5 in the 3rd: orange from a tie to the underdog up 6, red at 7 or more, nothing
        // while the favorite leads.
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(game(21, 21, 3, 300.0, homeRank = 5), cfb))
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(game(24, 21, 3, 300.0, homeRank = 5), cfb))
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(game(27, 21, 3, 300.0, homeRank = 5), cfb))
        assertEquals(UpsetLevel.ON, GameRules.upsetLevel(game(28, 21, 3, 300.0, homeRank = 5), cfb))
        assertNull(GameRules.upsetLevel(game(18, 21, 3, 300.0, homeRank = 5), cfb))
        // Finished: red.
        assertEquals(UpsetLevel.DONE, GameRules.upsetLevel(game(24, 21, 4, 0.0, state = GameState.FINAL, homeRank = 5), cfb))
        // Before kickoff: green when the sportsbook favors the lower-ranked team, nothing otherwise.
        val pre = game(0, 0, 1, 900.0, state = GameState.PRE, awayRank = 20, homeRank = 8)
        assertEquals(UpsetLevel.PREGAME, GameRules.upsetLevel(pre.copy(oddsFavoriteId = "A"), cfb))
        assertNull(GameRules.upsetLevel(pre.copy(oddsFavoriteId = "H"), cfb))
        assertNull(GameRules.upsetLevel(pre, cfb))
        // NFL: a tie is orange (records .700 apart).
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(game(17, 17, 3, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl))
    }

    @Test fun nflUpsetsNeedRecordsHalfAGameApart() {
        // Raiders 4-7 at Browns 6-4 (.236 apart): no upset tags, even with Cleveland favored on the odds.
        assertNull(GameRules.upsetLevel(game(17, 10, 3, 427.0, awayRecord = "4-7", homeRecord = "6-4").copy(oddsFavoriteId = "H"), nfl))
        // 2-9 at 9-2 (.636 apart), the 9-2 team favored: orange tied, red once the 2-9 team leads.
        val tied = game(10, 10, 3, 427.0, awayRecord = "2-9", homeRecord = "9-2")
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(tied.copy(oddsFavoriteId = "H"), nfl))
        assertEquals(UpsetLevel.ON, GameRules.upsetLevel(game(17, 10, 3, 427.0, awayRecord = "2-9", homeRecord = "9-2").copy(oddsFavoriteId = "H"), nfl))
        // No odds: the better record is the favorite.
        assertEquals(UpsetLevel.CLOSE, GameRules.upsetLevel(tied, nfl))
        // The odds favor the 2-9 team: then it's the favorite, and the 9-2 team leading is the upset.
        assertEquals(UpsetLevel.ON, GameRules.upsetLevel(game(10, 17, 3, 427.0, awayRecord = "2-9", homeRecord = "9-2").copy(oddsFavoriteId = "A"), nfl))
        // Finished: the favorite lost.
        assertEquals(UpsetLevel.DONE, GameRules.upsetLevel(game(20, 17, 4, 0.0, state = GameState.FINAL, awayRecord = "2-9", homeRecord = "9-2").copy(oddsFavoriteId = "H"), nfl))
    }
}
