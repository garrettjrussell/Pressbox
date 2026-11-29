package com.scorecheck.app.ui

import com.scorecheck.app.data.League
import com.scorecheck.app.ui.screens.Periods
import com.scorecheck.app.ui.screens.ScoreKind
import com.scorecheck.app.ui.screens.scoreKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which icon each scoring play gets. */
class ScoringIconTest {
    private val football = Periods.FOOTBALL

    @Test fun footballPlays() {
        assertEquals(ScoreKind.TOUCHDOWN, scoreKind("Passing Touchdown", "J. Smith 24 Yd pass to T. Ross (Kick)", football))
        assertEquals(ScoreKind.TOUCHDOWN, scoreKind("Interception Return Touchdown", "", football))
        assertEquals(ScoreKind.FIELD_GOAL, scoreKind("Field Goal Good", "D. Kick 41 Yd Field Goal", football))
        assertEquals(ScoreKind.SAFETY, scoreKind("Safety", "", football))
        assertEquals(ScoreKind.TWO_POINT, scoreKind("Two-Point Conversion", "", football))
        assertEquals(ScoreKind.EXTRA_POINT, scoreKind("Extra Point Good", "", football))
        assertEquals(ScoreKind.OTHER, scoreKind(null, "Something else", football))
    }

    @Test fun otherSports() {
        assertEquals(ScoreKind.GOAL, scoreKind("Goal", "Goal! Toronto 1, San Jose 0.", Periods.of(League.MLS)))
        assertEquals(ScoreKind.RUN, scoreKind("Bottom 3rd", "Walls hit sacrifice fly, Fortes scored.", Periods.of(League.MLB)))
    }
}
