package com.scorecheck.app.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.DgEvent
import com.scorecheck.app.data.DgEventSummary
import com.scorecheck.app.data.DgRound
import com.scorecheck.app.data.DiscGolfRepository
import com.scorecheck.app.data.PdgaParser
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
        override suspend fun dgptSeason(year: Int) = PdgaParser.dgptSeason(fixture("pdga_dgpt.json"), 2026)
        override suspend fun event(id: String): DgEvent = PdgaParser.event(id, fixture("pdga_event.json"))!!
        override suspend fun round(eventId: String, division: String, round: Int): DgRound {
            roundRequests += division to round
            return PdgaParser.round(fixture("pdga_round.json"), division, round)!!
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
        assertEquals(4, s.leaderboard!!.players.size)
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

    @Test fun mainFeedIsTheDgptSeason() {
        val vm = DiscGolfViewModel(ApplicationProvider.getApplicationContext<Application>(), FixtureRepo())
        vm.refreshHome(); idle()
        assertEquals(6, vm.home.value.events.size)
        assertTrue(vm.home.value.events.all { it.isDgpt })
    }
}
