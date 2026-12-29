package com.cineplay.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.data.repository.JtgFlixRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val typeFilter: String = "all",
    val results: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false
)

class SearchViewModel(private val repository: JtgFlixRepository) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _state.update { it.copy(query = newQuery, error = null) }
        searchJob?.cancel()
        if (newQuery.trim().length < 2) {
            _state.update { it.copy(results = emptyList(), isLoading = false, hasSearched = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(450L)
            executeSearch(newQuery.trim(), _state.value.typeFilter)
        }
    }

    fun onTypeFilterChange(type: String) {
        _state.update { it.copy(typeFilter = type) }
        val q = _state.value.query.trim()
        if (q.length >= 2) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch { executeSearch(q, type) }
        }
    }

    fun retry() {
        val q = _state.value.query.trim()
        if (q.length >= 2) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch { executeSearch(q, _state.value.typeFilter) }
        }
    }

    private suspend fun executeSearch(query: String, type: String) {
        _state.update { it.copy(isLoading = true, error = null) }
        runCatching { repository.search(query = query, type = type, page = 1, limit = 30) }
            .onSuccess { payload ->
                _state.update {
                    it.copy(
                        results = payload.results,
                        isLoading = false,
                        hasSearched = true
                    )
                }
            }
            .onFailure { err ->
                if (err is CancellationException) throw err
                _state.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        error = err.message ?: "Gagal mencari judul."
                    )
                }
            }
    }

    class Factory(private val repository: JtgFlixRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SearchViewModel(repository) as T
    }
}