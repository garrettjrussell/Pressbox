package com.scorecheck.app.data

/** How many hot games to expect: the heat a live game needs to count as hot. */
enum class HotSensitivity(val label: String, val threshold: Int, val note: String) {
    FEWER("Fewer", 68, "Only the wildest finishes"),
    NORMAL("Normal", 55, "Close, late games, and rivalries"),
    MORE("More", 44, "Anything getting interesting");

    companion object {
        val DEFAULT = NORMAL
    }
}

/**
 * How an upset is going, for the tag's colour:
 *  - [PREGAME] (green): before kickoff, the sportsbook favors the lower-ranked team.
 *  - [CLOSE] (orange): live, the favorite is tied or only a little ahead.
 *  - [ON] (red): live, the underdog is winning.
 *  - [DONE] (red): finished, the underdog won.
 */
enum class UpsetLevel { PREGAME, CLOSE, ON, DONE }

/** How a live game rates, 0 to 100, and the reasons, best first ("Division rivals", "2 lead changes"). */
data class Heat(val score: Int, val reasons: List<String>) {
    fun isHot(sensitivity: HotSensitivity) = score >= sensitivity.threshold
}

/**
 * Hot and Upset ratings. Each sport keeps its own rules in `data/heat/` (one file per sport,
 * sharing the recipe in [com.scorecheck.app.data.heat.SportHeat]); this just picks the sport.
 */
object Hotness {
    fun rules(league: League) = com.scorecheck.app.data.heat.SportHeat.of(league)

    /** "Divisional", "Conference" or null; shown on every game, finished ones included. */
    fun matchupLabel(game: Game, league: League, divisions: Map<String, String>): String? =
        rules(league).matchupLabel(game, divisions)

    /** How hot a live game is; null for games that aren't live. */
    fun of(
        game: Game,
        league: League,
        divisions: Map<String, String> = emptyMap(),
        favoriteIds: Set<String> = emptySet(),
        boostFavorites: Boolean = true,
    ): Heat? = rules(league).of(game, divisions, favoriteIds, boostFavorites)

    /** How big an upcoming game is; null for games that aren't upcoming or have nothing at stake. */
    fun preview(
        game: Game,
        league: League,
        divisions: Map<String, String> = emptyMap(),
        favoriteIds: Set<String> = emptySet(),
        boostFavorites: Boolean = true,
    ): Heat? = rules(league).preview(game, divisions, favoriteIds, boostFavorites)

    /** How the upset is going, or null for none. */
    fun upsetLevel(game: Game, league: League): UpsetLevel? = rules(league).upsetLevel(game)

    /** Live, and the favorite is behind. */
    fun upsetAlert(game: Game, league: League): Boolean = rules(league).upsetAlert(game)

    /** Finished, and the favorite lost. */
    fun upsetResult(game: Game, league: League): Boolean = rules(league).upsetResult(game)

    /** Live upset alert or finished upset: whichever applies. */
    fun upset(game: Game, league: League): Boolean = upsetAlert(game, league) || upsetResult(game, league)

    internal fun progress(game: Game, league: League): Double = rules(league).progress(game)
    internal fun leadChanges(game: Game): Int = rules(League.NFL).leadChanges(game)
}
