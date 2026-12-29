package com.cineplay.app.ui.screens.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Shield
import com.cineplay.app.player.NobarBar
import com.cineplay.app.player.NobarChat
import com.cineplay.app.player.Nobar
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.core.storage.PrefsStore
import com.cineplay.app.core.storage.WatchHistoryEntry
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.player.EmbedWebView
import com.cineplay.app.player.RequestLog
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgElevated
import com.cineplay.app.ui.theme.BgPrimary
import com.cineplay.app.ui.theme.BgSurface
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary

@Composable
fun WatchScreen(
    repository: JtgFlixRepository,
    authManager: AuthManager,
    userStore: FirestoreUserStore,
    prefsStore: PrefsStore,
    type: String,
    id: Int,
    initialSeason: Int,
    initialEpisode: Int,
    onBack: () -> Unit,
    onOpenDetail: (String, Int) -> Unit
) {
    val vm: WatchViewModel = viewModel(
        key = "watch_${type}_${id}_s${initialSeason}_e$initialEpisode",
        factory = WatchViewModel.Factory(repository, type, id, initialSeason, initialEpisode)
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    var isFullscreen by remember { mutableStateOf(false) }
    var isTallPlayer by remember { mutableStateOf(false) }
    var requestHosts by remember { mutableStateOf<String?>(null) }
    var appliedDefaultServer by remember { mutableStateOf(false) }

    // Setiap membuka halaman nonton selalu mulai dari CinemaOS.
    LaunchedEffect(state.servers) {
        if (!appliedDefaultServer && state.servers.isNotEmpty()) {
            val idx = state.servers.indexOfFirst { it.id.equals("cinemaos", ignoreCase = true) }
            vm.selectServer(idx.coerceAtLeast(0))
            appliedDefaultServer = true
        }
    }

    LaunchedEffect(
        currentUser?.uid,
        state.isLoading,
        state.title,
        state.season,
        state.episode,
        state.activeServer?.id
    ) {
        val uid = currentUser?.uid ?: return@LaunchedEffect
        if (state.isLoading || state.title.isBlank()) return@LaunchedEffect
        userStore.saveHistory(
            uid = uid,
            item = WatchHistoryEntry(
                id = state.id,
                type = state.type,
                title = state.title,
                poster = state.poster,
                season = state.season,
                episode = state.episode,
                lastServerId = state.activeServer?.id
            )
        )
    }

    requestHosts?.let { hosts ->
        AlertDialog(
            onDismissRequest = { requestHosts = null },
            title = { Text("Domain yang dimuat player") },
            text = {
                SelectionContainer {
                    Text(
                        text = hosts.ifBlank { "Belum ada request." },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { requestHosts = null }) { Text("Tutup") }
            }
        )
    }

    when {
        state.isLoading -> LoadingView()
        state.error != null -> ErrorRetryView(message = state.error!!, onRetry = vm::loadInitial)
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgPrimary)
            ) {
                if (!isFullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgSurface)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.title.ifBlank { "Watch • ${type.uppercase()} #$id" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.type == "tv") {
                                Text(
                                    text = "Season ${state.season} • Episode ${state.episode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { requestHosts = RequestLog.snapshot() }
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Popup blocked",
                                tint = AccentRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${state.blockedCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { isTallPlayer = !isTallPlayer }) {
                            Icon(
                                imageVector = if (isTallPlayer) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore,
                                contentDescription = if (isTallPlayer) "Kecilkan player" else "Tinggikan player",
                                tint = if (isTallPlayer) AccentRed else TextPrimary
                            )
                        }
                        IconButton(onClick = { isFullscreen = true }) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                Box(
                    modifier = if (isFullscreen) {
                        Modifier.fillMaxSize()
                    } else if (isTallPlayer) {
                        Modifier
                            .fillMaxWidth()
                            .weight(3f)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    }
                ) {
                    val activeUrl = state.activeServer?.embedUrl.orEmpty()
                    if (activeUrl.isNotBlank()) {
                        EmbedWebView(
                            url = activeUrl,
                            forceFullscreen = isFullscreen,
                            modifier = Modifier.fillMaxSize(),
                            onBlockedEvent = vm::onBlockedEvent,
                            onLoadingChanged = vm::onPageLoadingChanged,
                            onFullscreenChanged = { isFullscreen = it }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("URL server tidak tersedia.", color = TextSecondary)
                        }
                    }

                    if (isFullscreen) {
                        IconButton(
                            onClick = { isFullscreen = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FullscreenExit,
                                contentDescription = "Exit Fullscreen",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                NobarBar(
                    visible = !isFullscreen,
                    type = state.type,
                    id = state.id,
                    episode = state.episode,
                    serverId = state.activeServer?.id,
                    onServer = { wanted ->
                        val i = state.servers.indexOfFirst { it.id == wanted }
                        if (i >= 0) vm.selectServer(i)
                    },
                    onEpisode = vm::selectEpisode
                )

                if (!isFullscreen && Nobar.code != null && Nobar.chatOpen) {
                    NobarChat(Modifier.weight(1f))
                } else if (!isFullscreen) {
                    if (state.isPageLoading) {
                        LinearProgressIndicator(
                            color = AccentRed,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "servers") {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Pilih Server (${state.servers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(state.servers, key = { _, s -> s.id }) { idx, server ->
                                    val selected = idx == state.activeServerIndex
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.selectServer(idx) },
                                        label = { Text("${server.index}. ${server.name}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = BgElevated,
                                            labelColor = TextSecondary,
                                            selectedContainerColor = AccentRed,
                                            selectedLabelColor = TextPrimary
                                        )
                                    )
                                }
                            }
                            state.lastBlockedMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Shield: $msg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        if (state.type != "tv") {
                            if (Nobar.code == null) item(key = "movie_information") {
                                val detail = state.detail
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Informasi Film",
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        detail?.rating?.let { rating ->
                                            Text(
                                                text = "★ ${"%.1f".format(rating)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    Surface(
                                        color = BgElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            AsyncImage(
                                                model = detail?.poster ?: state.poster,
                                                contentDescription = state.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .height(132.dp)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(BgPrimary)
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = state.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = TextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val metadata = listOfNotNull(
                                                    detail?.year?.toString(),
                                                    detail?.runtimeMinutes?.let { "$it menit" },
                                                    detail?.genres?.take(3)?.joinToString(" • ")?.takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                if (metadata.isNotBlank()) {
                                                    Text(
                                                        text = metadata,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                                val overview = detail?.overview?.takeIf { it.isNotBlank() }
                                                Text(
                                                    text = overview ?: "Sinopsis belum tersedia.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    maxLines = 5,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                }
                            }

                            val recommendations = state.detail?.recommendations.orEmpty()
                                .filter { it.poster != null }
                                .take(12)
                            if (recommendations.isNotEmpty()) {
                                if (Nobar.code == null) item(key = "similar_movies") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Film Serupa",
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(
                                                recommendations,
                                                key = { "${it.type}_${it.id}" }
                                            ) { item ->
                                                Column(
                                                    modifier = Modifier
                                                        .width(104.dp)
                                                        .clickable { onOpenDetail(item.type, item.id) }
                                                ) {
                                                    AsyncImage(
                                                        model = item.poster,
                                                        contentDescription = item.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(2f / 3f)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(BgElevated)
                                                    )
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextPrimary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    item.year?.let { year ->
                                                        Text(
                                                            text = year.toString(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.type == "tv") {
                            item(key = "ep_controls") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = vm::prevEpisode,
                                        enabled = state.canGoPrev,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Prev")
                                    }
                                    OutlinedButton(
                                        onClick = vm::nextEpisode,
                                        enabled = state.canGoNext,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Next")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Filled.SkipNext, contentDescription = null)
                                    }
                                }
                            }

                            if (state.episodes.isNotEmpty()) {
                                item(key = "ep_title") {
                                    Text(
                                        text = "Season ${state.season} Episodes",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                items(state.episodes, key = { "w_s${it.season}e${it.episode}" }) { ep ->
                                    val isPlaying = ep.episode == state.episode
                                    Surface(
                                        color = if (isPlaying) AccentRed.copy(alpha = 0.2f) else BgElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .clickable { vm.selectEpisode(ep.episode) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = ep.still,
                                                contentDescription = ep.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(96.dp)
                                                    .height(54.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(BgPrimary)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "E${ep.episode} • ${ep.title}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isPlaying) AccentRed else TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                ep.runtimeMinutes?.let { min ->
                                                    Text(
                                                        text = "${min} min",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}