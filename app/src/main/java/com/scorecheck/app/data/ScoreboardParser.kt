package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject

/**
 * Parses ESPN's public scoreboard JSON. The format is undocumented, so everything is read
 * leniently: missing or odd fields degrade to null instead of failing the whole response.
 */
object ScoreboardParser {
    /** ESPN's calendar includes an "Off Season" period (type 4) with no games; leave it out. */
    private const val OFF_SEASON = 4

    fun parse(body: String): Scoreboard {
        val root = espnJson.parseToJsonElement(body).obj ?: return Scoreboard(null, null, emptyList(), emptyList())
        val league = root["leagues"].arr?.firstOrNull()?.obj
        val seasonType = root["season"].obj?.get("type").int ?: league?.get("season").obj?.get("type").obj?.get("type").int
        val season = root["season"].obj?.get("year").int ?: league?.get("season").obj?.get("year").int
        val weekNumber = root["week"].obj?.get("number").int

        val weeks = league?.get("calendar").arr.orEmpty().flatMap { period ->
            val p = period.obj ?: return@flatMap emptyList()
            val type = p["value"].int ?: return@flatMap emptyList()
            if (type == OFF_SEASON) return@flatMap emptyList()
            p["entries"].arr.orEmpty().mapNotNull { e -> parseWeek(e.obj, type) }
        }
        val current = weeks.firstOrNull { it.seasonType == seasonType && it.number == weekNumber }

        val games = root["events"].arr.orEmpty().mapNotNull { e ->
            val event = e.obj ?: return@mapNotNull null
            parseCompetition(
                id = event["id"].str,
                fallbackDate = event["date"].str,
                comp = event["competitions"].arr?.firstOrNull()?.obj,
                fallbackStatus = event["status"].obj,
            )
        }
        return Scoreboard(season, current, weeks, games)
    }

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
            situation = if (state == GameState.LIVE) situation?.get("downDistanceText").str else null,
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
            id = id,
            name = team["displayName"].str ?: team["shortDisplayName"].str ?: team["location"].str ?: team["name"].str ?: "TBD",
            shortName = team["shortDisplayName"].str ?: team["location"].str ?: team["name"].str ?: "TBD",
            abbreviation = team["abbreviation"].str ?: "",
            logoUrl = logo,
            color = team["color"].str,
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
