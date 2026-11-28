package com.scorecheck.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

/** A tournament in a list (this week's events, search results, starred events). */
data class DgEventSummary(
    val id: String,
    val name: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val tier: String?,          // raw tier code, e.g. "M", "ES", "A", "B", "C"
    val tierLabel: String?,     // e.g. "Major", "A-Tier"
    val location: String?,
    val players: Int?,
    /** Event logo (from DGPT.com) when known. */
    val logoUrl: String? = null,
) {
    fun isLive(today: LocalDate): Boolean =
        startDate != null && endDate != null && !today.isBefore(startDate) && !today.isAfter(endDate)

    /** Bigger events first: majors and pro tour, then A/B/C tiers, then leagues and the rest. */
    val tierRank: Int
        get() = when (tier?.uppercase()) {
            "M", "XM", "MAJOR" -> 0
            "ES", "DISC GOLF PRO TOUR" -> 1
            "NT" -> 2
            "A", "XA" -> 3
            "B", "XB" -> 4
            "C", "XC" -> 5
            else -> 6
        }

    /**
     * A pro Major: PDGA tier "M"/"Major", minus the amateur, junior, college and masters
     * championships (those share the tier but aren't the pro majors).
     */
    val isProMajor: Boolean
        get() = (tier.equals("M", ignoreCase = true) || tier.equals("XM", ignoreCase = true) ||
            tierLabel.equals("Major", ignoreCase = true)) &&
            NON_PRO_MAJOR.none { name.contains(it, ignoreCase = true) }

    /** College/collegiate events: searchable, but left out of the main events list. */
    val isCollegiate: Boolean get() = COLLEGIATE.containsMatchIn(name)

    /** PDGA marks official Disc Golf Pro Tour events with tier "ES" / "Disc Golf Pro Tour". */
    val isDgpt: Boolean
        get() = tier.equals("ES", ignoreCase = true) || tierLabel.equals("Disc Golf Pro Tour", ignoreCase = true)

    fun toFavorite() = FavoriteEvent(id, name, startDate?.toString(), endDate?.toString(), location, tierLabel ?: tier)
}

private val NON_PRO_MAJOR = listOf("Amateur", "Junior", "College", "Masters")

/** "Collegiate", "College Disc Golf ...", "College Championships"; not places like "College Park". */
private val COLLEGIATE = Regex("""\bcollegiate\b|\bcollege\s+(disc\s+golf|championships?|nationals?|national|series|singles|doubles)""", RegexOption.IGNORE_CASE)

/** A division winner, as shown on finished event cards. */
data class DgWinner(val division: String, val name: String, val shortName: String, val toPar: Int?, val prize: String?)

data class DgDivision(val code: String, val name: String, val players: Int?, val latestRound: Int?)

data class DgRoundInfo(val number: Int, val label: String)

/** Event header: divisions and rounds to pick from. */
data class DgEvent(
    val id: String,
    val name: String,
    val dateRange: String?,
    val location: String?,
    val tierLabel: String?,
    val divisions: List<DgDivision>,
    val rounds: List<DgRoundInfo>,
    val latestRound: Int?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
)

data class DgHole(val label: String, val par: Int?)

data class DgPlayer(
    val id: String,
    val name: String,
    val place: Int?,
    val tied: Boolean,
    val rating: Int?,
    val toPar: Int?,          // event total vs par
    val roundToPar: Int?,     // this round vs par
    val roundScore: Int?,
    val total: Int?,
    val played: Int,          // holes completed this round
    val completed: Boolean,   // finished this round
    val teeTime: String?,     // "12:50:00" event-local
    val roundRating: Int?,
    val location: String?,
    val holeScores: List<Int?>,
    val profileUrl: String?,
    val prize: String?,
    /** Won a sudden-death playoff for the title (PDGA reports this on every round's rows). */
    val wonPlayoff: Boolean = false,
)

data class DgRound(val division: String, val number: Int, val holes: List<DgHole>, val players: List<DgPlayer>)

/** A starred tournament. Kept with enough detail to list it without a network call. */
data class FavoriteEvent(
    val id: String,
    val name: String,
    val startDate: String?,
    val endDate: String?,
    val location: String?,
    val tierLabel: String?,
) {
    fun toSummary() = DgEventSummary(
        id, name, startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, null, tierLabel, location, null,
    )
}

/** Parses PDGA Live's JSON (undocumented, so read leniently like the ESPN parsers). */
object PdgaParser {
    private fun root(body: String): JsonObject? = espnJson.parseToJsonElement(body).obj?.get("data").obj

    private fun date(s: String?): LocalDate? = s?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun summary(o: JsonObject?): DgEventSummary? {
        o ?: return null
        val id = o["TournID"].str ?: return null
        return DgEventSummary(
            id = id,
            name = (o["SimpleName"].str ?: o["Name"].str ?: "Tournament").trim(),
            startDate = date(o["StartDate"].str),
            endDate = date(o["EndDate"].str),
            tier = o["HighestTier"].str ?: o["Tier"].str,
            tierLabel = o["FormattedTier"].str ?: o["Tier"].str,
            location = o["Location"].str?.trim(),
            players = o["Players"].int,
        )
    }

    /** This week's tournaments (leagues are left out). */
    fun recentEvents(body: String): List<DgEventSummary> =
        root(body)?.get("Tournaments").arr.orEmpty().mapNotNull { summary(it.obj) }

    /**
     * Division winners from the "top players" feed: 1st place in each division's final standings.
     * MPO and FPO come first. Only meaningful once the event is over.
     */
    fun winners(body: String): List<DgWinner> {
        val standings = root(body)?.get("DivisionStandings").arr.orEmpty().mapNotNull { it.obj }
        return standings.mapNotNull { s ->
            val division = s["division"].str ?: return@mapNotNull null
            val first = s["scores"].arr.orEmpty().mapNotNull { it.obj }
                .minByOrNull { it["RunningPlace"].int ?: Int.MAX_VALUE } ?: return@mapNotNull null
            val name = first["Name"].str ?: return@mapNotNull null
            DgWinner(
                division = division,
                name = name,
                shortName = first["ShortName"].str ?: name,
                toPar = first["ParThruRound"].int ?: first["ToPar"].int,
                prize = first["Prize"].str?.ifBlank { null },
            )
        }.sortedBy { listOf("MPO", "FPO").indexOf(it.division).let { i -> if (i < 0) 99 else i } }
    }

    /** Search results come one row per matching player too, so de-duplicate by tournament. */
    fun searchResults(body: String): List<DgEventSummary> =
        espnJson.parseToJsonElement(body).obj?.get("data").arr.orEmpty()
            .mapNotNull { summary(it.obj) }
            .distinctBy { it.id }
            .sortedByDescending { it.startDate }

    fun event(id: String, body: String): DgEvent? {
        val d = root(body) ?: return null
        val rounds = d["RoundsList"].obj?.values.orEmpty().mapNotNull { r ->
            val o = r.obj ?: return@mapNotNull null
            val n = o["Number"].int ?: return@mapNotNull null
            DgRoundInfo(n, o["Label"].str ?: "Round $n")
        }.sortedBy { it.number }
        return DgEvent(
            id = id,
            name = (d["SimpleName"].str ?: d["Name"].str ?: "Tournament").trim(),
            dateRange = d["DateRange"].str,
            location = d["Location"].str?.trim(),
            tierLabel = d["FormattedTier"].str ?: d["Tier"].str,
            divisions = d["Divisions"].arr.orEmpty().mapNotNull { v ->
                val o = v.obj ?: return@mapNotNull null
                val code = o["Division"].str ?: return@mapNotNull null
                DgDivision(code, o["DivisionName"].str ?: code, o["Players"].int, o["LatestRound"].int)
            },
            rounds = rounds,
            latestRound = d["LatestRound"].int,
            startDate = date(d["StartDate"].str),
            endDate = date(d["EndDate"].str),
        )
    }

    fun round(body: String, division: String, number: Int): DgRound? {
        val d = root(body) ?: return null
        val holes = d["holes"].arr.orEmpty().mapNotNull { h ->
            val o = h.obj ?: return@mapNotNull null
            DgHole(o["Label"].str ?: o["HoleOrdinal"].str ?: "?", o["Par"].int)
        }
        val players = d["scores"].arr.orEmpty().mapNotNull { v ->
            val o = v.obj ?: return@mapNotNull null
            DgPlayer(
                id = o["ResultID"].str ?: o["PDGANum"].str ?: return@mapNotNull null,
                name = o["Name"].str ?: listOfNotNull(o["FirstName"].str, o["LastName"].str).joinToString(" "),
                place = o["RunningPlace"].int,
                tied = o["Tied"].bool == true,
                rating = o["Rating"].int,
                // ParThruRound is the running total vs par through this round; ToPar is only
                // reliable on the final round, so prefer the running figure.
                toPar = o["ParThruRound"].int ?: o["ToPar"].int,
                roundToPar = o["RoundtoPar"].int,
                roundScore = o["RoundScore"].int?.takeIf { it > 0 },
                total = o["GrandTotal"].int?.takeIf { it > 0 },
                played = o["Played"].int ?: 0,
                completed = o["Completed"].int == 1,
                teeTime = o["TeeTime"].str,
                roundRating = o["RoundRating"].int?.takeIf { it > 0 },
                location = o["FullLocation"].str?.trim()?.ifBlank { null },
                holeScores = o["HoleScores"].arr.orEmpty().map { it.str?.toIntOrNull() },
                profileUrl = o["ProfileURL"].str,
                prize = o["Prize"].str?.ifBlank { null },
                wonPlayoff = o["WonPlayoff"].str.equals("yes", ignoreCase = true) || o["WonPlayoff"].bool == true,
            )
        }.sortedWith(compareBy(nullsLast()) { it.place })
        return DgRound(division, number, holes, players)
    }
}

/** PDGA Live's public (unofficial, keyless) feeds. */
open class DiscGolfRepository {
    open suspend fun recentEvents(): List<DgEventSummary> = withContext(Dispatchers.IO) {
        PdgaParser.recentEvents(get("$BASE/live_results_fetch_recent_events"))
    }

    /**
     * DGPT and Major events for [year] from PDGA's tournament search (any year; fast). The first two
     * pages are fetched together since a season usually spans two.
     */
    open suspend fun tourSeason(year: Int): List<DgEventSummary> = coroutineScope {
        val first = (0..1).map { page -> async(Dispatchers.IO) { PdgaTourParser.page(get(pdgaTourSearchUrl(year, page))) } }.awaitAll()
        val events = first.flatMap { it.events }.toMutableList()
        var page = 2
        var more = first.last().hasNext
        while (more && page < MAX_TOUR_PAGES) {
            val p = withContext(Dispatchers.IO) { PdgaTourParser.page(get(pdgaTourSearchUrl(year, page))) }
            events += p.events
            more = p.hasNext
            page++
        }
        buildSeason(events, emptyMap())
    }

    /** DGPT.com's logos and titles for [year] (2024 on). Slow (seconds), so loaded after the list. */
    open suspend fun dgptSchedule(year: Int): Map<String, DgptScheduleItem> {
        if (year < DGPT_SCHEDULE_FROM) return emptyMap()
        return withContext(Dispatchers.IO) {
            DgptScheduleParser.items(post(DGPT_AJAX, "action=rk_get_schedule_items&range=full_schedule&year=$year&classification=all"))
        }
    }

    /** Division winners of a finished event (small "top players" feed). */
    open suspend fun winners(eventId: String): List<DgWinner> = withContext(Dispatchers.IO) {
        PdgaParser.winners(get("$BASE/live_results_fetch_event_top_players?TournID=$eventId"))
    }

    open suspend fun search(query: String): List<DgEventSummary> = withContext(Dispatchers.IO) {
        PdgaParser.searchResults(get("$BASE/live_results_fetch_events_by_query?Query=${URLEncoder.encode(query, "UTF-8")}"))
    }

    open suspend fun event(id: String): DgEvent = withContext(Dispatchers.IO) {
        PdgaParser.event(id, get("$BASE/live_results_fetch_event?TournID=$id")) ?: throw IOException("Event unavailable")
    }

    open suspend fun round(eventId: String, division: String, round: Int): DgRound = withContext(Dispatchers.IO) {
        PdgaParser.round(get("$BASE/live_results_fetch_round?TournID=$eventId&Division=$division&Round=$round"), division, round)
            ?: throw IOException("Leaderboard unavailable")
    }

    private fun post(url: String, form: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            conn.setRequestProperty("User-Agent", "Sportscast-Android")
            conn.outputStream.use { it.write(form.toByteArray()) }
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("DGPT returned HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "Sportscast-Android")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("PDGA returned HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://www.pdga.com/apps/tournament/live-api"
        private const val DGPT_AJAX = "https://www.dgpt.com/wp-admin/admin-ajax.php"
        private const val DGPT_SCHEDULE_FROM = 2024
        private const val MAX_TOUR_PAGES = 4
    }
}
