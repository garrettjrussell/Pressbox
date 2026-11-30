package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate

/**
 * Parses ESPN's public scoreboard JSON. The format is undocumented, so everything is read
 * leniently: missing or odd fields degrade to null instead of failing the whole response.
 */
object ScoreboardParser {
    /** ESPN's calendar includes an "Off Season" period (type 4) with no games; leave it out. */
    private const val OFF_SEASON = 4

    /** [fillDays]: the calendar only lists landmark days (MLB); list every day between them. */
    fun parse(body: String, fillDays: Boolean = false): Scoreboard {
        val root = espnJson.parseToJsonElement(body).obj ?: return Scoreboard(null, null, emptyList(), emptyList())
        val league = root["leagues"].arr?.firstOrNull()?.obj
        val seasonType = root["season"].obj?.get("type").int ?: league?.get("season").obj?.get("type").obj?.get("type").int
        val season = root["season"].obj?.get("year").int ?: league?.get("season").obj?.get("year").int
        val weekNumber = root["week"].obj?.get("number").int

        val calendar = league?.get("calendar").arr.orEmpty()
        val games = root["events"].arr.orEmpty().mapNotNull { e ->
            val event = e.obj ?: return@mapNotNull null
            parseCompetition(
                id = event["id"].str,
                fallbackDate = event["date"].str,
                comp = event["competitions"].arr?.firstOrNull()?.obj,
                fallbackStatus = event["status"].obj,
            )
        }

        // Basketball: the calendar is a plain list of game days ("2026-11-28T08:00Z").
        if (calendar.firstOrNull() is JsonPrimitive) {
            val days = calendar.mapNotNull { it.str?.take(10)?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() } }
                .distinct()
                .let { listed ->
                    if (!fillDays || listed.isEmpty()) listed
                    else generateSequence(listed.min()) { it.plusDays(1) }.takeWhile { it <= listed.max() }.toList()
                }
                .map(::dayEntry)
            // ESPN dates games by US Eastern time; the scoreboard's day is the one its games are on.
            val day = root["day"].obj?.get("date").str?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: games.mapNotNull { it.startTime?.atZone(ESPN_ZONE)?.toLocalDate() }
                    .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            // Season = the year the season ends (2026–27 is ESPN's 2027).
            val dailySeason = season ?: days.lastOrNull()?.date?.year
            return Scoreboard(dailySeason, days.firstOrNull { it.date == day }, days, games)
        }

        val weeks = calendar.flatMap { period ->
            val p = period.obj ?: return@flatMap emptyList()
            val type = p["value"].int ?: return@flatMap emptyList()
            if (type == OFF_SEASON) return@flatMap emptyList()
            p["entries"].arr.orEmpty().mapNotNull { e -> parseWeek(e.obj, type) }
        }
        val current = weeks.firstOrNull { it.seasonType == seasonType && it.number == weekNumber }
        return Scoreboard(season, current, weeks, games)
    }

    private val ESPN_ZONE = java.time.ZoneId.of("America/New_York")
    private val dayLabel = java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", java.util.Locale.US)

    /** One game day as a dropdown entry ("Sat, Nov 28"). */
    internal fun dayEntry(date: LocalDate) = Week(
        label = date.format(dayLabel),
        detail = null,
        number = date.year * 10_000 + date.monthValue * 100 + date.dayOfMonth,
        seasonType = 0,
        start = null,
        end = null,
        date = date,
    )

    private fun parseWeek(e: JsonObject?, seasonType: Int): Week? {
        e ?: return null
        val number = e["value"].int ?: return null
        return Week(
            label = e["label"].str ?: "Week $number",
            detail = e["detail"].str,
            number = number,
            seasonType = seasonType,
            start = parseInstant(e["startDate"].str),
            end = parseInstant(e["endDate"].str),
        )
    }

    /** Parses one competition object; shared by the scoreboard and the game summary header. */
    internal fun parseCompetition(
        id: String?,
        fallbackDate: String?,
        comp: JsonObject?,
        fallbackStatus: JsonObject? = null,
        venueOverride: String? = null,
    ): Game? {
        id ?: return null
        comp ?: return null
        val type = (comp["status"].obj ?: fallbackStatus)?.get("type").obj
        val state = when (type?.get("state").str) {
            "in" -> GameState.LIVE
            "post" -> GameState.FINAL
            else -> when (type?.get("name").str) {
                "STATUS_POSTPONED", "STATUS_CANCELED", "STATUS_DELAYED" -> GameState.POSTPONED
                else -> GameState.PRE
            }
        }
        val situation = comp["situation"].obj
        val possessionId = situation?.get("possession").str
        val competitors = comp["competitors"].arr.orEmpty().mapNotNull { parseTeam(it.obj, possessionId, state) }
        val home = competitors.firstOrNull { it.isHome } ?: competitors.getOrNull(0) ?: return null
        val away = competitors.firstOrNull { !it.isHome && it !== home } ?: competitors.getOrNull(1) ?: return null

        val broadcast = comp["broadcasts"].arr.orEmpty()
            .flatMap { b ->
                val o = b.obj
                o?.get("names").arr.orEmpty().mapNotNull { it.str } + listOfNotNull(o?.get("media").obj?.get("shortName").str)
            }
            .distinct().joinToString(", ").ifBlank { null }

        return Game(
            id = id,
            startTime = parseInstant(comp["date"].str ?: fallbackDate),
            state = state,
            statusDetail = type?.get("shortDetail").str ?: type?.get("detail").str ?: type?.get("description").str ?: "",
            away = away,
            home = home,
            broadcast = broadcast,
            venue = venueOverride ?: comp["venue"].obj?.get("fullName").str,
            location = comp["venue"].obj?.get("address").obj?.let { a ->
                listOfNotNull(a["city"].str, a["state"].str ?: a["country"].str).joinToString(", ").ifBlank { null }
            },
            note = comp["notes"].arr?.firstOrNull()?.obj?.get("headline").str,
            period = (comp["status"].obj ?: fallbackStatus)?.get("period").int?.takeIf { it > 0 },
            clockSeconds = (comp["status"].obj ?: fallbackStatus)?.get("clock").str?.toDoubleOrNull(),
            conferenceGame = comp["conferenceCompetition"].bool == true,
            oddsFavoriteId = oddsFavorite(comp["odds"].arr?.firstOrNull()?.obj, away.id, home.id),
            // Only with a real point spread: soccer's "details" is a moneyline ("CHI +135").
            spread = comp["odds"].arr?.firstOrNull()?.obj?.takeIf { it["spread"] != null }?.get("details").str?.let(::spreadOf),
            overUnder = comp["odds"].arr?.firstOrNull()?.obj?.get("overUnder").str?.toDoubleOrNull()?.let(::lineText),
            field = if (state == GameState.LIVE) parseField(situation) else null,
            situation = if (state == GameState.LIVE) {
                situation?.get("downDistanceText").str
                    // Baseball: "1 out" / "2 outs".
                    ?: situation?.get("outs").int?.let { if (it == 1) "1 out" else "$it outs" }
            } else null,
        )
    }

    /**
     * Who the sportsbook favors: ESPN's favorite flags, else the lower moneyline, else the spread
     * (negative for the home side means home is favored).
     */
    private fun oddsFavorite(o: JsonObject?, awayId: String, homeId: String): String? {
        o ?: return null
        if (o["homeTeamOdds"].obj?.get("favorite").bool == true) return homeId
        if (o["awayTeamOdds"].obj?.get("favorite").bool == true) return awayId
        fun ml(side: String) = (o["moneyline"].obj?.get(side).obj?.let { it["close"].obj ?: it["open"].obj }?.get("odds").str
            ?: o["${side}TeamOdds"].obj?.get("moneyLine").str)?.replace("+", "")?.toIntOrNull()
        val a = ml("away"); val h = ml("home")
        if (a != null && h != null && a != h) return if (a < h) awayId else homeId
        val spread = o["spread"].str?.toDoubleOrNull()
            ?: o["pointSpread"].obj?.get("home").obj?.let { it["close"].obj ?: it["open"].obj }?.get("line").str
                ?.replace("+", "")?.toDoubleOrNull()
        return when {
            spread == null || spread == 0.0 -> null
            spread < 0 -> homeId
            else -> awayId
        }
    }

    /** "TB -3.5" → "-3.5"; "EVEN" or "PK" → "PK". */
    private fun spreadOf(details: String): String? {
        val last = details.trim().substringAfterLast(' ')
        val n = last.toDoubleOrNull() ?: return if (details.contains("EVEN", true) || details.contains("PK", true)) "PK" else null
        return if (n == 0.0) "PK" else lineText(n)
    }

    /** 3.0 → "3", -3.5 → "-3.5". */
    private fun lineText(n: Double): String = if (n % 1.0 == 0.0) n.toInt().toString() else n.toString()

    /** Football only: other sports' situations have no yard line. */
    private fun parseField(s: JsonObject?): FieldState? {
        s ?: return null
        val yard = s["yardLine"].int?.takeIf { it in 0..100 } ?: return null
        val drive = s["lastPlay"].obj?.get("drive").obj
        return FieldState(
            yardLine = yard,
            possessionId = s["possession"].str,
            down = s["down"].int?.takeIf { it in 1..4 },
            distance = s["distance"].int?.takeIf { it > 0 },
            possessionText = s["possessionText"].str,
            downText = s["shortDownDistanceText"].str,
            isRedZone = s["isRedZone"].bool == true,
            driveStart = drive?.get("start").obj?.get("yardLine").int?.takeIf { it in 0..100 },
            driveSummary = drive?.get("description").str,
            lastPlay = s["lastPlay"].obj?.get("text").str,
        )
    }

    private fun parseTeam(c: JsonObject?, possessionId: String?, state: GameState): TeamScore? {
        c ?: return null
        val team = c["team"].obj ?: return null
        val id = team["id"].str ?: c["id"].str ?: return null
        val rank = (c["curatedRank"].obj?.get("current").int ?: c["rank"].int)?.takeIf { it in 1..25 }
        val records = c["records"].arr ?: c["record"].arr
        val record = records?.firstOrNull { it.obj?.get("type").str == "total" }?.obj?.get("summary").str
            ?: records?.firstOrNull()?.obj?.get("summary").str
        val logo = team["logo"].str ?: team["logos"].arr?.firstOrNull()?.obj?.get("href").str
        val possession = possessionId?.let { it == id } ?: (c["possession"].bool == true)
        return TeamScore(
            conferenceId = team["conferenceId"].str,
            id = id,
            name = team["displayName"].str ?: team["shortDisplayName"].str ?: team["location"].str ?: team["name"].str ?: "TBD",
            shortName = team["shortDisplayName"].str ?: team["location"].str ?: team["name"].str ?: "TBD",
            abbreviation = team["abbreviation"].str ?: "",
            logoUrl = logo,
            color = team["color"].str,
            alternateColor = team["alternateColor"].str,
            score = if (state == GameState.PRE) null else c["score"].str,
            rank = rank,
            record = record,
            isHome = c["homeAway"].str == "home",
            isWinner = c["winner"].bool == true,
            hasPossession = state == GameState.LIVE && possession,
            lineScores = c["linescores"].arr.orEmpty().mapNotNull { ls ->
                val o = ls.obj
                o?.get("displayValue").str ?: o?.get("value").int?.toString()
            },
        )
    }
}
