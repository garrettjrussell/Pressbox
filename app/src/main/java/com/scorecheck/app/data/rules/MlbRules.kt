package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** MLB: nine innings, division rivals, records instead of rankings. */
object MlbRules : SportRules(League.MLB) {
    /** Halfway through the current inning (the scoreboard doesn't say top or bottom here). */
    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        return (p - 0.5) / 9.0
    }

    override val overtimeLabel = "Extra innings"

    // ---- Excitement ----
    /** Within 2 runs from the 8th inning (if already exciting): Nail-biter. */
    override val lateNailFrom = 7.5 / 9.0
    override val lateNailMargin = 2
    /** Over 6 runs, within one score, in a weighted game: Racing. */
    override val highScore = 6
    /** Two runs. */
    override val closeMargin = 2
    override val seesawAt = intArrayOf(2, 3, 4)
    /** A slugfest: trailing team on pace for 6 / 8 / 10 runs. */
    override val shootoutPace = doubleArrayOf(6.0, 8.0, 10.0)
    override val shootoutNailMargin = 1
    override val shootoutFrom = 0.33
    /** A pitchers' duel: two winning teams, about 3 runs combined per game, within 1. */
    override fun defensiveEligible(game: Game) = bothWinning(game)
    override val defensivePace = 3.0
    override val defensiveMargin = 1
    override val comebackDeficit = 4
    /** A comeback under way: 5 down, now within 1. */
    override val rallyDeficit = 5
    override val rallyWithin = 1
    /** Within 2 runs in the 9th. */
    override val crunchFrom = 0.94
    /** Tied from the 7th inning on. */
    override val tiedLateFrom = 6.5 / 9.0
    /** The 9th inning. */
    override val finalStretch = 0.94
    override val coolOffMargin = 5

    // ---- Matchups ----
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        sharedGroup(game, divisions)

    // ---- Upsets ----
    override val upsetRecordGap = 0.2
}
