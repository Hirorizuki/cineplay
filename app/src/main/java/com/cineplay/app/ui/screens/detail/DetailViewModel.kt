package com.cineplay.app.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.data.model.DetailPayload
import com.cineplay.app.data.model.EpisodeItem
import com.cineplay.app.data.repository.JtgFlixRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val detail: DetailPayload? = null,
    val selectedSeason: Int = 1,
    val episodes: List<EpisodeItem> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingEpisodes: Boolean = false,
    val error: String? = null
)

class DetailViewModel(
    private val repository: JtgFlixRepository,
    private val type: String,
    private val id: Int
) : ViewModel() {
    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private var episodeJob: Job? = null

    init {
        loadDetail()
    }

    fun loadDetail() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val initialSeason = if (type == "tv") 1 else null
                repository.detail(input = id.toString(), fallbackType = type, season = initialSeason)
            }.onSuccess { detail ->
                val defaultSeason = detail.seasonList
                    .firstOrNull { it.season > 0 }?.season
                    ?: detail.seasonList.firstOrNull()?.season
                    ?: 1
                _state.update {
                    it.copy(
                        detail = detail,
                        selectedSeason = defaultSeason,
                        episodes = detail.episodeList,
                        isLoading = false
                    )
                }
                // detail() selalu memuat season 1; muat ulang kalau season default berbeda.
                if (type == "tv" && detail.seasonList.isNotEmpty() &&
                    (detail.episodeList.isEmpty() || defaultSeason != 1)
                ) {
                    loadSeasonEpisodes(defaultSeason)
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(isLoading = false, error = err.message ?: "Gagal memuat detail judul.")
                }
            }
        }
    }

    fun selectSeason(season: Int) {
        if (_state.value.selectedSeason == season && _state.value.episodes.isNotEmpty()) return
        _state.update { it.copy(selectedSeason = season) }
        loadSeasonEpisodes(season)
    }

    private fun loadSeasonEpisodes(season: Int) {
        episodeJob?.cancel()
        _state.update { it.copy(episodes = emptyList(), isLoadingEpisodes = true) }
        episodeJob = viewModelScope.launch {
            runCatching { repository.episodes(id, season) }
                .onSuccess { list ->
                    _state.update { it.copy(episodes = list, isLoadingEpisodes = false) }
                }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _state.update { it.copy(episodes = emptyList(), isLoadingEpisodes = false) }
                }
        }
    }

    class Factory(
        private val repository: JtgFlixRepository,
        private val type: String,
        private val id: Int
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailViewModel(repository, type, id) as T
    }
}