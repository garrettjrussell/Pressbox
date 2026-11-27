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
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

data class LiveUiState(
    val loading: Boolean = true,
    val games: List<Game> = emptyList(),
    val weekLabel: String? = null,
    val lastUpdated: Instant? = null,
    val error: String? = null,
    /** True only while a pull-to-refresh the user started is running (drives the spinner). */
    val refreshing: Boolean = false,
)

/** The game shown in the details pop-up. [game] comes from the list so the header shows instantly. */
data class DetailUiState(
    val game: Game,
    val detail: GameDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val currentGame: Game get() = detail?.game ?: game
}

data class ResultsUiState(
    val loading: Boolean = true,
    val weeks: List<Week> = emptyList(),
    val selectedWeek: Week? = null,
    val games: List<Game> = emptyList(),
    val error: String? = null,
    /** True only while a pull-to-refresh the user started is running (drives the spinner). */
    val refreshing: Boolean = false,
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

    private val _live = MutableStateFlow(LiveUiState())
    val live: StateFlow<LiveUiState> = _live.asStateFlow()

    private val _results = MutableStateFlow(ResultsUiState())
    val results: StateFlow<ResultsUiState> = _results.asStateFlow()

    private val _detail = MutableStateFlow<DetailUiState?>(null)
    val detail: StateFlow<DetailUiState?> = _detail.asStateFlow()

    private var detailJob: Job? = null
    private var liveJob: Job? = null
    private var resultsJob: Job? = null

    init {
        loadResults(week = null)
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

    /** Applies [change]; if that changes which group is fetched, reloads both tabs. */
    private inline fun changeFetchedGroup(change: () -> Unit) {
        val before = fetchConference
        change()
        if (fetchConference == before) return
        // Drop the old group's games so they don't flash while the new ones load.
        liveJob?.cancel()
        _live.update { LiveUiState() }
        refreshLive()
        _results.update { it.copy(games = emptyList()) }
        loadResults(_results.value.selectedWeek)
    }

    fun setTopTwentyFiveOnly(enabled: Boolean) {
        _filters.update { it.copy(topTwentyFiveOnly = enabled) }
        prefs.edit().putBoolean(KEY_TOP25, enabled).apply()
    }

    /** Refreshes the current week's scoreboard. Called on a timer while the Live tab is visible. */
    fun refreshLive(manual: Boolean = false) {
        // Show the pull spinner even if an automatic refresh is already in flight; it clears when that ends.
        if (manual) _live.update { it.copy(refreshing = true) }
        if (liveJob?.isActive == true) return
        val conference = fetchConference
        liveJob = viewModelScope.launch {
            _live.update { it.copy(loading = true) }
            runCatching { repo.scoreboard(conference = conference) }
                .onSuccess { board ->
                    _live.update {
                        it.copy(
                            loading = false,
                            games = board.games.sortedBy { g -> g.startTime },
                            weekLabel = board.currentWeek?.label,
                            lastUpdated = Instant.now(),
                            error = null,
                            refreshing = false,
                        )
                    }
                }
                .onFailure { e -> _live.update { it.copy(loading = false, refreshing = false, error = e.friendlyMessage()) } }
        }
    }

    fun selectWeek(week: Week) {
        if (week.key == _results.value.selectedWeek?.key && _results.value.error == null) return
        loadResults(week)
    }

    fun retryResults() = loadResults(_results.value.selectedWeek)

    fun pullToRefreshResults() = loadResults(_results.value.selectedWeek, manual = true)

    private fun loadResults(week: Week?, manual: Boolean = false) {
        resultsJob?.cancel()
        val conference = fetchConference
        resultsJob = viewModelScope.launch {
            _results.update { it.copy(loading = true, refreshing = manual, selectedWeek = week ?: it.selectedWeek, error = null) }
            runCatching { repo.scoreboard(week, conference) }
                .onSuccess { board ->
                    _results.update {
                        it.copy(
                            loading = false,
                            weeks = board.weeks.ifEmpty { it.weeks },
                            selectedWeek = week ?: board.currentWeek ?: it.selectedWeek,
                            games = board.games.sortedWith(compareBy<Game> { g -> g.startTime }.thenBy { g -> g.home.name }),
                            refreshing = false,
                        )
                    }
                }
                .onFailure { e -> _results.update { it.copy(loading = false, refreshing = false, error = e.friendlyMessage()) } }
        }
    }

    fun openGame(game: Game) {
        detailJob?.cancel()
        _detail.value = DetailUiState(game)
        refreshDetail()
    }

    fun closeGame() {
        detailJob?.cancel()
        _detail.value = null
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

    private companion object {
        const val KEY_CONFERENCE = "conference"
        const val KEY_TOP25 = "top25"
        const val KEY_FAVORITES_ONLY = "favorites_only"
    }
}

/** Splits the live scoreboard into the sections the Live tab shows. */
fun List<Game>.liveSections(): Triple<List<Game>, List<Game>, List<Game>> = Triple(
    filter { it.state == GameState.LIVE },
    filter { it.state == GameState.PRE },
    filter { it.state == GameState.FINAL }.reversed(),
)

internal fun Throwable.friendlyMessage(): String = when (this) {
    is java.net.UnknownHostException -> "No internet connection"
    is java.net.SocketTimeoutException -> "The score service timed out"
    else -> message ?: "Something went wrong"
}
