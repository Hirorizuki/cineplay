package com.cineplay.app.ui.screens.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.data.model.BrowseFilter
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.data.repository.JtgFlixRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val type: String = "movie",
    val selectedProvider: String? = null,
    val selectedGenre: String? = null,
    val selectedSort: String = "popular",
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

class BrowseViewModel(
    private val repository: JtgFlixRepository,
    initialType: String,
    initialProvider: String?
) : ViewModel() {
    private val _state = MutableStateFlow(
        BrowseUiState(
            type = initialType.ifBlank { "movie" },
            selectedProvider = initialProvider
        )
    )
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun selectType(type: String) {
        if (_state.value.type == type) return
        _state.update { it.copy(type = type, selectedGenre = null, page = 1) }
        refresh()
    }

    fun selectProvider(provider: String?) {
        _state.update { it.copy(selectedProvider = provider, page = 1) }
        refresh()
    }

    fun selectGenre(genre: String?) {
        _state.update { it.copy(selectedGenre = genre, page = 1) }
        refresh()
    }

    fun selectSort(sort: String) {
        _state.update { it.copy(selectedSort = sort, page = 1) }
        refresh()
    }

    fun refresh() {
        val current = _state.value
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true, isLoadingMore = false, error = null, page = 1) }
        loadJob = viewModelScope.launch {
            runCatching {
                repository.browse(
                    type = current.type,
                    filter = BrowseFilter(
                        provider = current.selectedProvider,
                        genre = current.selectedGenre,
                        sort = current.selectedSort.takeIf { it != "popular" },
                        page = 1,
                        limit = 20
                    )
                )
            }.onSuccess { payload ->
                _state.update {
                    it.copy(
                        items = payload.results,
                        page = payload.page,
                        totalPages = payload.totalPages,
                        isLoading = false
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _state.update {
                    it.copy(isLoading = false, error = err.message ?: "Gagal memuat katalog.")
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || current.page >= current.totalPages) return
        val nextPage = current.page + 1
        _state.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            runCatching {
                repository.browse(
                    type = current.type,
                    filter = BrowseFilter(
                        provider = current.selectedProvider,
                        genre = current.selectedGenre,
                        sort = current.selectedSort.takeIf { it != "popular" },
                        page = nextPage,
                        limit = 20
                    )
                )
            }.onSuccess { payload ->
                _state.update {
                    val existingKeys = it.items.map { m -> "${m.type}:${m.id}" }.toSet()
                    val merged = it.items + payload.results.filterNot { m -> "${m.type}:${m.id}" in existingKeys }
                    it.copy(
                        items = merged,
                        page = payload.page,
                        totalPages = payload.totalPages,
                        isLoadingMore = false
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    class Factory(
        private val repository: JtgFlixRepository,
        private val initialType: String,
        private val initialProvider: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BrowseViewModel(repository, initialType, initialProvider) as T
    }
}