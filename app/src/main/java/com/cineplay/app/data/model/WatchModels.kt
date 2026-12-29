package com.cineplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ServerDef(
    val id: String,
    val name: String,
    val movieTpl: String,
    val tvTpl: String
) {
    fun buildMovieUrl(id: Int): String = movieTpl.replace("{id}", id.toString())

    fun buildTvUrl(id: Int, season: Int, episode: Int): String = tvTpl
        .replace("{id}", id.toString())
        .replace("{s}", season.coerceAtLeast(1).toString())
        .replace("{e}", episode.coerceAtLeast(1).toString())
}

@Serializable
data class ServerLink(
    val index: Int,
    val id: String,
    val name: String,
    val embedUrl: String
)

@Serializable
data class WatchPayload(
    val type: String,
    val id: Int,
    val season: Int? = null,
    val episode: Int? = null,
    val playUrl: String,
    val embedUrl: String? = null,
    val servers: List<ServerLink> = emptyList()
)

object DefaultServers {
    val LIST: List<ServerDef> = listOf(
        ServerDef("cinezo", "Cinezo Live", "https://player.cinezo.live/embed/movie/{id}", "https://player.cinezo.live/embed/tv/{id}/{s}/{e}"),
        ServerDef("helium", "Helium Multi-Lang", "https://111movies.net/movie/{id}", "https://111movies.net/tv/{id}/{s}/{e}"),
        ServerDef("vidlink", "VidLink Pro", "https://vidlink.pro/movie/{id}", "https://vidlink.pro/tv/{id}/{s}/{e}?autoplay=true"),
        ServerDef("vidsrcvip", "VidSrc TO VIP", "https://vidsrc.to/embed/movie/{id}", "https://vidsrc.to/embed/tv/{id}/{s}/{e}"),
        ServerDef("vidfast", "VidFast", "https://vidfast.vc/movie/{id}", "https://vidfast.vc/tv/{id}/{s}/{e}?autoPlay=true&nextButton=true&autoNext=true"),
        ServerDef("vidbolt", "VidBolt", "https://vidbolt.xyz/movie/{id}", "https://vidbolt.xyz/tv/{id}/{s}/{e}?autoPlay=true"),
        ServerDef("vidsrc", "VidSrc", "https://vidsrc.sh/embed/movie?tmdb={id}&autoplay=1", "https://vidsrc.sh/embed/tv?tmdb={id}&season={s}&episode={e}&autoplay=1"),
        ServerDef("multiembed", "MultiEmbed", "https://multiembed.mov/?video_id={id}&tmdb=1", "https://multiembed.mov/?video_id={id}&tmdb=1&s={s}&e={e}"),
        ServerDef("vidcore", "VidCore", "https://vidcore.org/embed/movie/{id}", "https://vidcore.org/embed/tv/{id}/{s}/{e}"),
        ServerDef("vidnest", "VidNest", "https://vidnest.pro/movie/{id}", "https://vidnest.pro/tv/{id}/{s}/{e}?autoplay=1"),
        ServerDef("vidup", "Vidup", "https://vidup.to/movie/{id}", "https://vidup.to/tv/{id}/{s}/{e}?autoPlay=true&nextButton=true&autoNext=true"),
        ServerDef("cinemaos", "CinemaOS", "https://cinemaos.tech/player/{id}", "https://cinemaos.tech/player/{id}/{s}/{e}")
    )
}