package com.scorecheck.app.data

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
        // End of the 3rd: 31 for the trailing team is a 41-point pace (Tense), 35 a 47 pace (Racing).
        assertEquals(TENSE, ex(game(35, 31, 3, 0.0)).level)
        assertEquals(RACING, ex(game(38, 35, 3, 0.0)).level)
        assertEquals(NAIL_BITER, ex(game(42, 41, 3, 0.0)).level)
        // 49-20 is a lot of points but a blowout: resting.
        assertEquals(RESTING, ex(game(49, 20, 3, 0.0)).level)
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
        // A conference game between ordinary teams counts as weighted too.
        val conf = game(7, 7, 1, 150.0).copy(conferenceGame = true)
        assertEquals(TENSE, ex(conf).level)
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
        assertTrue("Shootout" in plain.reasons && "High-scoring and close" !in plain.reasons)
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
        val tl = (1..9).map { i -> if (i % 2 == 1) (i * 8 to i * 8 - 2) else (i * 8 - 2 to i * 8) } + (80 to 76)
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

    @Test fun upsetsAreAlwaysExciting() {
        // Unranked Iowa up 17-7 on #4 Ohio State early in the 4th (red: up 7 or more): Racing.
        val red = ex(game(17, 7, 4, 750.0, homeRank = 4), listOf(3 to 0, 3 to 7, 10 to 7, 17 to 7))
        assertEquals(RACING, red.level)
        assertTrue(red.reasons.contains("Upset brewing"))
        // Iowa up 3 in the 3rd (orange): Tense.
        assertEquals(TENSE, ex(game(10, 7, 3, 600.0, homeRank = 4)).level)
        // Iowa up 7 or less with 8 minutes or less left: Nail-biter (orange or red). Up 6 with 10 left: Tense.
        assertEquals(NAIL_BITER, ex(game(13, 7, 4, 420.0, homeRank = 4)).level)
        assertEquals(NAIL_BITER, ex(game(14, 7, 4, 420.0, homeRank = 4)).level)
        assertEquals(TENSE, ex(game(13, 7, 4, 600.0, homeRank = 4)).level)
        // Up 10 with 7 left: within 10 in the last 8 minutes, Nail-biter too; up 14 late: Racing.
        assertEquals(NAIL_BITER, ex(game(17, 7, 4, 420.0, homeRank = 4)).level)
        assertEquals(RACING, ex(game(21, 7, 4, 420.0, homeRank = 4)).level)
        // Even an underdog blowout stays exciting.
        assertEquals(RACING, ex(game(31, 7, 4, 600.0, homeRank = 4)).level)
    }

    @Test fun situationFitsOnOneLine() {
        val fits = { max: Int -> { s: String -> s.length <= max } }
        assertEquals("3rd & 2 at IOWA 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(20)))
        assertEquals("3rd & 2 at IO 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(16)))
        assertEquals("3rd&2 IO 34", com.scorecheck.app.ui.components.fitSituation("3rd & 2 at IOWA 34", fits(12)))
    }
}
