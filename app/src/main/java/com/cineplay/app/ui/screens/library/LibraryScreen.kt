package com.cineplay.app.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.BookmarkEntry
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.core.storage.WatchHistoryEntry
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgElevated
import com.cineplay.app.ui.theme.BgPrimary
import com.cineplay.app.ui.theme.BgSurface
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary

@Composable
fun LibraryScreen(
    authManager: AuthManager,
    userStore: FirestoreUserStore,
    onOpenLogin: () -> Unit,
    onOpenWatch: (type: String, id: Int, season: Int, episode: Int) -> Unit,
    onOpenDetail: (type: String, id: Int) -> Unit
) {
    val vm: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(authManager, userStore)
    )
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (state.user != null) {
                IconButton(onClick = vm::refresh) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh",
                        tint = TextPrimary
                    )
                }
            }
            IconButton(onClick = onOpenLogin) {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = "Account",
                    tint = if (state.user != null) AccentRed else TextSecondary
                )
            }
        }

        if (state.user == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Masuk untuk Simpan Library",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Riwayat tontonan dan bookmark tersinkronisasi otomatis ke akun Google lo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onOpenLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                ) {
                    Text("Login dengan Google", color = TextPrimary)
                }
            }
            return
        }

        val tabs = LibraryTab.entries
        val selectedIndex = tabs.indexOf(state.selectedTab)

        TabRow(
            selectedTabIndex = selectedIndex,
            containerColor = BgSurface,
            contentColor = TextPrimary,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[selectedIndex]),
                    color = AccentRed
                )
            }
        ) {
            Tab(
                selected = state.selectedTab == LibraryTab.HISTORY,
                onClick = { vm.selectTab(LibraryTab.HISTORY) },
                text = { Text("History (${state.history.size})") },
                icon = { Icon(Icons.Filled.History, contentDescription = null) }
            )
            Tab(
                selected = state.selectedTab == LibraryTab.BOOKMARKS,
                onClick = { vm.selectTab(LibraryTab.BOOKMARKS) },
                text = { Text("Bookmarks (${state.bookmarks.size})") },
                icon = { Icon(Icons.Filled.Bookmark, contentDescription = null) }
            )
        }

        when {
            state.isLoading && state.history.isEmpty() && state.bookmarks.isEmpty() -> LoadingView()
            state.error != null && state.history.isEmpty() && state.bookmarks.isEmpty() ->
                ErrorRetryView(message = state.error!!, onRetry = vm::refresh)
            state.selectedTab == LibraryTab.HISTORY -> HistoryList(
                items = state.history,
                onOpen = { item -> onOpenWatch(item.type, item.id, item.season, item.episode) },
                onDelete = vm::removeHistoryItem,
                onClearAll = vm::clearAllHistory
            )
            else -> BookmarkList(
                items = state.bookmarks,
                onOpen = { item -> onOpenDetail(item.type, item.id) },
                onDelete = vm::removeBookmarkItem
            )
        }
    }
}

@Composable
private fun HistoryList(
    items: List<WatchHistoryEntry>,
    onOpen: (WatchHistoryEntry) -> Unit,
    onDelete: (WatchHistoryEntry) -> Unit,
    onClearAll: () -> Unit
) {
    if (items.isEmpty()) {
        EmptyState("Belum ada riwayat tontonan.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "clear_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onClearAll) {
                    Text("Hapus Semua", color = AccentRed)
                }
            }
        }
        items(items, key = { it.docId }) { item ->
            Surface(
                color = BgElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(item) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = item.poster,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(56.dp)
                            .height(84.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BgPrimary)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title.ifBlank { "${item.type.uppercase()} #${item.id}" },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val subtitle = if (item.type == "tv") {
                            "TV • S${item.season} E${item.episode}"
                        } else {
                            "Movie"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkList(
    items: List<BookmarkEntry>,
    onOpen: (BookmarkEntry) -> Unit,
    onDelete: (BookmarkEntry) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState("Belum ada bookmark tersimpan.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.docId }) { item ->
            Surface(
                color = BgElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(item) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = item.poster,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(56.dp)
                            .height(84.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BgPrimary)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title.ifBlank { "${item.type.uppercase()} #${item.id}" },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val meta = buildString {
                            append(if (item.type == "tv") "TV" else "Movie")
                            item.year?.let { append(" • $it") }
                            item.rating?.let { append(" • ★ %.1f".format(it)) }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove bookmark",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}