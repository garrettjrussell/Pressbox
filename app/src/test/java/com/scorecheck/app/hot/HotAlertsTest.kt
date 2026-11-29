package com.scorecheck.app.hot

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Settings
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.data.Week
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HotAlertsTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    private fun team(id: String, name: String, score: Int, home: Boolean) =
        TeamScore(id, name, name, id, null, null, "$score", null, null, home, false, false)

    /** A tied NFL game in the last two minutes: hot. */
    private fun hotGame(id: String = "g1") = Game(
        id, null, GameState.LIVE, "1:45 - 4th", team("BUF", "Bills", 24, false), team("KC", "Chiefs", 24, true),
        null, null, null, period = 4, clockSeconds = 105.0,
    )
    /** A first-quarter blowout: not hot. */
    private fun coldGame() = hotGame("g2").copy(
        period = 1, clockSeconds = 600.0, home = team("KC", "Chiefs", 21, true), away = team("BUF", "Bills", 0, false),
    )

    @Before fun allowNotifications() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test fun hotGamesNotifyOnceColdGamesNever() {
        val settings = Settings()
        val first = HotAlerts.check(app, League.NFL, listOf(hotGame(), coldGame()), emptyMap(), settings, emptySet())
        assertEquals(listOf("g1"), first.map { it.id })
        val posted = shadowOf(nm).allNotifications
        assertEquals(1, posted.size)
        val n = shadowOf(posted.single())
        assertEquals("Hot game: Bills 24, Chiefs 24", n.contentTitle)
        assertTrue(n.contentText.toString(), n.contentText.toString().startsWith("1:45 - 4th  ·  "))
        // The next refresh: still hot, already alerted.
        assertTrue(HotAlerts.check(app, League.NFL, listOf(hotGame()), emptyMap(), settings, emptySet()).isEmpty())
        assertEquals(1, shadowOf(nm).allNotifications.size)
    }

    @Test fun respectsTheSettings() {
        assertTrue(HotAlerts.check(app, League.NFL, listOf(hotGame("a")), emptyMap(), Settings(hotAlerts = false), emptySet()).isEmpty())
        assertTrue(HotAlerts.check(app, League.NFL, listOf(hotGame("b")), emptyMap(), Settings(hotLeagues = setOf(League.NBA)), emptySet()).isEmpty())
        assertEquals(0, shadowOf(nm).allNotifications.size)
    }

    @Test fun backgroundCheckFindsHotGames() = runBlocking {
        HotGamesWorker.repoFor = { league ->
            object : ScoresRepository(league) {
                override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?) =
                    Scoreboard(2026, null, emptyList(), if (league == League.NFL) listOf(hotGame("w1")) else emptyList())
                override suspend fun divisions(): Map<String, String> = emptyMap()
            }
        }
        try {
            val result = TestListenableWorkerBuilder<HotGamesWorker>(app).build().doWork()
            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(1, shadowOf(nm).allNotifications.size)
        } finally {
            HotGamesWorker.repoFor = { ScoresRepository(it) }
        }
    }
}
