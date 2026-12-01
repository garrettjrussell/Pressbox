package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject

/** A player's page: who they are, their team, a few headline numbers, season stats and recent games. */
data class PlayerProfile(
    val id: String,
    val name: String,
    val headshot: String?,
    /** "#23 · Forward". */
    val subtitle: String,
    val teamName: String?,
    val teamLogo: String?,
    /** ESPN's team colours (hex, no #). */
    val teamColor: String?,
    val teamAltColor: String?,
    /** Headline season numbers: ("PPG", "25.6"). */
    val headline: List<Pair<String, String>>,
    /** Bio facts: ("Age", "33"), ("Height", "6' 10\""), … */
    val bio: List<Pair<String, String>>,
    /** Season, last 5, career… one row each. */
    val seasonStats: PlayerStatTable?,
    /** The last few games: opponent, result, that game's line. */
    val recentGames: PlayerStatTable?,
)

/** Parses ESPN's athlete page ("…/athletes/{id}") and its overview ("…/overview"). */
object PlayerProfileParser {
    fun parse(bioBody: String, overviewBody: String?): PlayerProfile? {
        val a = espnJson.parseToJsonElement(bioBody).obj?.get("athlete").obj ?: return null
        val id = a["id"].str ?: return null
        val team = a["team"].obj
        val position = a["position"].obj?.get("displayName").str
        val headline = a["statsSummary"].obj?.get("statistics").arr.orEmpty().mapNotNull { it.obj }.mapNotNull { s ->
            val label = s["shortDisplayName"].str ?: s["abbreviation"].str ?: return@mapNotNull null
            val value = s["displayValue"].str ?: return@mapNotNull null
            label to value
        }.take(4)
        val bio = listOfNotNull(
            a["age"].str?.let { "Age" to it },
            a["displayHeight"].str?.let { h -> "Height" to listOfNotNull(h, a["displayWeight"].str).joinToString(", ") },
            a["displayBirthPlace"].str?.let { "Born" to it },
            a["college"].obj?.get("name").str?.let { "College" to it },
            a["displayDraft"].str?.let { "Draft" to it },
            a["displayExperience"].str?.let { "Experience" to it },
        )
        val overview = overviewBody?.let { runCatching { espnJson.parseToJsonElement(it).obj }.getOrNull() }
        return PlayerProfile(
            id = id,
            name = a["displayName"].str ?: return null,
            headshot = a["headshot"].obj?.get("href").str,
            subtitle = listOfNotNull(a["displayJersey"].str ?: a["jersey"].str?.let { "#$it" }, position).joinToString(" · "),
            teamName = team?.get("displayName").str,
            teamLogo = team?.get("logos").arr?.firstOrNull()?.obj?.get("href").str,
            teamColor = team?.get("color").str,
            teamAltColor = team?.get("alternateColor").str,
            headline = headline,
            bio = bio,
            seasonStats = overview?.let(::seasonStats),
            recentGames = overview?.let(::recentGames),
        )
    }

    /** "Regular Season", "Last 5 Games", "Career"…: a row each. */
    private fun seasonStats(o: JsonObject): PlayerStatTable? {
        val st = o["statistics"].obj ?: return null
        val labels = st["labels"].arr.orEmpty().mapNotNull { it.str }
        val rows = st["splits"].arr.orEmpty().mapNotNull { it.obj }.mapNotNull { s ->
            val name = s["displayName"].str ?: return@mapNotNull null
            PlayerStatRow(name, null, s["stats"].arr.orEmpty().mapNotNull { it.str })
        }
        return if (labels.isEmpty() || rows.isEmpty()) null else PlayerStatTable("Season stats", labels, rows)
    }

    /** The last five games: "@ TOR" with "W 103-99", then that game's line. */
    private fun recentGames(o: JsonObject): PlayerStatTable? {
        val gl = o["gameLog"].obj ?: return null
        val events = gl["events"].obj ?: return null
        val totals = gl["statistics"].arr?.firstOrNull()?.obj ?: return null
        val labels = totals["labels"].arr.orEmpty().mapNotNull { it.str }
        val rows = totals["events"].arr.orEmpty().mapNotNull { it.obj }.take(5).mapNotNull { e ->
            val ev = events[e["eventId"].str ?: return@mapNotNull null].obj ?: return@mapNotNull null
            val opp = ev["opponent"].obj?.get("abbreviation").str ?: return@mapNotNull null
            PlayerStatRow(
                name = "${ev["atVs"].str ?: "vs"} $opp",
                detail = listOfNotNull(ev["gameResult"].str, ev["score"].str).joinToString(" ").ifBlank { null },
                stats = e["stats"].arr.orEmpty().mapNotNull { it.str },
                headshot = ev["opponent"].obj?.get("logo").str,
            )
        }
        return if (labels.isEmpty() || rows.isEmpty()) null else PlayerStatTable("Last ${rows.size} games", labels, rows)
    }
}
