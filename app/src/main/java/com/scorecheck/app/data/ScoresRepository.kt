package com.scorecheck.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Fetches scoreboards from ESPN's public (unofficial, keyless) site API. */
open class ScoresRepository(private val league: League = League.COLLEGE_FOOTBALL) {

    /**
     * Current scoreboard (this week), or a specific [week]. [season] picks a past season (ESPN's
     * `dates=YYYY` together with the week); null means the current one.
     */
    open suspend fun scoreboard(
        week: Week? = null,
        conference: Conference = league.defaultConference,
        season: Int? = null,
    ): Scoreboard = withContext(Dispatchers.IO) {
        ScoreboardParser.parse(get(scoreboardUrl(week, conference, season)), fillDays = league.fillCalendar)
    }

    internal fun scoreboardUrl(week: Week?, conference: Conference, season: Int? = null): String {
        val params = buildList {
            conference.id?.let { add("groups=$it") }
            add("limit=500")
            val day = week?.date
            if (day != null) {
                // Basketball: one game day (the date also picks the season).
                add("dates=%04d%02d%02d".format(day.year, day.monthValue, day.dayOfMonth))
            } else if (season != null) {
                add("dates=$season")
            }
            if (week != null && day == null) {
                add("week=${week.number}")
                add("seasontype=${week.seasonType}")
            }
        }.joinToString("&")
        return "$BASE/${league.sportPath}/scoreboard?$params"
    }

    /**
     * Standings tables. College leagues are fetched one conference at a time ([groupId], the same
     * ids as the scoreboard's conference filter); the NFL and MLB come by division, the NBA and MLS
     * by conference.
     */
    open suspend fun standings(groupId: String? = null): List<StandingsGroup> = withContext(Dispatchers.IO) {
        StandingsParser.parse(get(standingsUrl(groupId)))
    }

    internal fun standingsUrl(groupId: String?): String {
        val param = when (league) {
            League.COLLEGE_FOOTBALL, League.COLLEGE_BASKETBALL -> groupId?.let { "?group=$it" } ?: ""
            League.NFL, League.MLB -> "?level=3"
            else -> ""
        }
        return "$STANDINGS_BASE/${league.sportPath}/standings$param"
    }

    /**
     * Team id → division (NFL, NBA, MLB) or conference (MLS), for the hot-game rating's rivalry
     * weight. College uses the scoreboard's own conference-game flag instead, so it's empty there.
     * Fetched at most once a day per league and kept in memory.
     */
    open suspend fun divisions(): Map<String, String> {
        if (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) return emptyMap()
        divisionCache[league]?.let { (at, map) -> if (System.currentTimeMillis() - at < DAY_MS) return map }
        return withContext(Dispatchers.IO) {
            val level = if (league == League.MLS) "" else "?level=3"
            val groups = StandingsParser.parse(get("$STANDINGS_BASE/${league.sportPath}/standings$level"))
            groups.flatMap { g -> g.rows.map { it.teamId to g.name } }.toMap()
                .also { divisionCache[league] = System.currentTimeMillis() to it }
        }
    }

    /** Polls (college only): AP, Coaches, and the CFP committee's ranking once it's out. */
    open suspend fun rankings(): List<Poll> = withContext(Dispatchers.IO) {
        RankingsParser.parse(get("$BASE/${league.sportPath}/rankings"))
    }

    /** A team's season schedule and results. */
    open suspend fun teamSchedule(teamId: String): TeamSchedule = withContext(Dispatchers.IO) {
        TeamScheduleParser.parse(teamId, get("$BASE/${league.sportPath}/teams/$teamId/schedule"))
            ?: throw IOException("Schedule unavailable")
    }

    open suspend fun gameDetail(eventId: String): GameDetail = withContext(Dispatchers.IO) {
        GameSummaryParser.parse(eventId, get("$BASE/${league.sportPath}/summary?event=$eventId"))
            ?: throw IOException("Game details unavailable")
    }

    /** The score after every scoring play, from the game feed (see [GameSummaryParser.scoreTimeline]). */
    open suspend fun scoreTimeline(eventId: String): List<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        GameSummaryParser.scoreTimeline(get("$BASE/${league.sportPath}/summary?event=$eventId"))
    }

    /** Cancelling the caller aborts the request at once (disconnecting unblocks a stuck read). */
    private suspend fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        val abort = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.invokeOnCompletion { conn.disconnect() }
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("Server returned HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            abort?.dispose()
            conn.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://site.api.espn.com/apis/site/v2/sports"
        private const val STANDINGS_BASE = "https://site.api.espn.com/apis/v2/sports"
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private val divisionCache = java.util.concurrent.ConcurrentHashMap<League, Pair<Long, Map<String, String>>>()
    }
}
