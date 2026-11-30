package com.scorecheck.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.scorecheck.app.data.VideoClip
import com.scorecheck.app.ui.components.HighlightsRow
import com.scorecheck.app.ui.theme.PressboxTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Each thumbnail opens its own clip, not whichever one played first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HighlightsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun eachThumbnailPlaysItsOwnClip() {
        val clips = listOf("one", "two", "three").map { VideoClip(it, "Clip $it", 20, null, "https://example.com/$it.mp4") }
        compose.setContent { PressboxTheme { HighlightsRow(clips) } }
        compose.onAllNodesWithText("Clip one")[0].performClick()
        compose.waitForIdle()
        assertEquals(2, compose.onAllNodesWithText("Clip one").fetchSemanticsNodes().size)   // thumbnail + card
        compose.onNodeWithContentDescription("Close").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onAllNodesWithText("Clip two")[0].performClick()
        compose.waitForIdle()
        assertEquals(2, compose.onAllNodesWithText("Clip two").fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithText("Clip one").fetchSemanticsNodes().size)
    }
}
