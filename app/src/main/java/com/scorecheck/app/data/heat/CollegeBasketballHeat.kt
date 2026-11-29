package com.scorecheck.app.data.heat

import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League

/** College basketball: two 20-minute halves, rankings, conference games. */
object CollegeBasketballHeat : SportHeat(League.COLLEGE_BASKETBALL) {
    /** A couple of baskets. */
    override val closeUnit = 5.0

    override fun progress(game: Game): Double {
        val p = game.period ?: return 0.0
        val clock = game.clockSeconds ?: 0.0
        return ((p - 1) * 1200 + (1200 - clock).coerceIn(0.0, 1200.0)) / 2400.0
    }

    override fun matchupLabel(game: Game, divisions: Map<String, String>) =
        if (game.conferenceGame) "Conference" else null
    override val matchupBonus = 10.0
    override val matchupReason = "Conference game"
    override val previewMatchupBonus = 10

    override val bothRankedBonus = 10.0
    override val top10Bonus = 5.0
    override val oneRankedBonus = 4.0
    override val previewBothRanked = 30
    override val previewTop10 = 15

    override val overtimeBonus = 20.0
    override val upsetRankGap = 1
    override val upsetRecordGap = 0.2
}
