package com.scorecheck.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.scorecheck.app.data.League
import com.scorecheck.app.data.StandingsParser
import com.scorecheck.app.ui.screens.StandingsDialog
import com.scorecheck.app.ui.theme.PressboxTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The standings card is a long list: scrolling it, in any direction, must never swipe it away. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-xhdpi")
class StandingsSwipeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var dismissed = false

    private fun show() {
        val groups = StandingsParser.parse(javaClass.classLoader!!.getResource("standings_nfl.json")!!.readText())
        compose.setContent {
            PressboxTheme {
                StandingsDialog(
                    state = StandingsUiState(groups = groups),
                    league = League.NFL,
                    tabs = listOf(StandingsTab.STANDINGS),
                    favoriteIds = emptySet(),
                    onTab = {}, onGroup = {}, onRetry = {}, onTeamClick = {},
                    onDismiss = { dismissed = true },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test fun scrollingAndFlingingTheTablesNeverDismisses() {
        show()
        // Sideways first (while AFC East is on screen), then hard vertical flings both ways.
        compose.onNodeWithText("AFC East").performTouchInput { swipeRight(startX = centerX, endX = centerX + 900f, durationMillis = 100) }
        compose.waitForIdle()
        compose.onNodeWithText("AFC East").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 900f, durationMillis = 100) }
        compose.waitForIdle()
        val row = compose.onNodeWithText("Bills")
        row.performTouchInput { swipeDown(startY = centerY, endY = centerY + 1400f, durationMillis = 120) }
        compose.waitForIdle()
        row.performTouchInput { swipeUp(startY = centerY, endY = centerY - 1400f, durationMillis = 120) }
        compose.waitForIdle()
        assertFalse(dismissed)
    }

    @Test fun theHeaderStillSwipesItAway() {
        show()
        compose.onNodeWithText("Standings").performTouchInput { swipeDown(startY = centerY, endY = centerY + 1500f, durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }
}
