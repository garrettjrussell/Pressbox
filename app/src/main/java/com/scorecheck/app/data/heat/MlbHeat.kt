package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** MLB: nine innings, division rivals, records instead of rankings. */
object MlbHeat : SportHeat(League.MLB) {
    /** Two runs. */
    override val closeUnit = 2.0

    /** Halfway through the current inning (the scoreboard doesn't say top or bottom here). */
    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        return (p - 0.5) / 9.0
    }

    override val overtimeLabel = "Extra innings"
    override val overtimeBonus = 20.0

    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (sameGroup(game, divisions)) "Divisional" else null
    override val matchupBonus = 14.0
    override val matchupReason = "Division rivals"
    override val previewMatchupBonus = 20

    override val upsetRecordGap = 0.2
}
