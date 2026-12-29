package com.cineplay.app.ui.screens.watch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.data.model.DetailPayload
import com.cineplay.app.data.model.EpisodeItem
import com.cineplay.app.data.model.ServerLink
import com.cineplay.app.data.repository.JtgFlixRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WatchUiState(
    val type: String,
    val id: Int,
    val title: String = "",
    val poster: String? = null,
    val detail: DetailPayload? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val servers: List<ServerLink> = emptyList(),
    val activeServerIndex: Int = 0,
    val episodes: List<EpisodeItem> = emptyList(),
    val isLoading: Boolean = true,
    val isPageLoading: Boolean = false,
    val blockedCount: Int = 0,
    val lastBlockedMessage: String? = null,
    val error: String? = null
) {
    val activeServer: ServerLink?
        get() = servers.getOrNull(activeServerIndex)

    val canGoPrev: Boolean
        get() = type == "tv" && episode > 1

    val canGoNext: Boolean
        get() = type == "tv" && (episodes.isEmpty() || episodes.any { it.episode > episode })
}

class WatchViewModel(
    private val repository: JtgFlixRepository,
    private val type: String,
    private val id: Int,
    initialSeason: Int,
    initialEpisode: Int
) : ViewModel() {

    private val _state = MutableStateFlow(
        WatchUiState(
            type = type,
            id = id,
            season = initialSeason.coerceAtLeast(1),
            episode = initialEpisode.coerceAtLeast(1)
        )
    )
    val state: StateFlow<WatchUiState> = _state.asStateFlow()

    init {
        loadInitial()
    }

    fun loadInitial() {
        val current = _state.value
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                repository.watch(
                    input = id.toString(),
                    fallbackType = type,
                    season = current.season,
                    episode = current.episode
                )
            }.onSuccess { payload ->
                _state.update {
                    it.copy(
                        servers = payload.servers,
                        activeServerIndex = 0,
                        isLoading = false
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Gagal menyiapkan server player."
                    )
                }
            }

            runCatching {
                repository.detail(input = id.toString(), fallbackType = type)
            }.onSuccess { detail ->
                _state.update { it.copy(title = detail.title, poster = detail.poster, detail = detail) }
            }

            if (type == "tv") {
                loadEpisodes(current.season)
            }
        }
    }

    fun selectServer(index: Int) {
        if (index !in _state.value.servers.indices) return
        _state.update {
            it.copy(
                activeServerIndex = index,
                isPageLoading = true
            )
        }
    }

    fun selectEpisode(episode: Int) {
        if (type != "tv" || episode < 1) return
        val s = _state.value.season
        val currentServerId = _state.value.activeServer?.id
        viewModelScope.launch {
            runCatching {
                repository.watch(
                    input = id.toString(),
                    fallbackType = type,
                    season = s,
                    episode = episode
                )
            }.onSuccess { payload ->
                val keepIdx = payload.servers.indexOfFirst { it.id == currentServerId }
                    .takeIf { it >= 0 } ?: 0
                _state.update {
                    it.copy(
                        episode = episode,
                        servers = payload.servers,
                        activeServerIndex = keepIdx,
                        isPageLoading = true
                    )
                }
            }
        }
    }

    fun prevEpisode() {
        val prev = _state.value.episode - 1
        if (prev >= 1) selectEpisode(prev)
    }

    fun nextEpisode() {
        val next = _state.value.episode + 1
        selectEpisode(next)
    }

    fun onBlockedEvent(message: String) {
        _state.update {
            it.copy(
                blockedCount = it.blockedCount + 1,
                lastBlockedMessage = message
            )
        }
    }

    fun onPageLoadingChanged(loading: Boolean) {
        _state.update { it.copy(isPageLoading = loading) }
    }

    private suspend fun loadEpisodes(season: Int) {
        runCatching { repository.episodes(id, season) }
            .onSuccess { list ->
                _state.update { it.copy(episodes = list) }
            }
    }

    class Factory(
        private val repository: JtgFlixRepository,
        private val type: String,
        private val id: Int,
        private val initialSeason: Int,
        private val initialEpisode: Int
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WatchViewModel(repository, type, id, initialSeason, initialEpisode) as T
    }
}