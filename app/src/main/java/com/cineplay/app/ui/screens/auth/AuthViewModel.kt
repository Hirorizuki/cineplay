package com.cineplay.app.ui.screens.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.auth.AuthResult
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val user: FirebaseUser? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class AuthViewModel(
    private val authManager: AuthManager
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState(user = authManager.currentUser.value))
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            authManager.currentUser.collect { user ->
                _state.update { it.copy(user = user) }
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = authManager.signInWithGoogle(context)) {
                is AuthResult.Success ->
                    _state.update { it.copy(user = result.user, isLoading = false, error = null) }
                AuthResult.Cancelled ->
                    _state.update { it.copy(isLoading = false) }
                is AuthResult.Error ->
                    _state.update { it.copy(isLoading = false, error = result.message) }
            }
        }
    }

    fun signOut() {
        authManager.signOut()
        _state.update { it.copy(user = null, error = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    class Factory(
        private val authManager: AuthManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AuthViewModel(authManager) as T
    }
}