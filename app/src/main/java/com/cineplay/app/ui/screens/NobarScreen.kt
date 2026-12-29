package com.cineplay.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cineplay.app.data.model.CatalogConstants
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.player.Nobar
import com.cineplay.app.player.NobarJoinDialog
import com.cineplay.app.ui.components.PosterCard
import com.cineplay.app.ui.screens.browse.BrowseScreen
import kotlinx.coroutines.delay

@Composable
fun NobarScreen(repository: JtgFlixRepository, onOpenWatch: (String, Int, Int, Int) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }
    var platform by remember { mutableStateOf<String?>(null) } // "" = semua
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<MediaItem>()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val full = Modifier.fillMaxWidth()

    BackHandler(enabled = creating) {
        if (platform != null || query.isNotEmpty()) { platform = null; query = "" } else creating = false
    }

    LaunchedEffect(query) {
        results = emptyList()
        message = null
        val q = query.trim()
        if (q.isEmpty()) return@LaunchedEffect
        delay(400)
        message = "Memuat..."
        runCatching { repository.search(q, limit = 30).results }
            .onSuccess {
                results = it.filter { item -> item.type != "person" }
                message = if (results.isEmpty()) "Tidak ada hasil." else null
            }.onFailure { message = "Gagal memuat." }
    }

    val pick: (String, Int) -> Unit = { mediaType, id ->
        if (!busy) {
            busy = true
            Nobar.create(mediaType, id,
                onDone = { busy = false; onOpenWatch(mediaType, id, 1, 1) },
                onFail = { busy = false; message = it })
        }
    }

    val browsing = creating && query.isBlank() && platform != null
    // Browse sudah punya padding sendiri.
    Column(full.fillMaxHeight().padding(if (browsing) 0.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!creating) {
            Text("Nobar", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { creating = true }, modifier = full) { Text("Buat room") }
            OutlinedButton(onClick = { showJoin = true }, modifier = full) { Text("Gabung pakai kode") }
        } else {
            OutlinedTextField(query, { query = it }, full.padding(horizontal = if (browsing) 16.dp else 0.dp), singleLine = true, label = { Text("Cari film atau serial") })
            if (platform == null && query.isBlank()) {
                Text("Pilih platform", style = MaterialTheme.typography.titleMedium)
                LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("") + CatalogConstants.PROVIDERS.map { it.name }) { name ->
                        OutlinedButton(onClick = { platform = name }) { Text(name.ifEmpty { "Semua" }, maxLines = 1) }
                    }
                }
            } else {
                message?.let { Text(it) }
                if (query.isBlank()) {
                    // Tampilan Browse asli: tab Movies/TV/Anime, urutan, genre, dan muat halaman berikutnya.
                    BrowseScreen(
                        repository = repository,
                        initialType = "movie",
                        initialProvider = platform?.ifEmpty { null },
                        onOpenDetail = pick,
                        showTitle = false
                    )
                } else {
                    LazyVerticalGrid(
                        GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(results) { item ->
                            PosterCard(item = item, modifier = full, onClick = { pick(item.type, item.id) })
                        }
                    }
                }
            }
        }
    }

    if (showJoin) NobarJoinDialog(onOpenWatch) { showJoin = false }
}
