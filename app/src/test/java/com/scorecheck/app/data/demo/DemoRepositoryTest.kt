package com.scorecheck.app.data.demo

import com.scorecheck.app.data.GameRules
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.League
import com.scorecheck.app.data.UpsetLevel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRepositoryTest {
    @Test fun demoGamesPlayOut() = runBlocking {
        val repo = DemoRepository(League.COLLEGE_FOOTBALL)
        val board = repo.scoreboard()
        assertEquals(8, board.games.size)
        assertEquals("Demo", board.currentWeek?.label)
        // Staggered starts: some games are live right away, and live ones have a heartbeat.
        val live = board.games.filter { it.state == GameState.LIVE }
        assertTrue(live.isNotEmpty())
        live.forEach { g ->
            val tl = repo.scoreTimeline(g.id)
            assertTrue(GameRules.excitement(g, League.COLLEGE_FOOTBALL, tl) != null)
            tl.lastOrNull()?.let { (a, h) -> assertEquals("$a-$h", "${g.away.score}-${g.home.score}") }
        }
        // Exactly one team has the ball in each live game.
        live.forEach { g -> assertEquals(1, listOf(g.away.hasPossession, g.home.hasPossession).count { it }) }
        // ...and the field shows that team's drive.
        live.forEach { g ->
            val f = g.field!!
            assertEquals(if (g.home.hasPossession) g.home.id else g.away.id, f.possessionId)
            assertTrue(f.yardLine in 0..100 && f.downText != null)
        }
        board.games.filter { it.state != GameState.LIVE }.forEach { assertTrue(!it.away.hasPossession && !it.home.hasPossession) }
        assertEquals(5, DemoRepository(League.NFL).scoreboard().games.size)
    }

    @Test fun eachDemoReachesItsMoment() = runBlocking {
        for (league in listOf(League.COLLEGE_FOOTBALL, League.NFL)) {
            val repo = DemoRepository(league)
            val t0 = System.currentTimeMillis()
            val best = HashMap<String, com.scorecheck.app.data.ExciteLevel>()
            val upsets = HashMap<String, MutableSet<com.scorecheck.app.data.UpsetLevel>>()
            for (sec in 0..1700 step 2) {
                repo.nowMs = { t0 + sec * 1000L }
                for (g in repo.scoreboard().games) {
                    val e = GameRules.excitement(g, league, repo.scoreTimeline(g.id))
                    if (e != null && e.level > (best[g.id] ?: com.scorecheck.app.data.ExciteLevel.RESTING)) best[g.id] = e.level
                    GameRules.upsetLevel(g, league)?.let { upsets.getOrPut(g.id) { mutableSetOf() } += it }
                }
            }
            val n = com.scorecheck.app.data.ExciteLevel.NAIL_BITER
            if (league == League.COLLEGE_FOOTBALL) {
                listOf("demo-seesaw", "demo-shootout", "demo-defense", "demo-comeback").forEach { assertEquals(it, n, best[it]) }
                // A blowout: at most Tense, early on while Texas is only up a touchdown (an orange upset watch).
                assertTrue((best["demo-blowout"] ?: com.scorecheck.app.data.ExciteLevel.RESTING) <= com.scorecheck.app.data.ExciteLevel.TENSE)
                assertTrue(upsets["demo-upset"]!!.containsAll(listOf(UpsetLevel.CLOSE, UpsetLevel.ON, UpsetLevel.DONE)))
                assertTrue(UpsetLevel.PREGAME in upsets["demo-pregame"]!!)
            } else {
                listOf("demo-nfl-seesaw", "demo-nfl-shootout", "demo-nfl-defense").forEach { assertEquals(it, n, best[it]) }
                assertTrue((best["demo-nfl-blowout"] ?: com.scorecheck.app.data.ExciteLevel.RESTING) <= com.scorecheck.app.data.ExciteLevel.TENSE)
                assertTrue(upsets["demo-nfl-upset"]!!.containsAll(listOf(UpsetLevel.CLOSE, UpsetLevel.ON, UpsetLevel.DONE)))
            }
        }
    }
}
