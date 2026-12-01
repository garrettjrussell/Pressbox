package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** NBA: four 12-minute quarters, division rivals, records instead of rankings. */
object NbaRules : SportRules(League.NBA) {
    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 720 + (720 - clock).coerceIn(0.0, 720.0)) / 2880.0
    }

    // ---- Excitement ----
    /** Within 8 with 8 minutes or less left (if already exciting): Nail-biter. */
    override val lateNailFrom = 40.0 / 48.0
    override val lateNailMargin = 8
    /** Over 110 points, within one score, in a weighted game: Racing. */
    override val highScore = 110
    /** Two possessions. */
    override val closeMargin = 6
    /** NBA leads change a lot: 9 / 13 / 17. */
    override val seesawAt = intArrayOf(9, 13, 17)
    /** Trailing team on pace for 122 / 130 / 138. */
    override val shootoutPace = doubleArrayOf(122.0, 130.0, 138.0)
    override val shootoutNailMargin = 3
    /** Two winning teams, under about 200 combined per game, within 5. */
    override fun defensiveEligible(game: Game) = bothWinning(game)
    override val defensivePace = 200.0
    override val defensiveMargin = 5
    override val comebackDeficit = 15
    /** A comeback under way: 18 down, now within 3. */
    override val rallyDeficit = 18
    override val rallyWithin = 3
    /** Two possessions in the final 2 minutes. */
    override val crunchFrom = 46.0 / 48.0
    override val finalStretch = 43.0 / 48.0
    override val coolOffMargin = 15

    // ---- Matchups ----
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        sharedGroup(game, divisions)

    // ---- Upsets ----
    override val upsetRecordGap = 0.2
}
