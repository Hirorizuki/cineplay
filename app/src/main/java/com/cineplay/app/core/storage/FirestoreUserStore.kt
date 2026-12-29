package com.cineplay.app.core.storage

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class WatchHistoryEntry(
    val id: Int = 0,
    val type: String = "movie",
    val title: String = "",
    val poster: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val lastServerId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val docId: String get() = "${type}_$id"
}

data class BookmarkEntry(
    val id: Int = 0,
    val type: String = "movie",
    val title: String = "",
    val poster: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val addedAt: Long = System.currentTimeMillis()
) {
    val docId: String get() = "${type}_$id"
}

class FirestoreUserStore {
    // Lazy: getInstance() melempar exception kalau Firebase belum dikonfigurasi.
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().also { firestore ->
            runCatching {
                firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            }
        }
    }

    private fun historyRef(uid: String) =
        db.collection("users").document(uid).collection("watch_history")

    private fun bookmarksRef(uid: String) =
        db.collection("users").document(uid).collection("bookmarks")

    // --- Watch History ---

    suspend fun saveHistory(uid: String, item: WatchHistoryEntry): Result<Unit> = runCatching {
        val data = hashMapOf(
            "id" to item.id,
            "type" to item.type,
            "title" to item.title,
            "poster" to item.poster,
            "season" to item.season,
            "episode" to item.episode,
            "lastServerId" to item.lastServerId,
            "updatedAt" to System.currentTimeMillis()
        )
        historyRef(uid)
            .document(item.docId)
            .set(data, SetOptions.merge())
            .await()
    }

    suspend fun getHistory(uid: String, limit: Long = 50): Result<List<WatchHistoryEntry>> =
        runCatching {
            val snapshot = historyRef(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                val id = doc.getLong("id")?.toInt() ?: return@mapNotNull null
                WatchHistoryEntry(
                    id = id,
                    type = doc.getString("type").orEmpty().ifBlank { "movie" },
                    title = doc.getString("title").orEmpty(),
                    poster = doc.getString("poster"),
                    season = doc.getLong("season")?.toInt() ?: 1,
                    episode = doc.getLong("episode")?.toInt() ?: 1,
                    lastServerId = doc.getString("lastServerId"),
                    updatedAt = doc.getLong("updatedAt") ?: 0L
                )
            }
        }

    suspend fun removeHistory(uid: String, type: String, id: Int): Result<Unit> = runCatching {
        historyRef(uid).document("${type}_$id").delete().await()
    }

    suspend fun clearHistory(uid: String): Result<Unit> = runCatching {
        val docs = historyRef(uid).get().await().documents
        if (docs.isEmpty()) return@runCatching
        val batch = db.batch()
        docs.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    // --- Bookmarks ---

    suspend fun saveBookmark(uid: String, item: BookmarkEntry): Result<Unit> = runCatching {
        val data = hashMapOf(
            "id" to item.id,
            "type" to item.type,
            "title" to item.title,
            "poster" to item.poster,
            "year" to item.year,
            "rating" to item.rating,
            "addedAt" to System.currentTimeMillis()
        )
        bookmarksRef(uid)
            .document(item.docId)
            .set(data, SetOptions.merge())
            .await()
    }

    suspend fun removeBookmark(uid: String, type: String, id: Int): Result<Unit> = runCatching {
        bookmarksRef(uid).document("${type}_$id").delete().await()
    }

    suspend fun isBookmarked(uid: String, type: String, id: Int): Result<Boolean> = runCatching {
        bookmarksRef(uid).document("${type}_$id").get().await().exists()
    }

    suspend fun getBookmarks(uid: String, limit: Long = 100): Result<List<BookmarkEntry>> =
        runCatching {
            val snapshot = bookmarksRef(uid)
                .orderBy("addedAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                val id = doc.getLong("id")?.toInt() ?: return@mapNotNull null
                BookmarkEntry(
                    id = id,
                    type = doc.getString("type").orEmpty().ifBlank { "movie" },
                    title = doc.getString("title").orEmpty(),
                    poster = doc.getString("poster"),
                    year = doc.getLong("year")?.toInt(),
                    rating = doc.getDouble("rating"),
                    addedAt = doc.getLong("addedAt") ?: 0L
                )
            }
        }
}