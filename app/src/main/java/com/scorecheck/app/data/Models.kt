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
    /** Games most days (basketball, baseball, soccer): ESPN's calendar lists days, not weeks. */
    val byDay: Boolean = false,
    /** Periods in regulation (4 quarters, 2 halves, 9 innings), and what one is called. */
    val regulationPeriods: Int = 4,
    val periodName: String = "Quarter",
    /** Season runs over New Year (basketball): ESPN's 2027 season is "2026–27". */
    val spansYears: Boolean = false,
    /** ESPN's calendar only lists a few landmark days (MLB): show every day between them. */
    val fillCalendar: Boolean = false,
    /** Daily leagues: a past season opens on the first Saturday on or after this month/day. */
    val pastSeasonMonth: Int = 12,
    val pastSeasonDay: Int = 1,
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
        spansYears = true,
    ),
    NBA(
        "NBA",
        "basketball/nba",
        listOf(Conference(null, "All NBA")),
        hasRankings = false,
        byDay = true,
        spansYears = true,
    ),
    MLB(
        "MLB",
        "baseball/mlb",
        listOf(Conference(null, "All MLB")),
        hasRankings = false,
        byDay = true,
        regulationPeriods = 9,
        periodName = "Inning",
        fillCalendar = true,
        pastSeasonMonth = 6,
        pastSeasonDay = 1,
    ),
    MLS(
        "MLS",
        "soccer/usa.1",
        listOf(Conference(null, "All MLS")),
        hasRankings = false,
        byDay = true,
        regulationPeriods = 2,
        periodName = "Half",
        pastSeasonMonth = 5,
        pastSeasonDay = 1,
    );

    /** The game day a past season opens on (Saturdays reliably have games). */
    fun pastSeasonOpener(season: Int): java.time.LocalDate =
        java.time.LocalDate.of(if (spansYears) season - 1 else season, pastSeasonMonth, pastSeasonDay)
            .with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SATURDAY))

    /** How a season reads: "2026" for football, "2026–27" for basketball (ESPN calls that 2027). */
    fun seasonLabel(year: Int): String =
        if (spansYears) "${year - 1}–${(year % 100).toString().padStart(2, '0')}" else year.toString()

    val defaultConference: Conference get() = conferences.first()
    val hasConferencePicker: Boolean get() = conferences.size > 1
}

/** A tab across the top. Football tabs read ESPN ([league]); disc golf reads PDGA Live. */
enum class Sport(val tabLabel: String, val league: League?) {
    COLLEGE_FOOTBALL("CFB", League.COLLEGE_FOOTBALL),
    NFL("NFL", League.NFL),
    COLLEGE_BASKETBALL("CBB", League.COLLEGE_BASKETBALL),
    NBA("NBA", League.NBA),
    MLB("MLB", League.MLB),
    MLS("MLS", League.MLS),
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
    /** ESPN's second team colour (hex, no #). */
    val alternateColor: String? = null,
    /** College: the team's conference (ESPN group id, as in [League.conferences]). */
    val conferenceId: String? = null,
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
    /** Live football: where the ball is, for the field gamecast. */
    val field: FieldState? = null,
    /** City and state of the venue ("Columbus, OH"), when ESPN gives it. */
    val location: String? = null,
    /** ESPN's note on special games: "College Football Playoff Quarterfinal", "AFC Wild Card Playoffs". */
    val note: String? = null,
    /** Current period (quarter, half, inning) and its clock in seconds, for live games. Soccer's clock
     *  counts up (minutes played); the others count down. */
    val period: Int? = null,
    val clockSeconds: Double? = null,
    /** Both teams in the same conference (ESPN's flag; reliable for college). */
    val conferenceGame: Boolean = false,
    /** The betting favorite's team id, from the scoreboard's odds (null when there are none). */
    val oddsFavoriteId: String? = null,
    /** The favorite's point spread, e.g. "-3.5" ("PK" for a pick'em); null without odds. */
    val spread: String? = null,
    /** The over/under total, e.g. "43.5". */
    val overUnder: String? = null,
) {
    val isRankedMatchup: Boolean get() = away.rank != null || home.rank != null

    fun involvesAny(teamIds: Set<String>): Boolean = away.id in teamIds || home.id in teamIds
}

/**
 * Live football field position from ESPN's scoreboard "situation". Yard lines are measured from
 * the HOME team's goal line (0–100); the away team's end zone is drawn on the left.
 */
data class FieldState(
    val yardLine: Int,
    /** Team id with the ball; null between plays (kickoffs, timeouts). */
    val possessionId: String?,
    val down: Int?,
    val distance: Int?,
    /** "MICH 19". */
    val possessionText: String?,
    /** "2nd & 15", "1st & Goal". */
    val downText: String? = null,
    val isRedZone: Boolean,
    val driveStart: Int?,
    /** "3 plays, 41 yards, 1:12". */
    val driveSummary: String?,
    val lastPlay: String?,
) {
    /** Ball position in yards from the LEFT (away) goal line. */
    val ballFromLeft: Int get() = 100 - yardLine
    val driveStartFromLeft: Int? get() = driveStart?.let { 100 - it }

    /** First-down line from the left, or null with no team on offense. [homeHasBall] picks the direction. */
    fun firstDownFromLeft(homeHasBall: Boolean): Int? {
        val d = distance?.takeIf { it > 0 && possessionId != null } ?: return null
        return (if (homeHasBall) ballFromLeft - d else ballFromLeft + d).coerceIn(0, 100)
    }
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
    val betting: BettingOdds? = null,
    val predictions: Predictions? = null,
    /** Highlight clips, when ESPN has any (often none, especially for the NFL). */
    val videos: List<VideoClip> = emptyList(),
    /** Every player's stats, per team (away first), for the full player stats card. */
    val playerStats: List<TeamPlayerStats> = emptyList(),
)

/** One team's player stats: a table per category (passing, rushing… or one box score). */
data class TeamPlayerStats(val teamId: String, val tables: List<PlayerStatTable>)

/** A stat category: its column labels and a row per player. */
data class PlayerStatTable(val title: String, val labels: List<String>, val rows: List<PlayerStatRow>)

/** One player's line. [detail]: position or jersey; [played] false for a DNP or unused sub. */
data class PlayerStatRow(
    val name: String,
    val detail: String?,
    val stats: List<String>,
    val starter: Boolean = false,
    val played: Boolean = true,
    /** ESPN's athlete id and headshot, when the feed has them. */
    val athleteId: String? = null,
    val headshot: String? = null,
)

/** One highlight clip from the game feed: an MP4 to play in the app. */
data class VideoClip(
    val id: String,
    val headline: String,
    val durationSec: Int?,
    val thumbnail: String?,
    val url: String,
)

/** A price and, for spreads and totals, its line: "-5.5" at "-105", or "o47.5" at "-110". */
data class OddsLine(val line: String?, val odds: String?)

/** One sportsbook's lines (ESPN shows DraftKings). [live] = in-game prices; otherwise the latest pregame. */
data class BettingOdds(
    val provider: String?,
    val live: Boolean,
    val awaySpread: OddsLine?,
    val homeSpread: OddsLine?,
    val over: OddsLine?,
    val under: OddsLine?,
    val awayMoneyline: String?,
    val homeMoneyline: String?,
    /** Opening lines, for comparison. */
    val openHomeSpread: String?,
    val openAwaySpread: String?,
    val openTotal: String?,
    val openAwayMoneyline: String?,
    val openHomeMoneyline: String?,
)

/** ESPN's forecasts: chances are 0–100 for the home team unless named otherwise. */
data class Predictions(
    /** ESPN Analytics matchup predictor (away %, home %), mostly NBA. */
    val matchupAway: Float?,
    val matchupHome: Float?,
    /** Home win chance before kickoff, and after each play since (live and final games). */
    val winProbability: List<Float>,
    /** Against-the-spread records, e.g. "7-4-0". */
    val atsAway: String?,
    val atsHome: String?,
) {
    val pregameHome: Float? get() = winProbability.firstOrNull()
    val latestHome: Float? get() = winProbability.lastOrNull()
    val isEmpty: Boolean get() = matchupHome == null && winProbability.isEmpty() && atsAway == null && atsHome == null
}
