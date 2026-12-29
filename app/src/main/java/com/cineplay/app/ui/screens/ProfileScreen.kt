package com.cineplay.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.FirestoreUserStore
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

@Composable
fun ProfileScreen(authManager: AuthManager, userStore: FirestoreUserStore, onOpenLogin: () -> Unit) {
    val current by authManager.currentUser.collectAsState()
    val user = current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall)
        if (user == null) {
            Button(onClick = onOpenLogin) { Text("Login") }
            return@Column
        }
        val doc = remember(user.uid) { FirebaseFirestore.getInstance().collection("users").document(user.uid) }
        var name by remember(user.uid) { mutableStateOf(user.displayName.orEmpty()) }
        var bio by remember(user.uid) { mutableStateOf("") }
        var stats by remember(user.uid) { mutableStateOf(Triple(0, 0, 0L)) }
        var message by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(user.uid) {
            val watched = userStore.getHistory(user.uid).getOrNull()?.size ?: 0
            val saved = userStore.getBookmarks(user.uid).getOrNull()?.size ?: 0
            stats = Triple(watched, saved, stats.third)
            doc.get().addOnSuccessListener {
                bio = it.getString("bio").orEmpty()
                stats = stats.copy(third = it.getLong("nobarCount") ?: 0)
            }
        }

        val avatar = Modifier.size(96.dp).clip(CircleShape)
        if (user.photoUrl != null) AsyncImage(user.photoUrl, "Foto profil", avatar, contentScale = ContentScale.Crop)
        else Surface(avatar, color = MaterialTheme.colorScheme.primary) {
            Box(contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge)
            }
        }
        Text(user.email.orEmpty(), style = MaterialTheme.typography.bodySmall)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("${stats.first}" to "Ditonton", "${stats.second}" to "Watchlist", "${stats.third}" to "Nobar")
                .forEach { (value, label) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, style = MaterialTheme.typography.titleLarge)
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
        }

        OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("Nama") }, singleLine = true)
        OutlinedTextField(bio, { bio = it.take(150) }, Modifier.fillMaxWidth(), label = { Text("Bio") }, maxLines = 3)
        Button(
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                message = "Menyimpan..."
                user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build())
                    .continueWithTask { doc.set(mapOf("bio" to bio.trim()), SetOptions.merge()) }
                    .addOnSuccessListener { message = "Tersimpan." }
                    .addOnFailureListener { message = "Gagal menyimpan." }
            }
        ) { Text("Simpan") }
        message?.let { Text(it) }
        TextButton(onClick = { authManager.signOut() }) { Text("Keluar akun") }
    }
}
