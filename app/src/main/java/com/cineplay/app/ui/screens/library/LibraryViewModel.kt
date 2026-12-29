package com.cineplay.app.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.BookmarkEntry
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.core.storage.WatchHistoryEntry
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab { HISTORY, BOOKMARKS }

data class LibraryUiState(
    val user: FirebaseUser? = null,
    val selectedTab: LibraryTab = LibraryTab.HISTORY,
    val history: List<WatchHistoryEntry> = emptyList(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class LibraryViewModel(
    private val authManager: AuthManager,
    private val userStore: FirestoreUserStore
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState(user = authManager.currentUser.value))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            authManager.currentUser.collect { user ->
                _state.update { it.copy(user = user, error = null) }
                if (user != null) {
                    refresh()
                } else {
                    _state.update {
                        it.copy(history = emptyList(), bookmarks = emptyList(), isLoading = false)
                    }
                }
            }
        }
    }

    fun selectTab(tab: LibraryTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun refresh() {
        val uid = _state.value.user?.uid ?: return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val historyRes = userStore.getHistory(uid)
            val bookmarksRes = userStore.getBookmarks(uid)

            val err = historyRes.exceptionOrNull()?.message
                ?: bookmarksRes.exceptionOrNull()?.message

            _state.update {
                it.copy(
                    history = historyRes.getOrDefault(it.history),
                    bookmarks = bookmarksRes.getOrDefault(it.bookmarks),
                    isLoading = false,
                    error = err
                )
            }
        }
    }

    fun removeHistoryItem(item: WatchHistoryEntry) {
        val uid = _state.value.user?.uid ?: return
        viewModelScope.launch {
            userStore.removeHistory(uid, item.type, item.id)
                .onSuccess {
                    _state.update { st ->
                        st.copy(history = st.history.filterNot { it.docId == item.docId })
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(error = err.message ?: "Gagal menghapus riwayat.") }
                }
        }
    }

    fun clearAllHistory() {
        val uid = _state.value.user?.uid ?: return
        viewModelScope.launch {
            userStore.clearHistory(uid)
                .onSuccess { _state.update { it.copy(history = emptyList()) } }
                .onFailure { err ->
                    _state.update { it.copy(error = err.message ?: "Gagal mengosongkan riwayat.") }
                }
        }
    }

    fun removeBookmarkItem(item: BookmarkEntry) {
        val uid = _state.value.user?.uid ?: return
        viewModelScope.launch {
            userStore.removeBookmark(uid, item.type, item.id)
                .onSuccess {
                    _state.update { st ->
                        st.copy(bookmarks = st.bookmarks.filterNot { it.docId == item.docId })
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(error = err.message ?: "Gagal menghapus bookmark.") }
                }
        }
    }

    class Factory(
        private val authManager: AuthManager,
        private val userStore: FirestoreUserStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(authManager, userStore) as T
    }
}