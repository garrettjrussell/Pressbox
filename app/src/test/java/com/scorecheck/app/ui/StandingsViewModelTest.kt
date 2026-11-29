package com.scorecheck.app.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Poll
import com.scorecheck.app.data.RankingsParser
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoreboardParser
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.StandingsGroup
import com.scorecheck.app.data.StandingsParser
import com.scorecheck.app.data.Week
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StandingsViewModelTest {
    private fun text(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private inner class Repo : ScoresRepository(League.COLLEGE_FOOTBALL) {
        val groupsAsked = mutableListOf<String?>()
        override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard =
            if (week?.seasonType == 3) ScoreboardParser.parse(text("postseason_cfb.json"))
            else ScoreboardParser.parse(text("scoreboard.json"))
        override suspend fun standings(groupId: String?): List<StandingsGroup> {
            groupsAsked += groupId
            return StandingsParser.parse(text("standings_cfb.json"))
        }
        override suspend fun rankings(): List<Poll> = RankingsParser.parse(text("rankings_cfb.json"))
    }

    @Test fun opensOnTheFirstConferenceAndLoadsEachTabOnce() {
        val repo = Repo()
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        idle()
        assertEquals(listOf(StandingsTab.STANDINGS, StandingsTab.RANKINGS, StandingsTab.POSTSEASON), vm.standingsTabs)
        vm.openStandings(); idle()
        assertEquals(listOf<String?>("1"), repo.groupsAsked)                 // ACC: first after "All FBS"
        assertEquals("Big Ten Conference", vm.standings.value!!.groups!!.single().name)
        vm.selectStandingsGroup("5"); idle()
        assertEquals("5", repo.groupsAsked.last())
        vm.selectStandingsTab(StandingsTab.RANKINGS); idle()
        assertEquals(3, vm.standings.value!!.polls!!.size)
        vm.selectStandingsTab(StandingsTab.POSTSEASON); idle()
        val rounds = vm.standings.value!!.postseason!!
        assertEquals(listOf("College Football Playoff", "Bowl games"), rounds.map { it.name })
        assertTrue(rounds.first().games.size >= 5)
        vm.selectStandingsTab(StandingsTab.STANDINGS); idle()
        assertEquals("tabs already loaded aren't fetched again", 2, repo.groupsAsked.size)
        vm.closeStandings()
        assertEquals(null, vm.standings.value)
    }

    @Test fun dailyLeaguesHaveNoPostseasonTab() {
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), ScoresRepository(League.NBA), League.NBA)
        assertEquals(listOf(StandingsTab.STANDINGS), vm.standingsTabs)
    }
}
