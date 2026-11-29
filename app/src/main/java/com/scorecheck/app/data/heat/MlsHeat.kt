package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** MLS: two 45-minute halves on a running clock, conference rivals, wins-draws-losses records. */
object MlsHeat : SportHeat(League.MLS) {
    /** Two goals. */
    override val closeUnit = 2.0

    /** The clock counts up in soccer. */
    override fun progress(game: Game): Double = (game.clockSeconds ?: 0.0) / 5400.0

    /** Extra time: past regulation periods, or deep past 90 minutes. */
    override fun inOvertime(game: Game): Boolean =
        (game.period ?: 0) > league.regulationPeriods || (game.clockSeconds ?: 0.0) > 5400.0 + 600
    override val overtimeLabel = "Extra time"
    override val overtimeBonus = 20.0

    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (sameGroup(game, divisions)) "Conference" else null
    override val matchupBonus = 8.0
    override val matchupReason = "Conference rivals"
    override val previewMatchupBonus = 10

    override val upsetRecordGap = 0.2

    /** MLS records read wins-draws-losses; draws count half. */
    override fun winPct(record: String?): Double? {
        val parts = record?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (parts.size < 2) return null
        val games = parts.sum().takeIf { it >= minGamesForRecord } ?: return null
        return (parts[0] + parts[1] * 0.5) / games
    }
}
