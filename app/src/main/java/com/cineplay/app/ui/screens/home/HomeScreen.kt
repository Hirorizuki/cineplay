package com.cineplay.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.HeroCarousel
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.components.SectionRow
import com.cineplay.app.ui.theme.BgElevated
import com.cineplay.app.ui.theme.BgPrimary
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    repository: JtgFlixRepository,
    onOpenDetail: (String, Int) -> Unit,
    onOpenWatch: (String, Int) -> Unit,
    onOpenProvider: (String) -> Unit
) {
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(repository))
    val uiState by vm.state.collectAsStateWithLifecycle()

    when (val s = uiState) {
        HomeUiState.Loading -> LoadingView()
        is HomeUiState.Error -> ErrorRetryView(message = s.message, onRetry = vm::loadHome)
        is HomeUiState.Success -> {
            val data = s.data
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgPrimary),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val heroes = data.heroes.ifEmpty { listOfNotNull(data.hero) }
                if (heroes.isNotEmpty()) {
                    item(key = "hero") {
                        HeroCarousel(
                            heroes = heroes,
                            onPlayClick = { onOpenWatch(it.type, it.id) },
                            onDetailClick = { onOpenDetail(it.type, it.id) }
                        )
                    }
                }

                if (data.providers.isNotEmpty()) {
                    item(key = "providers") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Providers",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(data.providers, key = { it.id }) { provider ->
                                    Surface(
                                        color = BgElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { onOpenProvider(provider.name) }
                                    ) {
                                        Text(
                                            text = provider.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (data.top10.isNotEmpty()) {
                    item(key = "top10") {
                        SectionRow(
                            title = "Top 10",
                            items = data.top10,
                            isRanked = true,
                            onItemClick = { onOpenDetail(it.type, it.id) }
                        )
                    }
                }

                if (data.collections.isNotEmpty()) {
                    item(key = "collections") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Collections",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(data.collections, key = { it.slug }) { col ->
                                    Box(
                                        modifier = Modifier
                                            .width(200.dp)
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(BgElevated)
                                    ) {
                                        AsyncImage(
                                            model = col.backdrop ?: col.poster,
                                            contentDescription = col.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(BgPrimary.copy(alpha = 0.45f))
                                        )
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = col.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            col.filmCount?.let { count ->
                                                Text(
                                                    text = "$count films",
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

                items(
                    items = data.rows.filterNot { it.title.contains("top 10", ignoreCase = true) },
                    key = { "row_${it.title}" }
                ) { section ->
                    SectionRow(
                        title = section.title,
                        items = section.items,
                        onItemClick = { onOpenDetail(it.type, it.id) }
                    )
                }
            }
        }
    }
}