package com.scorecheck.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scorecheck.app.data.DgEvent
import com.scorecheck.app.data.DgEventSummary
import com.scorecheck.app.data.DgPlayer
import com.scorecheck.app.data.DgRound
import com.scorecheck.app.data.DgWinner
import com.scorecheck.app.data.DgptScheduleItem
import com.scorecheck.app.data.DiscGolfCache
import com.scorecheck.app.data.withDgpt
import com.scorecheck.app.data.DiscGolfRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

data class DgHomeState(
    val loading: Boolean = true,
    val events: List<DgEventSummary> = emptyList(),
    val lastUpdated: Instant? = null,
    val error: String? = null,
    val refreshing: Boolean = false,
    /** Winners of finished events in the list, by event id. */
    val winners: Map<String, List<DgWinner>> = emptyMap(),
)

data class DgSearchState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<DgEventSummary> = emptyList(),
    val error: String? = null,
)

/** The tournament shown in the pop-up card. [summary] comes from the list so the header shows at once. */
data class DgEventState(
    val summary: DgEventSummary,
    val event: DgEvent? = null,
    val division: String? = null,
    val round: Int? = null,
    val leaderboard: DgRound? = null,
    val loading: Boolean = true,
    val error: String? = null,
    /** Winners of a finished event, by division, as they become known from loaded leaderboards. */
    val winners: Map<String, DgPlayer> = emptyMap(),
) {
    val winner: DgPlayer? get() = division?.let { winners[it] }
}

class DiscGolfViewModel(
    application: Application,
    private val repo: DiscGolfRepository,
    private val today: () -> LocalDate = { LocalDate.now() },
) : AndroidViewModel(application) {

    /** Used by the default ViewModel factory. */
    constructor(application: Application) : this(application, DiscGolfRepository())

    private val _home = MutableStateFlow(DgHomeState())
    val home: StateFlow<DgHomeState> = _home.asStateFlow()

    /** The season shown on the main feed. */
    private val _year = MutableStateFlow(today().year)
    val year: StateFlow<Int> = _year.asStateFlow()

    /** This year and the four before it. */
    val years: List<Int> get() = (today().year downTo today().year - 4).toList()

    /** Loaded seasons by year, with when they were fetched. Past seasons never change. */
    private val seasons = mutableMapOf<Int, Pair<List<DgEventSummary>, Instant>>()

    private val _search = MutableStateFlow(DgSearchState())
    val search: StateFlow<DgSearchState> = _search.asStateFlow()

    private val _event = MutableStateFlow<DgEventState?>(null)
    val event: StateFlow<DgEventState?> = _event.asStateFlow()

    private var homeJob: Job? = null
    private var searchJob: Job? = null
    private var eventJob: Job? = null

    private val cache = DiscGolfCache(application)

    init {
        // Winners never change: start from the ones saved on the phone.
        _home.update { it.copy(winners = cache.winners()) }
        // Load the season as soon as the app opens, so the page is ready when the tab is tapped.
        refreshHome()
    }

    /**
     * The chosen season's DGPT events and pro Majors. Shows what's saved on the phone instantly,
     * then refreshes: PDGA's list (fast) first, DGPT.com's logos (slow) when they arrive. Past
     * seasons are never re-fetched unless pulled; the current one at most every [SEASON_MAX_AGE_MS].
     */
    fun refreshHome(manual: Boolean = false) {
        val y = _year.value
        if (seasons[y] == null) {
            cache.season(y)?.let { saved ->
                seasons[y] = saved.events to saved.savedAt
                show(y, saved.events, saved.savedAt)
            }
        }
        val cached = seasons[y]
        if (!manual && cached != null) {
            val fresh = y < today().year || Instant.now().toEpochMilli() - cached.second.toEpochMilli() < SEASON_MAX_AGE_MS
            if (fresh) {
                loadWinners(cached.first)
                return
            }
        }
        if (manual) _home.update { it.copy(refreshing = true) }
        if (homeJob?.isActive == true) return
        homeJob = viewModelScope.launch {
            _home.update { it.copy(loading = true) }
            runCatching { repo.tourSeason(y) }
                .onSuccess { tour ->
                    publish(y, applyDgpt(tour, cache.dgpt(y)))
                    loadWinners(seasons[y]?.first.orEmpty())
                    // Logos and nicer titles from DGPT.com, without holding up the list.
                    launch {
                        runCatching { repo.dgptSchedule(y) }.onSuccess { items ->
                            if (items.isNotEmpty()) {
                                cache.saveDgpt(y, items)
                                publish(y, applyDgpt(tour, items))
                            }
                        }
                    }
                }
                .onFailure { e -> _home.update { it.copy(loading = false, refreshing = false, error = e.friendlyMessage()) } }
        }
    }

    private fun applyDgpt(tour: List<DgEventSummary>, items: Map<String, DgptScheduleItem>) =
        tour.map { it.withDgpt(items[it.id]) }

    /**
     * Store a freshly fetched season (memory and phone) and show it if it's the selected one. The
     * file is a few KB, so it's written right away, which also keeps saves in order (the version with
     * logos must not be overwritten by the earlier one without).
     */
    private fun publish(y: Int, list: List<DgEventSummary>) {
        val now = Instant.now()
        seasons[y] = list to now
        cache.saveSeason(y, list, now)
        show(y, list, now)
    }

    private fun show(y: Int, list: List<DgEventSummary>, at: Instant) {
        if (_year.value != y) return
        _home.update { it.copy(loading = false, refreshing = false, events = list, lastUpdated = at, error = null) }
    }

    /** Fetch winners for finished events we don't know yet (they never change once known). */
    private fun loadWinners(events: List<DgEventSummary>) {
        val now = today()
        events.filter { e -> e.endDate?.isBefore(now) == true && e.id !in _home.value.winners }.forEach { e ->
            viewModelScope.launch {
                runCatching { repo.winners(e.id) }.onSuccess { w ->
                    if (w.isNotEmpty()) {
                        _home.update { it.copy(winners = it.winners + (e.id to w)) }
                        cache.saveWinners(_home.value.winners)
                    }
                }
            }
        }
    }

    /** Switch the main feed to another season; saved seasons show instantly. */
    fun setYear(y: Int) {
        if (y == _year.value) return
        homeJob?.cancel()
        _year.value = y
        val cached = seasons[y] ?: cache.season(y)?.let { (it.events to it.savedAt).also { p -> seasons[y] = p } }
        _home.update {
            it.copy(
                events = cached?.first.orEmpty(),
                lastUpdated = cached?.second,
                loading = cached == null,
                refreshing = false,
                error = null,
            )
        }
        refreshHome()
    }

    /** Search as you type, after a short pause; needs at least 3 characters. */
    fun setQuery(query: String) {
        _search.update { it.copy(query = query) }
        searchJob?.cancel()
        val q = query.trim()
        if (q.length < 3) {
            _search.update { it.copy(loading = false, results = emptyList(), error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _search.update { it.copy(loading = true, error = null) }
            runCatching { repo.search(q) }
                .onSuccess { r -> _search.update { it.copy(loading = false, results = r) } }
                .onFailure { e -> _search.update { it.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    fun openEvent(summary: DgEventSummary) {
        eventJob?.cancel()
        _event.value = DgEventState(summary)
        eventJob = viewModelScope.launch {
            runCatching { repo.event(summary.id) }
                .onSuccess { ev ->
                    // Default to the first division (MPO for pro events) at its latest round.
                    val division = ev.divisions.firstOrNull()
                    val round = division?.latestRound?.takeIf { r -> ev.rounds.any { it.number == r } }
                        ?: ev.latestRound?.takeIf { r -> ev.rounds.any { it.number == r } }
                        ?: ev.rounds.firstOrNull()?.number
                    _event.update { it?.copy(event = ev, division = division?.code, round = round) }
                    loadRound()
                }
                .onFailure { e -> _event.update { it?.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    fun selectDivision(code: String) {
        val ev = _event.value?.event ?: return
        val latest = ev.divisions.firstOrNull { it.code == code }?.latestRound
        val round = latest?.takeIf { r -> ev.rounds.any { it.number == r } } ?: _event.value?.round
        _event.update { it?.copy(division = code, round = round, leaderboard = null) }
        eventJob?.cancel()
        eventJob = viewModelScope.launch { loadRound() }
    }

    fun selectRound(number: Int) {
        _event.update { it?.copy(round = number, leaderboard = null) }
        eventJob?.cancel()
        eventJob = viewModelScope.launch { loadRound() }
    }

    /** Re-fetch the shown leaderboard (live refresh timer). */
    fun refreshEvent() {
        val s = _event.value ?: return
        if (s.event == null) return openEvent(s.summary)
        if (eventJob?.isActive == true) return
        eventJob = viewModelScope.launch { loadRound() }
    }

    fun closeEvent() {
        eventJob?.cancel()
        _event.value = null
    }

    private suspend fun loadRound() {
        val s = _event.value ?: return
        val division = s.division
        val round = s.round
        if (division == null || round == null) {
            _event.update { it?.copy(loading = false, error = "No scores posted yet") }
            return
        }
        _event.update { it?.copy(loading = true, error = null) }
        runCatching { repo.round(s.summary.id, division, round) }
            .onSuccess { lb ->
                _event.update { cur ->
                    cur ?: return@update null
                    val winner = winnerOf(cur, division, round, lb)
                    cur.copy(
                        loading = false,
                        leaderboard = lb,
                        winners = if (winner != null) cur.winners + (division to winner) else cur.winners,
                    )
                }
            }
            .onFailure { e -> _event.update { it?.copy(loading = false, error = e.friendlyMessage()) } }
    }

    /**
     * The winner of a finished event's division: whoever won a playoff (flagged on every round), or
     * else 1st place on the division's final round. Unknown while the event is still running.
     */
    private fun winnerOf(s: DgEventState, division: String, round: Int, lb: DgRound): DgPlayer? {
        val end = s.event?.endDate ?: s.summary.endDate ?: return null
        if (!end.isBefore(today())) return null
        lb.players.firstOrNull { it.wonPlayoff }?.let { return it }
        val finalRound = s.event?.divisions?.firstOrNull { it.code == division }?.latestRound
        if (finalRound != null && round != finalRound) return null
        return lb.players.filter { it.place == 1 }.singleOrNull()
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
        const val SEASON_MAX_AGE_MS = 15 * 60 * 1000L
    }
}
