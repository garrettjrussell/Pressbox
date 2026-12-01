package com.scorecheck.app.data

/** How exciting a live game is right now: every live game has one, resting unless it qualifies. */
enum class ExciteLevel(val label: String) {
    RESTING(""),
    TENSE("Tense"),
    /** Shown as "Shootout": high-scoring and close. */
    RACING("Shootout"),
    /** A weighted game where a team has come back from a big deficit; ranks with Shootout, and wins over it. */
    COMEBACK("Comeback"),
    NAIL_BITER("Nail-biter"),
}

/** The heartbeat level and why ("Seesaw · 5 lead changes", "Shootout"), best first. */
data class Excitement(val level: ExciteLevel, val reasons: List<String>)

/**
 * College football's playoff picture: the CFP committee's ranking and the field size (12 teams in
 * 2026, 24 from 2027). In the picture: ranked within the field; on the bubble: the last few spots
 * in and the first few out ([field] − 2 to [field] + 4, ranks only go to 25).
 */
data class Playoff(val ranks: Map<String, Int>, val field: Int) {
    enum class Status { IN, BUBBLE }

    fun statusOf(rank: Int?): Status? {
        rank ?: return null
        return when {
            rank in (field - 2)..minOf(field + 4, 25) -> Status.BUBBLE
            rank < field - 2 -> Status.IN
            else -> null
        }
    }

    /** The game's status: bubble if either team is on it, else in if either is in. */
    fun statusOf(game: Game): Status? {
        val s = listOfNotNull(statusOf(ranks[game.away.id]), statusOf(ranks[game.home.id]))
        return if (Status.BUBBLE in s) Status.BUBBLE else s.firstOrNull()
    }

    companion object {
        val NONE = Playoff(emptyMap(), 12)
        fun fieldFor(season: Int?): Int = if ((season ?: 0) >= 2027) 24 else 12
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
    fun excitement(
        game: Game, league: League, timeline: List<Pair<Int, Int>>? = null,
        divisions: Map<String, String> = emptyMap(), race: Set<String> = emptySet(),
        playoff: Playoff = Playoff.NONE,
    ): Excitement? = rules(league).excitement(game, timeline, divisions, race, playoff)

    /** The playoff picture's tag for a game, or null: "CFP bubble" beats "Playoff race". */
    fun playoffTag(game: Game, playoff: Playoff): String? = playoff.statusOf(game)?.let { if (it == Playoff.Status.BUBBLE) "CFP bubble" else "Playoff race" }

    /** How the upset is going, or null for none. */
    fun upsetLevel(game: Game, league: League): UpsetLevel? = rules(league).upsetLevel(game)

    /** Live, and the favorite is behind (or, where a sport has orange alerts, barely ahead). */
    fun upsetAlert(game: Game, league: League): Boolean = rules(league).upsetAlert(game)

    /** Finished, and the favorite lost. */
    fun upsetResult(game: Game, league: League): Boolean = rules(league).upsetResult(game)

    internal fun progress(game: Game, league: League): Double = rules(league).progress(game)
}
