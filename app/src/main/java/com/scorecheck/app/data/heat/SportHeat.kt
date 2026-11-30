package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.Heat
import com.scorecheck.app.data.HotSensitivity
import com.scorecheck.app.data.League
import kotlin.math.abs
import kotlin.math.pow

/**
 * The Hot and Upset rules for one sport. Each sport has its own file ([CollegeFootballHeat],
 * [NflHeat], [CollegeBasketballHeat], [NbaHeat], [MlbHeat], [MlsHeat]) that sets every number
 * below, so one sport can be tuned without touching the others. The recipe itself lives here:
 *
 * Live games, 0 to 100:
 *  - Game state (up to [maxStateHeat]): how close it is ([closeUnit] is one "score" of margin;
 *    closeness reaches 0 at [closeSpan] scores), weighted by how late it is (early games count
 *    [earlyWeight] of the full amount).
 *  - Overtime: [overtimeBonus]. Lead changes: [leadChangeBonus] each, up to [leadChangeMax].
 *  - Importance, scaled down when the game isn't close: the matchup ([matchupBonus]), rankings
 *    ([bothRankedBonus] + [top10Bonus], or [oneRankedBonus]), an upset alert ([upsetBonus]),
 *    one of your teams ([favoriteBonus]).
 *  - Both teams under .500: the total is multiplied by [losingDamp].
 *  - An upset alert is always hot when [upsetAlwaysHot], until the favorite gets back in front.
 *
 * Upcoming games: the stakes only ([preview]). Finished games: never hot.
 */
abstract class SportHeat(val league: League) {

    // ---- Game state -------------------------------------------------------------------------

    /** Most heat the score and clock alone can give. */
    open val maxStateHeat = 66.0
    /** One "score" of margin: a touchdown, a couple of baskets, a couple of runs or goals. */
    abstract val closeUnit: Double
    /** Closeness reaches 0 at this many scores of margin. */
    open val closeSpan = 2.5
    /** How much an early game counts, 0 to 1; it climbs to the full amount at the end. */
    open val earlyWeight = 0.35
    /** "Tied late" / "Close finish" from this far through the game. */
    open val lateFrom = 0.75

    /** How far through regulation the game is, 0 to 1 (more than 1 in overtime). */
    abstract fun progress(game: Game): Double

    open fun inOvertime(game: Game): Boolean = (game.period ?: 0) > league.regulationPeriods
    open val overtimeLabel = "Overtime"
    open val overtimeBonus = 20.0
    open val leadChangeBonus = 6
    open val leadChangeMax = 18

    // ---- Importance ---------------------------------------------------------------------------

    /** "Divisional", "Conference" or null: the label shown on the game, finished ones included. */
    abstract fun matchupLabel(game: Game, divisions: Map<String, String>): String?
    /** Heat a matchup (division or conference game) adds to a live game, and the reason shown. */
    open val matchupBonus = 0.0
    open val matchupReason = ""

    open val bothRankedBonus = 10.0
    open val top10Bonus = 5.0
    open val oneRankedBonus = 4.0
    open val upsetBonus = 12.0
    open val favoriteBonus = 10.0

    // ---- Upsets -------------------------------------------------------------------------------

    /** Upset alerts start this far through the game (0.4: late in the first half). */
    open val upsetFrom = 0.4
    /** A ranked team losing to one at least this many spots lower (or unranked) is an upset. */
    open val upsetRankGap = 1
    /** Unranked teams: the loser's win percentage has to be this much better than the winner's. */
    open val upsetRecordGap = 0.2
    /** #1 losing is always an upset, whoever they play (no [upsetRankGap] needed). */
    open val numberOneAlwaysFavored = false
    /**
     * Orange "close" alerts: the favorite tied or ahead by at most this many points. Below 0: off,
     * and a tie counts as a full (red) upset alert.
     */
    open val upsetCloseMargin = -1
    /** Green pregame alert when the sportsbook favors the lower-ranked team. */
    open val pregameUpsets = false
    /** A live upset alert is always tagged Hot, at every sensitivity. */
    open val upsetAlwaysHot = true

    // ---- Records ------------------------------------------------------------------------------

    /** Both teams below .500: the heat is multiplied by this. */
    open val losingDamp = 0.6
    /** Records with fewer games than this are too early to judge. */
    open val minGamesForRecord = 4

    /** Share of games won, ties counting half. Records read wins-losses(-ties). */
    open fun winPct(record: String?): Double? {
        val parts = record?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (parts.size < 2) return null
        val games = parts.sum().takeIf { it >= minGamesForRecord } ?: return null
        return (parts[0] + (parts.getOrNull(2) ?: 0) * 0.5) / games
    }

    // ---- Upcoming games -----------------------------------------------------------------------

    open val previewBothRanked = 30
    open val previewTop10 = 15
    open val previewMatchupBonus = 0
    /** Both teams winning at least this share of games... */
    open val previewWinningPct = 0.6
    open val previewWinning = 25
    /** ...and more still when their records are this close. */
    open val previewSimilarGap = 0.1
    open val previewSimilar = 10
    open val previewFavorite = 15

    // ---- The recipe ---------------------------------------------------------------------------

    fun of(game: Game, divisions: Map<String, String>, favoriteIds: Set<String>, boostFavorites: Boolean): Heat? {
        if (game.state != GameState.LIVE) return null
        val away = game.away.score?.toIntOrNull() ?: return null
        val home = game.home.score?.toIntOrNull() ?: return null
        val margin = abs(away - home)
        val reasons = mutableListOf<Pair<Int, String>>()

        // 1 when tied, easing off gently for small margins and reaching 0 at closeSpan scores.
        val closeness = 1.0 - (margin / (closeUnit * closeSpan)).coerceIn(0.0, 1.0).pow(1.5)
        val progress = progress(game)
        val lateness = earlyWeight + (1 - earlyWeight) * progress.coerceIn(0.0, 1.0).pow(1.5)
        val state = maxStateHeat * closeness * lateness
        if (closeness >= 0.8 && progress >= lateFrom) reasons += 30 to if (margin == 0) "Tied late" else "Close finish"

        var bonus = 0.0
        if (inOvertime(game)) { bonus += overtimeBonus; reasons += 40 to overtimeLabel }
        val changes = leadChanges(game)
        if (changes > 0) {
            bonus += minOf(changes * leadChangeBonus, leadChangeMax)
            reasons += 20 to if (changes == 1) "1 lead change" else "$changes lead changes"
        }

        var importance = 0.0
        if (matchupLabel(game, divisions) != null && matchupBonus > 0) {
            importance += matchupBonus; reasons += 25 to matchupReason
        }
        val ra = game.away.rank
        val rh = game.home.rank
        when {
            ra != null && rh != null -> {
                val top10 = ra <= 10 && rh <= 10
                importance += bothRankedBonus + if (top10) top10Bonus else 0.0
                reasons += 22 to if (top10) "Top-10 matchup" else "Ranked matchup"
            }
            ra != null || rh != null -> importance += oneRankedBonus
        }
        val upsetOn = upsetAlert(game)
        if (upsetOn) { importance += upsetBonus; reasons += 35 to "Upset alert" }
        if (boostFavorites && game.involvesAny(favoriteIds)) { importance += favoriteBonus; reasons += 10 to "Your team" }

        var score = (state + bonus + importance * (0.4 + 0.6 * closeness)) * damp(game)
        if (upsetOn && upsetAlwaysHot) score = maxOf(score, ALWAYS_HOT.toDouble())
        return Heat(score.toInt().coerceIn(0, 100), reasons.sortedByDescending { it.first }.map { it.second })
    }

    fun preview(game: Game, divisions: Map<String, String>, favoriteIds: Set<String>, boostFavorites: Boolean): Heat? {
        if (game.state != GameState.PRE) return null
        val reasons = mutableListOf<Pair<Int, String>>()
        var score = 0
        val ra = game.away.rank
        val rh = game.home.rank
        if (ra != null && rh != null) {
            val top10 = ra <= 10 && rh <= 10
            score += previewBothRanked + if (top10) previewTop10 else 0
            reasons += 40 to if (top10) "Top-10 matchup" else "Ranked matchup"
        }
        if (matchupLabel(game, divisions) != null && previewMatchupBonus > 0) {
            score += previewMatchupBonus; reasons += 30 to matchupReason
        }
        val pa = winPct(game.away.record)
        val ph = winPct(game.home.record)
        if (pa != null && ph != null && pa >= previewWinningPct && ph >= previewWinningPct) {
            score += previewWinning
            if (abs(pa - ph) <= previewSimilarGap) score += previewSimilar
            reasons += 35 to "Two winning teams"
        }
        if (boostFavorites && game.involvesAny(favoriteIds)) { score += previewFavorite; reasons += 10 to "Your team" }
        if (score == 0) return null
        return Heat((score * damp(game)).toInt().coerceIn(0, 100), reasons.sortedByDescending { it.first }.map { it.second })
    }

    /** Live and far enough in, with the favorite behind, tied, or (orange) barely ahead. */
    fun upsetAlert(game: Game): Boolean = upsetLevel(game).let { it == com.scorecheck.app.data.UpsetLevel.ON || it == com.scorecheck.app.data.UpsetLevel.CLOSE }

    /** How the upset is going right now, or null for none. See [com.scorecheck.app.data.UpsetLevel]. */
    fun upsetLevel(game: Game): com.scorecheck.app.data.UpsetLevel? {
        val fav = favorite(game) ?: return null
        val other = if (fav === game.away) game.home else game.away
        return when (game.state) {
            GameState.PRE ->
                if (pregameUpsets && game.oddsFavoriteId != null && game.oddsFavoriteId == other.id) com.scorecheck.app.data.UpsetLevel.PREGAME else null
            GameState.LIVE -> {
                val mine = fav.score?.toIntOrNull() ?: return null
                val theirs = other.score?.toIntOrNull() ?: return null
                if (progress(game) < upsetFrom) return null
                val lead = mine - theirs
                when {
                    lead < 0 -> com.scorecheck.app.data.UpsetLevel.ON
                    upsetCloseMargin < 0 -> if (lead == 0) com.scorecheck.app.data.UpsetLevel.ON else null
                    lead <= upsetCloseMargin -> com.scorecheck.app.data.UpsetLevel.CLOSE
                    else -> null
                }
            }
            GameState.FINAL -> if (upsetResult(game)) com.scorecheck.app.data.UpsetLevel.DONE else null
            else -> null
        }
    }

    /** Finished, and the favorite lost. */
    fun upsetResult(game: Game): Boolean {
        if (game.state != GameState.FINAL) return false
        val away = game.away.score?.toIntOrNull() ?: return false
        val home = game.home.score?.toIntOrNull() ?: return false
        return underdogAhead(game, away, home)
    }

    /** The favorite won't be ahead: they trail (finished games: they lost). */
    fun underdogAhead(game: Game, away: Int, home: Int): Boolean {
        if (away == home) return false
        val fav = favorite(game) ?: return false
        return if (fav === game.away) away < home else home < away
    }

    /**
     * The team expected to win, or null when neither clearly is. Rankings first: a ranked team over
     * an unranked one, #1 over anyone (when [numberOneAlwaysFavored]), or the better rank by at
     * least [upsetRankGap]. Otherwise records: a win
     * percentage at least [upsetRecordGap] better.
     */
    open fun favorite(game: Game): com.scorecheck.app.data.TeamScore? {
        val ra = game.away.rank
        val rh = game.home.rank
        if (ra != null || rh != null) {
            if (ra == null) return game.home                      // ranked over unranked
            if (rh == null) return game.away
            if (numberOneAlwaysFavored && ra == 1) return game.away
            if (numberOneAlwaysFavored && rh == 1) return game.home
            val a = ra
            val h = rh
            return when {
                h.toLong() - a >= upsetRankGap -> game.away
                a.toLong() - h >= upsetRankGap -> game.home
                else -> null
            }
        }
        val pa = winPct(game.away.record) ?: return null
        val ph = winPct(game.home.record) ?: return null
        return when {
            pa - ph >= upsetRecordGap -> game.away
            ph - pa >= upsetRecordGap -> game.home
            else -> null
        }
    }

    /** [losingDamp] when both teams are under .500, else 1. */
    fun damp(game: Game): Double {
        val a = winPct(game.away.record) ?: return 1.0
        val h = winPct(game.home.record) ?: return 1.0
        return if (a < 0.5 && h < 0.5) losingDamp else 1.0
    }

    /** Lead changes between periods: how often the leader at the end of a period differs from the last one. */
    open fun leadChanges(game: Game): Int {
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

    protected fun sameGroup(game: Game, divisions: Map<String, String>): Boolean {
        val a = divisions[game.away.id]
        return a != null && a == divisions[game.home.id]
    }

    companion object {
        /** Hot at every sensitivity. */
        val ALWAYS_HOT = HotSensitivity.entries.maxOf { it.threshold }

        fun of(league: League): SportHeat = when (league) {
            League.COLLEGE_FOOTBALL -> CollegeFootballHeat
            League.NFL -> NflHeat
            League.COLLEGE_BASKETBALL -> CollegeBasketballHeat
            League.NBA -> NbaHeat
            League.MLB -> MlbHeat
            League.MLS -> MlsHeat
        }
    }
}
