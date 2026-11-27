package com.scorecheck.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/**
 * Parses ESPN's public scoreboard JSON. The format is undocumented, so everything is read
 * leniently: missing or odd fields degrade to null instead of failing the whole response.
 */
object ScoreboardParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(body: String): Scoreboard {
        val root = json.parseToJsonElement(body).obj ?: return Scoreboard(null, null, emptyList(), emptyList())
        val league = root["leagues"].arr?.firstOrNull()?.obj
        val seasonType = root["season"].obj?.get("type").int ?: league?.get("season").obj?.get("type").obj?.get("type").int
        val season = root["season"].obj?.get("year").int ?: league?.get("season").obj?.get("year").int
        val weekNumber = root["week"].obj?.get("number").int

        val weeks = league?.get("calendar").arr.orEmpty().flatMap { period ->
            val p = period.obj ?: return@flatMap emptyList()
            val type = p["value"].int ?: return@flatMap emptyList()
            p["entries"].arr.orEmpty().mapNotNull { e -> parseWeek(e.obj, type) }
        }
        val current = weeks.firstOrNull { it.seasonType == seasonType && it.number == weekNumber }

        val games = root["events"].arr.orEmpty().mapNotNull { parseGame(it.obj) }
        return Scoreboard(season, current, weeks, games)
    }

    private fun parseWeek(e: JsonObject?, seasonType: Int): Week? {
        e ?: return null
        val number = e["value"].int ?: return null
        val label = e["label"].str ?: "Week $number"
        return Week(
            label = label,
            detail = e["detail"].str,
            number = number,
            seasonType = seasonType,
            start = parseInstant(e["startDate"].str),
            end = parseInstant(e["endDate"].str),
        )
    }

    private fun parseGame(event: JsonObject?): Game? {
        event ?: return null
        val id = event["id"].str ?: return null
        val comp = event["competitions"].arr?.firstOrNull()?.obj ?: return null
        val status = (comp["status"].obj ?: event["status"].obj)
        val type = status?.get("type").obj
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
        val away = competitors.firstOrNull { !it.isHome } ?: competitors.getOrNull(1) ?: return null

        val broadcast = comp["broadcasts"].arr.orEmpty()
            .flatMap { b -> b.obj?.get("names").arr.orEmpty().mapNotNull { it.str } }
            .distinct().joinToString(", ").ifBlank { null }

        return Game(
            id = id,
            startTime = parseInstant(event["date"].str ?: comp["date"].str),
            state = state,
            statusDetail = type?.get("shortDetail").str ?: type?.get("detail").str ?: type?.get("description").str ?: "",
            away = away,
            home = home,
            broadcast = broadcast,
            venue = comp["venue"].obj?.get("fullName").str,
            situation = if (state == GameState.LIVE) situation?.get("downDistanceText").str else null,
        )
    }

    private fun parseTeam(c: JsonObject?, possessionId: String?, state: GameState): TeamScore? {
        c ?: return null
        val team = c["team"].obj ?: return null
        val id = team["id"].str ?: c["id"].str ?: return null
        val rank = c["curatedRank"].obj?.get("current").int?.takeIf { it in 1..25 }
        val record = c["records"].arr?.firstOrNull { it.obj?.get("type").str == "total" }?.obj?.get("summary").str
            ?: c["records"].arr?.firstOrNull()?.obj?.get("summary").str
        val logo = team["logo"].str ?: team["logos"].arr?.firstOrNull()?.obj?.get("href").str
        return TeamScore(
            id = id,
            name = team["displayName"].str ?: team["name"].str ?: "TBD",
            shortName = team["shortDisplayName"].str ?: team["location"].str ?: team["name"].str ?: "TBD",
            abbreviation = team["abbreviation"].str ?: "",
            logoUrl = logo,
            color = team["color"].str,
            score = if (state == GameState.PRE) null else c["score"].str,
            rank = rank,
            record = record,
            isHome = c["homeAway"].str == "home",
            isWinner = c["winner"].bool == true,
            hasPossession = state == GameState.LIVE && possessionId != null && possessionId == id,
        )
    }

    /** ESPN uses ISO-8601 with or without seconds, e.g. "2026-11-28T17:00Z". */
    internal fun parseInstant(s: String?): Instant? {
        if (s.isNullOrBlank()) return null
        return runCatching { Instant.parse(s) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mmX")).toInstant() }.getOrNull()
    }

    private val JsonElement?.obj: JsonObject? get() = this as? JsonObject
    private val JsonElement?.arr: JsonArray? get() = this as? JsonArray
    private val JsonElement?.str: String? get() = (this as? JsonPrimitive)?.contentOrNull
    private val JsonElement?.int: Int? get() = str?.toDoubleOrNull()?.toInt()
    private val JsonElement?.bool: Boolean? get() = str?.toBooleanStrictOrNull()
}
