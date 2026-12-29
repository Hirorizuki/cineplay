package com.cineplay.app.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query

private val EMOJIS = listOf("😂", "😭", "😱", "🔥", "❤️", "👍")

@Composable
fun NobarChat(modifier: Modifier = Modifier) {
    val code = Nobar.code ?: return
    val messages = Nobar.room(code).collection("messages")
    var list by remember(code) { mutableStateOf(emptyList<DocumentSnapshot>()) }
    var input by remember(code) { mutableStateOf("") }
    var error by remember(code) { mutableStateOf(false) }
    val scroll = rememberLazyListState()

    DisposableEffect(code) {
        val reg = messages.orderBy("at", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { s, e ->
                error = e != null
                if (s != null) list = s.documents
            }
        onDispose { reg.remove() }
    }
    // Daftar dibalik: indeks 0 adalah pesan terbaru, di paling bawah.
    LaunchedEffect(list.firstOrNull()?.id) { scroll.scrollToItem(0) }

    fun send(text: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (text.isBlank()) return
        messages.add(
            mapOf(
                "uid" to user.uid,
                "host" to (Nobar.created == code),
                "name" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Penonton"),
                "text" to text.trim().take(300),
                "at" to FieldValue.serverTimestamp()
            )
        ).addOnFailureListener { error = true }
    }

    Column(modifier.fillMaxWidth().imePadding().padding(horizontal = 12.dp)) {
        if (error) Text("Chat gagal. Cek Firestore rules.", color = MaterialTheme.colorScheme.error)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = scroll,
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list, key = { it.id }) { m ->
                val text = m.getString("text").orEmpty()
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(m.getString("name").orEmpty(), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                        if (m.getBoolean("host") == true) Surface(color = MaterialTheme.colorScheme.primary) {
                            Text("HOST", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (text in EMOJIS) Text(text, fontSize = 32.sp)
                    else Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            EMOJIS.forEach { emoji -> TextButton(onClick = { send(emoji) }) { Text(emoji, fontSize = 22.sp) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it.take(300) }, Modifier.weight(1f),
                placeholder = { Text("Tulis pesan ke room...") }, maxLines = 3)
            TextButton(onClick = { send(input); input = "" }, enabled = input.isNotBlank()) { Text("Kirim") }
        }
    }
}
