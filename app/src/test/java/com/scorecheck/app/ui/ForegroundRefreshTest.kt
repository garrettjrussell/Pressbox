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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/** Reopening the app refreshes at once, and "today" moves on to the new day. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ForegroundRefreshTest {
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    /** College basketball's live scoreboard; [today] is the day ESPN says it is. */
    private inner class DayRepo : ScoresRepository(League.COLLEGE_BASKETBALL) {
        var today: LocalDate = LocalDate.of(2026, 11, 27)
        var calls = 0
        override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard {
            calls++
            val board = ScoreboardParser.parse(javaClass.classLoader!!.getResource("cbb_scoreboard.json")!!.readText())
            return board.copy(currentWeek = board.weeks.first { it.date == today })
        }
    }

    @Test fun reopeningRefreshesRightAwayUnlessItJustLoaded() {
        val repo = DayRepo()
        val vm = ScoresViewModel(app, repo, League.COLLEGE_BASKETBALL)
        idle()
        assertEquals(1, repo.calls)
        vm.onForeground(); idle()
        assertEquals("just loaded: no second fetch", 1, repo.calls)
        vm.clock = { Instant.now().plusSeconds(3600) }         // back an hour later
        vm.onForeground(); idle()
        assertEquals(2, repo.calls)
    }

    @Test fun todayMovesOnAfterANightInTheBackground() {
        val repo = DayRepo()
        val vm = ScoresViewModel(app, repo, League.COLLEGE_BASKETBALL)
        idle()
        assertEquals("Fri, Nov 27", vm.scores.value.selectedWeek?.label)
        repo.today = LocalDate.of(2026, 11, 28)
        vm.clock = { Instant.now().plusSeconds(12 * 3600) }
        vm.onForeground(); idle()
        val s = vm.scores.value
        assertEquals("Sat, Nov 28", s.selectedWeek?.label)
        assertTrue(s.isCurrentWeek)
    }

    @Test fun aPastDayStaysPutAndIsNotRefetched() {
        val repo = DayRepo()
        val vm = ScoresViewModel(app, repo, League.COLLEGE_BASKETBALL)
        idle()
        vm.selectWeek(vm.scores.value.weeks.first { it.label == "Thu, Nov 26" }); idle()
        val before = repo.calls
        vm.clock = { Instant.now().plusSeconds(3600) }
        vm.onForeground(); idle()
        assertEquals(before, repo.calls)
        assertEquals("Thu, Nov 26", vm.scores.value.selectedWeek?.label)
    }

    @Test fun aRequestStuckFromBeforeTheBackgroundIsReplacedAtOnce() {
        val repo = object : ScoresRepository(League.COLLEGE_BASKETBALL) {
            var calls = 0
            var hang = false
            override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard {
                calls++
                if (hang) kotlinx.coroutines.awaitCancellation()      // a request frozen mid-flight
                return ScoreboardParser.parse(javaClass.classLoader!!.getResource("cbb_scoreboard.json")!!.readText())
            }
        }
        val vm = ScoresViewModel(app, repo, League.COLLEGE_BASKETBALL)
        idle()
        val firstUpdate = vm.scores.value.lastUpdated!!
        // A timer refresh starts just as the app goes to the background, and never finishes.
        repo.hang = true
        vm.autoRefresh(); idle()
        assertTrue(vm.scores.value.loading)
        // Back later: the stuck request is dropped and a fresh one runs immediately.
        repo.hang = false
        vm.clock = { Instant.now().plusSeconds(3600) }
        vm.onForeground(); idle()
        val s = vm.scores.value
        assertEquals(3, repo.calls)
        assertEquals(false, s.loading)
        assertEquals(false, s.refreshing)
        assertEquals(null, s.error)
        assertTrue(s.lastUpdated!! >= firstUpdate)
    }
}
