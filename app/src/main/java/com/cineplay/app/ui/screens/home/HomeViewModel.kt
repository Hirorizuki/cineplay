package com.cineplay.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.data.model.HomePayload
import com.cineplay.app.data.repository.JtgFlixRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val data: HomePayload) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel(private val repository: JtgFlixRepository) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        loadHome()
    }

    fun loadHome() {
        _state.value = HomeUiState.Loading
        viewModelScope.launch {
            runCatching { repository.getHome(limit = 15, rowLimit = 8) }
                .onSuccess { _state.value = HomeUiState.Success(it) }
                .onFailure {
                    _state.value = HomeUiState.Error(it.message ?: "Gagal memuat halaman Home.")
                }
        }
    }

    class Factory(private val repository: JtgFlixRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(repository) as T
    }
}