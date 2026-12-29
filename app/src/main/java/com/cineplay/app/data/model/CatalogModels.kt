package com.cineplay.app.data.model

import com.cineplay.app.core.util.HtmlUtils
import kotlinx.serialization.Serializable

@Serializable
data class ProviderItem(
    val id: Int,
    val name: String,
    val logo: String? = null,
    val url: String = "${HtmlUtils.BASE_URL}/tv?provider=$id"
)

object CatalogConstants {
    val PROVIDERS = listOf(
        ProviderItem(8, "Netflix"),
        ProviderItem(9, "Amazon Prime Video"),
        ProviderItem(337, "Disney Plus"),
        ProviderItem(350, "Apple TV+"),
        ProviderItem(2, "Apple TV"),
        ProviderItem(15, "Hulu"),
        ProviderItem(1899, "HBO Max"),
        ProviderItem(531, "Paramount Plus"),
        ProviderItem(386, "Peacock Premium"),
        ProviderItem(283, "Crunchyroll"),
        ProviderItem(43, "Starz"),
        ProviderItem(526, "AMC+")
    )

    val MOVIE_GENRES = mapOf(
        "action" to 28,
        "adventure" to 12,
        "animation" to 16,
        "comedy" to 35,
        "crime" to 80,
        "documentary" to 99,
        "drama" to 18,
        "family" to 10751,
        "fantasy" to 14,
        "history" to 36,
        "horror" to 27,
        "music" to 10402,
        "mystery" to 9648,
        "romance" to 10749,
        "science fiction" to 878,
        "scifi" to 878,
        "tv movie" to 10770,
        "thriller" to 53,
        "war" to 10752,
        "western" to 37
    )

    val TV_GENRES = mapOf(
        "action & adventure" to 10759,
        "action" to 10759,
        "adventure" to 10759,
        "animation" to 16,
        "comedy" to 35,
        "crime" to 80,
        "documentary" to 99,
        "drama" to 18,
        "family" to 10751,
        "kids" to 10762,
        "mystery" to 9648,
        "news" to 10763,
        "reality" to 10764,
        "sci-fi & fantasy" to 10765,
        "scifi" to 10765,
        "fantasy" to 10765,
        "soap" to 10766,
        "talk" to 10767,
        "war & politics" to 10768,
        "western" to 37
    )

    fun resolveProvider(value: String?): Int? {
        if (value.isNullOrBlank()) return null
        value.toIntOrNull()?.let { return it }
        val lower = value.lowercase()
        return PROVIDERS.firstOrNull { it.name.lowercase() == lower }?.id
            ?: PROVIDERS.firstOrNull { it.name.lowercase().contains(lower) }?.id
    }

    fun resolveGenre(type: String, value: String?): Int? {
        if (value.isNullOrBlank()) return null
        value.toIntOrNull()?.let { return it }
        val map = if (type == "tv" || type == "anime") TV_GENRES else MOVIE_GENRES
        return map[value.lowercase()]
    }

    fun resolveSort(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return when (value.lowercase()) {
            "popular" -> null
            "popularity" -> "popularity.desc"
            "top-rated", "top", "rating" -> "vote_average.desc"
            "newest", "latest" -> "first_air_date.desc"
            else -> value
        }
    }
}