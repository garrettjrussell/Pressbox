package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** NFL: four 15-minute quarters, division rivals, records instead of rankings. */
object NflHeat : SportHeat(League.NFL) {
    /** One touchdown and two-point try. */
    override val closeUnit = 8.0

    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 900 + (900 - clock).coerceIn(0.0, 900.0)) / 3600.0
    }

    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (sameGroup(game, divisions)) "Divisional" else null
    override val matchupBonus = 14.0
    override val matchupReason = "Division rivals"
    override val previewMatchupBonus = 20

    override val overtimeBonus = 20.0
    override val upsetRecordGap = 0.2
}
