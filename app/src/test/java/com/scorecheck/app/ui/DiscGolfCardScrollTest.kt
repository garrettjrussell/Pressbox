package com.scorecheck.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.scorecheck.app.data.DgEventSummary
import com.scorecheck.app.data.PdgaParser
import com.scorecheck.app.ui.screens.DiscGolfEventCard
import com.scorecheck.app.ui.theme.SportscastTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opening an event must show the top of the leaderboard, not the middle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class DiscGolfCardScrollTest {
    @get:Rule val compose = createComposeRule()
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun leaderboardOpensAtTheTop() {
        val ev = PdgaParser.event("96402", fixture("pdga_event.json"))!!
        val base = PdgaParser.round(fixture("pdga_round.json"), "MPO", 3)!!
        // A full field: 60 players, like a real pro event.
        val many = base.copy(players = (1..60).map { i -> base.players[i % base.players.size].copy(id = "p$i", name = "Player $i", place = i) })
        val summary = DgEventSummary("96402", ev.name, ev.startDate, ev.endDate, "ES", ev.tierLabel, ev.location, 99)
        var state by mutableStateOf(DgEventState(summary))   // as opened: header only, scores loading

        compose.setContent {
            SportscastTheme {
                DiscGolfEventCard(
                    state = state, live = false, starred = false,
                    onToggleStar = {}, onDivision = {}, onRound = {}, onRetry = {}, onClose = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            state = DgEventState(summary, ev, "MPO", 3, many, loading = false)   // scores arrive
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Player 1").assertIsDisplayed()
    }
}
