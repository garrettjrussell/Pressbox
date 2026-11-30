package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** NFL: four 15-minute quarters, division rivals, records instead of rankings. */
object NflRules : SportRules(League.NFL) {
    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 900 + (900 - clock).coerceIn(0.0, 900.0)) / 3600.0
    }

    // ---- Excitement ----
    /** Within 10 with 8 minutes or less left (if already exciting): Nail-biter. */
    override val lateNailFrom = 52.0 / 60.0
    override val lateNailMargin = 10
    /** Over 30 points, within one score, in a weighted game: Racing. */
    override val highScore = 30
    override val closeMargin = 8
    override val seesawAt = intArrayOf(3, 4, 6)
    /** NFL scores run lower than college: trailing team on pace for 31 / 38 / 45. */
    override val shootoutPace = doubleArrayOf(31.0, 38.0, 45.0)
    override val shootoutNailMargin = 3
    /** Two winning teams, about 27 combined per game, within a touchdown. */
    override fun defensiveEligible(game: Game) = bothWinning(game)
    override val defensivePace = 27.0
    override val defensiveMargin = 7
    override val comebackDeficit = 14
    /** One score in the final 2 minutes. */
    override val crunchFrom = 58.0 / 60.0
    /** The underdog up a touchdown or less in the last 8 minutes: Nail-biter. */
    override val upsetNailFrom = 52.0 / 60.0
    override val upsetNailMargin = 7
    override val finalStretch = 55.0 / 60.0
    override val coolOffMargin = 16

    // ---- Matchups ----
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        sharedGroup(game, divisions)

    // ---- Upsets ----
    /** The betting favorite is the favorite (the better record when there are no odds)... */
    override val oddsFavorites = true
    override val upsetRecordGap = 0.5
    /** ...but only when the records are .500 or more apart. */
    override val upsetRecordGate = 0.5
    /** Orange while the favorite is tied or up by a touchdown or less; red once they trail. */
    override val upsetCloseMargin = 7
}
