package com.scorecheck.app.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private fun idle() = shadowOf(Looper.getMainLooper()).idle()

/** The pull spinner must turn on for a user pull and off again when that refresh finishes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PullToRefreshTest {
    /** Each scoreboard call waits until the test completes it. */
    private class ControlledRepo : ScoresRepository() {
        val pending = ArrayDeque<CompletableDeferred<Scoreboard>>()
        override suspend fun scoreboard(week: Week?, conference: Conference): Scoreboard =
            CompletableDeferred<Scoreboard>().also { pending.addLast(it) }.await()
        fun finishAll() {
            while (pending.isNotEmpty()) pending.removeFirst().complete(Scoreboard(2026, null, emptyList(), emptyList()))
            idle()
        }
    }

    private val repo = ControlledRepo()
    private val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)


    @Test fun livePullShowsThenHidesSpinner() {
        idle()
        repo.finishAll()
        vm.refreshLive(); idle(); repo.finishAll() // first automatic load
        assertFalse(vm.live.value.refreshing)

        vm.refreshLive(manual = true); idle()
        assertTrue("spinner on while the pull's refresh runs", vm.live.value.refreshing)
        repo.finishAll()
        assertFalse("spinner off when it finishes", vm.live.value.refreshing)
    }

    @Test fun livePullDuringAutoRefreshStillHidesSpinner() {
        idle(); repo.finishAll()
        vm.refreshLive(); idle()              // automatic refresh in flight
        vm.refreshLive(manual = true); idle() // user pulls meanwhile
        assertTrue(vm.live.value.refreshing)
        repo.finishAll()
        assertFalse(vm.live.value.refreshing)
    }

    @Test fun scoresTabPullShowsThenHidesSpinner() {
        idle(); repo.finishAll()
        vm.pullToRefreshResults(); idle()
        assertTrue(vm.results.value.refreshing)
        repo.finishAll()
        assertFalse(vm.results.value.refreshing)
    }
}
