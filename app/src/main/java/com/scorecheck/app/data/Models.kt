package com.scorecheck.app.data

import java.time.Instant

/** A sport/league the app can show. Add entries here to support more sports later. */
enum class League(
    val displayName: String,
    val sportPath: String,
    /** Conference choices; the first is the default "everything" group. One entry = no picker. */
    val conferences: List<Conference>,
    /** Whether games carry AP/CFP rankings (enables the Top 25 filter). */
    val hasRankings: Boolean,
    /** Games most days (basketball): ESPN's calendar lists days, not weeks. */
    val byDay: Boolean = false,
    /** Periods in regulation (4 quarters, or 2 halves), and what one is called. */
    val regulationPeriods: Int = 4,
    val periodName: String = "Quarter",
) {
    COLLEGE_FOOTBALL(
        "College Football",
        "football/college-football",
        // ESPN "groups" ids. 80 = all of FBS.
        listOf(
            Conference("80", "All FBS"),
            Conference("1", "ACC"),
            Conference("151", "American"),
            Conference("4", "Big 12"),
            Conference("5", "Big Ten"),
            Conference("12", "Conference USA"),
            Conference("18", "FBS Independents"),
            Conference("15", "MAC"),
            Conference("17", "Mountain West"),
            Conference("9", "Pac-12"),
            Conference("8", "SEC"),
            Conference("37", "Sun Belt"),
        ),
        hasRankings = true,
    ),
    NFL(
        "NFL",
        "football/nfl",
        listOf(Conference(null, "All NFL")),
        hasRankings = false,
    ),
    COLLEGE_BASKETBALL(
        "College Basketball",
        "basketball/mens-college-basketball",
        // ESPN "groups" ids for Division I men's basketball (50 = all of D-I), checked against
        // the teams each filter returns.
        listOf(Conference("50", "All D-I")) + listOf(
            Conference("2", "ACC"),
            Conference("1", "America East"),
            Conference("62", "American"),
            Conference("3", "Atlantic 10"),
            Conference("46", "ASUN"),
            Conference("8", "Big 12"),
            Conference("4", "Big East"),
            Conference("5", "Big Sky"),
            Conference("6", "Big South"),
            Conference("7", "Big Ten"),
            Conference("9", "Big West"),
            Conference("10", "CAA"),
            Conference("11", "Conference USA"),
            Conference("45", "Horizon"),
            Conference("12", "Ivy League"),
            Conference("13", "MAAC"),
            Conference("14", "MAC"),
            Conference("16", "MEAC"),
            Conference("18", "Missouri Valley"),
            Conference("44", "Mountain West"),
            Conference("19", "Northeast"),
            Conference("20", "Ohio Valley"),
            Conference("21", "Pac-12"),
            Conference("22", "Patriot"),
            Conference("23", "SEC"),
            Conference("24", "SoCon"),
            Conference("25", "Southland"),
            Conference("49", "Summit"),
            Conference("27", "Sun Belt"),
            Conference("26", "SWAC"),
            Conference("30", "WAC"),
            Conference("29", "WCC"),
        ).sortedBy { it.name },
        hasRankings = true,
        byDay = true,
        regulationPeriods = 2,
        periodName = "Half",
    );

    /** How a season reads: "2026" for football, "2026–27" for basketball (ESPN calls that 2027). */
    fun seasonLabel(year: Int): String =
        if (byDay) "${year - 1}–${(year % 100).toString().padStart(2, '0')}" else year.toString()

    val defaultConference: Conference get() = conferences.first()
    val hasConferencePicker: Boolean get() = conferences.size > 1
}

/** A tab across the top. Football tabs read ESPN ([league]); disc golf reads PDGA Live. */
enum class Sport(val tabLabel: String, val league: League?) {
    COLLEGE_FOOTBALL("CFB", League.COLLEGE_FOOTBALL),
    NFL("NFL", League.NFL),
    COLLEGE_BASKETBALL("CBB", League.COLLEGE_BASKETBALL),
    DISC_GOLF("Disc Golf", null);

    val fullName: String get() = league?.displayName ?: "Disc Golf (PDGA)"
}

/** An ESPN "groups" filter; a null [id] means no filter (the whole league). */
data class Conference(val id: String?, val name: String)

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
    /** Points per period, e.g. ["7", "3", "0", "14"]. */
    val lineScores: List<String> = emptyList(),
) {
    fun toFavorite(league: League) = FavoriteTeam(id, shortName, logoUrl, league)
}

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

    fun involvesAny(teamIds: Set<String>): Boolean = away.id in teamIds || home.id in teamIds
}

/** One selectable week (or bowl/playoff round) in the season calendar. */
data class Week(
    val label: String,
    val detail: String?,
    val number: Int,
    val seasonType: Int,
    val start: Instant?,
    val end: Instant?,
    /** For leagues that run by day (basketball): the game day this entry stands for. */
    val date: java.time.LocalDate? = null,
) {
    val key: String get() = date?.toString() ?: "$seasonType-$number"
}

data class Scoreboard(
    val season: Int?,
    val currentWeek: Week?,
    val weeks: List<Week>,
    val games: List<Game>,
)

data class ScoringPlay(
    val teamId: String?,
    val teamLogo: String?,
    val type: String?,
    val text: String,
    val period: Int?,
    val clock: String?,
    val awayScore: String?,
    val homeScore: String?,
)

data class StatLine(val label: String, val away: String, val home: String)

data class Leader(val name: String, val position: String?, val headshot: String?, val line: String)

data class LeaderCategory(val label: String, val away: Leader?, val home: Leader?)

data class GameDetail(
    val game: Game,
    val scoringPlays: List<ScoringPlay>,
    val teamStats: List<StatLine>,
    val leaders: List<LeaderCategory>,
    val location: String?,
    val attendance: Int?,
    val odds: String?,
)
