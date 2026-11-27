package com.scorecheck.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.ScoresRepository
import com.scorecheck.app.data.Week
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class LiveUiState(
    val loading: Boolean = true,
    val live: List<Game> = emptyList(),
    val upcoming: List<Game> = emptyList(),
    val recentFinals: List<Game> = emptyList(),
    val weekLabel: String? = null,
    val lastUpdated: Instant? = null,
    val error: String? = null,
)

data class ResultsUiState(
    val loading: Boolean = true,
    val weeks: List<Week> = emptyList(),
    val selectedWeek: Week? = null,
    val games: List<Game> = emptyList(),
    val topTwentyFiveOnly: Boolean = false,
    val error: String? = null,
) {
    val visibleGames: List<Game>
        get() = if (topTwentyFiveOnly) games.filter { it.isRankedMatchup } else games
}

class ScoresViewModel(
    private val repo: ScoresRepository = ScoresRepository(),
) : ViewModel() {

    private val _live = MutableStateFlow(LiveUiState())
    val live: StateFlow<LiveUiState> = _live.asStateFlow()

    private val _results = MutableStateFlow(ResultsUiState())
    val results: StateFlow<ResultsUiState> = _results.asStateFlow()

    private var liveJob: Job? = null
    private var resultsJob: Job? = null

    init {
        loadResults(week = null)
    }

    /** Refreshes the current week's scoreboard. Called on a timer while the Live tab is visible. */
    fun refreshLive() {
        if (liveJob?.isActive == true) return
        liveJob = viewModelScope.launch {
            _live.update { it.copy(loading = true) }
            runCatching { repo.scoreboard() }
                .onSuccess { board ->
                    val byTime = board.games.sortedBy { it.startTime }
                    _live.update {
                        it.copy(
                            loading = false,
                            live = byTime.filter { g -> g.state == GameState.LIVE },
                            upcoming = byTime.filter { g -> g.state == GameState.PRE },
                            recentFinals = byTime.filter { g -> g.state == GameState.FINAL }.reversed(),
                            weekLabel = board.currentWeek?.label,
                            lastUpdated = Instant.now(),
                            error = null,
                        )
                    }
                }
                .onFailure { e -> _live.update { it.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    fun selectWeek(week: Week) {
        if (week.key == _results.value.selectedWeek?.key && _results.value.error == null) return
        loadResults(week)
    }

    fun retryResults() = loadResults(_results.value.selectedWeek)

    fun setTopTwentyFiveOnly(enabled: Boolean) = _results.update { it.copy(topTwentyFiveOnly = enabled) }

    private fun loadResults(week: Week?) {
        resultsJob?.cancel()
        resultsJob = viewModelScope.launch {
            _results.update { it.copy(loading = true, selectedWeek = week ?: it.selectedWeek, error = null) }
            runCatching { repo.scoreboard(week) }
                .onSuccess { board ->
                    _results.update {
                        it.copy(
                            loading = false,
                            weeks = board.weeks.ifEmpty { it.weeks },
                            selectedWeek = week ?: board.currentWeek ?: it.selectedWeek,
                            games = board.games.sortedWith(compareBy<Game> { g -> g.startTime }.thenBy { g -> g.home.name }),
                        )
                    }
                }
                .onFailure { e -> _results.update { it.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    private fun Throwable.friendlyMessage(): String = when (this) {
        is java.net.UnknownHostException -> "No internet connection"
        is java.net.SocketTimeoutException -> "The score service timed out"
        else -> message ?: "Something went wrong"
    }
}
