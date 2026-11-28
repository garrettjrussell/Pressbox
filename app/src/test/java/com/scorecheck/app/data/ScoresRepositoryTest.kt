package com.scorecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScoresRepositoryTest {
    private val base = "https://site.api.espn.com/apis/site/v2/sports"

    @Test fun collegeUrlFiltersToFbs() {
        val url = ScoresRepository(League.COLLEGE_FOOTBALL).scoreboardUrl(null, League.COLLEGE_FOOTBALL.defaultConference)
        assertEquals("$base/football/college-football/scoreboard?groups=80&limit=500", url)
    }

    @Test fun pastSeasonAddsDates() {
        val week = Week("Week 5", null, 5, 2, null, null)
        val url = ScoresRepository(League.COLLEGE_FOOTBALL).scoreboardUrl(week, League.COLLEGE_FOOTBALL.defaultConference, 2023)
        assertEquals("$base/football/college-football/scoreboard?groups=80&limit=500&dates=2023&week=5&seasontype=2", url)
    }

    @Test fun nflUrlHasNoGroupFilter() {
        val week = Week("Week 13", null, 13, 2, null, null)
        val url = ScoresRepository(League.NFL).scoreboardUrl(week, League.NFL.defaultConference)
        assertEquals("$base/football/nfl/scoreboard?limit=500&week=13&seasontype=2", url)
        assertFalse(League.NFL.hasConferencePicker)
        assertFalse(League.NFL.hasRankings)
    }
}
