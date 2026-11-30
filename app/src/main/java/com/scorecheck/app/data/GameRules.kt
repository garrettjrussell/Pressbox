package com.scorecheck.app.data

/** How exciting a live game is right now: every live game has one, resting unless it qualifies. */
enum class ExciteLevel(val label: String) {
    RESTING(""),
    TENSE("Tense"),
    RACING("Racing"),
    NAIL_BITER("Nail-biter"),
}

/** The heartbeat level and why ("Seesaw · 5 lead changes", "Shootout"), best first. */
data class Excitement(val level: ExciteLevel, val reasons: List<String>)

/**
 * How an upset is going, for the tag's colour:
 *  - [PREGAME] (green): before kickoff, the sportsbook favors the lower-ranked team.
 *  - [CLOSE] (orange): live, the favorite is tied or only a little ahead.
 *  - [ON] (red): live, the underdog is winning.
 *  - [DONE] (red): finished, the underdog won.
 */
enum class UpsetLevel { PREGAME, CLOSE, ON, DONE }

/**
 * Excitement, upsets and matchup labels. Each sport keeps its own rules in `data/rules/` (one
 * file per sport, sharing the recipes in [com.scorecheck.app.data.rules.SportRules]).
 */
object GameRules {
    fun rules(league: League) = com.scorecheck.app.data.rules.SportRules.of(league)

    /** "Divisional", "Conference", "SEC Champ" or null; shown on every game, finished ones included. */
    fun matchupLabel(game: Game, league: League, divisions: Map<String, String>): String? =
        rules(league).matchupLabel(game, divisions)

    /** The heartbeat for a live game; null otherwise. [timeline]: the score after each scoring play. */
    fun excitement(game: Game, league: League, timeline: List<Pair<Int, Int>>? = null, divisions: Map<String, String> = emptyMap()): Excitement? =
        rules(league).excitement(game, timeline, divisions)

    /** How the upset is going, or null for none. */
    fun upsetLevel(game: Game, league: League): UpsetLevel? = rules(league).upsetLevel(game)

    /** Live, and the favorite is behind (or, where a sport has orange alerts, barely ahead). */
    fun upsetAlert(game: Game, league: League): Boolean = rules(league).upsetAlert(game)

    /** Finished, and the favorite lost. */
    fun upsetResult(game: Game, league: League): Boolean = rules(league).upsetResult(game)

    internal fun progress(game: Game, league: League): Double = rules(league).progress(game)
}
