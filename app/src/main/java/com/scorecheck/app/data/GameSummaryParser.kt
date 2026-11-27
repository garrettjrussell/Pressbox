package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject

/** Parses ESPN's per-game "summary" JSON into a [GameDetail]. Lenient, like [ScoreboardParser]. */
object GameSummaryParser {

    fun parse(eventId: String, body: String): GameDetail? {
        val root = espnJson.parseToJsonElement(body).obj ?: return null
        val header = root["header"].obj
        val gameInfo = root["gameInfo"].obj
        val venue = gameInfo?.get("venue").obj
        val game = ScoreboardParser.parseCompetition(
            id = header?.get("id").str ?: eventId,
            fallbackDate = null,
            comp = header?.get("competitions").arr?.firstOrNull()?.obj,
            venueOverride = venue?.get("fullName").str,
        ) ?: return null

        val address = venue?.get("address").obj
        val location = listOfNotNull(address?.get("city").str, address?.get("state").str)
            .joinToString(", ").ifBlank { null }

        return GameDetail(
            game = game,
            scoringPlays = root["scoringPlays"].arr.orEmpty().mapNotNull { parseScoringPlay(it.obj) },
            teamStats = parseTeamStats(root["boxscore"].obj, game),
            leaders = parseLeaders(root, game),
            location = location,
            attendance = gameInfo?.get("attendance").int?.takeIf { it > 0 },
            odds = parseOdds(root),
        )
    }

    private fun parseScoringPlay(p: JsonObject?): ScoringPlay? {
        p ?: return null
        val text = p["text"].str ?: return null
        val team = p["team"].obj
        return ScoringPlay(
            teamId = team?.get("id").str,
            teamLogo = team?.get("logo").str ?: team?.get("logos").arr?.firstOrNull()?.obj?.get("href").str,
            type = p["type"].obj?.get("text").str,
            text = text,
            period = p["period"].obj?.get("number").int,
            clock = p["clock"].obj?.get("displayValue").str,
            awayScore = p["awayScore"].str,
            homeScore = p["homeScore"].str,
        )
    }

    private fun parseTeamStats(boxscore: JsonObject?, game: Game): List<StatLine> {
        val teams = boxscore?.get("teams").arr.orEmpty().mapNotNull { it.obj }
        fun statsFor(teamId: String): Map<String, Pair<String, String>> =
            teams.firstOrNull { it["team"].obj?.get("id").str == teamId }
                ?.get("statistics").arr.orEmpty()
                .mapNotNull { s ->
                    val o = s.obj ?: return@mapNotNull null
                    val name = o["name"].str ?: return@mapNotNull null
                    val value = o["displayValue"].str ?: return@mapNotNull null
                    name to ((o["label"].str ?: name) to value)
                }.toMap()

        val away = statsFor(game.away.id)
        val home = statsFor(game.home.id)
        // Keep ESPN's order, but only stats both teams report.
        return away.keys.filter { it in home }.map { key ->
            StatLine(label = away.getValue(key).first, away = away.getValue(key).second, home = home.getValue(key).second)
        }
    }

    private fun parseLeaders(root: JsonObject, game: Game): List<LeaderCategory> {
        val byTeam = root["leaders"].arr.orEmpty().mapNotNull { it.obj }.associateBy { it["team"].obj?.get("id").str }
        fun categories(teamId: String): Map<String, Pair<String, Leader?>> =
            byTeam[teamId]?.get("leaders").arr.orEmpty().mapNotNull { c ->
                val o = c.obj ?: return@mapNotNull null
                val name = o["name"].str ?: return@mapNotNull null
                val label = o["displayName"].str ?: name
                val top = o["leaders"].arr?.firstOrNull()?.obj
                val athlete = top?.get("athlete").obj
                val leader = athlete?.let {
                    Leader(
                        name = it["shortName"].str ?: it["displayName"].str ?: return@let null,
                        position = it["position"].obj?.get("abbreviation").str,
                        headshot = it["headshot"].obj?.get("href").str,
                        line = top?.get("displayValue").str ?: "",
                    )
                }
                name to (label to leader)
            }.toMap()

        val away = categories(game.away.id)
        val home = categories(game.home.id)
        return (away.keys + home.keys).distinct().map { key ->
            LeaderCategory(
                label = (away[key] ?: home[key])!!.first,
                away = away[key]?.second,
                home = home[key]?.second,
            )
        }.filter { it.away != null || it.home != null }
    }

    private fun parseOdds(root: JsonObject): String? {
        val pick = root["pickcenter"].arr?.firstOrNull()?.obj ?: root["odds"].arr?.firstOrNull()?.obj ?: return null
        val details = pick["details"].str
        val ou = pick["overUnder"].str?.let { "O/U $it" }
        return listOfNotNull(details, ou).joinToString("  ·  ").ifBlank { null }
    }
}
