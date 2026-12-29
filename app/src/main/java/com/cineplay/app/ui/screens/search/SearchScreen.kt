package com.cineplay.app.ui.screens.search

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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.ui.components.EmptyView
import com.cineplay.app.ui.components.ErrorRetryView
import com.cineplay.app.ui.components.FilterChipBar
import com.cineplay.app.ui.components.LoadingView
import com.cineplay.app.ui.components.PosterCard
import com.cineplay.app.ui.theme.BgPrimary

@Composable
fun SearchScreen(
    repository: JtgFlixRepository,
    onOpenDetail: (String, Int) -> Unit
) {
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.Factory(repository))
    val state by vm.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = vm::onQueryChange,
            placeholder = { Text("Cari film, serial, anime...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))
        FilterChipBar(
            items = listOf("all", "movie", "tv"),
            selected = state.typeFilter,
            onSelect = { vm.onTypeFilterChange(it ?: "all") },
            allowDeselect = false
        )
        Spacer(modifier = Modifier.height(8.dp))

        when {
            state.isLoading -> LoadingView()
            state.error != null -> ErrorRetryView(message = state.error!!, onRetry = vm::retry)
            !state.hasSearched -> EmptyView(message = "Ketik minimal 2 huruf buat mulai nyari.")
            state.results.isEmpty() -> EmptyView(message = "Hasil nggak ditemukan buat \"${state.query}\".")
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.results, key = { "${it.type}:${it.id}" }) { item ->
                        PosterCard(item = item, onClick = { onOpenDetail(item.type, item.id) })
                    }
                }
            }
        }
    }
}