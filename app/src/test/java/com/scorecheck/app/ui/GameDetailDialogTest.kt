package com.scorecheck.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.scorecheck.app.data.GameSummaryParser
import com.scorecheck.app.ui.screens.GameDetailDialog
import com.scorecheck.app.ui.theme.ScorecastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-xhdpi")
class GameDetailDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val detail = GameSummaryParser.parse(
        "401", javaClass.classLoader!!.getResource("summary.json")!!.readText(),
    )!!

    private var dismissed = false
    private var visibility = -1f

    private var favorites by mutableStateOf(emptySet<String>())

    private fun showDialog() {
        compose.setContent {
            var open by mutableStateOf(true)
            ScorecastTheme() {
                if (open) {
                    GameDetailDialog(
                        favoriteIds = favorites,
                        onToggleFavorite = { t -> favorites = if (t.id in favorites) favorites - t.id else favorites + t.id },
                        state = DetailUiState(game = detail.game, detail = detail, loading = false),
                        onDismiss = { dismissed = true; open = false },
                        onRefresh = {},
                        onVisibility = { visibility = it },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun opensFullScreenAndFullyVisible() {
        showDialog()
        assertEquals("blur/scrim fully on once open", 1f, visibility, 0.01f)
        // The dialog window should cover the screen so the scrim and swipe have room.
        val dialogSize = compose.onNode(isDialog()).fetchSemanticsNode().size
        val screen = compose.activity.window.decorView
        assertEquals(screen.width, dialogSize.width)
        assertEquals(screen.height, dialogSize.height)
        assertFalse(dismissed)
    }

    @Test fun swipeDownOnHeaderDismisses() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f, durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
        assertEquals(0f, visibility, 0.01f)
    }

    @Test fun swipeUpOnHeaderDismisses() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeUp(startY = centerY, endY = centerY - 900f, durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun smallDragSpringsBack() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeDown(startY = centerY, endY = centerY + 60f, durationMillis = 600) }
        compose.waitForIdle()
        assertFalse(dismissed)
        assertEquals(1f, visibility, 0.01f)
    }

    @Test fun pullingDownPastTopOfContentDismisses() {
        showDialog()
        compose.onNodeWithText("Boxscore").performTouchInput { swipeDown(startY = centerY, endY = centerY + 1200f, durationMillis = 200) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun swipeLeftOnHeaderDismisses() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 700f, durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun swipeRightInsideScrollingContentDismisses() {
        showDialog()
        // Horizontal drags aren't claimed by the vertical list, so they move the card from anywhere.
        compose.onNodeWithText("Boxscore").performTouchInput { swipeRight(startX = centerX, endX = centerX + 700f, durationMillis = 150) }
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun diagonalFlingDismisses() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput {
            swipe(start = center, end = center + Offset(500f, 500f), durationMillis = 120)
        }
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun smallSidewaysDragSpringsBack() {
        showDialog()
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeRight(startX = centerX, endX = centerX + 60f, durationMillis = 600) }
        compose.waitForIdle()
        assertFalse(dismissed)
        assertEquals(1f, visibility, 0.01f)
    }

    @Test fun starButtonTogglesFavorite() {
        showDialog()
        compose.onNodeWithContentDescription("Add Ohio State to favorites").performClick()
        compose.waitForIdle()
        assertEquals(setOf("194"), favorites)
        compose.onNodeWithContentDescription("Remove Ohio State from favorites").performClick()
        compose.waitForIdle()
        assertEquals(emptySet<String>(), favorites)
        assertFalse(dismissed)
    }

    @Test fun quickShortFlickSpringsBack() {
        showDialog()
        // A short, fast flick (~1500 dp/s over a small distance) is below the firmer thresholds.
        compose.onNodeWithText("MICH @ OSU").performTouchInput { swipeDown(startY = centerY, endY = centerY + 120f, durationMillis = 40) }
        compose.waitForIdle()
        assertFalse(dismissed)
    }

    @Test fun closeButtonDismisses() {
        showDialog()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
        assertTrue(dismissed)
    }

    @Test fun liveGamecastRefreshesItselfEverySeveralSeconds() {
        val live = com.scorecheck.app.data.ScoreboardParser.parse(javaClass.classLoader!!.getResource("scoreboard.json")!!.readText())
            .games.first { it.field != null }
        var fieldRefreshes = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ScorecastTheme() {
                GameDetailDialog(
                    state = DetailUiState(game = live, detail = detail.copy(game = live), loading = false),
                    onDismiss = {},
                    onRefresh = {},
                    refreshMillis = null,                                   // detail refresh off: only the gamecast polls
                    onFieldRefresh = { fieldRefreshes++ },
                )
            }
        }
        compose.mainClock.advanceTimeBy(com.scorecheck.app.ui.screens.GAMECAST_REFRESH_MS * 3 + 500)
        assertTrue("polled $fieldRefreshes times", fieldRefreshes >= 3)
    }
}
