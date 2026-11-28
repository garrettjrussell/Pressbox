package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject
import java.time.Instant

/** A team's season: every game with its result, or its start time if not played yet. */
data class TeamSchedule(
    val teamName: String,
    val record: String?,
    val games: List<ScheduleGame>,
) {
    /** The game to open on: the one in progress, else the next one, else the last. */
    val focusIndex: Int get() =
        games.indexOfFirst { it.state == GameState.LIVE }.takeIf { it >= 0 }
            ?: games.indexOfFirst { it.state == GameState.PRE }.takeIf { it >= 0 }
            ?: games.lastIndex.coerceAtLeast(0)
}

data class ScheduleGame(
    val id: String,
    val date: Instant?,
    val isHome: Boolean,
    val opponent: String,
    val opponentAbbr: String,
    val opponentLogo: String?,
    val opponentRank: Int?,
    val state: GameState,
    val teamScore: String?,
    val opponentScore: String?,
    /** true = won, false = lost, null = not finished (or a tie). */
    val won: Boolean?,
    /** "Final/OT", "10:55 - 2nd", "4/9 - 7:00 PM EDT". */
    val statusDetail: String,
    /** "Postseason" etc.; null for the regular season. */
    val seasonPart: String?,
)

/** ESPN's teams/{id}/schedule feed. */
object TeamScheduleParser {
    fun parse(teamId: String, body: String): TeamSchedule? {
        val root = espnJson.parseToJsonElement(body).obj ?: return null
        val team = root["team"].obj
        val games = root["events"].arr.orEmpty().mapNotNull { parseGame(teamId, it.obj) }
        return TeamSchedule(
            teamName = team?.get("displayName").str ?: team?.get("shortDisplayName").str ?: "Team",
            record = team?.get("recordSummary").str,
            games = games.sortedBy { it.date },
        )
    }

    private fun parseGame(teamId: String, e: JsonObject?): ScheduleGame? {
        e ?: return null
        val comp = e["competitions"].arr?.firstOrNull()?.obj ?: return null
        val sides = comp["competitors"].arr.orEmpty().mapNotNull { it.obj }
        val us = sides.firstOrNull { it["team"].obj?.get("id").str == teamId || it["id"].str == teamId } ?: return null
        val them = sides.firstOrNull { it !== us } ?: return null
        val themTeam = them["team"].obj
        val type = comp["status"].obj?.get("type").obj
        val state = when (type?.get("state").str) {
            "in" -> GameState.LIVE
            "post" -> GameState.FINAL
            else -> if (type?.get("name").str in setOf("STATUS_POSTPONED", "STATUS_CANCELED")) GameState.POSTPONED else GameState.PRE
        }
        fun score(o: JsonObject) = o["score"].obj?.get("displayValue").str ?: o["score"].str
        val ours = score(us)
        val theirs = score(them)
        val won = when {
            state != GameState.FINAL -> null
            us["winner"].bool == true -> true
            them["winner"].bool == true -> false
            else -> null
        }
        val part = e["seasonType"].obj?.get("name").str?.takeIf { it != "Regular Season" }
        return ScheduleGame(
            id = e["id"].str ?: return null,
            date = parseInstant(e["date"].str ?: comp["date"].str),
            isHome = us["homeAway"].str == "home",
            opponent = themTeam?.get("shortDisplayName").str ?: themTeam?.get("displayName").str ?: "TBD",
            opponentAbbr = themTeam?.get("abbreviation").str ?: "",
            opponentLogo = themTeam?.get("logo").str ?: themTeam?.get("logos").arr?.firstOrNull()?.obj?.get("href").str,
            opponentRank = them["curatedRank"].obj?.get("current").int?.takeIf { it in 1..25 },
            state = state,
            teamScore = if (state == GameState.PRE) null else ours,
            opponentScore = if (state == GameState.PRE) null else theirs,
            won = won,
            statusDetail = type?.get("shortDetail").str ?: type?.get("detail").str ?: "",
            seasonPart = part,
        )
    }
}
