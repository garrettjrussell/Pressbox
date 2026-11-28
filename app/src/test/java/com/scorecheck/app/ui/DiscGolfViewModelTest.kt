package com.scorecheck.app.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.DgEvent
import com.scorecheck.app.data.DgEventSummary
import com.scorecheck.app.data.DgRound
import com.scorecheck.app.data.DiscGolfRepository
import com.scorecheck.app.data.PdgaParser
import com.scorecheck.app.data.PdgaTourParser
import com.scorecheck.app.data.DgptScheduleParser
import com.scorecheck.app.data.buildSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DiscGolfViewModelTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    private inner class FixtureRepo : DiscGolfRepository() {
        val roundRequests = mutableListOf<Pair<String, Int>>()
        val seasonCalls = mutableMapOf<Int, Int>()
        var failNetwork = false
        override suspend fun tourSeason(year: Int): List<DgEventSummary> {
            if (failNetwork) throw java.io.IOException("offline")
            seasonCalls[year] = (seasonCalls[year] ?: 0) + 1
            val events = PdgaTourParser.page(fixture("pdga_tour_p0.html")).events + PdgaTourParser.page(fixture("pdga_tour_p1.html")).events
            return buildSeason(events, emptyMap())
        }
        override suspend fun dgptSchedule(year: Int) =
            if (failNetwork) throw java.io.IOException("offline") else DgptScheduleParser.items(fixture("dgpt_schedule.html"))
        override suspend fun winners(eventId: String) =
            if (failNetwork) throw java.io.IOException("offline") else PdgaParser.winners(fixture("pdga_top_players.json"))
        override suspend fun event(id: String): DgEvent = PdgaParser.event(id, fixture("pdga_event.json"))!!
        override suspend fun round(eventId: String, division: String, round: Int): DgRound {
            roundRequests += division to round
            val file = if (round == 3) "pdga_round_final.json" else "pdga_round.json"
            return PdgaParser.round(fixture(file), division, round)!!
        }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun openingAnEventShowsFirstDivisionAtItsLatestRound() {
        val repo = FixtureRepo()
        val vm = DiscGolfViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        vm.openEvent(DgEventSummary("96402", "MVP Big Easy Open", null, null, "ES", null, null, null))
        idle()
        val s = vm.event.value!!
        assertEquals("MPO", s.division)
        assertEquals(3, s.round)                 // MPO's latest round in the real feed
        assertEquals(3, s.leaderboard!!.players.size)
        assertEquals("MPO" to 3, repo.roundRequests.last())
    }

    @Test fun switchingDivisionAndRoundReloadsTheLeaderboard() {
        val repo = FixtureRepo()
        val vm = DiscGolfViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)
        vm.openEvent(DgEventSummary("96402", "MVP Big Easy Open", null, null, "ES", null, null, null))
        idle()
        vm.selectDivision("FPO"); idle()
        assertEquals("FPO", repo.roundRequests.last().first)
        vm.selectRound(1); idle()
        assertEquals("FPO" to 1, repo.roundRequests.last())
    }

    private fun vmOn(date: String, repo: DiscGolfRepository = FixtureRepo()) =
        DiscGolfViewModel(ApplicationProvider.getApplicationContext<Application>(), repo) { java.time.LocalDate.parse(date) }

    private val bigEasy = DgEventSummary("96402", "MVP Big Easy Open", null, null, "ES", null, null, null)

    @Test fun finishedEventShowsTheWinner() {
        val vm = vmOn("2026-11-28")
        vm.openEvent(bigEasy); idle()
        val winner = vm.event.value!!.winner!!
        assertEquals("Gannon Buhr", winner.name)
        assertTrue(winner.wonPlayoff)
    }

    @Test fun noWinnerWhileTheEventIsStillOn() {
        val vm = vmOn("2026-03-14")              // during the event (Mar 13-15)
        vm.openEvent(bigEasy); idle()
        assertEquals(null, vm.event.value!!.winner)
    }

    @Test fun mainFeedIsDgptPlusProMajorsWithWinnersForFinishedEvents() {
        val vm = vmOn("2026-11-28")
        idle()                                   // loads on its own as soon as it's created
        val events = vm.home.value.events
        assertEquals(22, events.size)                                   // 18 DGPT + 4 pro majors
        assertTrue(events.all { it.isDgpt || it.isProMajor })
        assertEquals(events.sortedBy { it.startDate }, events)
        // Every event has finished by late November, so each gets its winners.
        assertEquals(events.map { it.id }.toSet(), vm.home.value.winners.keys)
        assertEquals("G. Buhr", vm.home.value.winners.values.first().first().shortName)
        // DGPT.com's logos are applied once they arrive.
        assertEquals(4, events.count { it.logoUrl != null })
    }

    @Test fun reopeningShowsTheSavedSeasonInstantlyEvenOffline() {
        vmOn("2026-11-28"); idle()                 // first run: fetches and saves on the phone
        val offline = FixtureRepo().apply { failNetwork = true }
        val vm = vmOn("2026-11-28", offline)       // app reopened, no network
        assertEquals(22, vm.home.value.events.size)
        assertEquals(4, vm.home.value.events.count { it.logoUrl != null })
        assertEquals(22, vm.home.value.winners.size)
    }

    @Test fun seasonIsNotRefetchedOnEveryTimerTickButPullAlwaysRefetches() {
        val repo = FixtureRepo()
        val vm = vmOn("2026-11-28", repo)
        idle()                                   // initial load
        vm.refreshHome(); idle()                 // timer tick shortly after: cached
        assertEquals(1, repo.seasonCalls[2026])
        vm.refreshHome(manual = true); idle()    // pull-to-refresh
        assertEquals(2, repo.seasonCalls[2026])
    }

    @Test fun yearPickerOffersFiveSeasonsAndCachesPastOnes() {
        val repo = FixtureRepo()
        val vm = vmOn("2026-11-28", repo)
        assertEquals(listOf(2026, 2025, 2024, 2023, 2022), vm.years)
        idle()
        vm.setYear(2023); idle()
        assertEquals(2023, vm.year.value)
        assertEquals(1, repo.seasonCalls[2023])
        vm.setYear(2026); idle()                 // back: cached, no refetch
        vm.setYear(2023); idle()                 // past season: cached for good
        assertEquals(1, repo.seasonCalls[2023])
        assertEquals(1, repo.seasonCalls[2026])
    }
}
