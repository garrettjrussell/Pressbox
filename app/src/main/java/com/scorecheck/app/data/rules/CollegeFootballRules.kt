package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** College football: four 15-minute quarters, rankings, conference games. */
object CollegeFootballRules : SportRules(League.COLLEGE_FOOTBALL) {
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
    /** One score: a touchdown and two-point try. */
    override val closeMargin = 8
    override val seesawAt = intArrayOf(3, 4, 6)
    /** Trailing team on pace for 35 / 42 / 49 points. */
    override val shootoutPace = doubleArrayOf(35.0, 42.0, 49.0)
    override val shootoutNailMargin = 3
    /** Both ranked, about 30 combined per game, within a touchdown. */
    override val defensivePace = 30.0
    override val defensiveMargin = 7
    override val comebackDeficit = 14
    /** One score in the final 2 minutes. */
    override val crunchFrom = 58.0 / 60.0
    /** The underdog up a touchdown or less in the last 8 minutes: Nail-biter. */
    override val upsetNailFrom = 52.0 / 60.0
    override val upsetNailMargin = 7
    /** The last 5 minutes. */
    override val finalStretch = 55.0 / 60.0
    /** Two scores. */
    override val coolOffMargin = 16

    // ---- Matchups ----
    /** "SEC Champ" for a title game, else the conference ("SEC", "B1G") for a conference game. */
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        championshipLabel(game) ?: if (game.conferenceGame) conferenceName(game) else null

    // ---- Upsets ----
    /** Ranked teams need to be at least 4 spots apart for the lower one winning to be an upset... */
    override val upsetRankGap = 4
    /** ...except #1, who losing to anyone is an upset. */
    override val numberOneAlwaysFavored = true
    /** Orange from a tie until the underdog is up 6; red once the underdog leads by 7 or more. */
    override val upsetCloseMargin = 0
    override val upsetRedFrom = 7
    /** Green before kickoff when the sportsbook favors the lower-ranked team. */
    override val pregameUpsets = true
    override val upsetRecordGap = 0.2
}
