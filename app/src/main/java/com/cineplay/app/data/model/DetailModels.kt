package com.cineplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class TrailerItem(
    val name: String,
    val url: String
)

@Serializable
data class CastItem(
    val id: Int,
    val name: String,
    val character: String? = null,
    val profile: String? = null
)

@Serializable
data class CrewItem(
    val id: Int,
    val name: String,
    val job: String,
    val profile: String? = null
)

@Serializable
data class SeasonItem(
    val season: Int,
    val name: String,
    val episodeCount: Int = 0,
    val airDate: String? = null,
    val poster: String? = null,
    val overview: String? = null
)

@Serializable
data class EpisodeItem(
    val season: Int,
    val episode: Int,
    val title: String,
    val overview: String? = null,
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val rating: Double? = null,
    val still: String? = null,
    val playUrl: String? = null
)

@Serializable
data class DetailPayload(
    val id: Int,
    val type: String,
    val title: String,
    val originalTitle: String? = null,
    val tagline: String? = null,
    val year: Int? = null,
    val releaseDate: String? = null,
    val rating: Double? = null,
    val votes: Int? = null,
    val runtimeMinutes: Int? = null,
    val seasons: Int? = null,
    val episodes: Int? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val overview: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val trailer: TrailerItem? = null,
    val cast: List<CastItem> = emptyList(),
    val crew: List<CrewItem> = emptyList(),
    val collection: CollectionItem? = null,
    val seasonList: List<SeasonItem> = emptyList(),
    val episodeList: List<EpisodeItem> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    val url: String? = null,
    val playUrl: String? = null,
    val watch: WatchPayload? = null,
    val sourceMethod: String = "tmdb",
    val note: String? = null
)