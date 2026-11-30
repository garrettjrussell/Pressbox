package com.scorecheck.app.data

import com.scorecheck.app.ui.screens.Periods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** NBA, MLB and MLS: daily ESPN calendars like CBB, with their own seasons and periods. */
class ProLeaguesTest {
    private fun text(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun nbaDaysAndSeason() {
        val board = ScoreboardParser.parse(text("nba_scoreboard.json"))
        assertEquals(2027, board.season)
        assertEquals("Fri, Nov 27", board.currentWeek?.label)
        assertEquals(177, board.weeks.size)
        assertTrue(board.games.isNotEmpty())
        assertEquals("2026–27", League.NBA.seasonLabel(2027))
    }

    @Test fun mlbFillsEveryDayOfTheSeason() {
        // ESPN lists only landmark days for MLB (opening of camp, All-Star break, postseason…).
        val sparse = ScoreboardParser.parse(text("mlb_scoreboard.json"))
        assertEquals(24, sparse.weeks.size)
        val board = ScoreboardParser.parse(text("mlb_scoreboard.json"), fillDays = League.MLB.fillCalendar)
        assertEquals(LocalDate.of(2026, 2, 19), board.weeks.first().date)
        assertEquals(LocalDate.of(2026, 11, 11), board.weeks.last().date)
        assertEquals(266, board.weeks.size)
        assertEquals(LocalDate.of(2026, 10, 28), board.currentWeek?.date)   // the last game, not in ESPN's list
        assertEquals(2026, board.season)
        assertEquals("2026", League.MLB.seasonLabel(2026))
    }

    @Test fun mlsDays() {
        val board = ScoreboardParser.parse(text("mls_scoreboard.json"))
        assertEquals(2026, board.season)
        assertEquals("Sat, Nov 28", board.currentWeek?.label)
        // Betting favorite from the odds: Chicago (away) at +135 against +160.
        assertEquals("182", board.games.first { it.id == "401933737" }.oddsFavoriteId)
        // Spread and total: "CHI +135" is a moneyline (no point spread), total 3.5.
        assertEquals("3.5", board.games.first { it.id == "401933737" }.overUnder)
        org.junit.Assert.assertNull(board.games.first { it.id == "401933737" }.spread)
        assertEquals("2026", League.MLS.seasonLabel(2026))
    }

    @Test fun pastSeasonsOpenOnASaturdayInSeason() {
        assertEquals(LocalDate.of(2026, 6, 6), League.MLB.pastSeasonOpener(2026))
        assertEquals(LocalDate.of(2025, 5, 3), League.MLS.pastSeasonOpener(2025))
        assertEquals(LocalDate.of(2025, 12, 6), League.NBA.pastSeasonOpener(2026))
    }

    @Test fun urls() {
        val day = ScoreboardParser.dayEntry(LocalDate.of(2026, 6, 6))
        val base = "https://site.api.espn.com/apis/site/v2/sports"
        assertEquals("$base/baseball/mlb/scoreboard?limit=500&dates=20260606", ScoresRepository(League.MLB).scoreboardUrl(day, League.MLB.defaultConference))
        assertEquals("$base/soccer/usa.1/scoreboard?limit=500", ScoresRepository(League.MLS).scoreboardUrl(null, League.MLS.defaultConference))
        assertEquals("$base/basketball/nba/scoreboard?limit=500", ScoresRepository(League.NBA).scoreboardUrl(null, League.NBA.defaultConference))
    }

    @Test fun mlbScoringPlaysFromPlayByPlay() {
        val d = GameSummaryParser.parse("1", text("mlb_summary.json"))!!
        assertEquals(9, d.scoringPlays.size)
        assertEquals("Bottom 3rd", d.scoringPlays.first().type)
        assertEquals("1", d.scoringPlays.first().homeScore)
    }

    @Test fun mlsGoalsFromKeyEvents() {
        val d = GameSummaryParser.parse("1", text("mls_summary.json"))!!
        assertEquals(2, d.scoringPlays.size)
        assertEquals("Goal", d.scoringPlays.first().type)
        assertEquals("2'", d.scoringPlays.first().clock)
    }

    @Test fun periodLabels() {
        val mlb = Periods.of(League.MLB)
        assertEquals("7th Inning", mlb.label(7))
        assertEquals("11th Inning", mlb.label(11))
        assertEquals(listOf("1", "9", "10"), listOf(mlb.column(0, 10), mlb.column(8, 10), mlb.column(9, 10)))
        val nba = Periods.of(League.NBA)
        assertEquals(listOf("4", "OT"), listOf(nba.column(3, 5), nba.column(4, 5)))
        assertEquals("2OT", nba.column(5, 6))
        val mls = Periods.of(League.MLS)
        assertEquals("2nd Half", mls.label(2))
        assertEquals("Extra time", mls.label(3))
        assertEquals("1st Half", Periods.of(League.COLLEGE_BASKETBALL).label(1))
        assertEquals("Quarter 2", Periods.FOOTBALL.label(2))
    }
}
