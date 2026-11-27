package com.scorecheck.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scorecheck.app.data.GameDetail
import com.scorecheck.app.data.ScoresRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameDetailUiState(
    val loading: Boolean = true,
    val detail: GameDetail? = null,
    val error: String? = null,
)

class GameDetailViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {
    private val eventId: String = checkNotNull(savedStateHandle[ARG_GAME_ID])
    private val repo = ScoresRepository()

    private val _state = MutableStateFlow(GameDetailUiState())
    val state: StateFlow<GameDetailUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching { repo.gameDetail(eventId) }
                .onSuccess { d -> _state.update { GameDetailUiState(loading = false, detail = d) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.friendlyMessage()) } }
        }
    }

    companion object {
        const val ARG_GAME_ID = "gameId"
    }
}
