package com.cineplay.app.ui.navigation

object Routes {
    const val HOME = "home"
    const val NOBAR = "nobar"
    const val PROFILE = "profile"
    const val BROWSE = "browse?type={type}&provider={provider}"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DETAIL = "detail/{type}/{id}"
    const val WATCH = "watch/{type}/{id}?season={season}&episode={episode}"

    fun browse(type: String = "movie", provider: String? = null): String {
        val p = provider.orEmpty()
        return "browse?type=$type&provider=$p"
    }

    fun detail(type: String, id: Int): String = "detail/$type/$id"

    fun watch(type: String, id: Int, season: Int = 1, episode: Int = 1): String =
        "watch/$type/$id?season=$season&episode=$episode"
}