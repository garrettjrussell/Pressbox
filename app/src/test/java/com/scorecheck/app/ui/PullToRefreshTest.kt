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
        override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard =
            CompletableDeferred<Scoreboard>().also { pending.addLast(it) }.await()
        fun finishAll() {
            while (pending.isNotEmpty()) pending.removeFirst().complete(Scoreboard(2026, null, emptyList(), emptyList()))
            idle()
        }
    }

    private val repo = ControlledRepo()
    private val vm = ScoresViewModel(ApplicationProvider.getApplicationContext<Application>(), repo)


    @Test fun pullShowsThenHidesSpinner() {
        idle()
        repo.finishAll()                         // first load
        assertFalse(vm.scores.value.refreshing)

        vm.refresh(manual = true); idle()
        assertTrue("spinner on while the pull's refresh runs", vm.scores.value.refreshing)
        repo.finishAll()
        assertFalse("spinner off when it finishes", vm.scores.value.refreshing)
    }

    @Test fun pullDuringAutoRefreshStillHidesSpinner() {
        idle(); repo.finishAll()
        vm.autoRefresh(); idle()                 // automatic refresh in flight
        vm.refresh(manual = true); idle()        // user pulls meanwhile
        assertTrue(vm.scores.value.refreshing)
        repo.finishAll()
        assertFalse(vm.scores.value.refreshing)
    }
}
