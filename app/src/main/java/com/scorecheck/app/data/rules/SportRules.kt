package com.scorecheck.app.data.rules

import com.scorecheck.app.data.ExciteLevel
import com.scorecheck.app.data.Excitement
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.League
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.data.UpsetLevel
import kotlin.math.abs

/**
 * One sport's rules for the excitement heartbeat, upset tags and matchup labels. Each sport has
 * its own file ([CollegeFootballRules], [NflRules], [CollegeBasketballRules], [NbaRules],
 * [MlbRules], [MlsRules]) that sets every number below, so one sport can be tuned without
 * touching the others. The recipes themselves live here.
 *
 * Excitement (live games only; every live game has a heartbeat, resting unless one of these fits):
 *  - Seesaw: lead changes ([seesawAt]: Tense, Racing, Nail-biter) while within [closeMargin].
 *  - Shootout: a team past [highScore] and the trailing team scoring at a full-game pace of
 *    [shootoutPace] while within [closeMargin] (Nail-biter also needs [shootoutNailMargin] or less). Blowouts never count,
 *    because the trailing team's score is what's measured.
 *  - Defensive battle: [defensiveEligible] teams (college: both ranked) combining for at most
 *    [defensivePace] per full game, within [defensiveMargin], from [defensiveFrom] on.
 *  - Comeback: a team erased a [comebackDeficit] deficit (tied or ahead now), or is within
 *    [rallyWithin] after being [rallyDeficit] down. In a weighted game within one score that's the
 *    Comeback level (alongside Shootout, and winning over it); otherwise Tense.
 *  - Tied from [tiedLateFrom] on (the 4th quarter): at least Tense.
 *  - Overtime: Nail-biter.
 *  - Tense or better and within [lateNailMargin] from [lateNailFrom] (the last 8 minutes): Nail-biter.
 *  - Close in the final couple of minutes ([crunchFrom], within [closeMargin]): Nail-biter.
 *  - Matchup weight ([matchupTier], or a conference/division game): Tense while within one score,
 *    from kickoff; Racing once a team passes [highScore] and it's still within one score (Nail-biter
 *    in the 4th); a wider margin drops it back. A conference/division game only counts when
 *    someone in it is winning.
 *  - Division race: a division game with a team leading it or within a game counts as weighted,
 *    whatever the records (not a bad matchup).
 *  - Bad matchup (both teams .500 or worse): flat, except overtime or a one-score finish in the
 *    last 2 minutes, and then only Tense.
 *  - Seesaws, defensive battles and comebacks are Tense; high-scoring games can be Shootouts.
 *  - Margin past [coolOffMargin]: back to resting (not in overtime).
 *  - Nail-biter only from [nailBiterFrom] (the 4th quarter) or in overtime; before, Racing at most.
 *  - Upsets don't move the heartbeat: the Upset tag says that on its own.
 *
 * Lead changes and comebacks come from the game feed's scoring plays (every score, in order),
 * or from the period-by-period line score when the feed hasn't loaded.
 */
abstract class SportRules(val league: League) {

    /** How far through regulation the game is, 0 to 1 (more than 1 in overtime). */
    abstract fun progress(game: Game): Double

    open fun inOvertime(game: Game): Boolean = (game.period ?: 0) > league.regulationPeriods
    open val overtimeLabel = "Overtime"

    // ---- Excitement ---------------------------------------------------------------------------

    /** Within this, a game is close: one score. */
    abstract val closeMargin: Int
    /** Lead changes for Tense, Racing and Nail-biter. */
    abstract val seesawAt: IntArray
    /** The trailing team's full-game scoring pace for Tense, Racing and Nail-biter. */
    abstract val shootoutPace: DoubleArray
    /** A Nail-biter shootout must also be this close. */
    abstract val shootoutNailMargin: Int
    /** Too early before this to judge a scoring pace. */
    open val shootoutFrom = 0.25

    open val defensiveBattles = true
    /** Most combined points per full game for a defensive battle. */
    open val defensivePace = 0.0
    open val defensiveMargin = 0
    /** Defensive battles start here (halftime); Racing from [defensiveLate]. */
    open val defensiveFrom = 0.5
    open val defensiveLate = 0.75
    /** Who a defensive battle is worth watching between: both ranked by default. */
    open fun defensiveEligible(game: Game): Boolean = game.away.rank != null && game.home.rank != null


    /** A Tense-or-better game within [lateNailMargin] from [lateNailFrom] on (the final 8 minutes): Nail-biter. */
    abstract val lateNailFrom: Double
    abstract val lateNailMargin: Int

    /** Within [closeMargin] from here on (the final 2 minutes) is a Nail-biter, whatever else. */
    abstract val crunchFrom: Double

    /** Tied from here on (the start of the 4th quarter) is at least Tense. */
    open val tiedLateFrom = 0.75
    /** Nail-biter only from here on (the 4th quarter); before it, Racing at most. */
    open val nailBiterFrom: Double get() = tiedLateFrom

    // ---- Matchup quality ----
    /** A weighted game with a team past this many points, still within one score, is Racing. */
    abstract val highScore: Int
    /** Both ranked with ranks adding to this or less (#9 vs #11): a heavyweight matchup. */
    open val heavyweightRankSum = 20
    /** Pros (or unranked): both teams winning this share of games make a heavyweight matchup... */
    open val heavyweightPct = 0.7
    /** ...and this share a good one. */
    open val goodPct = 0.6

    abstract val comebackDeficit: Int
    /** A comeback under way: back from this far down... */
    abstract val rallyDeficit: Int
    /** ...to within this. */
    abstract val rallyWithin: Int
    /** The last few minutes: close games here get a level more. */
    abstract val finalStretch: Double
    /** Beyond this margin the heartbeat rests. */
    abstract val coolOffMargin: Int

    /**
     * The heartbeat for a live game (null for any other). [timeline]: the score after each
     * scoring play, in order (away, home), from the game feed; null to use the line score.
     */
    /** How strong the matchup is: 2 heavyweights, 1 good (ranked or winning), 0 ordinary, -1 both .500 or worse. */
    fun matchupTier(game: Game): Int {
        val ra = game.away.rank
        val rh = game.home.rank
        if (ra != null && rh != null) return if (ra + rh <= heavyweightRankSum) 2 else 1
        val pa = winPct(game.away.record)
        val ph = winPct(game.home.record)
        if (pa != null && ph != null) {
            if (pa >= heavyweightPct && ph >= heavyweightPct) return 2
            if (pa >= goodPct && ph >= goodPct) return 1
            if (pa <= 0.5 && ph <= 0.5) return -1          // both .500 or worse: a bad matchup
        }
        return 0
    }

    fun excitement(
        game: Game,
        timeline: List<Pair<Int, Int>>? = null,
        divisions: Map<String, String> = emptyMap(),
        /** Teams leading their division (college: conference) or within a game of it: a division game with one matters. */
        race: Set<String> = emptySet(),
        /** College football's playoff picture: a game with a team in it matters. */
        playoff: com.scorecheck.app.data.Playoff = com.scorecheck.app.data.Playoff.NONE,
    ): Excitement? {
        if (game.state != GameState.LIVE) return null
        val a = game.away.score?.toIntOrNull() ?: return null
        val h = game.home.score?.toIntOrNull() ?: return null
        val margin = abs(a - h)
        val p = progress(game)
        val pace = p.coerceAtMost(1.0)
        val ot = inOvertime(game)
        val tl = (timeline?.takeIf { it.isNotEmpty() } ?: lineTimeline(game)) + (a to h)
        val found = mutableListOf<Pair<ExciteLevel, String>>()

        if (ot) found += ExciteLevel.NAIL_BITER to overtimeLabel

        val changes = leadChanges(tl)
        // Most things make a game Tense; Racing is for high-scoring games (and red upsets).
        if (margin <= closeMargin && changes >= seesawAt[0]) found += ExciteLevel.TENSE to "Seesaw · $changes lead changes"

        // A real shootout: a team actually past [highScore] (not just two early scores on a fast pace).
        if (margin <= closeMargin && p >= shootoutFrom && maxOf(a, h) > highScore) {
            val trailingPace = minOf(a, h) / pace
            levelFor(trailingPace, shootoutPace.toList())?.let {
                val level = if (it == ExciteLevel.NAIL_BITER && margin > shootoutNailMargin) ExciteLevel.RACING else it
                found += level to "Scoring pace"
            }
        }

        if (defensiveBattles && defensiveEligible(game) && p >= defensiveFrom && margin <= defensiveMargin &&
            a + h <= defensivePace * pace
        ) {
            val level = if (p >= finalStretch && margin <= shootoutNailMargin) ExciteLevel.NAIL_BITER else ExciteLevel.TENSE
            found += level to "Defensive battle"
        }

        if (margin == 0 && p >= tiedLateFrom) found += ExciteLevel.TENSE to "Tied late"

        val comeback = comeback(tl)
        if (comeback >= comebackDeficit) found += ExciteLevel.TENSE to "Comeback from $comeback down"

        var level = found.maxOfOrNull { it.first } ?: ExciteLevel.RESTING
        if (p >= crunchFrom && margin <= closeMargin) {
            level = ExciteLevel.NAIL_BITER
            found += ExciteLevel.NAIL_BITER to "Close finish"
        }
        // Matchup weight. Two bad teams rate a level lower (overtime and close finishes still count).
        // A weighted game (good or heavyweight teams, or a conference/division game) is Tense while
        // it's within one score, from kickoff; Racing once a team has scored over [highScore] and
        // it's still within one score (a Nail-biter in the 4th). A wider margin drops it back.
        val label = matchupLabel(game, divisions)
        // A division game with the division lead at stake counts, whatever the records.
        val divisionRace = label != null && (game.away.id in race || game.home.id in race)
        val playoffStatus = playoff.statusOf(game)
        val tier = matchupTier(game).let { if ((divisionRace || playoffStatus != null) && it < 0) 0 else it }
        val crunch = p >= crunchFrom && margin <= closeMargin
        if (tier < 0 && !ot && !crunch && level > ExciteLevel.RESTING) level = when (level) {
            ExciteLevel.NAIL_BITER -> ExciteLevel.RACING
            ExciteLevel.COMEBACK, ExciteLevel.RACING -> ExciteLevel.TENSE
            else -> ExciteLevel.RESTING
        }
        // Both teams have to be respectable (ranked, or .500 or better) for anything below to weigh in:
        // a great team against a bad one isn't a big game.
        fun respectable(t: TeamScore) = t.rank != null || (winPct(t.record) ?: 0.0) >= 0.5
        fun top(t: TeamScore) = t.rank != null || (winPct(t.record) ?: 0.0) >= heavyweightPct
        val bothRespectable = respectable(game.away) && respectable(game.home)
        // A top team (ranked, or a pro team winning [heavyweightPct]) against a respectable one...
        val topTeam = bothRespectable && (top(game.away) || top(game.home))
        // ...or a conference/division game between two respectable teams.
        val weighted = tier > 0 || divisionRace || playoffStatus != null || (tier == 0 && ((label != null && bothRespectable) || topTeam))
        if (weighted && margin <= closeMargin) {
            val high = maxOf(a, h) > highScore
            val floor = when {
                high && p >= tiedLateFrom -> ExciteLevel.NAIL_BITER
                high -> ExciteLevel.RACING
                else -> ExciteLevel.TENSE
            }
            if (level < floor) level = floor
            found += floor to when {
                high -> "High-scoring and close"
                playoffStatus == com.scorecheck.app.data.Playoff.Status.BUBBLE -> "CFP bubble"
                playoffStatus != null -> "Playoff race"
                divisionRace -> if (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) "Conf race" else "Division race"
                tier == 2 -> "Heavyweight matchup"
                tier == 1 -> "Quality matchup"; label != null -> label; else -> "Top team in a close game"
            }
            if (tier > 0 && high) found += ExciteLevel.TENSE to if (tier == 2) "Heavyweight matchup" else "Quality matchup"
            if (label != null) found += ExciteLevel.TENSE to label
        }
        // Nail-biters belong to the 4th quarter (and overtime): earlier, Racing at most.
        if (level == ExciteLevel.NAIL_BITER && p < nailBiterFrom && !ot) level = ExciteLevel.RACING
        // Comeback: in a weighted game, a team back from [comebackDeficit] down to tied or ahead, or
        // from [rallyDeficit] down to within [rallyWithin], while it's within one score. Wins over Shootout.
        if (weighted && margin <= closeMargin && level < ExciteLevel.COMEBACK) {
            val rally = rally(tl)
            if (comeback >= comebackDeficit || rally >= rallyDeficit) {
                level = ExciteLevel.COMEBACK
                found += ExciteLevel.COMEBACK to "Comeback from ${maxOf(comeback, rally)} down"
            }
        }
        if (!ot && margin > coolOffMargin) level = ExciteLevel.RESTING
        // Anything exciting that's still within [lateNailMargin] in the last stretch ([lateNailFrom]:
        // the final 8 minutes) is a Nail-biter.
        if (level >= ExciteLevel.TENSE && p >= lateNailFrom && margin <= lateNailMargin && level < ExciteLevel.NAIL_BITER) {
            level = ExciteLevel.NAIL_BITER
            found += ExciteLevel.NAIL_BITER to "Close finish"
        }
        // A bad matchup (both teams .500 or worse) is rated very low: flat, except overtime or a
        // one-score finish in the last 2 minutes, and even then only Tense.
        if (tier < 0) {
            level = if (ot || crunch) ExciteLevel.TENSE else ExciteLevel.RESTING
            found.removeAll { true }
            if (ot) found += ExciteLevel.TENSE to overtimeLabel else if (crunch) found += ExciteLevel.TENSE to "Close finish"
        }
        val reasons = if (level == ExciteLevel.RESTING) emptyList()
            else found.sortedByDescending { it.first }.map { it.second }.distinct()
        return Excitement(level, reasons)
    }

    /** The highest level whose threshold [value] reaches, or null. */
    private fun levelFor(value: Double, thresholds: List<Double>): ExciteLevel? = when {
        value >= thresholds[2] -> ExciteLevel.NAIL_BITER
        value >= thresholds[1] -> ExciteLevel.RACING
        value >= thresholds[0] -> ExciteLevel.TENSE
        else -> null
    }

    /** The score at the end of each period, from the line score. */
    fun lineTimeline(game: Game): List<Pair<Int, Int>> {
        val aw = game.away.lineScores.map { it.toDoubleOrNull()?.toInt() ?: 0 }
        val hm = game.home.lineScores.map { it.toDoubleOrNull()?.toInt() ?: 0 }
        var ta = 0; var th = 0
        return (0 until maxOf(aw.size, hm.size)).map { i ->
            ta += aw.getOrElse(i) { 0 }; th += hm.getOrElse(i) { 0 }
            ta to th
        }
    }

    /**
     * Lead changes: the lead flipping straight from one team to the other, or the trailing team
     * tying it (counted the moment it's tied; whoever then goes back ahead doesn't add another).
     * Browns 3-0, 3-3, Browns 10-3, 10-10, Browns 13-10, 13-13 is three.
     */
    fun leadChanges(timeline: List<Pair<Int, Int>>): Int {
        var state = 0
        var changes = 0
        for ((a, h) in timeline) {
            val now = when { a > h -> 1; h > a -> -1; else -> 0 }
            if (state != 0 && now != state) changes++          // tied up, or flipped
            state = now
        }
        return changes
    }

    /** The trailing team's worst deficit, when it's now within [rallyWithin] (a comeback under way); 0 otherwise. */
    fun rally(timeline: List<Pair<Int, Int>>): Int {
        val (a, h) = timeline.lastOrNull() ?: return 0
        if (a == h || abs(a - h) > rallyWithin) return 0
        return if (a < h) timeline.maxOf { it.second - it.first }.coerceAtLeast(0)
            else timeline.maxOf { it.first - it.second }.coerceAtLeast(0)
    }

    /** The biggest deficit a team has come back from to be tied or ahead now; 0 for none. */
    fun comeback(timeline: List<Pair<Int, Int>>): Int {
        val (a, h) = timeline.lastOrNull() ?: return 0
        val awayWorst = timeline.maxOf { it.second - it.first }.coerceAtLeast(0)
        val homeWorst = timeline.maxOf { it.first - it.second }.coerceAtLeast(0)
        return maxOf(if (a >= h) awayWorst else 0, if (h >= a) homeWorst else 0)
    }

    // ---- Matchups -----------------------------------------------------------------------------

    /** "Divisional", "Conference", "SEC Champ" or null: shown on the game, finished ones included. */
    abstract fun matchupLabel(game: Game, divisions: Map<String, String>): String?

    // ---- Upsets -------------------------------------------------------------------------------

    /** Upset alerts start this far through the game (0.2: late in the 1st quarter). */
    open val upsetFrom = 0.2
    /** A ranked team losing to one at least this many spots lower (or unranked) is an upset. */
    open val upsetRankGap = 1
    /** Unranked teams: the loser's win percentage has to be this much better than the winner's. */
    open val upsetRecordGap = 0.2
    /** #1 losing is always an upset, whoever they play (no [upsetRankGap] needed). */
    open val numberOneAlwaysFavored = false
    /**
     * Orange "close" alerts: the favorite tied or ahead by at most this many points. Below 0: off,
     * and a tie counts as a full (red) upset alert.
     */
    open val upsetCloseMargin = -1
    /** Red needs the underdog ahead by at least this much; less is orange. */
    open val upsetRedFrom = 1
    /** Records must differ by at least this much for any upset, odds or not (null: no such rule). */
    open val upsetRecordGate: Double? = null
    /** Green pregame alert when the sportsbook favors the lower-ranked team. */
    open val pregameUpsets = false
    /** The sportsbook's favorite is the favorite (records only when there are no odds). */
    open val oddsFavorites = false

    /** Records with fewer games than this are too early to judge. */
    open val minGamesForRecord = 4

    /** Share of games won, ties counting half. Records read wins-losses(-ties). */
    open fun winPct(record: String?): Double? {
        val parts = record?.split("-")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (parts.size < 2) return null
        val games = parts.sum().takeIf { it >= minGamesForRecord } ?: return null
        return (parts[0] + (parts.getOrNull(2) ?: 0) * 0.5) / games
    }

    /** Live and far enough in, with the favorite behind, tied, or (orange) barely ahead. */
    fun upsetAlert(game: Game): Boolean = upsetLevel(game).let { it == UpsetLevel.ON || it == UpsetLevel.CLOSE }

    /** How the upset is going right now, or null for none. See [UpsetLevel]. */
    fun upsetLevel(game: Game): UpsetLevel? {
        val fav = favorite(game) ?: return null
        val other = if (fav === game.away) game.home else game.away
        return when (game.state) {
            GameState.PRE ->
                if (pregameUpsets && game.oddsFavoriteId != null && game.oddsFavoriteId == other.id) UpsetLevel.PREGAME else null
            GameState.LIVE -> {
                val mine = fav.score?.toIntOrNull() ?: return null
                val theirs = other.score?.toIntOrNull() ?: return null
                if (progress(game) < upsetFrom) return null
                val lead = mine - theirs
                when {
                    lead < 0 -> if (-lead >= upsetRedFrom) UpsetLevel.ON else UpsetLevel.CLOSE
                    upsetCloseMargin < 0 -> if (lead == 0) UpsetLevel.ON else null
                    lead <= upsetCloseMargin -> UpsetLevel.CLOSE
                    else -> null
                }
            }
            GameState.FINAL -> if (upsetResult(game)) UpsetLevel.DONE else null
            else -> null
        }
    }

    /** Finished, and the favorite lost. */
    fun upsetResult(game: Game): Boolean {
        if (game.state != GameState.FINAL) return false
        val away = game.away.score?.toIntOrNull() ?: return false
        val home = game.home.score?.toIntOrNull() ?: return false
        if (away == home) return false
        val fav = favorite(game) ?: return false
        return if (fav === game.away) away < home else home < away
    }

    /**
     * The team expected to win, or null when neither clearly is. Rankings first: a ranked team over
     * an unranked one, #1 over anyone (when [numberOneAlwaysFavored]), or the better rank by at
     * least [upsetRankGap]. Otherwise records: a win percentage at least [upsetRecordGap] better.
     * With [oddsFavorites], the sportsbook's favorite comes first.
     */
    open fun favorite(game: Game): TeamScore? {
        upsetRecordGate?.let { gate ->
            val pa = winPct(game.away.record) ?: return null
            val ph = winPct(game.home.record) ?: return null
            if (kotlin.math.abs(pa - ph) < gate - 1e-9) return null
        }
        if (oddsFavorites) when (game.oddsFavoriteId) {
            game.away.id -> return game.away
            game.home.id -> return game.home
        }
        val ra = game.away.rank
        val rh = game.home.rank
        if (ra != null || rh != null) {
            if (ra == null) return game.home
            if (rh == null) return game.away
            if (numberOneAlwaysFavored && ra == 1) return game.away
            if (numberOneAlwaysFavored && rh == 1) return game.home
            return when {
                rh - ra >= upsetRankGap -> game.away
                ra - rh >= upsetRankGap -> game.home
                else -> null
            }
        }
        val pa = winPct(game.away.record) ?: return null
        val ph = winPct(game.home.record) ?: return null
        return when {
            pa - ph >= upsetRecordGap -> game.away
            ph - pa >= upsetRecordGap -> game.home
            else -> null
        }
    }

    // ---- Helpers ------------------------------------------------------------------------------

    /** Both teams winning at least 60% of their games (pro defensive battles). */
    protected fun bothWinning(game: Game): Boolean =
        (winPct(game.away.record) ?: 0.0) >= 0.6 && (winPct(game.home.record) ?: 0.0) >= 0.6

    /**
     * College title games read e.g. "SEC Champ" or "Big 12 Champ" (from ESPN's game note,
     * "Dr Pepper Big 12 Championship"); null for any other game.
     */
    protected fun championshipLabel(game: Game): String? {
        val note = game.note ?: return null
        if (!note.contains("Championship", ignoreCase = true) || note.contains("National", ignoreCase = true)) return null
        val conf = CONFERENCE_SHORT.entries.firstOrNull { note.contains(it.key, ignoreCase = true) }?.value ?: "Conf"
        return "$conf Champ"
    }

    /**
     * The shared division or conference by name, shortened ("AFC West", "Atlantic", "East"), when
     * both teams are in it; null otherwise.
     */
    protected fun sharedGroup(game: Game, divisions: Map<String, String>): String? {
        val a = divisions[game.away.id] ?: return null
        if (a != divisions[game.home.id]) return null
        return when {
            a.startsWith("Eastern Conference") -> "East"
            a.startsWith("Western Conference") -> "West"
            else -> a.removeSuffix(" Division").removeSuffix(" Conference")
                .replace("American League", "AL").replace("National League", "NL")
        }
    }

    /** College: the conference both teams play in, by its short name ("SEC", "B1G"); "Conference" if unknown. */
    protected fun conferenceName(game: Game): String {
        val id = game.away.conferenceId ?: game.home.conferenceId ?: return "Conference"
        val name = league.conferences.firstOrNull { it.id == id }?.name ?: return "Conference"
        return COLLEGE_SHORT[name] ?: name
    }

    protected fun sameGroup(game: Game, divisions: Map<String, String>): Boolean {
        val a = divisions[game.away.id]
        return a != null && a == divisions[game.home.id]
    }

    companion object {
        /** Conference names (as in the filters) → how they read on a game card. */
        private val COLLEGE_SHORT = mapOf(
            "Big Ten" to "B1G", "American" to "AAC", "Mountain West" to "MWC", "Conference USA" to "C-USA",
            "Mid-American" to "MAC", "Atlantic 10" to "A-10", "West Coast" to "WCC", "Missouri Valley" to "MVC",
        )

        /** Conference names in game notes → their short form, longest names first. */
        private val CONFERENCE_SHORT = linkedMapOf(
            "Mid-American" to "MAC", "Conference USA" to "C-USA", "Mountain West" to "MWC",
            "Sun Belt" to "Sun Belt", "Big Ten" to "Big Ten", "Big 12" to "Big 12", "Big East" to "Big East",
            "American" to "AAC", "Pac-12" to "Pac-12", "SEC" to "SEC", "ACC" to "ACC", "MAC" to "MAC",
        )

        fun of(league: League): SportRules = when (league) {
            League.COLLEGE_FOOTBALL -> CollegeFootballRules
            League.NFL -> NflRules
            League.COLLEGE_BASKETBALL -> CollegeBasketballRules
            League.NBA -> NbaRules
            League.MLB -> MlbRules
            League.MLS -> MlsRules
        }
    }
}
