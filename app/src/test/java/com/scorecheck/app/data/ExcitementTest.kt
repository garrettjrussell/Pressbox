package com.scorecheck.app.data

import com.scorecheck.app.data.ExciteLevel.COMEBACK
import com.scorecheck.app.data.ExciteLevel.NAIL_BITER
import com.scorecheck.app.data.ExciteLevel.RACING
import com.scorecheck.app.data.ExciteLevel.RESTING
import com.scorecheck.app.data.ExciteLevel.TENSE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The excitement heartbeat: seesaws, shootouts, defensive battles, comebacks, overtime, close finishes. */
class ExcitementTest {
    private fun team(id: String, score: Int, home: Boolean, rank: Int? = null, record: String? = null, lines: List<Int> = emptyList()) =
        TeamScore(id, "Team $id", "Team $id", id, null, null, "$score", rank, record, home, false, false, lines.map { "$it" })

    /** College football by default; [clock] is seconds left in the quarter. */
    private fun game(
        away: Int, home: Int, period: Int, clock: Double,
        state: GameState = GameState.LIVE,
        awayRank: Int? = null, homeRank: Int? = null,
        awayLines: List<Int> = emptyList(), homeLines: List<Int> = emptyList(),
    ) = Game(
        id = "g", startTime = null, state = state, statusDetail = "Q$period", away = team("A", away, false, awayRank, null, awayLines),
        home = team("H", home, true, homeRank, null, homeLines), broadcast = null, venue = null, situation = null,
        period = period, clockSeconds = clock,
    )

    private val cfb = League.COLLEGE_FOOTBALL
    private fun ex(g: Game, timeline: List<Pair<Int, Int>>? = null, league: League = cfb) = GameRules.excitement(g, league, timeline)!!

    /** A timeline where the lead flips [flips] times, ending at (a, h). */
    private fun seesaw(flips: Int, a: Int, h: Int): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        var x = 0; var y = 0
        repeat(flips + 1) { i -> if (i % 2 == 0) { x += 7; if (x <= y) x = y + 7 } else { y += 7; if (y <= x) y = x + 3 }; out += x to y }
        return out + (a to h)
    }

    @Test fun onlyLiveGames() {
        assertNull(GameRules.excitement(game(0, 0, 1, 900.0, state = GameState.PRE), cfb))
        assertNull(GameRules.excitement(game(24, 21, 4, 0.0, state = GameState.FINAL), cfb))
    }

    @Test fun anOrdinaryGameRests() {
        val e = ex(game(14, 10, 2, 400.0), listOf(7 to 0, 7 to 7, 14 to 7, 14 to 10))
        assertEquals(RESTING, e.level)
        assertTrue(e.reasons.isEmpty())
    }

    @Test fun seesawNeedsLeadChangesAndACloseGame() {
        val tl3 = listOf(7 to 0, 7 to 10, 14 to 10, 14 to 17)
        assertEquals(TENSE, ex(game(14, 17, 3, 600.0), tl3).level)
        // More lead changes stay Tense: Racing is for high-scoring games.
        assertEquals(TENSE, ex(game(21, 17, 3, 600.0), tl3 + (21 to 17)).level)
        val tl6 = tl3 + listOf(21 to 17, 21 to 24, 28 to 24)
        val six = ex(game(28, 24, 4, 600.0), tl6)
        assertEquals(TENSE, six.level)
        assertEquals("Seesaw · 6 lead changes", six.reasons.first())
        // All those changes, but now a two-score game and more: rests.
        assertEquals(RESTING, ex(game(45, 24, 4, 600.0), tl6 + (45 to 24)).level)
    }

    @Test fun shootoutMeasuresTheTrailingTeam() {
        // End of the 3rd: 31 for the trailing team is a 41-point pace (Tense), 35 a 47 pace (Shootout).
        assertEquals(TENSE, ex(game(35, 31, 3, 0.0)).level)
        assertEquals(RACING, ex(game(38, 35, 3, 0.0)).level)
        // 49-20 is a lot of points but a blowout: resting.
        assertEquals(RESTING, ex(game(49, 20, 3, 0.0)).level)
        // 14-14 early in the 2nd is a fast pace, but nobody's past 30: not a shootout.
        assertEquals(RESTING, ex(game(14, 14, 2, 818.0)).level)
    }

    @Test fun defensiveBattleNeedsRankedTeamsAndASecondHalf() {
        // #18 vs #22, 10-7 midway through the 3rd: Tense; 4th: Racing; final 2 minutes within 3: Nail-biter.
        val e = ex(game(10, 7, 3, 600.0, awayRank = 18, homeRank = 22))
        assertEquals(TENSE, e.level)
        assertTrue(e.reasons.contains("Defensive battle"))
        assertEquals(TENSE, ex(game(10, 7, 4, 600.0, awayRank = 18, homeRank = 22)).level)
        assertEquals(NAIL_BITER, ex(game(10, 9, 4, 120.0, awayRank = 18, homeRank = 22)).level)
        // Same score, unranked: just a quiet game.
        assertEquals(RESTING, ex(game(10, 7, 3, 600.0)).level)
        // First half: no defensive battle yet (the ranked matchup alone keeps it Tense).
        assertTrue("Defensive battle" !in ex(game(3, 0, 2, 600.0, awayRank = 18, homeRank = 22)).reasons)
    }

    @Test fun bigMatchupsMatterFromKickoff() {
        // #9 Penn State vs #11 Notre Dame tied 7-7 in the 1st: a weighted game within one score, Tense.
        val hw = ex(game(7, 7, 1, 150.0, awayRank = 9, homeRank = 11))
        assertEquals(TENSE, hw.level)
        assertTrue(hw.reasons.contains("Heavyweight matchup"))
        // Two scores apart: nothing from the matchup.
        assertEquals(RESTING, ex(game(21, 7, 2, 600.0, awayRank = 9, homeRank = 11)).level)
        // A conference game counts as weighted when someone in it is winning...
        val conf = game(7, 7, 1, 150.0).copy(conferenceGame = true)
        assertEquals(TENSE, ex(conf.copy(away = conf.away.copy(record = "7-3"), home = conf.home.copy(record = "6-5"))).level)
        // ...not between two teams without winning records.
        assertEquals(RESTING, ex(conf).level)
        // NFL 8-3 vs 9-2, 27-21 in the 3rd: Tense; 2-9 vs 3-8 at the same score: resting.
        val nfl = Game(
            id = "n", startTime = null, state = GameState.LIVE, statusDetail = "Q3",
            away = team("A", 27, false, record = "8-3"), home = team("H", 21, true, record = "9-2"),
            broadcast = null, venue = null, situation = null, period = 3, clockSeconds = 400.0,
        )
        assertEquals(TENSE, GameRules.excitement(nfl, League.NFL)!!.level)
        val bad = nfl.copy(away = team("A", 27, false, record = "2-9"), home = team("H", 21, true, record = "3-8"))
        assertEquals(RESTING, GameRules.excitement(bad, League.NFL)!!.level)
    }

    @Test fun weightedHighScoringCloseGamesRace() {
        // #9 vs #11, 31-28 in the 3rd: a team over 30 and within one score, Racing.
        val e = ex(game(31, 28, 3, 600.0, awayRank = 9, homeRank = 11))
        assertEquals(RACING, e.level)
        assertTrue(e.reasons.contains("High-scoring and close"))
        // Still close in the 4th: Nail-biter.
        assertEquals(NAIL_BITER, ex(game(34, 31, 4, 600.0, awayRank = 9, homeRank = 11)).level)
        // The margin widens past a score: back to normal.
        assertEquals(RESTING, ex(game(38, 28, 3, 600.0, awayRank = 9, homeRank = 11)).level)
        // Unweighted, the same score is still Racing through the shootout rule (a 48-point pace).
        val plain = ex(game(31, 28, 3, 600.0))
        assertTrue("Scoring pace" in plain.reasons && "High-scoring and close" !in plain.reasons)
    }

    @Test fun comebacks() {
        val tl = listOf(0 to 7, 0 to 14, 0 to 17, 7 to 17, 14 to 17, 21 to 17, 24 to 21)
        val e = ex(game(24, 21, 4, 600.0), tl)
        assertEquals(TENSE, e.level)
        assertTrue(e.reasons.contains("Comeback from 17 down"))
    }

    @Test fun overtimeIsMaxPulse() {
        val e = ex(game(31, 31, 5, 0.0))
        assertEquals(NAIL_BITER, e.level)
        assertEquals("Overtime", e.reasons.first())
    }

    @Test fun excitingGamesWithin10InTheLast8MinutesAreNailBiters() {
        // A plain 3-point game with 3:00 left (nothing else going on) stays a flatline.
        assertEquals(RESTING, ex(game(20, 17, 4, 180.0), listOf(7 to 0, 14 to 0, 14 to 7, 20 to 7, 20 to 17)).level)
        // A Tense seesaw up 4 with 7:00 left: Nail-biter. With 9:00 left: still Tense.
        val tl = listOf(7 to 0, 7 to 10, 14 to 10, 14 to 17, 21 to 17)
        val e = ex(game(21, 17, 4, 420.0), tl)
        assertEquals(NAIL_BITER, e.level)
        assertTrue(e.reasons.contains("Close finish"))
        assertEquals(TENSE, ex(game(21, 17, 4, 540.0), tl).level)
        // Up 11 with 7:00 left: not close enough (and past one score, the seesaw rests too).
        assertTrue(ex(game(28, 17, 4, 420.0), tl + (28 to 17)).level < NAIL_BITER)
    }

    @Test fun lineScoreStandsInUntilTheFeedLoads() {
        // Quarter by quarter: away, home, away leads → 2 changes, then 3 in the 4th from the live score.
        val g = game(24, 27, 4, 600.0, awayLines = listOf(7, 0, 14), homeLines = listOf(0, 10, 3))
        assertEquals(TENSE, ex(g).level)
    }

    @Test fun eachSportHasItsOwnNumbers() {
        // NBA: 9 lead changes within 6 is Tense; in football that many would be a Nail-biter.
        val nba = Game(
            id = "n", startTime = null, state = GameState.LIVE, statusDetail = "Q3", away = team("A", 80, false), home = team("H", 76, true),
            broadcast = null, venue = null, situation = null, period = 3, clockSeconds = 400.0,
        )
        // The lead flips nine times (away, home, away, ...), ending with the away team up 80-76.
        val tl = (1..9).map { i -> if (i % 2 == 1) (i * 8 - 2 to i * 8) else (i * 8 to i * 8 - 2) } + (80 to 76)
        assertEquals(TENSE, GameRules.excitement(nba, League.NBA, tl)!!.level)
    }

    @Test fun tyingTheGameCountsAsALeadChange() {
        // Raiders at Browns: CLE 3-0, 3-3, CLE 10-3, 10-10, CLE 13-10. Cleveland never trailed, but
        // the Raiders tied it twice: 2 lead changes (a tie counts at once; retaking adds nothing).
        val tl = listOf(0 to 3, 3 to 3, 3 to 10, 10 to 10, 10 to 13)
        assertEquals(2, GameRules.rules(League.NFL).leadChanges(tl))
        // Tied again at 13 makes 3 (a Tense seesaw), and the Browns going back ahead keeps it at 3.
        assertEquals(3, GameRules.rules(League.NFL).leadChanges(tl + (13 to 13)))
        val e = ex(game(13, 16, 4, 800.0), tl + listOf(13 to 13, 13 to 16), League.NFL)
        assertEquals(TENSE, e.level)
        assertEquals("Seesaw · 3 lead changes", e.reasons.first())
        // A straight flip still counts once, not twice.
        assertEquals(1, GameRules.rules(League.NFL).leadChanges(listOf(7 to 0, 7 to 10)))
    }

    @Test fun tiedInTheFourthIsAtLeastTense() {
        // Tied at the start of the 4th, nothing else going on: Tense.
        val e = ex(game(10, 10, 4, 900.0), listOf(3 to 0, 3 to 10, 10 to 10))
        assertEquals(TENSE, e.level)
        assertTrue(e.reasons.contains("Tied late"))
        // Tied in the 3rd: not yet.
        assertEquals(RESTING, ex(game(10, 10, 3, 300.0), listOf(3 to 0, 3 to 10, 10 to 10)).level)
        // Tied in the last 8 minutes: a Nail-biter.
        assertEquals(NAIL_BITER, ex(game(10, 10, 4, 200.0), listOf(3 to 0, 3 to 10, 10 to 10)).level)
    }

    @Test fun oneScoreInTheFinalTwoMinutesIsANailBiter() {
        // Raiders 16, Browns 13 with 1:31 left, no upset tag: a Nail-biter.
        val tl = listOf(0 to 3, 3 to 3, 3 to 10, 10 to 10, 10 to 13, 13 to 13, 16 to 13)
        val e = ex(game(16, 13, 4, 91.0), tl, League.NFL)
        assertEquals(NAIL_BITER, e.level)
        assertTrue(e.reasons.contains("Close finish"))
        // Two scores apart with 1:31 left: not a Nail-biter.
        assertTrue(ex(game(23, 13, 4, 91.0), null, League.NFL).level < NAIL_BITER)
    }

    @Test fun upsetsDontMoveTheHeartbeatButTopTeamsDo() {
        // Iowa is 7-4 throughout.
        fun exIowa(g: Game, tl: List<Pair<Int, Int>>? = null) = ex(g.copy(away = g.away.copy(record = "7-4")), tl)
        // Unranked Iowa up 17-7 on #4 Ohio State early in the 4th: two scores apart, nothing exciting
        // (the Upset tag says the rest).
        val e = exIowa(game(17, 7, 4, 750.0, homeRank = 4), listOf(3 to 0, 3 to 7, 10 to 7, 17 to 7))
        assertEquals(RESTING, e.level)
        // 10-7 in the 3rd with #4 playing: a close game with a top team, Tense.
        val close = exIowa(game(10, 7, 3, 600.0, homeRank = 4))
        assertEquals(TENSE, close.level)
        assertTrue(close.reasons.contains("Top team in a close game"))
        assertTrue(close.reasons.none { it.startsWith("Upset") })
        // Within 10 with 7 minutes left: Nail-biter; with 10 left: Tense.
        assertEquals(NAIL_BITER, exIowa(game(13, 7, 4, 420.0, homeRank = 4)).level)
        assertEquals(TENSE, exIowa(game(13, 7, 4, 600.0, homeRank = 4)).level)
        // An underdog blowout: resting.
        assertEquals(RESTING, exIowa(game(31, 7, 4, 600.0, homeRank = 4)).level)
    }

    @Test fun situationFitsOnOneLine() {
        val fits = { max: Int -> { s: String -> s.length <= max } }
        assertEquals("3rd & 2 at IOWA 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(20)))
        assertEquals("3rd & 2 at IO 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(16)))
        assertEquals("3rd&2 IO 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(12)))
    }

    @Test fun comebacksInWeightedGames() {
        // #16 Tennessee down 0-21 to #22 Ole Miss, back to 21-21 in the 3rd: Comeback.
        val tl = listOf(0 to 7, 0 to 14, 0 to 21, 7 to 21, 14 to 21, 21 to 21)
        val e = ex(game(21, 21, 3, 600.0, awayRank = 16, homeRank = 22), tl)
        assertEquals(COMEBACK, e.level)
        assertTrue(e.reasons.contains("Comeback from 21 down"))
        // Under way: down 17, now within 3 (17-20): Comeback too.
        val rally = listOf(0 to 7, 0 to 17, 7 to 17, 14 to 17, 17 to 17, 17 to 20)
        assertEquals(COMEBACK, ex(game(17, 20, 3, 600.0, awayRank = 16, homeRank = 22), listOf(0 to 7, 0 to 17, 7 to 17, 14 to 17, 17 to 20)).level)
        // Same comeback, unweighted (unranked, non-conference, no records): just Tense.
        assertEquals(TENSE, ex(game(21, 21, 3, 600.0), tl).level)
        // Wins over Shootout: back from 21 down to 35-35 in a ranked game.
        val big = listOf(0 to 7, 0 to 14, 0 to 21, 7 to 21, 14 to 21, 21 to 21, 21 to 28, 28 to 28, 28 to 35, 35 to 35)
        assertEquals(COMEBACK, ex(game(35, 35, 3, 300.0, awayRank = 16, homeRank = 22), big).level)
        // In the last 8 minutes within 8: Nail-biter takes over.
        assertEquals(NAIL_BITER, ex(game(21, 21, 4, 400.0, awayRank = 16, homeRank = 22), tl).level)
        // Pulls away past one score: back to normal.
        assertTrue(ex(game(31, 21, 3, 300.0, awayRank = 16, homeRank = 22), tl + (31 to 21)).level < COMEBACK)
    }

    @Test fun lateNailBiterNeedsWithin8() {
        // A Tense seesaw up 8 with 7:00 left: Nail-biter; up 9 (a 10-point rule no longer): not.
        val tl = listOf(7 to 0, 7 to 10, 14 to 10, 14 to 17, 25 to 17)
        assertEquals(NAIL_BITER, ex(game(25, 17, 4, 420.0, awayRank = 16, homeRank = 22), tl).level)
        assertTrue(ex(game(26, 17, 4, 420.0, awayRank = 16, homeRank = 22), tl + (26 to 17)).level < NAIL_BITER)
    }

    @Test fun badMatchupsRateVeryLow() {
        // Panthers 5-5 at Buccaneers 3-7, an NFC South game: a bad matchup (both .500 or worse).
        val div = mapOf("A" to "NFC South", "H" to "NFC South")
        fun nfl(a: Int, h: Int, period: Int, clock: Double) = Game(
            id = "n", startTime = null, state = GameState.LIVE, statusDetail = "Q$period",
            away = team("A", a, false, record = "5-5"), home = team("H", h, true, record = "3-7"),
            broadcast = null, venue = null, situation = null, period = period, clockSeconds = clock,
        )
        // Tied in the 2nd, a seesaw, a shootout pace, tied in the 4th: all flat.
        assertEquals(RESTING, GameRules.excitement(nfl(14, 14, 2, 300.0), League.NFL, null, div)!!.level)
        assertEquals(RESTING, GameRules.excitement(nfl(31, 28, 3, 300.0), League.NFL, listOf(7 to 0, 7 to 10, 14 to 10, 14 to 17, 21 to 17, 21 to 28, 31 to 28), div)!!.level)
        assertEquals(RESTING, GameRules.excitement(nfl(17, 17, 4, 600.0), League.NFL, null, div)!!.level)
        // One score in the last 2 minutes, or overtime: Tense, no more.
        assertEquals(TENSE, GameRules.excitement(nfl(20, 17, 4, 90.0), League.NFL, null, div)!!.level)
        assertEquals(TENSE, GameRules.excitement(nfl(20, 20, 5, 600.0), League.NFL, null, div)!!.level)
    }

    @Test fun divisionRaceCountsWhateverTheRecords() {
        // Panthers 5-5 lead the NFC South: their division game with the 3-7 Bucs matters.
        val div = mapOf("A" to "NFC South", "H" to "NFC South")
        val g = Game(
            id = "n", startTime = null, state = GameState.LIVE, statusDetail = "Q2",
            away = team("A", 14, false, record = "5-5"), home = team("H", 14, true, record = "3-7"),
            broadcast = null, venue = null, situation = null, period = 2, clockSeconds = 300.0,
        )
        val e = GameRules.excitement(g, League.NFL, null, div, race = setOf("A"))!!
        assertEquals(TENSE, e.level)
        assertTrue(e.reasons.contains("Division race"))
        // Without the race, it's a bad matchup: flat.
        assertEquals(RESTING, GameRules.excitement(g, League.NFL, null, div)!!.level)
    }

    @Test fun mismatchesArentWeighted() {
        // Cowboys 3-8 vs Eagles 9-2, an NFC East game, 0-7 in the 1st: a mismatch, so nothing.
        val div = mapOf("A" to "NFC East", "H" to "NFC East")
        fun nfl(a: Int, h: Int, ar: String, hr: String, period: Int = 1, clock: Double = 400.0) = Game(
            id = "n", startTime = null, state = GameState.LIVE, statusDetail = "Q$period",
            away = team("A", a, false, record = ar), home = team("H", h, true, record = hr),
            broadcast = null, venue = null, situation = null, period = period, clockSeconds = clock,
        )
        assertEquals(RESTING, GameRules.excitement(nfl(0, 7, "3-8", "9-2"), League.NFL, null, div)!!.level)
        // Raiders 2-9 vs Browns 9-2, 0-0: nothing either.
        assertEquals(RESTING, GameRules.excitement(nfl(0, 0, "2-9", "9-2"), League.NFL)!!.level)
        // A 6-5 team vs the 9-2 Eagles in the division, within a score: Tense.
        assertEquals(TENSE, GameRules.excitement(nfl(0, 7, "6-5", "9-2"), League.NFL, null, div)!!.level)
        // Unranked 7-4 Iowa vs #4: still counts (a top team against a respectable one).
        val iowa = game(10, 7, 3, 600.0, homeRank = 4).let { it.copy(away = it.away.copy(record = "7-4")) }
        assertEquals(TENSE, ex(iowa).level)
    }
}
