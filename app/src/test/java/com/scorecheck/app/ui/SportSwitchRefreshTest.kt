package com.scorecheck.app.ui

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.FeedView
import com.scorecheck.app.data.League
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import com.scorecheck.app.ui.screens.LiveScreen
import com.scorecheck.app.ui.theme.ScorecheckTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Switching sport tabs must move the Live tab's auto-refresh to the newly shown sport. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SportSwitchRefreshTest {
    @get:Rule val compose = createComposeRule()

    private class CountingRepo(league: League) : ScoresRepository(league) {
        var liveCalls = 0
        override suspend fun scoreboard(week: Week?, conference: Conference): Scoreboard {
            if (week == null) liveCalls++
            return Scoreboard(2026, null, emptyList(), emptyList())
        }
    }

    @Test fun liveTabRefreshesTheSportOnScreen() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val cfbRepo = CountingRepo(League.COLLEGE_FOOTBALL)
        val nflRepo = CountingRepo(League.NFL)
        val cfb = ScoresViewModel(app, cfbRepo, League.COLLEGE_FOOTBALL)
        val nfl = ScoresViewModel(app, nflRepo, League.NFL)
        var shown by mutableStateOf(cfb)

        compose.mainClock.autoAdvance = false
        compose.setContent {
            ScorecheckTheme {
                LiveScreen(shown, PaddingValues(), RefreshInterval.SEC_15, emptySet(), FeedView.STANDARD) {}
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        val nflBefore = nflRepo.liveCalls

        compose.runOnUiThread {                      // user taps the NFL tab
            shown = nfl
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertTrue("NFL loads as soon as its tab is shown", nflRepo.liveCalls > nflBefore)

        val nflAfterSwitch = nflRepo.liveCalls
        val cfbAfterSwitch = cfbRepo.liveCalls
        compose.mainClock.advanceTimeBy(31_000)      // two auto-refresh periods
        assertTrue("NFL keeps auto-refreshing", nflRepo.liveCalls > nflAfterSwitch)
        assertTrue("college stops refreshing while hidden", cfbRepo.liveCalls == cfbAfterSwitch)
    }
}
