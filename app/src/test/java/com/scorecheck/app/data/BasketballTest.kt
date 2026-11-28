package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** College basketball: a daily calendar instead of weeks, two halves, "2026–27" seasons. */
class BasketballTest {
    private val board = ScoreboardParser.parse(javaClass.classLoader!!.getResource("cbb_scoreboard.json")!!.readText())

    @Test fun calendarIsGameDays() {
        assertEquals(2027, board.season)                               // ESPN names a season by the year it ends
        assertEquals("Sun, Nov 1", board.weeks.first().label)
        assertEquals(LocalDate.of(2027, 3, 7), board.weeks.last().date)
        assertEquals(board.weeks.size, board.weeks.map { it.key }.distinct().size)
        // The games ran on the evening of Nov 27, US Eastern, even where UTC says Nov 28.
        assertEquals("Fri, Nov 27", board.currentWeek?.label)
        assertTrue(board.games.isNotEmpty())
    }

    @Test fun dayUrlUsesDates() {
        val url = ScoresRepository(League.COLLEGE_BASKETBALL)
            .scoreboardUrl(ScoreboardParser.dayEntry(LocalDate.of(2026, 12, 5)), League.COLLEGE_BASKETBALL.defaultConference, 2027)
        assertEquals(
            "https://site.api.espn.com/apis/site/v2/sports/basketball/mens-college-basketball/scoreboard?groups=50&limit=500&dates=20261205",
            url,
        )
    }

    @Test fun seasonLabels() {
        assertEquals("2026–27", League.COLLEGE_BASKETBALL.seasonLabel(2027))
        assertEquals("2000–01", League.COLLEGE_BASKETBALL.seasonLabel(2001))
        assertEquals("2026", League.COLLEGE_FOOTBALL.seasonLabel(2026))
        assertEquals("CFB", Sport.COLLEGE_FOOTBALL.tabLabel)
        assertEquals("CBB", Sport.COLLEGE_BASKETBALL.tabLabel)
    }
}
