package com.scorecheck.app.data

import java.time.Instant

/** A sport/league the app can show. Add entries here to support more sports later. */
enum class League(
    val displayName: String,
    val sportPath: String,
    /** ESPN "groups" filter. 80 = all FBS games for college football. */
    val groups: String? = null,
) {
    COLLEGE_FOOTBALL("College Football", "football/college-football", groups = "80"),
}

enum class GameState { PRE, LIVE, FINAL, POSTPONED }

data class TeamScore(
    val id: String,
    val name: String,
    val shortName: String,
    val abbreviation: String,
    val logoUrl: String?,
    val color: String?,
    val score: String?,
    val rank: Int?,
    val record: String?,
    val isHome: Boolean,
    val isWinner: Boolean,
    val hasPossession: Boolean,
)

data class Game(
    val id: String,
    val startTime: Instant?,
    val state: GameState,
    /** Short human status, e.g. "Final", "Q3 - 4:12", "Sat, Nov 28 - 3:30 PM EST". */
    val statusDetail: String,
    val away: TeamScore,
    val home: TeamScore,
    val broadcast: String?,
    val venue: String?,
    /** Down & distance during live play, e.g. "2nd & 7 at OSU 35". */
    val situation: String?,
) {
    val isRankedMatchup: Boolean get() = away.rank != null || home.rank != null
}

/** One selectable week (or bowl/playoff round) in the season calendar. */
data class Week(
    val label: String,
    val detail: String?,
    val number: Int,
    val seasonType: Int,
    val start: Instant?,
    val end: Instant?,
) {
    val key: String get() = "$seasonType-$number"
}

data class Scoreboard(
    val season: Int?,
    val currentWeek: Week?,
    val weeks: List<Week>,
    val games: List<Game>,
)
