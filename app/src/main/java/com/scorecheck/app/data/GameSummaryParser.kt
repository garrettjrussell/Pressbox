package com.scorecheck.app.data

import kotlinx.serialization.json.JsonObject

/** Parses ESPN's per-game "summary" JSON into a [GameDetail]. Lenient, like [ScoreboardParser]. */
object GameSummaryParser {

    /**
     * The score after every scoring play, in order (away, home), from the game feed: football's
     * scoring plays, soccer's goals, or the scoring plays in basketball and baseball play-by-play.
     * For lead changes and comebacks in the excitement heartbeat.
     */
    fun scoreTimeline(body: String): List<Pair<Int, Int>> {
        val root = espnJson.parseToJsonElement(body).obj ?: return emptyList()
        val plays = root["scoringPlays"].arr?.takeIf { it.isNotEmpty() }
            ?: root["keyEvents"].arr?.filter { it.obj?.get("scoringPlay").bool == true }?.takeIf { it.isNotEmpty() }
            ?: root["plays"].arr?.filter { it.obj?.get("scoringPlay").bool == true }
            ?: return emptyList()
        val out = ArrayList<Pair<Int, Int>>(plays.size)
        for (p in plays) {
            val o = p.obj ?: continue
            val a = o["awayScore"].str?.toDoubleOrNull()?.toInt() ?: continue
            val h = o["homeScore"].str?.toDoubleOrNull()?.toInt() ?: continue
            if (out.lastOrNull() != (a to h)) out += a to h
        }
        return out
    }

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
            scoringPlays = root["scoringPlays"].arr.orEmpty().mapNotNull { parseScoringPlay(it.obj) }
                .ifEmpty { otherScoring(root) },
            teamStats = parseTeamStats(root["boxscore"].obj, game),
            leaders = parseLeaders(root, game),
            location = location,
            attendance = gameInfo?.get("attendance").int?.takeIf { it > 0 },
            odds = parseOdds(root),
            betting = parseBetting(root, live = game.state == GameState.LIVE),
            predictions = parsePredictions(root, game).takeIf { !it.isEmpty },
            videos = parseVideos(root),
        )
    }

    /** Highlight clips: the HD MP4 (or the plain one), with headline, length and thumbnail. */
    private fun parseVideos(root: JsonObject): List<VideoClip> =
        root["videos"].arr.orEmpty().mapNotNull { it.obj }.mapNotNull { v ->
            val source = v["links"].obj?.get("source").obj
            val url = source?.get("HD").obj?.get("href").str ?: source?.get("href").str ?: return@mapNotNull null
            if (!url.startsWith("https://")) return@mapNotNull null
            VideoClip(
                id = v["id"].str ?: url,
                headline = v["headline"].str ?: v["title"].str ?: "Highlight",
                durationSec = v["duration"].int?.takeIf { it > 0 },
                thumbnail = v["thumbnail"].str,
                url = url,
            )
        }.distinctBy { it.url }

    /**
     * Soccer and baseball summaries have no "scoringPlays": goals are the scoring key events,
     * and baseball's play-by-play marks its scoring plays (only baseball has "atBats").
     */
    private fun otherScoring(root: JsonObject): List<ScoringPlay> {
        root["keyEvents"].arr?.let { events ->
            return events.mapNotNull { it.obj }.filter { it["scoringPlay"].bool == true }.mapNotNull(::parseScoringPlay)
        }
        if (root["atBats"] == null) return emptyList()
        return root["plays"].arr.orEmpty().mapNotNull { it.obj }.filter { it["scoringPlay"].bool == true }.mapNotNull { p ->
            val period = p["period"].obj
            // "Top 3rd": which half of the inning, in place of the unhelpful "Play Result".
            val half = listOfNotNull(period?.get("type").str, period?.get("number").int?.let(::ordinal)).joinToString(" ")
            parseScoringPlay(p)?.copy(type = half.ifBlank { null }, clock = null)
        }
    }

    private fun ordinal(n: Int): String = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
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

    /** Sportsbook lines: live prices during the game, else the closing (latest pregame) ones. */
    internal fun parseBetting(root: JsonObject, live: Boolean): BettingOdds? {
        val pick = root["pickcenter"].arr?.firstOrNull()?.obj ?: return null
        // Live prices read "OFF" while betting is paused; fall back to the latest pregame line then.
        fun usable(o: JsonObject?) = o?.takeIf { it["odds"].str.let { v -> v != null && v != "OFF" } }
        fun pick(o: JsonObject?): JsonObject? = o?.let { s -> (if (live) usable(s["live"].obj) else null) ?: s["close"].obj ?: s["current"].obj }
        fun line(o: JsonObject?) = pick(o)?.let { OddsLine(it["line"].str, it["odds"].str) }
        fun price(o: JsonObject?) = pick(o)?.get("odds").str
        fun open(o: JsonObject?, key: String) = o?.get("open").obj?.get(key).str
        val spread = pick["pointSpread"].obj
        val total = pick["total"].obj
        val ml = pick["moneyline"].obj
        val awayOdds = pick["awayTeamOdds"].obj
        val homeOdds = pick["homeTeamOdds"].obj
        // Older feeds only have the flat numbers.
        val flatSpread = pick["spread"].str?.toDoubleOrNull()
        fun signed(d: Double) = (if (d > 0) "+" else "") + d.toString().removeSuffix(".0")
        val odds = BettingOdds(
            provider = pick["provider"].obj?.get("name").str,
            live = live && usable(spread?.get("home").obj?.get("live").obj) != null,
            awaySpread = line(spread?.get("away").obj)
                ?: flatSpread?.let { OddsLine(signed(-it), awayOdds?.get("spreadOdds").str?.let(::moneyText)) },
            homeSpread = line(spread?.get("home").obj)
                ?: flatSpread?.let { OddsLine(signed(it), homeOdds?.get("spreadOdds").str?.let(::moneyText)) },
            over = line(total?.get("over").obj)
                ?: pick["overUnder"].str?.let { OddsLine("o" + it.removeSuffix(".0"), pick["overOdds"].str?.let(::moneyText)) },
            under = line(total?.get("under").obj)
                ?: pick["overUnder"].str?.let { OddsLine("u" + it.removeSuffix(".0"), pick["underOdds"].str?.let(::moneyText)) },
            awayMoneyline = price(ml?.get("away").obj) ?: awayOdds?.get("moneyLine").str?.let(::moneyText),
            homeMoneyline = price(ml?.get("home").obj) ?: homeOdds?.get("moneyLine").str?.let(::moneyText),
            openHomeSpread = open(spread?.get("home").obj, "line"),
            openAwaySpread = open(spread?.get("away").obj, "line"),
            openTotal = open(total?.get("over").obj, "line")?.removePrefix("o"),
            openAwayMoneyline = open(ml?.get("away").obj, "odds"),
            openHomeMoneyline = open(ml?.get("home").obj, "odds"),
        )
        val any = listOf(odds.awaySpread, odds.over, odds.awayMoneyline, odds.homeMoneyline).any { it != null }
        return odds.takeIf { any }
    }

    /** "-198.0" → "-198", "164" → "+164". */
    private fun moneyText(raw: String): String {
        val n = raw.toDoubleOrNull() ?: return raw
        val s = n.toLong().toString()
        return if (n > 0) "+$s" else s
    }

    internal fun parsePredictions(root: JsonObject, game: Game): Predictions {
        val predictor = root["predictor"].obj
        fun pct(team: String) = predictor?.get(team).obj?.get("gameProjection").str?.toFloatOrNull()
        val history = root["winprobability"].arr.orEmpty().mapNotNull { it.obj?.get("homeWinPercentage").str?.toFloatOrNull()?.times(100f) }
        val ats = root["againstTheSpread"].arr.orEmpty().mapNotNull { it.obj }
        fun atsFor(teamId: String) = ats.firstOrNull { it["team"].obj?.get("id").str == teamId }
            ?.get("records").arr?.firstOrNull()?.obj?.get("summary").str
        return Predictions(
            matchupAway = pct("awayTeam"),
            matchupHome = pct("homeTeam"),
            winProbability = history,
            atsAway = atsFor(game.away.id),
            atsHome = atsFor(game.home.id),
        )
    }

    private fun parseOdds(root: JsonObject): String? {
        val pick = root["pickcenter"].arr?.firstOrNull()?.obj ?: root["odds"].arr?.firstOrNull()?.obj ?: return null
        val details = pick["details"].str
        val ou = pick["overUnder"].str?.let { "O/U $it" }
        return listOfNotNull(details, ou).joinToString("  ·  ").ifBlank { null }
    }
}
