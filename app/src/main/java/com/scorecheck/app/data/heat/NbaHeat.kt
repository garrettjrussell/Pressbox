package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** NBA: four 12-minute quarters, division rivals, records instead of rankings. */
object NbaHeat : SportHeat(League.NBA) {
    /** A couple of baskets. */
    override val closeUnit = 5.0

    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 720 + (720 - clock).coerceIn(0.0, 720.0)) / 2880.0
    }

    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (sameGroup(game, divisions)) "Divisional" else null
    override val matchupBonus = 14.0
    override val matchupReason = "Division rivals"
    override val previewMatchupBonus = 20

    override val overtimeBonus = 20.0
    override val upsetRecordGap = 0.2
}
