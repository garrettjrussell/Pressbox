package com.scorecheck.app.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoreboardParser
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Week and season dropdowns: past seasons load with dates=YEAR and never auto-refresh. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SeasonWeekTest {
    private data class Call(val week: Week?, val season: Int?)

    private inner class RecordingRepo : ScoresRepository(League.COLLEGE_FOOTBALL) {
        val calls = mutableListOf<Call>()
        override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard {
            calls += Call(week, season)
            // The real 2026 week-14 scoreboard fixture: season 2026, current week 14.
            val board = ScoreboardParser.parse(javaClass.classLoader!!.getResource("scoreboard.json")!!.readText())
            return if (season != null) board.copy(season = season, currentWeek = null) else board
        }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun opensOnTheWeekInProgress() {
        val repo = RecordingRepo()
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        idle()
        val s = vm.scores.value
        assertEquals(2026, s.season)
        assertEquals("Week 14", s.selectedWeek?.label)
        assertTrue(s.isCurrentWeek)
        assertEquals(listOf(2026, 2025, 2024, 2023, 2022), s.seasons)
        assertEquals(Call(null, null), repo.calls.single())    // live scoreboard, no week/season
    }

    @Test fun pastSeasonOpensOnWeekOneAndDoesNotAutoRefresh() {
        val repo = RecordingRepo()
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        idle()
        vm.selectSeason(2023); idle()
        val last = repo.calls.last()
        assertEquals(2023, last.season)
        assertEquals(1, last.week?.number)
        assertEquals(2023, vm.scores.value.season)
        assertFalse(vm.scores.value.isCurrentWeek)
        val before = repo.calls.size
        vm.autoRefresh(); idle()                                // timer tick: nothing to refresh
        assertEquals(before, repo.calls.size)
    }

    @Test fun backToThisWeekFromAnotherWeekOrSeason() {
        val repo = RecordingRepo()
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        idle()
        vm.selectWeek(vm.scores.value.weeks.first { it.label == "Week 13" }); idle()
        vm.goToCurrentWeek(); idle()
        assertTrue(vm.scores.value.isCurrentWeek)
        assertEquals("Week 14", vm.scores.value.selectedWeek?.label)
        assertEquals(Call(null, null), repo.calls.last())

        vm.selectSeason(2023); idle()
        vm.goToCurrentWeek(); idle()
        assertEquals(2026, vm.scores.value.season)
        assertTrue(vm.scores.value.isCurrentWeek)
        assertEquals(Call(null, null), repo.calls.last())
    }

    @Test fun pickingAnotherWeekFetchesItAndBackToCurrentUsesLiveFeed() {
        val repo = RecordingRepo()
        val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        idle()
        val week13 = vm.scores.value.weeks.first { it.label == "Week 13" }
        vm.selectWeek(week13); idle()
        assertEquals(Call(week13, null), repo.calls.last())
        assertFalse(vm.scores.value.isCurrentWeek)
        val week14 = vm.scores.value.weeks.first { it.label == "Week 14" }
        vm.selectWeek(week14); idle()
        assertTrue(vm.scores.value.isCurrentWeek)
        assertNull(repo.calls.last().season)
    }
}
