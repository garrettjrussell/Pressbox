package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject

/** One table: a conference, division or league, teams in standing order. */
data class StandingsGroup(val name: String, val rows: List<StandingRow>)

data class StandingRow(
    val teamId: String,
    val name: String,
    val abbreviation: String,
    val logoUrl: String?,
    /** Position or playoff seed shown at the left. */
    val position: Int?,
    /** ESPN's stat values by type ("total", "vsconf", "gamesbehind"…). */
    val stats: Map<String, String>,
    /** Clinched marker from ESPN ("x", "y", "z", "e"…), if any. */
    val clincher: String?,
)

/** A poll: AP Top 25, Coaches Poll, or the College Football Playoff committee's ranking. */
data class Poll(val name: String, val ranks: List<PollRank>)

data class PollRank(
    val rank: Int,
    val previous: Int?,
    val teamId: String,
    val name: String,
    val logoUrl: String?,
    val record: String?,
    val points: String?,
    val firstPlaceVotes: Int?,
)

/** A column in a league's standings table: its heading and the ESPN stat it shows. */
data class StandingsColumn(val label: String, val types: List<String>)

/** Which columns each league's table shows; the first stat type found wins. */
fun League.standingsColumns(): List<StandingsColumn> = when (this) {
    League.COLLEGE_FOOTBALL, League.COLLEGE_BASKETBALL -> listOf(
        StandingsColumn("Conf", listOf("vsconf")),
        StandingsColumn("Overall", listOf("total")),
        StandingsColumn("Strk", listOf("streak")),
    )
    League.NFL -> listOf(
        StandingsColumn("W-L", listOf("total")),
        StandingsColumn("Pct", listOf("winpercent")),
        StandingsColumn("Div", listOf("vsdiv", "divisionrecord")),
        StandingsColumn("Strk", listOf("streak")),
    )
    League.NBA, League.MLB -> listOf(
        StandingsColumn("W-L", listOf("total")),
        StandingsColumn("GB", listOf("gamesbehind")),
        StandingsColumn("L10", listOf("lasttengames")),
        StandingsColumn("Strk", listOf("streak")),
    )
    League.MLS -> listOf(
        StandingsColumn("Pts", listOf("points")),
        StandingsColumn("GP", listOf("gamesplayed")),
        StandingsColumn("W-D-L", listOf("total")),
        StandingsColumn("GD", listOf("pointdifferential")),
    )
}

/** ESPN's apis/v2 standings: a tree of groups whose leaves hold the teams. */
object StandingsParser {
    fun parse(body: String): List<StandingsGroup> {
        val root = espnJson.parseToJsonElement(body).obj ?: return emptyList()
        val out = mutableListOf<StandingsGroup>()
        fun walk(o: JsonObject) {
            val entries = o["standings"].obj?.get("entries").arr
            if (!entries.isNullOrEmpty()) {
                val rows = entries.mapNotNull { parseRow(it.obj) }
                // Order by playoff seed when every team has one, else keep ESPN's order.
                val ordered = if (rows.all { it.position != null }) rows.sortedBy { it.position } else rows
                out += StandingsGroup(o["name"].str ?: o["abbreviation"].str ?: "Standings", ordered)
            }
            o["children"].arr.orEmpty().mapNotNull { it.obj }.forEach(::walk)
        }
        walk(root)
        return out
    }

    private fun parseRow(e: JsonObject?): StandingRow? {
        e ?: return null
        val team = e["team"].obj ?: return null
        val stats = e["stats"].arr.orEmpty().mapNotNull { it.obj }
            .mapNotNull { s -> s["type"].str?.let { t -> t to (s["displayValue"].str ?: s["value"].str ?: "") } }
            .filter { (t, _) -> '_' !in t }                          // skip the home/away splits
            .toMap()
        return StandingRow(
            teamId = team["id"].str ?: return null,
            name = team["shortDisplayName"].str ?: team["displayName"].str ?: team["name"].str ?: "Team",
            abbreviation = team["abbreviation"].str ?: "",
            logoUrl = team["logos"].arr?.firstOrNull()?.obj?.get("href").str ?: team["logo"].str,
            position = (stats["playoffseed"] ?: stats["rank"])?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 },
            stats = stats,
            clincher = stats["clincher"]?.takeIf { it.isNotBlank() && it != "-" },
        )
    }
}

/** ESPN's site/v2 rankings: AP, Coaches and (football) the CFP committee. */
object RankingsParser {
    fun parse(body: String): List<Poll> {
        val root = espnJson.parseToJsonElement(body).obj ?: return emptyList()
        return root["rankings"].arr.orEmpty().mapNotNull { it.obj }
            .filter { it["type"].str != "fcs" }                       // FCS isn't in the app
            .mapNotNull { p ->
                val ranks = p["ranks"].arr.orEmpty().mapNotNull { r ->
                    val o = r.obj ?: return@mapNotNull null
                    val team = o["team"].obj ?: return@mapNotNull null
                    PollRank(
                        rank = o["current"].int ?: return@mapNotNull null,
                        previous = o["previous"].int?.takeIf { it > 0 },
                        teamId = team["id"].str ?: return@mapNotNull null,
                        name = team["location"].str ?: team["name"].str ?: "Team",
                        logoUrl = team["logo"].str ?: team["logos"].arr?.firstOrNull()?.obj?.get("href").str,
                        record = o["recordSummary"].str,
                        points = o["points"].str?.toDoubleOrNull()?.takeIf { it > 0 }?.toInt()?.toString(),
                        firstPlaceVotes = o["firstPlaceVotes"].int?.takeIf { it > 0 },
                    )
                }
                if (ranks.isEmpty()) null else Poll(p["name"].str ?: "Poll", ranks)
            }
    }
}
