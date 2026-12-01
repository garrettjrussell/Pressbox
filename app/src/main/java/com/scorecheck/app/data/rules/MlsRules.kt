package com.scorecheck.app.data.rules

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** MLS: two 45-minute halves on a running clock, conference rivals, wins-draws-losses records. */
object MlsRules : SportRules(League.MLS) {
    /** The clock counts up in soccer. */
    override fun progress(game: Game): Double = (game.clockSeconds ?: 0.0) / 5400.0

    /** Extra time: past regulation periods, or deep past 90 minutes. */
    override fun inOvertime(game: Game): Boolean =
        (game.period ?: 0) > league.regulationPeriods || (game.clockSeconds ?: 0.0) > 5400.0 + 600
    override val overtimeLabel = "Extra time"

    // ---- Excitement ----
    /** Within a goal from the 82nd minute (if already exciting): Nail-biter. */
    override val lateNailFrom = 82.0 / 90.0
    override val lateNailMargin = 1
    /** Over 2 goals, within one score, in a weighted game: Racing. */
    override val highScore = 2
    /** One goal. */
    override val closeMargin = 1
    override val seesawAt = intArrayOf(2, 3, 4)
    /** Trailing team on pace for 2 / 3 / 4 goals. */
    override val shootoutPace = doubleArrayOf(2.0, 3.0, 4.0)
    override val shootoutNailMargin = 1
    /** Low scores are normal in soccer: no defensive battles. */
    override val defensiveBattles = false
    override val comebackDeficit = 2
    /** A comeback under way: 3 down, now within 1. */
    override val rallyDeficit = 3
    override val rallyWithin = 1
    /** Within a goal from the 88th minute. */
    override val crunchFrom = 88.0 / 90.0
    /** From the 85th minute. */
    override val finalStretch = 85.0 / 90.0
    override val coolOffMargin = 2

    // ---- Matchups ----
    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        sharedGroup(game, divisions)

    // ---- Upsets ----
    override val upsetRecordGap = 0.2

    /** MLS records read wins-draws-losses; draws count half. */
    override fun winPct(record: String?): Double? {
        val parts = record?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (parts.size < 2) return null
        val games = parts.sum().takeIf { it >= minGamesForRecord } ?: return null
        return (parts[0] + parts[1] * 0.5) / games
    }
}
