package com.cineplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaItem(
    val id: Int,
    val type: String,
    val title: String = "",
    val originalTitle: String? = null,
    val year: Int? = null,
    val releaseDate: String? = null,
    val rating: Double? = null,
    val votes: Int? = null,
    val overview: String? = null,
    val genreIds: List<Int> = emptyList(),
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val url: String? = null,
    val playUrl: String? = null
)

@Serializable
data class HomeSection(
    val title: String,
    val items: List<MediaItem> = emptyList()
)

@Serializable
data class CollectionItem(
    val id: String,
    val slug: String,
    val name: String,
    val filmCount: Int? = null,
    val backdrop: String? = null,
    val poster: String? = null,
    val overview: String? = null,
    val url: String? = null,
    val parts: List<MediaItem> = emptyList()
)

@Serializable
data class HomePayload(
    val hero: MediaItem? = null,
    val heroes: List<MediaItem> = emptyList(),
    val providers: List<ProviderItem> = emptyList(),
    val top10: List<MediaItem> = emptyList(),
    val collections: List<CollectionItem> = emptyList(),
    val rows: List<HomeSection> = emptyList()
)

@Serializable
data class BrowsePayload(
    val sourceMethod: String = "ssr",
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
    val hero: MediaItem? = null,
    val heroes: List<MediaItem> = emptyList(),
    val providers: List<ProviderItem> = emptyList(),
    val results: List<MediaItem> = emptyList(),
    val rows: List<HomeSection> = emptyList()
)

@Serializable
data class SearchPayload(
    val sourceMethod: String = "tmdb-search",
    val query: String,
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
    val results: List<MediaItem> = emptyList(),
    val note: String? = null
)

data class BrowseFilter(
    val provider: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val country: String? = null,
    val sort: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
    val rows: Int = Int.MAX_VALUE
) {
    val hasActiveFilter: Boolean
        get() = !provider.isNullOrBlank() ||
            !genre.isNullOrBlank() ||
            year != null ||
            !country.isNullOrBlank() ||
            !sort.isNullOrBlank()
}