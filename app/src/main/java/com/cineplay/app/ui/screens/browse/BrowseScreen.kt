package com.cineplay.app.ui.screens.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cineplay.app.data.model.CatalogConstants
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.ui.components.EmptyView
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.FilterChipBar
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.components.PosterCard
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgPrimary
import com.cineplay.app.ui.theme.BgSurface

@Composable
fun BrowseScreen(
    repository: JtgFlixRepository,
    initialType: String,
    initialProvider: String?,
    onOpenDetail: (String, Int) -> Unit,
    showTitle: Boolean = true
) {
    val vm: BrowseViewModel = viewModel(
        key = "browse_${initialType}_${initialProvider.orEmpty()}",
        factory = BrowseViewModel.Factory(repository, initialType, initialProvider)
    )
    val state by vm.state.collectAsStateWithLifecycle()

    val mediaTabs = listOf("movie" to "Movies", "tv" to "TV", "anime" to "Anime")
    val selectedIndex = mediaTabs.indexOfFirst { it.first == state.type }.coerceAtLeast(0)
    val providerNames = CatalogConstants.PROVIDERS.take(8).map { it.name }
    val genreNames = if (state.type == "movie") {
        listOf("Action", "Adventure", "Animation", "Comedy", "Drama", "Horror", "SciFi", "Thriller")
    } else {
        listOf("Action", "Animation", "Comedy", "Crime", "Drama", "Mystery", "SciFi", "Fantasy")
    }
    val sorts = listOf("popular", "top-rated", "newest")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
    ) {
        if (showTitle) Text(
            text = "Browse",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        TabRow(selectedTabIndex = selectedIndex, containerColor = BgSurface) {
            mediaTabs.forEachIndexed { idx, (key, label) ->
                Tab(
                    selected = selectedIndex == idx,
                    onClick = { vm.selectType(key) },
                    text = { Text(label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FilterChipBar(
            items = sorts,
            selected = state.selectedSort,
            onSelect = { vm.selectSort(it ?: "popular") },
            allowDeselect = false
        )
        Spacer(modifier = Modifier.height(6.dp))
        // Di nobar platform sudah dipilih di langkah sebelumnya.
        if (showTitle) {
            FilterChipBar(
                items = providerNames,
                selected = state.selectedProvider,
                onSelect = vm::selectProvider
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        FilterChipBar(
            items = genreNames,
            selected = state.selectedGenre,
            onSelect = vm::selectGenre
        )
        Spacer(modifier = Modifier.height(8.dp))

        when {
            state.isLoading -> LoadingView()
            state.error != null -> ErrorRetryView(message = state.error!!, onRetry = vm::refresh)
            state.items.isEmpty() -> EmptyView(message = "Nggak ada judul yang cocok dengan filter ini.")
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.items, key = { "${it.type}:${it.id}" }) { item ->
                        PosterCard(item = item, onClick = { onOpenDetail(item.type, item.id) })
                    }
                    if (state.page < state.totalPages) {
                        item(span = { GridItemSpan(3) }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(color = AccentRed)
                                } else {
                                    Button(onClick = vm::loadMore) {
                                        Text("Muat Lebih Banyak")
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