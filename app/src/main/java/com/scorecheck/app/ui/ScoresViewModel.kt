package com.scorecheck.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scorecheck.app.data.Conference
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameDetail
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.League
import com.scorecheck.app.data.ScoreboardParser
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import com.scorecheck.app.data.Poll
import com.scorecheck.app.data.StandingsGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import java.time.Instant

data class Filters(
    val conference: Conference,
    val topTwentyFiveOnly: Boolean = false,
    /** Only games with a starred team. Searches all of FBS, ignoring [conference]. */
    val favoritesOnly: Boolean = false,
) {
    fun apply(games: List<Game>, favoriteIds: Set<String>): List<Game> = games.filter { g ->
        (!topTwentyFiveOnly || g.isRankedMatchup) && (!favoritesOnly || g.involvesAny(favoriteIds))
    }
}

/** One football league's scoreboard for the chosen season and week. */
data class ScoresUiState(
    val loading: Boolean = true,
    val games: List<Game> = emptyList(),
    val lastUpdated: Instant? = null,
    val error: String? = null,
    /** True only while a pull-to-refresh the user started is running (drives the spinner). */
    val refreshing: Boolean = false,
    /** Season shown (ESPN's season year, e.g. 2026). */
    val season: Int? = null,
    /** Weeks of [season] (regular season and postseason). */
    val weeks: List<Week> = emptyList(),
    val selectedWeek: Week? = null,
    /** The season and week happening now, as reported by ESPN on first load. */
    val currentSeason: Int? = null,
    val currentWeekKey: String? = null,
) {
    /** Only the week in progress refreshes automatically. */
    val isCurrentWeek: Boolean
        get() = season == currentSeason && (selectedWeek == null || selectedWeek.key == currentWeekKey)

    /** This season and the four before it. */
    val seasons: List<Int> get() = currentSeason?.let { (it downTo it - 4).toList() }.orEmpty()
}

/** The game shown in the details pop-up. [game] comes from the list so the header shows instantly. */
data class DetailUiState(
    val game: Game,
    val detail: GameDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    /** The summary's game, with the scoreboard's live field position (the summary has none). */
    val currentGame: Game get() = detail?.game?.let { d ->
        if (d.state == GameState.LIVE) d.copy(field = game.field, situation = d.situation ?: game.situation) else d
    } ?: game
}

/** Tabs of the standings sheet. Rankings are college only. */
enum class StandingsTab(val label: String) { STANDINGS("Standings"), RANKINGS("Rankings") }

/** The standings sheet opened from the scores tab's filter row. */
data class StandingsUiState(
    val tab: StandingsTab = StandingsTab.STANDINGS,
    /** College leagues: the conference shown (a scoreboard conference id). */
    val groupId: String? = null,
    val groups: List<StandingsGroup>? = null,
    val polls: List<Poll>? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

/** The small schedule pop-up opened from a team's logo in the game pop-up. */
data class ScheduleUiState(
    val team: com.scorecheck.app.data.TeamScore,
    val schedule: com.scorecheck.app.data.TeamSchedule? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

/** Scores for one league; one instance per sport tab. */
class ScoresViewModel(
    application: Application,
    private val repo: ScoresRepository,
    val league: League = League.COLLEGE_FOOTBALL,
) : AndroidViewModel(application) {

    // College football keeps the original file name so existing filter choices survive.
    private val prefs = application.getSharedPreferences(
        if (league == League.COLLEGE_FOOTBALL) "filters" else "filters_${league.name.lowercase()}",
        Context.MODE_PRIVATE,
    )

    val conferences: List<Conference> = league.conferences

    // Declared before init so the first load (which may already see live games) can use them.
    /** Team → division/conference (pros), for the matchup labels. */
    private val _divisions = MutableStateFlow<Map<String, String>>(emptyMap())
    val divisions: StateFlow<Map<String, String>> = _divisions.asStateFlow()
    /** Teams in their division race (leading or within a game), for the heartbeat. */
    private val _divisionRace = MutableStateFlow<Set<String>>(emptySet())
    val divisionRace: StateFlow<Set<String>> = _divisionRace.asStateFlow()
    /** College football: the CFP committee's ranking (team id → rank), for the playoff picture. */
    private val _playoffRanks = MutableStateFlow<Map<String, Int>>(emptyMap())
    val playoffRanks: StateFlow<Map<String, Int>> = _playoffRanks.asStateFlow()
    private var divisionsLoaded = false

    /**
     * Each live game's scoring timeline (the score after every scoring play) from its game feed,
     * for the excitement heartbeat's lead changes and comebacks. Game id → timeline.
     */
    private val _timelines = MutableStateFlow<Map<String, List<Pair<Int, Int>>>>(emptyMap())
    val timelines: StateFlow<Map<String, List<Pair<Int, Int>>>> = _timelines.asStateFlow()
    /** Per game: the score the timeline was last fetched at, and when. */
    private val timelineFetched = HashMap<String, Pair<String, Long>>()
    private val timelineJobs = HashMap<String, Job>()
    private val feedLimit = kotlinx.coroutines.sync.Semaphore(4)

    /**
     * Each game's betting favorite as first seen (normally before kickoff), kept so upsets judge
     * the game by its pregame line even if live odds swing or drop off the scoreboard.
     */
    private val oddsPrefs = application.getSharedPreferences("odds_favorites", Context.MODE_PRIVATE)

    private fun withPregameFavorites(games: List<Game>): List<Game> {
        val edit = oddsPrefs.edit()
        var changed = false
        val out = games.map { g ->
            val saved = oddsPrefs.getString(g.id, null)
            when {
                saved != null -> if (saved == g.oddsFavoriteId) g else g.copy(oddsFavoriteId = saved)
                g.oddsFavoriteId != null && g.state == GameState.PRE -> { edit.putString(g.id, g.oddsFavoriteId); changed = true; g }
                else -> g
            }
        }
        if (changed) {
            // Keep the list small: a few hundred games is weeks of every sport.
            val all = oddsPrefs.all
            if (all.size > 600) all.keys.sorted().take(all.size - 400).forEach { edit.remove(it) }
            edit.apply()
        }
        return out
    }

    /** Player pages already loaded this session, by athlete id. */
    private val playerCache = java.util.concurrent.ConcurrentHashMap<String, com.scorecheck.app.data.PlayerProfile>()

    /** A player's page for the player card (cached for the session). */
    suspend fun playerProfile(athleteId: String): com.scorecheck.app.data.PlayerProfile =
        playerCache[athleteId] ?: repo.playerProfile(athleteId).also { playerCache[athleteId] = it }

    /** A game to open once the scoreboard has it. */
    private var pendingOpenId: String? = null

    private val _filters = MutableStateFlow(
        Filters(
            conference = conferences.firstOrNull { it.id == prefs.getString(KEY_CONFERENCE, null) } ?: league.defaultConference,
            topTwentyFiveOnly = prefs.getBoolean(KEY_TOP25, false),
            favoritesOnly = prefs.getBoolean(KEY_FAVORITES_ONLY, false),
        )
    )

    /** The ESPN group actually fetched: favorites mode looks across all of FBS. */
    private val fetchConference: Conference
        get() = _filters.value.let { if (it.favoritesOnly) league.defaultConference else it.conference }
    val filters: StateFlow<Filters> = _filters.asStateFlow()

    private val _scores = MutableStateFlow(ScoresUiState())
    val scores: StateFlow<ScoresUiState> = _scores.asStateFlow()

    private val _detail = MutableStateFlow<DetailUiState?>(null)
    val detail: StateFlow<DetailUiState?> = _detail.asStateFlow()

    private var detailJob: Job? = null
    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun setConference(conference: Conference) {
        if (conference == _filters.value.conference) return
        changeFetchedGroup {
            _filters.update { it.copy(conference = conference) }
            prefs.edit().putString(KEY_CONFERENCE, conference.id).apply()
        }
    }

    fun setFavoritesOnly(enabled: Boolean) {
        changeFetchedGroup {
            _filters.update { it.copy(favoritesOnly = enabled) }
            prefs.edit().putBoolean(KEY_FAVORITES_ONLY, enabled).apply()
        }
    }

    /** Applies [change]; if that changes which group is fetched, reloads the shown week. */
    private inline fun changeFetchedGroup(change: () -> Unit) {
        val before = fetchConference
        change()
        if (fetchConference == before) return
        // Drop the old group's games so they don't flash while the new ones load.
        loadJob?.cancel()
        _scores.update { it.copy(games = emptyList(), lastUpdated = null) }
        refresh()
    }

    fun setTopTwentyFiveOnly(enabled: Boolean) {
        _filters.update { it.copy(topTwentyFiveOnly = enabled) }
        prefs.edit().putBoolean(KEY_TOP25, enabled).apply()
    }

    /** Timer tick: refresh only while the week in progress is shown (past weeks don't change). */
    fun autoRefresh() {
        if (_scores.value.isCurrentWeek) refresh()
    }

    /**
     * The app came to the foreground (opened, or back from the background): refresh the current
     * week right away instead of waiting for the next timer tick, unless it just loaded.
     * This runs whatever the refresh setting is, Manual included.
     */
    /** For tests: what time it is now. */
    internal var clock: () -> Instant = { Instant.now() }

    fun onForeground() {
        val s = _scores.value
        if (!s.isCurrentWeek) return
        val last = s.lastUpdated
        if (last == null && s.loading) return          // the first load is already on its way
        if (last != null && !s.loading &&
            java.time.Duration.between(last, clock()).seconds < FOREGROUND_FRESH_SECONDS
        ) return
        // A request that was in flight when the app went to the background can be left hanging
        // (Android pauses background apps mid-request). Don't wait on it: drop it and load fresh,
        // with the refresh spinner showing, and one retry in case the network is still waking up.
        loadJob?.cancel()
        _scores.update { it.copy(refreshing = true) }
        load(retry = true)
    }

    /** Re-fetch the shown season and week. */
    fun refresh(manual: Boolean = false) {
        // Show the pull spinner even if a refresh is already in flight; it clears when that ends.
        if (manual) _scores.update { it.copy(refreshing = true) }
        if (loadJob?.isActive == true) return
        load()
    }

    fun selectWeek(week: Week) {
        val s = _scores.value
        if (week.key == s.selectedWeek?.key && s.error == null) return
        loadJob?.cancel()
        _scores.update { it.copy(selectedWeek = week, games = emptyList(), lastUpdated = null) }
        load()
    }

    /** Jump back to the week in progress (from any week or season). */
    fun goToCurrentWeek() {
        val s = _scores.value
        if (s.isCurrentWeek || s.currentSeason == null) return
        loadJob?.cancel()
        _scores.update {
            it.copy(
                season = it.currentSeason,
                selectedWeek = null,
                weeks = if (it.season == it.currentSeason) it.weeks else emptyList(),
                games = emptyList(),
                lastUpdated = null,
            )
        }
        load()
    }

    /** Switch season: the current one opens on this week, past ones on their first week. */
    fun selectSeason(year: Int) {
        val s = _scores.value
        if (year == s.season) return
        loadJob?.cancel()
        _scores.update {
            it.copy(
                season = year,
                selectedWeek = null,   // set once that season's weeks load
                weeks = emptyList(),
                games = emptyList(),
                lastUpdated = null,
            )
        }
        load(openFirstWeekOf = if (year == s.currentSeason) null else year)
    }

    /**
     * Fetch the selection. The week in progress is fetched without a week (ESPN's live scoreboard);
     * past seasons are fetched with `dates=season`.
     */
    private fun load(openFirstWeekOf: Int? = null, retry: Boolean = false) {
        val s = _scores.value
        val conference = fetchConference
        val pastSeason = s.season?.takeIf { s.currentSeason != null && it != s.currentSeason }
        val week = when {
            openFirstWeekOf != null -> firstWeekOf(openFirstWeekOf)
            s.isCurrentWeek -> null
            else -> s.selectedWeek
        }
        loadJob = viewModelScope.launch {
            _scores.update { it.copy(loading = true, error = null) }
            var result = runCatching { repo.scoreboard(week, conference, pastSeason ?: openFirstWeekOf) }
            if (retry && result.exceptionOrNull().let { it != null && it !is kotlinx.coroutines.CancellationException }) {
                delay(RETRY_DELAY_MS)
                result = runCatching { repo.scoreboard(week, conference, pastSeason ?: openFirstWeekOf) }
            }
            // A replaced (cancelled) load must not overwrite the newer one's state.
            if (!isActive || result.exceptionOrNull() is kotlinx.coroutines.CancellationException) return@launch
            result
                .onSuccess { board ->
                    _scores.update { cur ->
                        val first = cur.currentSeason == null
                        // The live scoreboard (no week asked for) says what "now" is. While the
                        // current week is on screen, follow it: after a night in the background,
                        // today moves on to the new day and this week to the next week.
                        val live = week == null && pastSeason == null && openFirstWeekOf == null
                        val followNow = live && (first || cur.isCurrentWeek)
                        val weeks = board.weeks.ifEmpty { cur.weeks }
                        cur.copy(
                            loading = false,
                            refreshing = false,
                            error = null,
                            games = withPregameFavorites(board.games).sortedWith(compareBy<Game> { g -> g.startTime }.thenBy { g -> g.home.name }).also { games ->
                                // An open pop-up follows the live game (field position comes from here).
                                _detail.update { d -> d?.copy(game = games.firstOrNull { it.id == d.game.id } ?: d.game) }
                                if (live) afterLiveBoard(games)
                                if (!divisionsLoaded) viewModelScope.launch { ensureDivisions() }
                            },
                            lastUpdated = Instant.now(),
                            weeks = weeks,
                            season = if (followNow) board.season ?: cur.season else cur.season ?: board.season,
                            currentSeason = if (followNow) board.season ?: cur.currentSeason else cur.currentSeason ?: board.season,
                            currentWeekKey = if (followNow) board.currentWeek?.key ?: cur.currentWeekKey else cur.currentWeekKey,
                            selectedWeek = when {
                                followNow && board.currentWeek != null -> board.currentWeek
                                cur.selectedWeek != null -> cur.selectedWeek
                                week != null -> weeks.firstOrNull { it.key == week.key } ?: week
                                else -> board.currentWeek
                            },
                        )
                    }
                }
                .onFailure { e -> _scores.update { it.copy(loading = false, refreshing = false, error = e.friendlyMessage()) } }
        }
    }


    /** Open a game by id now, or as soon as the scoreboard containing it arrives. */
    fun openGameById(id: String) {
        val game = _scores.value.games.firstOrNull { it.id == id }
        if (game != null) { pendingOpenId = null; openGame(game) } else pendingOpenId = id
    }

    /** Divisions (pros) for the "Divisional" labels: fetched once, for any board. */
    private suspend fun ensureDivisions() {
        if (divisionsLoaded) return
        divisionsLoaded = true
        kotlinx.coroutines.withTimeoutOrNull(6_000) { runCatching { repo.divisions() }.getOrNull() }
            ?.let { _divisions.value = it }
        // College asks each conference for its standings, so give it longer.
        kotlinx.coroutines.withTimeoutOrNull(if (league == League.COLLEGE_FOOTBALL || league == League.COLLEGE_BASKETBALL) 20_000 else 6_000) {
            runCatching { repo.divisionRace() }.getOrNull()
        }?.let { _divisionRace.value = it }
        if (league == League.COLLEGE_FOOTBALL) kotlinx.coroutines.withTimeoutOrNull(6_000) { runCatching { repo.playoffRanks() }.getOrNull() }
            ?.let { _playoffRanks.value = it }
    }

    /**
     * After each live scoreboard: refresh the game feed of any live game whose score changed
     * (football and soccer scores change rarely; basketball's constantly, so at most once a
     * minute there).
     */
    private fun afterLiveBoard(games: List<Game>) {
        pendingOpenId?.let { id -> games.firstOrNull { it.id == id }?.let { pendingOpenId = null; openGame(it) } }
        val now = System.currentTimeMillis()
        val minGap = if (league == League.NBA || league == League.COLLEGE_BASKETBALL) 60_000L else 0L
        for (g in games) {
            if (g.state != GameState.LIVE) continue
            val score = "${g.away.score}-${g.home.score}"
            val last = timelineFetched[g.id]
            if (last != null && (last.first == score || now - last.second < minGap)) continue
            if (timelineJobs[g.id]?.isActive == true) continue
            timelineFetched[g.id] = score to now
            timelineJobs[g.id] = viewModelScope.launch {
                val tl = feedLimit.withPermit { runCatching { repo.scoreTimeline(g.id) }.getOrNull() } ?: return@launch
                _timelines.update { it + (g.id to tl) }
            }
        }
    }

    private val _standings = MutableStateFlow<StandingsUiState?>(null)
    val standings: StateFlow<StandingsUiState?> = _standings.asStateFlow()
    private var standingsJob: Job? = null

    /** Tabs this league's standings sheet has. */
    val standingsTabs: List<StandingsTab> = buildList {
        add(StandingsTab.STANDINGS)
        if (league.hasRankings) add(StandingsTab.RANKINGS)
    }

    fun openStandings() {
        // College: the conference picked in the filter, or the first real one when it's "All".
        val group = if (league.hasConferencePicker) {
            _filters.value.conference.takeIf { it != league.defaultConference }?.id ?: league.conferences.getOrNull(1)?.id
        } else null
        _standings.value = StandingsUiState(groupId = group)
        loadStandingsTab()
    }

    fun closeStandings() {
        standingsJob?.cancel()
        _standings.value = null
    }

    fun selectStandingsTab(tab: StandingsTab) {
        _standings.update { it?.copy(tab = tab, error = null) }
        loadStandingsTab()
    }

    fun selectStandingsGroup(id: String) {
        _standings.update { it?.copy(groupId = id, groups = null, error = null) }
        loadStandingsTab(force = true)
    }

    fun retryStandings() = loadStandingsTab(force = true)

    private fun loadStandingsTab(force: Boolean = false) {
        val s = _standings.value ?: return
        val have = when (s.tab) {
            StandingsTab.STANDINGS -> s.groups != null
            StandingsTab.RANKINGS -> s.polls != null
        }
        if (have && !force) return
        standingsJob?.cancel()
        standingsJob = viewModelScope.launch {
            _standings.update { it?.copy(loading = true, error = null) }
            val result = runCatching {
                when (s.tab) {
                    StandingsTab.STANDINGS -> { val g = repo.standings(s.groupId); _standings.update { it?.copy(groups = g) } }
                    StandingsTab.RANKINGS -> { val p = repo.rankings(); _standings.update { it?.copy(polls = p) } }
                }
            }
            if (!isActive || result.exceptionOrNull() is kotlinx.coroutines.CancellationException) return@launch
            _standings.update { it?.copy(loading = false, error = result.exceptionOrNull()?.friendlyMessage()) }
        }
    }

    private val _schedule = MutableStateFlow<ScheduleUiState?>(null)
    val schedule: StateFlow<ScheduleUiState?> = _schedule.asStateFlow()
    private var scheduleJob: Job? = null

    fun openSchedule(team: com.scorecheck.app.data.TeamScore) {
        scheduleJob?.cancel()
        _schedule.value = ScheduleUiState(team)
        scheduleJob = viewModelScope.launch {
            runCatching { repo.teamSchedule(team.id) }
                .onSuccess { s -> _schedule.update { it?.copy(schedule = s, loading = false, error = null) } }
                .onFailure { e -> _schedule.update { it?.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    fun closeSchedule() {
        scheduleJob?.cancel()
        _schedule.value = null
    }

    fun openGame(game: Game) {
        detailJob?.cancel()
        _detail.value = DetailUiState(game)
        refreshDetail()
    }

    fun closeGame() {
        detailJob?.cancel()
        _detail.value = null
        closeSchedule()
    }

    /** The pop-up's refresh: the game's details plus the scoreboard, where live field position comes from. */
    fun refreshGame() {
        if (_detail.value?.game?.state == GameState.LIVE) refresh()
        refreshDetail()
    }

    fun refreshDetail() {
        val gameId = _detail.value?.game?.id ?: return
        if (detailJob?.isActive == true) return
        detailJob = viewModelScope.launch {
            _detail.update { it?.copy(loading = true) }
            runCatching { repo.gameDetail(gameId) }
                .onSuccess { d -> _detail.update { it?.copy(detail = d, loading = false, error = null) } }
                .onFailure { e -> _detail.update { it?.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    /**
     * Where a past season opens: week 1 of the regular season for football; for basketball,
     * December 1 of that season (a busy day that also brings in the season's game days).
     */
    private fun firstWeekOf(season: Int): Week =
        if (league.byDay) ScoreboardParser.dayEntry(league.pastSeasonOpener(season))
        else FIRST_WEEK

    private companion object {
        /** Regular season, week 1: where a past football season opens. */
        val FIRST_WEEK = Week("Week 1", null, 1, 2, null, null)
        const val KEY_CONFERENCE = "conference"
        const val KEY_TOP25 = "top25"
        const val KEY_FAVORITES_ONLY = "favorites_only"
    }
}

internal fun Throwable.friendlyMessage(): String = when (this) {
    is java.net.UnknownHostException -> "No internet connection"
    is java.net.SocketTimeoutException -> "The score service timed out"
    else -> message ?: "Something went wrong"
}

/** Coming back within this many seconds of the last load doesn't fetch again. */
private const val FOREGROUND_FRESH_SECONDS = 5L

/** Wait before the one retry of a foreground refresh (the network may still be reconnecting). */
private const val RETRY_DELAY_MS = 1_500L
