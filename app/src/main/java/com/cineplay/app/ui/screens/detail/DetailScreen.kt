package com.cineplay.app.ui.screens.detail

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.BookmarkEntry
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.FilterChipBar
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.components.SectionRow
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgElevated
import com.cineplay.app.ui.theme.BgPrimary
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    repository: JtgFlixRepository,
    authManager: AuthManager,
    userStore: FirestoreUserStore,
    type: String,
    id: Int,
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDetail: (String, Int) -> Unit,
    onOpenWatch: (String, Int, Int, Int) -> Unit
) {
    val vm: DetailViewModel = viewModel(
        key = "detail_${type}_$id",
        factory = DetailViewModel.Factory(repository, type, id)
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expandOverview by remember { mutableStateOf(false) }
    var isBookmarked by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser?.uid, type, id) {
        val uid = currentUser?.uid
        isBookmarked = if (uid != null) {
            userStore.isBookmarked(uid, type, id).getOrDefault(false)
        } else {
            false
        }
    }

    when {
        state.isLoading -> LoadingView()
        state.error != null -> ErrorRetryView(message = state.error!!, onRetry = vm::loadDetail)
        state.detail != null -> {
            val d = state.detail!!
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgPrimary),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item(key = "header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                    ) {
                        AsyncImage(
                            model = d.backdrop ?: d.poster,
                            contentDescription = d.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, BgPrimary.copy(alpha = 0.6f), BgPrimary)
                                    )
                                )
                        )
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(BgPrimary.copy(alpha = 0.6f))
                                .align(Alignment.TopStart)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                val uid = currentUser?.uid
                                if (uid == null) {
                                    onOpenLogin()
                                } else {
                                    scope.launch {
                                        if (isBookmarked) {
                                            userStore.removeBookmark(uid, d.type, d.id)
                                                .onSuccess { isBookmarked = false }
                                        } else {
                                            userStore.saveBookmark(
                                                uid = uid,
                                                item = BookmarkEntry(
                                                    id = d.id,
                                                    type = d.type,
                                                    title = d.title,
                                                    poster = d.poster,
                                                    year = d.year,
                                                    rating = d.rating
                                                )
                                            ).onSuccess { isBookmarked = true }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(BgPrimary.copy(alpha = 0.6f))
                                .align(Alignment.TopEnd)
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isBookmarked) "Remove Bookmark" else "Bookmark",
                                tint = if (isBookmarked) AccentRed else TextPrimary
                            )
                        }
                    }
                }

                item(key = "info") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(text = d.title, style = MaterialTheme.typography.headlineLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        val meta = buildList {
                            d.year?.let { add(it.toString()) }
                            d.rating?.let { add("★ $it") }
                            d.runtimeMinutes?.let { add("${it}m") }
                            if (d.type == "tv" && d.seasons != null) add("${d.seasons} Season")
                        }.joinToString(" • ")
                        Text(text = meta, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        if (d.genres.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = d.genres.joinToString(" / "),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onOpenWatch(d.type, d.id, state.selectedSeason, 1) },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play")
                            }
                            d.trailer?.let { trailer ->
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailer.url))
                                        runCatching { context.startActivity(intent) }
                                    }
                                ) {
                                    Text("Trailer", color = TextPrimary)
                                }
                            }
                        }

                        d.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = overview,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (expandOverview) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { expandOverview = !expandOverview }
                            )
                        }
                    }
                }

                if (d.type == "tv" && d.seasonList.isNotEmpty()) {
                    item(key = "season_selector") {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Episodes",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val seasonLabels = d.seasonList.map { "S${it.season}" }
                        FilterChipBar(
                            items = seasonLabels,
                            selected = "S${state.selectedSeason}",
                            onSelect = { label ->
                                val num = label?.removePrefix("S")?.toIntOrNull() ?: return@FilterChipBar
                                vm.selectSeason(num)
                            },
                            allowDeselect = false
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (state.isLoadingEpisodes) {
                        item(key = "ep_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = AccentRed)
                            }
                        }
                    } else {
                        items(state.episodes, key = { "s${it.season}e${it.episode}" }) { ep ->
                            Surface(
                                color = BgElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clickable { onOpenWatch(d.type, d.id, ep.season, ep.episode) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = ep.still ?: d.backdrop,
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(110.dp)
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BgPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "E${ep.episode} • ${ep.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        ep.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = ov,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (d.cast.isNotEmpty()) {
                    item(key = "cast") {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Cast",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(d.cast, key = { it.id }) { person ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(76.dp)
                                ) {
                                    AsyncImage(
                                        model = person.profile,
                                        contentDescription = person.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(BgElevated)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = person.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (d.recommendations.isNotEmpty()) {
                    item(key = "recommendations") {
                        Spacer(modifier = Modifier.height(20.dp))
                        SectionRow(
                            title = "Recommendations",
                            items = d.recommendations,
                            onItemClick = { onOpenDetail(it.type, it.id) }
                        )
                    }
                }
            }
        }
    }
}