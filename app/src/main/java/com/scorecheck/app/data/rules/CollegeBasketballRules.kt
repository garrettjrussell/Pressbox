package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** College basketball: two 20-minute halves, rankings, conference games. */
object CollegeBasketballRules : SportRules(League.COLLEGE_BASKETBALL) {
    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 1200 + (1200 - clock).coerceIn(0.0, 1200.0)) / 2400.0
    }

    // ---- Excitement ----
    /** Within 8 with 8 minutes or less left (if already exciting): Nail-biter. */
    override val lateNailFrom = 32.0 / 40.0
    override val lateNailMargin = 8
    /** Over 75 points, within one score, in a weighted game: Racing. */
    override val highScore = 75
    /** Two possessions. */
    override val closeMargin = 6
    override val seesawAt = intArrayOf(6, 9, 13)
    /** Trailing team on pace for 82 / 90 / 98. */
    override val shootoutPace = doubleArrayOf(82.0, 90.0, 98.0)
    override val shootoutNailMargin = 3
    /** Both ranked, under about 120 combined per game, within 5. */
    override val defensivePace = 120.0
    override val defensiveMargin = 5
    override val comebackDeficit = 12
    /** A comeback under way: 15 down, now within 3. */
    override val rallyDeficit = 15
    override val rallyWithin = 3
    /** Two possessions in the final 2 minutes. */
    override val crunchFrom = 38.0 / 40.0
    /** Tied in the last 10 minutes. */
    override val tiedLateFrom = 0.75
    /** The last 5 minutes. */
    override val finalStretch = 35.0 / 40.0
    override val coolOffMargin = 15

    // ---- Matchups ----
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (game.conferenceGame) conferenceName(game) else null

    // ---- Upsets ----
    override val upsetRankGap = 1
    override val upsetRecordGap = 0.2
}
