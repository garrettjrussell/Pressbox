package com.scorecheck.app.data

import kotlin.math.abs
import kotlin.math.pow

/** How many hot games to expect: the heat a live game needs to count as hot. */
enum class HotSensitivity(val label: String, val threshold: Int, val note: String) {
    FEWER("Fewer", 68, "Only the wildest finishes"),
    NORMAL("Normal", 55, "Close, late games, and rivalries"),
    MORE("More", 44, "Anything getting interesting");

    companion object {
        val DEFAULT = NORMAL
    }
}

/** How a live game rates, 0 to 100, and the reasons, best first ("Division rivals", "2 lead changes"). */
data class Heat(val score: Int, val reasons: List<String>) {
    fun isHot(sensitivity: HotSensitivity) = score >= sensitivity.threshold
}

/**
 * Rates how exciting a live game is right now, from what the scoreboard already says.
 *
 *  - Game state (up to 66): how close it is, scaled to the sport (a one-score football game, a
 *    5-point basketball game, a 2-run baseball game, a 2-goal soccer game), weighted by how
 *    late it is. Early games barely register; a tie in the last minutes is nearly hot on its own.
 *  - Overtime, extra innings or extra time: +20.
 *  - Lead changes, counted period by period from the line score: +6 each, up to +18.
 *  - Importance, scaled down when the game isn't close (a lopsided rivalry isn't hot):
 *    division rivals +14, conference game +10 (college) or +8 (MLS), ranked matchup +10 (+5 more
 *    when both are top 10) or one ranked team +4, an upset brewing +12, one of your teams +10.
 *
 * Division and conference games therefore outrank otherwise equal games, as asked.
 * Two teams with losing records rate low: the total is cut to 60%.
 */
object Hotness {
    /**
     * "Divisional" for two teams in the same division (NFL, NBA, MLB), "Conference" for a college
     * conference game or two MLS teams in the same conference; null otherwise. Shown on every game,
     * finished ones included.
     */
    fun matchupLabel(game: Game, league: League, divisions: Map<String, String>): String? {
        val a = divisions[game.away.id]
        val same = a != null && a == divisions[game.home.id]
        return when {
            league == League.MLS -> if (same) "Conference" else null
            same -> "Divisional"
            game.conferenceGame && (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) -> "Conference"
            else -> null
        }
    }

    /** [divisions]: team id → division (or conference) name, for the pro leagues. */
    fun of(
        game: Game,
        league: League,
        divisions: Map<String, String> = emptyMap(),
        favoriteIds: Set<String> = emptySet(),
        boostFavorites: Boolean = true,
    ): Heat? {
        if (game.state != GameState.LIVE) return null
        val away = game.away.score?.toIntOrNull() ?: return null
        val home = game.home.score?.toIntOrNull() ?: return null
        val margin = abs(away - home)
        val reasons = mutableListOf<Pair<Int, String>>()

        // 1 when tied, easing off gently for small margins and reaching 0 at two and a half "scores".
        val closeness = 1.0 - (margin / (closeUnit(league) * 2.5)).coerceIn(0.0, 1.0).pow(1.5)
        val progress = progress(game, league)
        val lateness = 0.35 + 0.65 * progress.coerceIn(0.0, 1.0).pow(1.5)
        val state = 66.0 * closeness * lateness
        if (closeness >= 0.8 && progress >= 0.75) reasons += 30 to if (margin == 0) "Tied late" else "Close finish"

        var bonus = 0.0
        if (inOvertime(game, league)) {
            bonus += 20
            reasons += 40 to when {
                league == League.MLB -> "Extra innings"
                league == League.MLS -> "Extra time"
                else -> "Overtime"
            }
        }
        val changes = leadChanges(game)
        if (changes > 0) {
            bonus += minOf(changes * 6, 18)
            reasons += 20 to if (changes == 1) "1 lead change" else "$changes lead changes"
        }

        var importance = 0.0
        val awayDiv = divisions[game.away.id]
        val sameGroup = awayDiv != null && awayDiv == divisions[game.home.id]
        when {
            league == League.MLS && sameGroup -> { importance += 8; reasons += 15 to "Conference rivals" }
            sameGroup -> { importance += 14; reasons += 25 to "Division rivals" }
            game.conferenceGame && (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) -> {
                importance += 10; reasons += 15 to "Conference game"
            }
        }
        val ra = game.away.rank
        val rh = game.home.rank
        when {
            ra != null && rh != null -> {
                importance += 10 + if (ra <= 10 && rh <= 10) 5 else 0
                reasons += 22 to if (ra <= 10 && rh <= 10) "Top-10 matchup" else "Ranked matchup"
            }
            ra != null || rh != null -> importance += 4
        }
        if (upsetAlert(game, league)) { importance += 12; reasons += 35 to "Upset alert" }
        if (boostFavorites && game.involvesAny(favoriteIds)) { importance += 10; reasons += 10 to "Your team" }

        val score = (state + bonus + importance * (0.4 + 0.6 * closeness)) * losingDamp(game, league)
        return Heat(score.toInt().coerceIn(0, 100), reasons.sortedByDescending { it.first }.map { it.second })
    }

    /**
     * Upcoming games worth watching: the stakes before kickoff. Two ranked teams (+30, +15 more when
     * both are top 10), division rivals (+20) or a conference game (+10), two winning teams (+25)
     * with similar records (+10), one of your teams (+15). Tagged Hot when it clears the same
     * thresholds as live games. Never notifies: alerts are for live games.
     */
    fun preview(
        game: Game,
        league: League,
        divisions: Map<String, String> = emptyMap(),
        favoriteIds: Set<String> = emptySet(),
        boostFavorites: Boolean = true,
    ): Heat? {
        if (game.state != GameState.PRE) return null
        val reasons = mutableListOf<Pair<Int, String>>()
        var score = 0
        val ra = game.away.rank
        val rh = game.home.rank
        if (ra != null && rh != null) {
            val top10 = ra <= 10 && rh <= 10
            score += 30 + if (top10) 15 else 0
            reasons += 40 to if (top10) "Top-10 matchup" else "Ranked matchup"
        }
        when (matchupLabel(game, league, divisions)) {
            "Divisional" -> { score += 20; reasons += 30 to "Division rivals" }
            "Conference" -> { score += 10; reasons += 20 to "Conference game" }
        }
        val pa = winPct(game.away.record, league)
        val ph = winPct(game.home.record, league)
        if (pa != null && ph != null && pa >= 0.6 && ph >= 0.6) {
            score += 25
            if (abs(pa - ph) <= 0.1) score += 10
            reasons += 35 to "Two winning teams"
        }
        if (boostFavorites && game.involvesAny(favoriteIds)) { score += 15; reasons += 10 to "Your team" }
        if (score == 0) return null
        score = (score * losingDamp(game, league)).toInt()
        return Heat(score.coerceIn(0, 100), reasons.sortedByDescending { it.first }.map { it.second })
    }

    /**
     * The favorite is losing: a ranked team trailing an unranked or lower-ranked one, or a team
     * with a clearly better record trailing, from late in the first half on (40% of the game).
     * Shown as its own tag on live cards, and counts toward the heat.
     */
    fun upsetAlert(game: Game, league: League): Boolean {
        if (game.state != GameState.LIVE) return false
        val away = game.away.score?.toIntOrNull() ?: return false
        val home = game.home.score?.toIntOrNull() ?: return false
        return progress(game, league) >= UPSET_FROM && upsetBrewing(game, league, away, home)
    }

    private const val UPSET_FROM = 0.4

    /** A finished game the underdog won (by ranking or record, as for live upset alerts). */
    fun upsetResult(game: Game, league: League): Boolean {
        if (game.state != GameState.FINAL) return false
        val away = game.away.score?.toIntOrNull() ?: return false
        val home = game.home.score?.toIntOrNull() ?: return false
        return upsetBrewing(game, league, away, home)
    }

    /** Live upset alert or finished upset: whichever applies. */
    fun upset(game: Game, league: League): Boolean = upsetAlert(game, league) || upsetResult(game, league)

    /**
     * Two teams with losing records (both under .500) rate low: their heat is cut to 60%, so only a
     * wild finish (overtime, a tie at the end with lead changes) still gets them tagged.
     */
    internal fun losingDamp(game: Game, league: League): Double {
        val a = winPct(game.away.record, league) ?: return 1.0
        val h = winPct(game.home.record, league) ?: return 1.0
        return if (a < 0.5 && h < 0.5) LOSING_DAMP else 1.0
    }

    private const val LOSING_DAMP = 0.6

    /** One "score" of margin in each sport. */
    private fun closeUnit(league: League): Double = when (league) {
        League.COLLEGE_FOOTBALL, League.NFL -> 8.0
        League.COLLEGE_BASKETBALL, League.NBA -> 5.0
        League.MLB -> 2.0
        League.MLS -> 2.0
    }

    /** How far through regulation the game is, 0 to 1 (more than 1 in overtime). */
    internal fun progress(game: Game, league: League): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return when (league) {
            League.COLLEGE_FOOTBALL, League.NFL -> ((p - 1) * 900 + (900 - clock).coerceIn(0.0, 900.0)) / 3600.0
            League.NBA -> ((p - 1) * 720 + (720 - clock).coerceIn(0.0, 720.0)) / 2880.0
            League.COLLEGE_BASKETBALL -> ((p - 1) * 1200 + (1200 - clock).coerceIn(0.0, 1200.0)) / 2400.0
            League.MLB -> (p - 0.5) / 9.0
            League.MLS -> clock / 5400.0                                  // clock counts up in soccer
        }
    }

    private fun inOvertime(game: Game, league: League): Boolean {
        val p = game.period ?: return false
        return p > league.regulationPeriods || (league == League.MLS && (game.clockSeconds ?: 0.0) > 5400.0 + 600)
    }

    /** Lead changes between periods: how often the leader at the end of a period differs from the last one. */
    internal fun leadChanges(game: Game): Int {
        val a = game.away.lineScores.map { it.toDoubleOrNull() ?: 0.0 }
        val h = game.home.lineScores.map { it.toDoubleOrNull() ?: 0.0 }
        var ta = 0.0; var th = 0.0
        var leader = 0
        var changes = 0
        for (i in 0 until maxOf(a.size, h.size)) {
            ta += a.getOrElse(i) { 0.0 }; th += h.getOrElse(i) { 0.0 }
            val now = when { ta > th -> 1; th > ta -> -1; else -> 0 }
            if (now != 0) {
                if (leader != 0 && now != leader) changes++
                leader = now
            }
        }
        return changes
    }

    /**
     * The team expected to win is behind: a ranked team trailing an unranked or lower-ranked
     * one (college), or a team with a clearly better record trailing (pros).
     */
    private fun upsetBrewing(game: Game, league: League, away: Int, home: Int): Boolean {
        if (away == home) return false
        val leading = if (away > home) game.away else game.home
        val trailing = if (away > home) game.home else game.away
        val tr = trailing.rank
        if (tr != null) {
            // Any ranked team losing to an unranked or lower-ranked one.
            val lr = leading.rank
            return lr == null || lr > tr
        }
        val tp = winPct(trailing.record, league) ?: return false
        val lp = winPct(leading.record, league) ?: return false
        return tp - lp >= 0.2
    }

    /** Share of games won, ties or draws counting half. MLS records read wins-draws-losses. */
    private fun winPct(record: String?, league: League): Double? {
        val parts = record?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (parts.size < 2) return null
        val games = parts.sum().takeIf { it >= 4 } ?: return null              // too early to judge
        val halves = if (league == League.MLS) parts[1] else parts.getOrNull(2) ?: 0
        return (parts[0] + halves * 0.5) / games
    }
}
