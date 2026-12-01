package com.scorecheck.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
    open suspend fun divisions(): Map<String, String> = divisionStandings().first

    /**
     * Teams in their division's race: leading it, or within 1 game of the lead, and not eliminated.
     * A division game involving one matters whatever the records (the excitement heartbeat).
     */
    open suspend fun divisionRace(): Set<String> = divisionStandings().second

    private suspend fun divisionStandings(): Pair<Map<String, String>, Set<String>> {
        if (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) return emptyMap<String, String>() to conferenceRace()
        divisionCache[league]?.let { (at, v) -> if (System.currentTimeMillis() - at < DAY_MS) return v }
        return withContext(Dispatchers.IO) {
            val level = if (league == League.MLS) "" else "?level=3"
            val groups = StandingsParser.parse(get("$STANDINGS_BASE/${league.sportPath}/standings$level"))
            val names = groups.flatMap { g -> g.rows.map { it.teamId to g.name } }.toMap()
            (names to divisionRaceOf(groups)).also { divisionCache[league] = System.currentTimeMillis() to it }
        }
    }

    /**
     * College: teams in their conference race, from each conference's standings: leading it (or
     * its division) or within one conference loss of the leader, not eliminated, once the leader
     * has played [League.conferenceRaceFrom] conference games. Fetched at most once a day.
     */
    private suspend fun conferenceRace(): Set<String> {
        conferenceRaceCache[league]?.let { (at, v) -> if (System.currentTimeMillis() - at < DAY_MS) return v }
        val confs = league.conferences.filter { it.id != null && it.id != league.defaultConference.id && !it.name.contains("Independent") }
        val groups = kotlinx.coroutines.coroutineScope {
            confs.map { c -> async { runCatching { standings(c.id) }.getOrNull().orEmpty() } }.map { it.await() }.flatten()
        }
        return conferenceRaceOf(groups, if (league == League.COLLEGE_FOOTBALL) 5 else 8)
            .also { conferenceRaceCache[league] = System.currentTimeMillis() to it }
    }

    /** College football: the CFP committee's ranking, team id → rank; empty until it's out. */
    open suspend fun playoffRanks(): Map<String, Int> {
        if (league != League.COLLEGE_FOOTBALL) return emptyMap()
        return rankings().firstOrNull { it.name.contains("Playoff", ignoreCase = true) }
            ?.ranks?.associate { it.teamId to it.rank }.orEmpty()
    }

    /** A player's page and overview (bio, season stats, recent games), for the player card. */
    open suspend fun playerProfile(athleteId: String): PlayerProfile = withContext(Dispatchers.IO) {
        val base = "$ATHLETE_BASE/${league.sportPath}/athletes/$athleteId"
        val (bio, overview) = kotlinx.coroutines.coroutineScope {
            val b = async { get(base) }
            val o = async { runCatching { get("$base/overview") }.getOrNull() }
            b.await() to o.await()
        }
        PlayerProfileParser.parse(bio, overview) ?: throw IOException("Player unavailable")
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
        /** ESPN's player pages. */
        const val ATHLETE_BASE = "https://site.web.api.espn.com/apis/common/v3/sports"
        private const val BASE = "https://site.api.espn.com/apis/site/v2/sports"
        private const val STANDINGS_BASE = "https://site.api.espn.com/apis/v2/sports"
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private val divisionCache = java.util.concurrent.ConcurrentHashMap<League, Pair<Long, Pair<Map<String, String>, Set<String>>>>()
        private val conferenceRaceCache = java.util.concurrent.ConcurrentHashMap<League, Pair<Long, Set<String>>>()

        /**
         * Conference race from conference standings: in each table, the fewest conference losses
         * ("vsconf" W-L) and everyone within one of it, minus the eliminated ("e"). Nothing until the
         * leader has played [minGames] conference games (too early to call).
         */
        internal fun conferenceRaceOf(groups: List<StandingsGroup>, minGames: Int): Set<String> = groups.flatMap { g ->
            val recs = g.rows.mapNotNull { r ->
                val p = r.stats["vsconf"]?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return@mapNotNull null
                if (p.size < 2) null else Triple(r, p[0], p[1])
            }
            val leader = recs.minByOrNull { it.third } ?: return@flatMap emptyList()
            if (leader.second + leader.third < minGames) return@flatMap emptyList()
            recs.filter { it.third <= leader.third + 1 && it.first.clincher != "e" }.map { it.first.teamId }
        }.toSet()

        /** Leaders and teams within a game of them ("gamesbehind" "-" or a number), minus the eliminated ("e"). */
        internal fun divisionRaceOf(groups: List<StandingsGroup>): Set<String> = groups.flatMap { g ->
            g.rows.filter { r ->
                val gb = r.stats["gamesbehind"]?.let { if (it.trim() == "-") 0.0 else it.toDoubleOrNull() } ?: return@filter false
                gb <= 1.0 && r.clincher != "e"
            }.map { it.teamId }
        }.toSet()
    }
}
