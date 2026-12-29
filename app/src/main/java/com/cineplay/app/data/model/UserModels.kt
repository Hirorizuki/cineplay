package com.cineplay.app.data.model

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null
)

data class HistoryItem(
    val key: String = "",
    val id: Int = 0,
    val type: String = "movie",
    val title: String = "",
    val poster: String? = null,
    val backdrop: String? = null,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val lastServerId: String? = null,
    val lastWatchedAt: Long = 0L
)

data class BookmarkItem(
    val key: String = "",
    val id: Int = 0,
    val type: String = "movie",
    val title: String = "",
    val poster: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val addedAt: Long = 0L
)