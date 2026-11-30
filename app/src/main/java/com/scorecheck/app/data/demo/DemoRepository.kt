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
 * Demo mode: made-up football games that play out on a loop, about twelve minutes each (5 game
 * seconds every real second), so the excitement heartbeat and upset tags can be watched changing.
 * Each game is scripted to show one thing: a seesaw into overtime, a shootout, a defensive battle,
 * a comeback, an upset (orange, then red), a blowout, an ordinary game, a green pregame upset.
 * Standings, rankings and schedules still come from ESPN.
 */
class DemoRepository(private val league: League) : ScoresRepository(league) {

    /** One scoring play: when (game seconds from kickoff; past 3600 is overtime), who, how many. */
    private data class Score(val at: Int, val home: Boolean, val pts: Int, val text: String)

    private data class Team(val id: String, val name: String, val abbr: String, val rank: Int? = null, val record: String? = null, val color: String? = null, val conf: String? = null)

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
        val phase = ((now + s.offset * OFFSET_SCALE) % cycle + cycle) % cycle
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
        // The drive in progress: who has the ball and where (the field and the possession football).
        val drive = if (state == GameState.LIVE && t != null) driveAt(s, t) else null
        val homeBall = drive?.home == true
        val awayBall = drive?.home == false
        val field = drive?.let { fieldOf(s, it, t!!) }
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
            conferenceId = tm.conf,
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
            situation = field?.let { f -> listOfNotNull(f.downText, f.possessionText?.let { "at $it" }).joinToString(" ").ifBlank { null } },
            field = field,
            period = period.takeIf { it > 0 },
            clockSeconds = clock ?: 0.0,
            conferenceGame = s.conference,
            note = s.note,
            oddsFavoriteId = s.oddsFavoriteHome?.let { if (it) s.home.id else s.away.id },
        )
    }

    /** One drive: [home] has the ball from [t0] to [t1] (game seconds), going from [fromYtg] to [toYtg] yards to go. */
    private data class Drive(val home: Boolean, val t0: Double, val t1: Double, val fromYtg: Int, val toYtg: Int)

    /**
     * The drive under way at [t]. Between scores, the team that received the kickoff (not the last
     * to score; the away team to start) drives from its 25. If it scores next, that's one drive to
     * the end zone (a field goal stops at the 18); if the other team scores next, it punts halfway
     * through and the other team drives in from its 20. After the last score, one long drive stalls.
     */
    private fun driveAt(s: Script, t: Double): Drive? {
        var t0 = 0.0
        var lastHome: Boolean? = null
        for (sc in s.scores) {
            val receiving = lastHome?.let { !it } ?: false
            val end = if (sc.pts == 3) 18 else 0
            if (t < sc.at) {
                return if (sc.home == receiving) Drive(receiving, t0, sc.at.toDouble(), 75, end)
                else {
                    val mid = (t0 + sc.at) / 2
                    if (t < mid) Drive(receiving, t0, mid, 75, 42) else Drive(sc.home, mid, sc.at.toDouble(), 80, end)
                }
            }
            t0 = sc.at.toDouble(); lastHome = sc.home
        }
        return Drive(lastHome?.let { !it } ?: false, t0, s.end.toDouble(), 75, 38)
    }

    /** The drive as a field: ball spot, down and distance, play by play (a play every few game seconds). */
    private fun fieldOf(s: Script, d: Drive, t: Double): com.scorecheck.app.data.FieldState {
        val plays = 9
        val f = ((t - d.t0) / (d.t1 - d.t0)).coerceIn(0.0, 1.0)
        val k = (f * plays).toInt().coerceAtMost(plays - 1)
        val ytg = d.fromYtg - (d.fromYtg - d.toYtg) * k / plays
        val down = k % 3 + 1
        val gained = (d.fromYtg - d.toYtg) / plays
        val distance = if (ytg <= 10) ytg.coerceAtLeast(1) else (10 - (down - 1) * gained.coerceAtMost(4)).coerceAtLeast(1)
        val offense = if (d.home) s.home else s.away
        val defense = if (d.home) s.away else s.home
        // Yard lines run from the home goal line: home attacks toward 100, away toward 0.
        val yardLine = if (d.home) 100 - ytg else ytg
        val spot = when {
            ytg == 50 -> "50"
            ytg > 50 -> "${offense.abbr} ${100 - ytg}"
            else -> "${defense.abbr} $ytg"
        }
        val downWord = when (down) { 1 -> "1st"; 2 -> "2nd"; else -> "3rd" }
        val downText = if (ytg <= 10) "$downWord & Goal" else "$downWord & $distance"
        return com.scorecheck.app.data.FieldState(
            yardLine = yardLine,
            possessionId = offense.id,
            down = down,
            distance = distance,
            possessionText = spot,
            downText = downText,
            isRedZone = ytg <= 20,
            driveStart = if (d.home) 100 - d.fromYtg else d.fromYtg,
            driveSummary = "${k + 1} plays, ${d.fromYtg - ytg} yards",
            lastPlay = if (k == 0) "${offense.name} take over at their own ${100 - d.fromYtg}" else "${offense.name} gain $gained yards",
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
            "demo-shootout", Team("2483", "Oregon", "ORE", 14, "9-2", conf = "5"), Team("30", "USC", "USC", 19, "8-3", conf = "5"),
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
            "demo-comeback", Team("2633", "Tennessee", "TENN", 16, "8-3", conf = "8"), Team("145", "Ole Miss", "MISS", 22, "8-3", conf = "8"),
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
        /** Game seconds per real second: a game in about twelve minutes. */
        private const val SPEED = 5.0
        private const val PRE_SECONDS = 30
        private const val FINAL_SECONDS = 60
        /** The scripts' start offsets were set for a 20x clock; stretch them to keep games staggered. */
        private const val OFFSET_SCALE = 4
        private val DEMO_WEEK = Week("Demo", "Sample games", 1, 2, null, null)
        /** Shared by every league's demo, so switching tabs doesn't restart the games. */
        private val START = System.currentTimeMillis()
        val LEAGUES = setOf(League.COLLEGE_FOOTBALL, League.NFL)
    }
}
