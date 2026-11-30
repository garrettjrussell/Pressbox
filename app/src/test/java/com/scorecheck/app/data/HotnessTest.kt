package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hot-game rating: close + late wins, rivalries and swings add, blowouts and early games don't. */
class HotnessTest {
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

    @Test fun onlyLiveGamesRate() {
        assertNull(Hotness.of(game(0, 0, 1, 900.0, state = GameState.PRE), nfl))
        assertNull(Hotness.of(game(24, 21, 4, 0.0, state = GameState.FINAL), nfl))
    }

    @Test fun aTieInTheLastMinutesIsHotOnItsOwn() {
        val h = Hotness.of(game(21, 21, 4, 90.0), nfl, otherDivisions)!!
        assertTrue("score ${h.score}", h.isHot(HotSensitivity.NORMAL))
        assertEquals("Tied late", h.reasons.first())
    }

    @Test fun earlyGamesAndBlowoutsStayCold() {
        assertTrue(Hotness.of(game(7, 7, 1, 600.0), nfl)!!.score < 30)
        assertFalse(Hotness.of(game(3, 31, 4, 120.0), nfl, sameDivision)!!.isHot(HotSensitivity.MORE))
    }

    @Test fun divisionGamesOutrankOtherwiseEqualGames() {
        val rivals = Hotness.of(game(17, 20, 4, 300.0), nfl, sameDivision)!!
        val strangers = Hotness.of(game(17, 20, 4, 300.0), nfl, otherDivisions)!!
        assertTrue("${rivals.score} > ${strangers.score}", rivals.score > strangers.score)
        assertTrue(rivals.reasons.contains("Division rivals"))
        // A field goal game late in the 4th is hot either way, but only rivals clear the "Fewer" bar.
        assertTrue(rivals.isHot(HotSensitivity.NORMAL) && strangers.isHot(HotSensitivity.NORMAL))
        assertTrue(rivals.isHot(HotSensitivity.FEWER))
        assertFalse(strangers.isHot(HotSensitivity.FEWER))
    }

    @Test fun leadChangesCountPeriodByPeriod() {
        // A leads after Q1, H after Q2, A after Q3, H in Q4: three changes.
        val g = game(24, 27, 4, 400.0, awayLines = listOf(7, 0, 14, 3), homeLines = listOf(0, 10, 7, 10))
        assertEquals(3, Hotness.leadChanges(g))
        assertTrue(Hotness.of(g, nfl)!!.reasons.contains("3 lead changes"))
    }

    @Test fun overtimeIsAlwaysHot() {
        val h = Hotness.of(game(24, 24, 5, 400.0), nfl)!!
        assertTrue(h.isHot(HotSensitivity.FEWER))
        assertTrue(h.reasons.contains("Overtime"))
        assertTrue(Hotness.of(game(4, 4, 10, 0.0).copy(), League.MLB)!!.reasons.contains("Extra innings"))
    }

    @Test fun collegeConferenceRankingsAndUpsets() {
        val cfb = League.COLLEGE_FOOTBALL
        // Unranked team leading the #3 team late in a conference game.
        val h = Hotness.of(game(27, 24, 4, 200.0, homeRank = 3, conference = true), cfb)!!
        assertTrue(h.reasons.containsAll(listOf("Upset alert", "Conference game")))
        assertEquals("Upset alert", h.reasons.first { it == "Upset alert" || it == "Conference game" })
        val top10 = Hotness.of(game(14, 17, 3, 300.0, awayRank = 4, homeRank = 7), cfb)!!
        assertTrue(top10.reasons.contains("Top-10 matchup"))
    }

    @Test fun proUpsetsUseRecords() {
        val h = Hotness.of(game(20, 17, 4, 300.0, awayRecord = "2-8", homeRecord = "9-1"), nfl)!!
        assertTrue(h.reasons.contains("Upset alert"))
    }

    @Test fun favoritesBoostOnlyWhenAsked() {
        val g = game(17, 20, 4, 300.0)
        val with = Hotness.of(g, nfl, favoriteIds = setOf("H"))!!
        val without = Hotness.of(g, nfl, favoriteIds = setOf("H"), boostFavorites = false)!!
        assertTrue(with.score > without.score)
        assertTrue(with.reasons.contains("Your team"))
    }

    @Test fun eachSportHasItsOwnScale() {
        // A 2-point basketball game and a 1-run baseball game, both late, are close; so is a 1-0 soccer game.
        assertTrue(Hotness.of(game(98, 100, 4, 60.0), League.NBA)!!.isHot(HotSensitivity.NORMAL))
        assertTrue(Hotness.of(game(3, 4, 9, 0.0), League.MLB)!!.isHot(HotSensitivity.NORMAL))
        assertTrue(Hotness.of(game(1, 0, 2, 5100.0), League.MLS)!!.isHot(HotSensitivity.NORMAL))
        assertFalse(Hotness.of(game(80, 100, 4, 60.0), League.NBA)!!.isHot(HotSensitivity.MORE))
    }

    @Test fun matchupLabels() {
        assertEquals("Divisional", Hotness.matchupLabel(game(0, 0, 1, 900.0, state = GameState.FINAL), nfl, sameDivision))
        assertNull(Hotness.matchupLabel(game(0, 0, 1, 900.0), nfl, otherDivisions))
        assertEquals("Conference", Hotness.matchupLabel(game(0, 0, 1, 900.0, conference = true), League.COLLEGE_FOOTBALL, emptyMap()))
        assertEquals("Conference", Hotness.matchupLabel(game(0, 0, 1, 900.0), League.MLS, mapOf("A" to "East", "H" to "East")))
    }

    @Test fun upcomingGamesAreNeverHot() {
        // Even a top-10 title game: Hot is only for live games.
        val pre = game(0, 0, 0, 0.0, state = GameState.PRE, awayRank = 1, homeRank = 3, awayRecord = "11-1", homeRecord = "10-2")
        assertNull(Hotness.of(pre, League.COLLEGE_FOOTBALL))
    }

    @Test fun conferenceChampionshipLabels() {
        val cfb = League.COLLEGE_FOOTBALL
        val g = game(0, 0, 0, 0.0, state = GameState.PRE, conference = true)
        assertEquals("SEC Champ", Hotness.matchupLabel(g.copy(note = "SEC Championship"), cfb, emptyMap()))
        assertEquals("Big 12 Champ", Hotness.matchupLabel(g.copy(note = "Dr Pepper Big 12 Championship"), cfb, emptyMap()))
        assertEquals("MAC Champ", Hotness.matchupLabel(g.copy(note = "Mid-American Championship"), cfb, emptyMap()))
        assertEquals("C-USA Champ", Hotness.matchupLabel(g.copy(note = "Conference USA Championship"), cfb, emptyMap()))
        assertEquals("Conference", Hotness.matchupLabel(g.copy(note = "Rivalry Week"), cfb, emptyMap()))
        assertEquals("Conference", Hotness.matchupLabel(g.copy(note = "CFP National Championship"), cfb, emptyMap()))
    }

    @Test fun upsetAlertFromLateFirstHalf() {
        // Seahawks (6-4) up 14-3 on the 49ers (9-1) with 2:00 left in the 2nd: upset alert, so hot.
        val g = game(14, 3, 2, 120.0, awayRecord = "6-4", homeRecord = "9-1")
        assertTrue(Hotness.upsetAlert(g, nfl))
        val h = Hotness.of(g, nfl, sameDivision)!!
        assertTrue(h.reasons.contains("Upset alert"))
        assertTrue("${h.score}", h.isHot(HotSensitivity.NORMAL))
        // Early in the game: too soon to call.
        assertFalse(Hotness.upsetAlert(game(7, 0, 1, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
        // The favorite leading: no upset.
        assertFalse(Hotness.upsetAlert(game(3, 14, 3, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
    }

    @Test fun finishedUpsets() {
        // The 2-8 team beat the 9-1 team: an upset. The favorite winning isn't.
        assertTrue(Hotness.upsetResult(game(24, 20, 4, 0.0, state = GameState.FINAL, awayRecord = "3-8", homeRecord = "9-2"), nfl))
        assertFalse(Hotness.upsetResult(game(20, 24, 4, 0.0, state = GameState.FINAL, awayRecord = "3-8", homeRecord = "10-1"), nfl))
        // Unranked beat #5 in college.
        assertTrue(Hotness.upsetResult(game(31, 28, 4, 0.0, state = GameState.FINAL, homeRank = 5), League.COLLEGE_FOOTBALL))
        assertFalse(Hotness.upsetAlert(game(31, 28, 4, 0.0, state = GameState.FINAL, homeRank = 5), League.COLLEGE_FOOTBALL))
        // #15 beat #9: any lower-ranked winner is an upset; #9 beating #15 isn't.
        assertTrue(Hotness.upsetResult(game(45, 10, 4, 0.0, state = GameState.FINAL, awayRank = 15, homeRank = 9), League.COLLEGE_FOOTBALL))
        assertFalse(Hotness.upsetResult(game(10, 45, 4, 0.0, state = GameState.FINAL, awayRank = 15, homeRank = 9), League.COLLEGE_FOOTBALL))
    }

    @Test fun twoLosingTeamsRateLow() {
        // Tied late, same game: two winning teams are hot, two losing teams aren't.
        val good = Hotness.of(game(17, 17, 4, 120.0, awayRecord = "7-4", homeRecord = "8-3"), nfl)!!
        val bad = Hotness.of(game(17, 17, 4, 120.0, awayRecord = "3-8", homeRecord = "4-7"), nfl)!!
        assertTrue(good.isHot(HotSensitivity.NORMAL))
        assertFalse(bad.isHot(HotSensitivity.NORMAL))
        assertTrue(bad.score < good.score * 0.7)
        // One losing team isn't enough to cool it (close records, so no upset alert either).
        assertEquals(good.score, Hotness.of(game(17, 17, 4, 120.0, awayRecord = "5-6", homeRecord = "6-5"), nfl)!!.score)
    }

    @Test fun upsetAlertIsAlwaysHot() {
        // Underdog up 14-3 before half: upset alert, so hot even at Fewer.
        val g = game(14, 3, 2, 120.0, awayRecord = "6-4", homeRecord = "9-1")
        assertTrue(Hotness.upsetAlert(g, nfl))
        assertTrue(Hotness.of(g, nfl)!!.isHot(HotSensitivity.FEWER))
        // The favorite retakes the lead: no longer automatically hot.
        val back = game(14, 24, 3, 600.0, awayRecord = "6-4", homeRecord = "9-1")
        assertFalse(Hotness.upsetAlert(back, nfl))
        assertFalse(Hotness.of(back, nfl)!!.isHot(HotSensitivity.NORMAL))
    }

    @Test fun tiedFavoriteIsUpsetAlert() {
        // 6-4 tied with 9-1 in the 3rd: upset alert. A tie early on isn't, nor a finished tie.
        assertTrue(Hotness.upsetAlert(game(17, 17, 3, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
        assertFalse(Hotness.upsetAlert(game(3, 3, 1, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
        assertFalse(Hotness.upsetResult(game(17, 17, 5, 0.0, state = GameState.FINAL, awayRecord = "6-4", homeRecord = "9-1"), nfl))
        // Unranked tied with #3 in college.
        assertTrue(Hotness.upsetAlert(game(21, 21, 3, 300.0, homeRank = 3), League.COLLEGE_FOOTBALL))
        // Evenly matched and tied: nothing.
        assertFalse(Hotness.upsetAlert(game(17, 17, 3, 300.0, awayRecord = "8-2", homeRecord = "9-1"), nfl))
    }

    @Test fun collegeUpsetRules() {
        val cfb = League.COLLEGE_FOOTBALL
        fun final(a: Int, h: Int, ar: Int?, hr: Int?) = game(a, h, 4, 0.0, state = GameState.FINAL, awayRank = ar, homeRank = hr)
        // Ranked teams need 4 spots between them: #12 over #9 isn't an upset, #13 over #9 is.
        assertFalse(Hotness.upsetResult(final(30, 20, 12, 9), cfb))
        assertTrue(Hotness.upsetResult(final(30, 20, 13, 9), cfb))
        // #1 losing is always an upset, even to #2.
        assertTrue(Hotness.upsetResult(final(30, 20, 2, 1), cfb))
        assertFalse(Hotness.upsetResult(final(20, 30, 2, 1), cfb))
        // Unranked beating anyone ranked still counts.
        assertTrue(Hotness.upsetResult(final(30, 20, null, 25), cfb))
        // Other sports keep any rank gap (none use rankings except college basketball).
        assertTrue(Hotness.upsetResult(final(30, 20, 12, 9), League.COLLEGE_BASKETBALL))
    }

    @Test fun collegeUpsetColors() {
        val cfb = League.COLLEGE_FOOTBALL
        // Unranked vs #5 in the 3rd: red while the underdog leads, orange tied or favorite up 7 or less.
        assertEquals(UpsetLevel.ON, Hotness.upsetLevel(game(24, 21, 3, 300.0, homeRank = 5), cfb))
        assertEquals(UpsetLevel.CLOSE, Hotness.upsetLevel(game(21, 21, 3, 300.0, homeRank = 5), cfb))
        assertEquals(UpsetLevel.CLOSE, Hotness.upsetLevel(game(14, 21, 3, 300.0, homeRank = 5), cfb))
        assertNull(Hotness.upsetLevel(game(13, 21, 3, 300.0, homeRank = 5), cfb))
        // Orange counts as an upset alert, so it's hot.
        assertTrue(Hotness.of(game(14, 21, 3, 300.0, homeRank = 5), cfb)!!.isHot(HotSensitivity.FEWER))
        // Finished: red.
        assertEquals(UpsetLevel.DONE, Hotness.upsetLevel(game(24, 21, 4, 0.0, state = GameState.FINAL, homeRank = 5), cfb))
        // Before kickoff: green when the sportsbook favors the lower-ranked team, nothing otherwise.
        val pre = game(0, 0, 1, 900.0, state = GameState.PRE, awayRank = 20, homeRank = 8)
        assertEquals(UpsetLevel.PREGAME, Hotness.upsetLevel(pre.copy(oddsFavoriteId = "A"), cfb))
        assertNull(Hotness.upsetLevel(pre.copy(oddsFavoriteId = "H"), cfb))
        assertNull(Hotness.upsetLevel(pre, cfb))
        // NFL keeps the old colours: a tie is a full upset alert.
        assertEquals(UpsetLevel.ON, Hotness.upsetLevel(game(17, 17, 3, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
        assertNull(Hotness.upsetLevel(game(14, 17, 3, 300.0, awayRecord = "6-4", homeRecord = "9-1"), nfl))
    }
}
