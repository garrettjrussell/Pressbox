package com.scorecheck.app.data.demo

import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameDetail
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Scoreboard
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.ScoringPlay
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.data.Week
import java.time.Instant

/**
 * Demo mode: made-up football games that play out on a loop, about three minutes each (20 game
 * seconds every real second), so the excitement heartbeat and upset tags can be watched changing.
 * Each game is scripted to show one thing: a seesaw into overtime, a shootout, a defensive battle,
 * a comeback, an upset (orange, then red), a blowout, an ordinary game, a green pregame upset.
 * Standings, rankings and schedules still come from ESPN.
 */
class DemoRepository(private val league: League) : ScoresRepository(league) {

    /** One scoring play: when (game seconds from kickoff; past 3600 is overtime), who, how many. */
    private data class Score(val at: Int, val home: Boolean, val pts: Int, val text: String)

    private data class Team(val id: String, val name: String, val abbr: String, val rank: Int? = null, val record: String? = null, val color: String? = null)

    private data class Script(
        val id: String,
        val away: Team,
        val home: Team,
        val scores: List<Score>,
        /** Real seconds into the loop this game starts, so games sit at different stages. */
        val offset: Int,
        val oddsFavoriteHome: Boolean? = null,
        val conference: Boolean = false,
        val note: String? = null,
    ) {
        val end: Int get() = maxOf(REGULATION, (scores.maxOfOrNull { it.at } ?: 0) + if (scores.any { it.at > REGULATION }) 30 else 0)
    }

    private val start = START
    /** For tests: the clock. */
    internal var nowMs: () -> Long = { System.currentTimeMillis() }

    private fun logo(id: String) = if (league == League.NFL) "https://a.espncdn.com/i/teamlogos/nfl/500/$id.png"
        else "https://a.espncdn.com/i/teamlogos/ncaa/500/$id.png"

    private val scripts: List<Script> = if (league == League.NFL) nflScripts() else cfbScripts()

    override suspend fun scoreboard(week: Week?, conference: Conference, season: Int?): Scoreboard {
        val now = (nowMs() - start) / 1000.0
        return Scoreboard(season = 2026, currentWeek = DEMO_WEEK, weeks = listOf(DEMO_WEEK), games = scripts.map { gameAt(it, now) })
    }

    override suspend fun scoreTimeline(eventId: String): List<Pair<Int, Int>> {
        val s = scripts.firstOrNull { it.id == eventId } ?: return emptyList()
        val t = gameSeconds(s, (nowMs() - start) / 1000.0) ?: return emptyList()
        var a = 0; var h = 0
        return s.scores.filter { it.at <= t }.map { if (it.home) h += it.pts else a += it.pts; a to h }
    }

    override suspend fun gameDetail(eventId: String): GameDetail {
        val s = scripts.first { it.id == eventId }
        val now = (nowMs() - start) / 1000.0
        val g = gameAt(s, now)
        val t = gameSeconds(s, now) ?: -1.0
        var a = 0; var h = 0
        val plays = s.scores.filter { it.at <= t }.map { sc ->
            if (sc.home) h += sc.pts else a += sc.pts
            val team = if (sc.home) s.home else s.away
            val (period, clock) = periodClock(sc.at.toDouble())
            ScoringPlay(team.id, logo(team.id), sc.text, "${team.name} ${sc.text.lowercase()}", period, clock?.let(::clockText), "$a", "$h")
        }
        return GameDetail(g, plays, emptyList(), emptyList(), location = "Demo Stadium", attendance = null, odds = null)
    }

    override suspend fun divisions(): Map<String, String> =
        if (league == League.NFL) mapOf(
            "kc" to "AFC West", "den" to "AFC West", "lv" to "AFC West",
            "bal" to "AFC North", "pit" to "AFC North", "cle" to "AFC North",
            "buf" to "AFC East", "mia" to "AFC East", "phi" to "NFC East", "dal" to "NFC East",
        ) else emptyMap()

    // ---- The clock ----

    /** Game seconds elapsed for [s] at [now] real seconds, or null before kickoff; past the end means final. */
    private fun gameSeconds(s: Script, now: Double): Double? {
        val live = s.end / SPEED
        val cycle = PRE_SECONDS + live + FINAL_SECONDS
        val phase = ((now + s.offset) % cycle + cycle) % cycle
        if (phase < PRE_SECONDS) return null
        return ((phase - PRE_SECONDS) * SPEED).coerceAtMost(s.end.toDouble() + 1)
    }

    private fun periodClock(t: Double): Pair<Int, Double?> =
        if (t >= REGULATION) 5 to null
        else (t / 900).toInt().coerceAtMost(3) + 1 to (900 - t % 900)

    private fun clockText(sec: Double): String = "%d:%02d".format(sec.toInt() / 60, sec.toInt() % 60)

    private fun gameAt(s: Script, now: Double): Game {
        val t = gameSeconds(s, now)
        val done = t != null && t > s.end
        val state = when { t == null -> GameState.PRE; done -> GameState.FINAL; else -> GameState.LIVE }
        val upTo = t ?: -1.0
        val shown = s.scores.filter { it.at <= upTo }
        val a = shown.filter { !it.home }.sumOf { it.pts }
        val h = shown.filter { it.home }.sumOf { it.pts }
        val ot = s.scores.any { it.at > REGULATION }
        // Who has the ball: whoever received the last kickoff, i.e. not the last team to score
        // (the away team takes the opening kickoff).
        val homeBall = state == GameState.LIVE && (shown.lastOrNull()?.let { !it.home } ?: false)
        val awayBall = state == GameState.LIVE && !homeBall
        fun lines(home: Boolean): List<String> {
            if (t == null) return emptyList()
            val periods = if (t >= REGULATION) 5 else (t / 900).toInt() + 1
            return (1..periods.coerceAtMost(if (ot) 5 else 4)).map { p ->
                "${shown.filter { it.home == home && (if (p == 5) it.at >= REGULATION else it.at / 900 + 1 == p && it.at < REGULATION) }.sumOf { it.pts }}"
            }
        }
        val (period, clock) = if (t == null) 0 to null else periodClock(t.coerceAtMost(s.end.toDouble()))
        val status = when (state) {
            GameState.PRE -> "Kickoff soon"
            GameState.FINAL -> if (ot) "Final/OT" else "Final"
            else -> if (clock == null) "OT" else "${clockText(clock)} - ${ordinal(period)}"
        }
        fun team(tm: Team, home: Boolean, score: Int) = TeamScore(
            id = tm.id, name = tm.name, shortName = tm.name, abbreviation = tm.abbr, logoUrl = logo(tm.id), color = tm.color,
            score = if (state == GameState.PRE) null else "$score", rank = tm.rank, record = tm.record, isHome = home,
            isWinner = done && (if (home) h > a else a > h), hasPossession = if (home) homeBall else awayBall, lineScores = lines(home),
        )
        return Game(
            id = s.id,
            startTime = Instant.now().plusSeconds(if (state == GameState.PRE) 60 else -3600),
            state = state,
            statusDetail = status,
            away = team(s.away, false, a),
            home = team(s.home, true, h),
            broadcast = "Demo",
            venue = "Demo Stadium",
            situation = null,
            period = period.takeIf { it > 0 },
            clockSeconds = clock ?: 0.0,
            conferenceGame = s.conference,
            note = s.note,
            oddsFavoriteId = s.oddsFavoriteHome?.let { if (it) s.home.id else s.away.id },
        )
    }

    private fun ordinal(n: Int) = when (n) { 1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th" }

    // ---- The games ----

    private fun td(at: Int, home: Boolean) = Score(at, home, 7, "Touchdown")
    private fun fg(at: Int, home: Boolean) = Score(at, home, 3, "Field Goal")

    private fun cfbScripts() = listOf(
        // Seesaw: the lead swaps all game, then overtime.
        Script(
            "demo-seesaw", Team("213", "Penn State", "PSU", 9, "9-2"), Team("87", "Notre Dame", "ND", 11, "9-2"),
            listOf(td(300, false), td(700, true), fg(1100, true), td(1500, false), td(1900, true), fg(2300, false),
                td(2700, false), td(3000, true), fg(3300, true), fg(3540, false), td(3700, false), td(3790, true), Score(3900, true, 6, "Touchdown")),
            offset = 0, oddsFavoriteHome = true,
        ),
        // Shootout: touchdown for touchdown.
        Script(
            "demo-shootout", Team("2483", "Oregon", "ORE", 14, "9-2"), Team("30", "USC", "USC", 19, "8-3"),
            listOf(td(200, false), td(420, true), td(700, false), td(950, true), td(1250, false), td(1500, true), td(1800, false),
                td(2050, true), td(2400, false), td(2650, true), fg(3000, false), td(3350, true), td(3520, false)),
            offset = 45, oddsFavoriteHome = false, conference = true,
        ),
        // Defensive battle between top-10 teams.
        Script(
            "demo-defense", Team("61", "Georgia", "UGA", 3, "10-1"), Team("333", "Alabama", "ALA", 6, "9-2"),
            listOf(fg(800, true), fg(1700, false), fg(2400, false), fg(3200, true), fg(3470, true)),
            offset = 90, oddsFavoriteHome = false, conference = true, note = "SEC Championship",
        ),
        // Comeback from 21 down.
        Script(
            "demo-comeback", Team("2633", "Tennessee", "TENN", 16, "8-3"), Team("145", "Ole Miss", "MISS", 22, "8-3"),
            listOf(td(300, true), td(800, true), td(1400, true), td(1950, false), td(2500, false), td(3050, false), fg(3480, false)),
            offset = 135, oddsFavoriteHome = true, conference = true,
        ),
        // Upset: unranked Iowa against #4 Ohio State (orange while Ohio State is barely ahead, red once Iowa leads).
        Script(
            "demo-upset", Team("2294", "Iowa", "IOWA", null, "7-4"), Team("194", "Ohio State", "OSU", 4, "10-1"),
            listOf(fg(500, false), td(1300, true), td(2000, false), td(2600, false), fg(3300, true)),
            offset = 20, oddsFavoriteHome = true,
        ),
        // Blowout: rests.
        Script(
            "demo-blowout", Team("2306", "Kansas State", "KSU", null, "6-5"), Team("251", "Texas", "TEX", 2, "10-1"),
            listOf(td(250, true), td(700, true), fg(1100, false), td(1400, true), td(1800, true), td(2500, true), td(3100, true)),
            offset = 65, oddsFavoriteHome = true,
        ),
        // An ordinary game.
        Script(
            "demo-ordinary", Team("275", "Wisconsin", "WIS", null, "6-5"), Team("228", "Clemson", "CLEM", null, "7-4"),
            listOf(td(600, true), fg(1300, false), td(2100, true), td(2900, false), fg(3300, true)),
            offset = 110, oddsFavoriteHome = true,
        ),
        // Pregame green: the odds like the lower-ranked team.
        Script(
            "demo-pregame", Team("2390", "Miami", "MIA", 18, "9-2"), Team("99", "LSU", "LSU", 12, "8-3"),
            listOf(td(500, false), fg(1200, true), td(2200, false), td(3000, true)),
            offset = 150, oddsFavoriteHome = false,
        ),
    )

    private fun nflScripts() = listOf(
        // Division seesaw.
        Script(
            "demo-nfl-seesaw", Team("kc", "Chiefs", "KC", record = "8-3"), Team("den", "Broncos", "DEN", record = "7-4"),
            listOf(td(400, false), fg(900, true), td(1300, true), fg(1700, false), td(2100, false), td(2500, true), fg(2900, true), fg(3200, false), td(3500, true)),
            offset = 0, oddsFavoriteHome = false,
        ),
        // Upset: the favored Browns fall behind the Raiders.
        Script(
            "demo-nfl-upset", Team("lv", "Raiders", "LV", record = "2-9"), Team("cle", "Browns", "CLE", record = "9-2"),
            listOf(fg(1000, true), fg(1500, false), td(1790, true), td(2000, false), td(2600, false), td(3000, false), fg(3400, true)),
            offset = 50, oddsFavoriteHome = true,
        ),
        // Defensive battle between winning teams.
        Script(
            "demo-nfl-defense", Team("bal", "Ravens", "BAL", record = "9-2"), Team("pit", "Steelers", "PIT", record = "8-3"),
            listOf(fg(900, false), fg(2000, true), fg(3100, true), fg(3480, false)),
            offset = 100, oddsFavoriteHome = false,
        ),
        // Shootout.
        Script(
            "demo-nfl-shootout", Team("buf", "Bills", "BUF", record = "8-3"), Team("mia", "Dolphins", "MIA", record = "6-5"),
            listOf(td(250, false), td(600, true), td(950, false), td(1300, true), td(1700, false), td(2050, true), td(2500, false), td(2900, true), td(3350, false)),
            offset = 140, oddsFavoriteHome = false,
        ),
        // Blowout.
        Script(
            "demo-nfl-blowout", Team("dal", "Cowboys", "DAL", record = "3-8"), Team("phi", "Eagles", "PHI", record = "9-2"),
            listOf(td(300, true), td(900, true), td(1500, true), fg(2000, false), td(2600, true)),
            offset = 30, oddsFavoriteHome = true,
        ),
    )

    companion object {
        private const val REGULATION = 3600
        /** Game seconds per real second: a game in about three minutes. */
        private const val SPEED = 20.0
        private const val PRE_SECONDS = 12
        private const val FINAL_SECONDS = 25
        private val DEMO_WEEK = Week("Demo", "Sample games", 1, 2, null, null)
        /** Shared by every league's demo, so switching tabs doesn't restart the games. */
        private val START = System.currentTimeMillis()
        val LEAGUES = setOf(League.COLLEGE_FOOTBALL, League.NFL)
    }
}
