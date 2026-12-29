package com.cineplay.app.data.repository

import com.cineplay.app.core.config.LiveConfigManager
import com.cineplay.app.core.network.HttpClient
import com.cineplay.app.core.network.TmdbClient
import com.cineplay.app.core.util.HtmlUtils
import com.cineplay.app.data.model.BrowseFilter
import com.cineplay.app.data.model.BrowsePayload
import com.cineplay.app.data.model.CastItem
import com.cineplay.app.data.model.CatalogConstants
import com.cineplay.app.data.model.CollectionItem
import com.cineplay.app.data.model.CrewItem
import com.cineplay.app.data.model.DetailPayload
import com.cineplay.app.data.model.EpisodeItem
import com.cineplay.app.data.model.HomePayload
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.data.model.SearchPayload
import com.cineplay.app.data.model.SeasonItem
import com.cineplay.app.data.model.ServerLink
import com.cineplay.app.data.model.TrailerItem
import com.cineplay.app.data.model.WatchPayload
import com.cineplay.app.data.parser.JtgFlixHtmlParser
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

class JtgFlixRepository(
    private val httpClient: HttpClient,
    private val liveConfig: LiveConfigManager,
    private val tmdbClient: TmdbClient
) {
    private suspend fun fetchSsrPage(path: String): String {
        val url = HtmlUtils.abs(path) ?: "${HtmlUtils.BASE_URL}/"
        val html = httpClient.getText(url)
        if (Regex("""Loading(?: search)?…|Loading\.\.\.""").containsMatchIn(html) && html.length < 60000) {
            throw IllegalStateException("Halaman $path tidak menyediakan data server-rendered.")
        }
        return html
    }

    suspend fun getHome(limit: Int = 20, rowLimit: Int = Int.MAX_VALUE): HomePayload {
        val html = fetchSsrPage("/")
        val rows = JtgFlixHtmlParser.parseSections(html, limit = limit, rowLimit = rowLimit)
        val top10 = rows.firstOrNull { it.title.contains("top 10", ignoreCase = true) }?.items.orEmpty()
        val heroes = JtgFlixHtmlParser.parseHeroes(html, limit = limit)
        return HomePayload(
            hero = heroes.firstOrNull() ?: JtgFlixHtmlParser.parseHero(html),
            heroes = heroes,
            providers = JtgFlixHtmlParser.parseProviders(html),
            top10 = top10,
            collections = JtgFlixHtmlParser.parseCollections(html, limit = limit),
            rows = rows
        )
    }

    suspend fun browse(type: String = "movie", filter: BrowseFilter = BrowseFilter()): BrowsePayload {
        liveConfig.ensureLiveConfig()
        val normalized = if (type == "series") "tv" else type
        require(normalized in listOf("movie", "tv", "anime")) { "Type harus movie, tv, atau anime." }

        val providerId = CatalogConstants.resolveProvider(filter.provider)
        val genreId = CatalogConstants.resolveGenre(if (normalized == "anime") "tv" else normalized, filter.genre)
        val resolvedSort = CatalogConstants.resolveSort(filter.sort)
        // /discover/movie tidak mengenal first_air_date.
        val sortValue = if (normalized == "movie" && resolvedSort == "first_air_date.desc") {
            "primary_release_date.desc"
        } else {
            resolvedSort
        }

        if (liveConfig.hasTmdbKey() && (filter.page > 1 || filter.hasActiveFilter)) {
            val actualType = if (normalized == "anime") "tv" else normalized
            val params = mutableMapOf<String, String?>(
                "page" to filter.page.toString(),
                "sort_by" to (sortValue ?: "popularity.desc"),
                "with_genres" to if (normalized == "anime") {
                    listOfNotNull(16, genreId).joinToString(",")
                } else {
                    genreId?.toString()
                },
                "with_watch_providers" to providerId?.toString(),
                "watch_region" to (filter.country ?: if (providerId != null) "US" else null),
                "with_original_language" to if (normalized == "anime") "ja" else null
            )
            if (filter.year != null) {
                val key = if (actualType == "movie") "primary_release_year" else "first_air_date_year"
                params[key] = filter.year.toString()
            }

            if (sortValue == "vote_average.desc") {
                params["vote_count.gte"] = "200"
            }

            val obj = tmdbClient.getJson("/discover/$actualType", params)
            val results = obj["results"]?.jsonArray
                ?.mapNotNull { normalizeTmdbItem(it.jsonObject, actualType) }
                ?.distinctBy { "${it.type}:${it.id}" }
                ?.take(filter.limit)
                .orEmpty()

            return BrowsePayload(
                sourceMethod = "tmdb-discover",
                page = obj["page"]?.jsonPrimitive?.intOrNull ?: filter.page,
                totalPages = obj["total_pages"]?.jsonPrimitive?.intOrNull ?: 1,
                totalResults = obj["total_results"]?.jsonPrimitive?.intOrNull ?: results.size,
                providers = CatalogConstants.PROVIDERS,
                results = results
            )
        }

        val query = mutableListOf<String>()
        genreId?.let { query.add("genre=$it") }
        filter.year?.let { query.add("year=$it") }
        providerId?.let { query.add("provider=$it") }
        if (!filter.country.isNullOrBlank() && !filter.country.equals("US", ignoreCase = true)) {
            query.add("country=${URLEncoder.encode(filter.country.uppercase(), "UTF-8")}")
        }
        sortValue?.let { query.add("sort=${URLEncoder.encode(it, "UTF-8")}") }

        val path = "/$normalized" + if (query.isNotEmpty()) "?${query.joinToString("&")}" else ""
        val html = fetchSsrPage(path)
        val heroes = JtgFlixHtmlParser.parseHeroes(html, limit = filter.limit)
        val rows = JtgFlixHtmlParser.parseSections(html, limit = filter.limit, rowLimit = filter.rows)

        return BrowsePayload(
            sourceMethod = "ssr",
            hero = heroes.firstOrNull() ?: JtgFlixHtmlParser.parseHero(html),
            heroes = heroes,
            providers = JtgFlixHtmlParser.parseProviders(html),
            results = JtgFlixHtmlParser.parseCards(html, limit = filter.limit.coerceAtLeast(40)),
            rows = rows
        )
    }

    suspend fun search(query: String, type: String = "all", page: Int = 1, limit: Int = 20): SearchPayload {
        val cleanQuery = query.trim()
        require(cleanQuery.isNotEmpty()) { "Query search wajib diisi." }
        liveConfig.ensureLiveConfig()

        if (liveConfig.hasTmdbKey()) {
            val obj = tmdbClient.getJson(
                "/search/multi",
                mapOf("query" to cleanQuery, "page" to page.toString(), "include_adult" to "false")
            )
            var results = obj["results"]?.jsonArray
                ?.mapNotNull { normalizeTmdbItem(it.jsonObject) }
                .orEmpty()
            if (type != "all") results = results.filter { it.type == type }

            return SearchPayload(
                sourceMethod = "tmdb-search",
                query = cleanQuery,
                page = obj["page"]?.jsonPrimitive?.intOrNull ?: page,
                totalPages = obj["total_pages"]?.jsonPrimitive?.intOrNull ?: 1,
                totalResults = obj["total_results"]?.jsonPrimitive?.intOrNull ?: results.size,
                results = results.distinctBy { "${it.type}:${it.id}" }.take(limit)
            )
        }

        val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val results = loadSsrCatalog()
            .filter { item -> tokens.all { t -> item.title.lowercase().contains(t) } }
            .filter { type == "all" || it.type == type }
            .take(limit)

        return SearchPayload(
            sourceMethod = "catalog-fallback",
            query = cleanQuery,
            results = results,
            note = "Tanpa TMDB_API_KEY, search memakai katalog SSR."
        )
    }

    suspend fun detail(
        input: String,
        fallbackType: String? = null,
        season: Int? = null,
        castLimit: Int = 20,
        recLimit: Int = 20
    ): DetailPayload {
        liveConfig.ensureLiveConfig()
        val (type, id) = HtmlUtils.parseIdInput(input, fallbackType)

        if (!liveConfig.hasTmdbKey()) {
            val item = loadSsrCatalog().firstOrNull { it.type == type && it.id == id }
                ?: throw IllegalStateException("Judul tidak ada di katalog SSR dan TMDB key tidak tersedia.")
            return DetailPayload(
                id = item.id,
                type = item.type,
                title = item.title,
                year = item.year,
                rating = item.rating,
                poster = item.poster,
                backdrop = item.backdrop,
                url = item.url,
                playUrl = item.playUrl,
                watch = buildWatchPayload(type, id, season ?: 1, 1),
                sourceMethod = "catalog-fallback",
                note = "TMDB key diperlukan untuk detail lengkap."
            )
        }

        val obj = tmdbClient.getJson(
            "/$type/$id",
            mapOf(
                "append_to_response" to "credits,videos,images,recommendations,watch/providers,external_ids",
                "include_image_language" to "en,null"
            )
        )

        val logos = obj["images"]?.jsonObject?.get("logos")?.jsonArray
        val logoPath = logos?.firstOrNull {
            it.jsonObject["iso_639_1"]?.jsonPrimitive?.contentOrNull == "en"
        }?.jsonObject?.get("file_path")?.jsonPrimitive?.contentOrNull
            ?: logos?.firstOrNull()?.jsonObject?.get("file_path")?.jsonPrimitive?.contentOrNull

        val videos = obj["videos"]?.jsonObject?.get("results")?.jsonArray
        val trailerObj = videos?.firstOrNull {
            val v = it.jsonObject
            v["site"]?.jsonPrimitive?.contentOrNull == "YouTube" && v["type"]?.jsonPrimitive?.contentOrNull == "Trailer"
        }?.jsonObject ?: videos?.firstOrNull {
            it.jsonObject["site"]?.jsonPrimitive?.contentOrNull == "YouTube"
        }?.jsonObject

        val trailer = trailerObj?.let {
            val key = it["key"]?.jsonPrimitive?.contentOrNull ?: return@let null
            TrailerItem(
                name = it["name"]?.jsonPrimitive?.contentOrNull ?: "Trailer",
                url = "https://www.youtube.com/watch?v=$key"
            )
        }

        val cast = obj["credits"]?.jsonObject?.get("cast")?.jsonArray
            ?.take(castLimit)
            ?.mapNotNull { el ->
                val p = el.jsonObject
                val pid = p["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                CastItem(
                    id = pid,
                    name = p["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    character = p["character"]?.jsonPrimitive?.contentOrNull,
                    profile = HtmlUtils.imgUrl(p["profile_path"]?.jsonPrimitive?.contentOrNull, "w185")
                )
            }?.distinctBy { it.id }.orEmpty()

        val crewJobs = setOf("Director", "Creator", "Producer", "Writer")
        val crew = obj["credits"]?.jsonObject?.get("crew")?.jsonArray
            ?.filter { it.jsonObject["job"]?.jsonPrimitive?.contentOrNull in crewJobs }
            ?.take(12)
            ?.mapNotNull { el ->
                val p = el.jsonObject
                val pid = p["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                CrewItem(
                    id = pid,
                    name = p["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    job = p["job"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    profile = HtmlUtils.imgUrl(p["profile_path"]?.jsonPrimitive?.contentOrNull, "w185")
                )
            }.orEmpty()

        val colObj = obj["belongs_to_collection"]?.let { el ->
            runCatching { el.jsonObject }.getOrNull()
        }
        val collection = colObj?.let {
            val cid = it["id"]?.jsonPrimitive?.intOrNull ?: return@let null
            CollectionItem(
                id = cid.toString(),
                slug = cid.toString(),
                name = it["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                poster = HtmlUtils.imgUrl(it["poster_path"]?.jsonPrimitive?.contentOrNull),
                backdrop = HtmlUtils.imgUrl(it["backdrop_path"]?.jsonPrimitive?.contentOrNull, "w780"),
                url = "${HtmlUtils.BASE_URL}/collection/$cid"
            )
        }

        val seasonList = obj["seasons"]?.jsonArray?.mapNotNull { el ->
            val s = el.jsonObject
            val num = s["season_number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            SeasonItem(
                season = num,
                name = s["name"]?.jsonPrimitive?.contentOrNull ?: "Season $num",
                episodeCount = s["episode_count"]?.jsonPrimitive?.intOrNull ?: 0,
                airDate = s["air_date"]?.jsonPrimitive?.contentOrNull,
                poster = HtmlUtils.imgUrl(s["poster_path"]?.jsonPrimitive?.contentOrNull),
                overview = s["overview"]?.jsonPrimitive?.contentOrNull
            )
        }.orEmpty()

        val recommendations = obj["recommendations"]?.jsonObject?.get("results")?.jsonArray
            ?.mapNotNull { normalizeTmdbItem(it.jsonObject, type) }
            ?.distinctBy { it.id }
            ?.take(recLimit)
            .orEmpty()

        val relDate = obj["release_date"]?.jsonPrimitive?.contentOrNull
            ?: obj["first_air_date"]?.jsonPrimitive?.contentOrNull
        val epRuntime = obj["episode_run_time"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.intOrNull
        val episodeList = if (type == "tv" && season != null) {
            runCatching { episodes(id, season) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        return DetailPayload(
            id = obj["id"]?.jsonPrimitive?.intOrNull ?: id,
            type = type,
            title = obj["title"]?.jsonPrimitive?.contentOrNull ?: obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            originalTitle = obj["original_title"]?.jsonPrimitive?.contentOrNull
                ?: obj["original_name"]?.jsonPrimitive?.contentOrNull,
            tagline = obj["tagline"]?.jsonPrimitive?.contentOrNull,
            year = HtmlUtils.yearOf(relDate),
            releaseDate = relDate,
            rating = HtmlUtils.ratingOf(obj["vote_average"]?.jsonPrimitive?.doubleOrNull),
            votes = obj["vote_count"]?.jsonPrimitive?.intOrNull,
            runtimeMinutes = obj["runtime"]?.jsonPrimitive?.intOrNull ?: epRuntime,
            seasons = obj["number_of_seasons"]?.jsonPrimitive?.intOrNull,
            episodes = obj["number_of_episodes"]?.jsonPrimitive?.intOrNull,
            status = obj["status"]?.jsonPrimitive?.contentOrNull,
            genres = obj["genres"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }.orEmpty(),
            overview = obj["overview"]?.jsonPrimitive?.contentOrNull,
            poster = HtmlUtils.imgUrl(obj["poster_path"]?.jsonPrimitive?.contentOrNull, "w500"),
            backdrop = HtmlUtils.imgUrl(obj["backdrop_path"]?.jsonPrimitive?.contentOrNull, "original"),
            logo = HtmlUtils.imgUrl(logoPath, "original"),
            trailer = trailer,
            cast = cast,
            crew = crew,
            collection = collection,
            seasonList = seasonList,
            episodeList = episodeList,
            recommendations = recommendations,
            url = "${HtmlUtils.BASE_URL}/$type/$id",
            playUrl = "${HtmlUtils.BASE_URL}/$type/$id?play=1",
            watch = buildWatchPayload(type, id, season ?: 1, 1),
            sourceMethod = "tmdb"
        )
    }

    suspend fun episodes(id: Int, season: Int = 1): List<EpisodeItem> {
        liveConfig.ensureLiveConfig()
        val obj = tmdbClient.getJson("/tv/$id/season/$season")
        return obj["episodes"]?.jsonArray?.mapNotNull { el ->
            val e = el.jsonObject
            val epNum = e["episode_number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val sNum = e["season_number"]?.jsonPrimitive?.intOrNull ?: season
            EpisodeItem(
                season = sNum,
                episode = epNum,
                title = e["name"]?.jsonPrimitive?.contentOrNull ?: "Episode $epNum",
                overview = e["overview"]?.jsonPrimitive?.contentOrNull,
                airDate = e["air_date"]?.jsonPrimitive?.contentOrNull,
                runtimeMinutes = e["runtime"]?.jsonPrimitive?.intOrNull,
                rating = HtmlUtils.ratingOf(e["vote_average"]?.jsonPrimitive?.doubleOrNull),
                still = HtmlUtils.imgUrl(e["still_path"]?.jsonPrimitive?.contentOrNull, "w500"),
                playUrl = "${HtmlUtils.BASE_URL}/tv/$id?play=1&season=$sNum&episode=$epNum"
            )
        }.orEmpty()
    }

    suspend fun watch(input: String, fallbackType: String? = null, season: Int = 1, episode: Int = 1): WatchPayload {
        liveConfig.ensureLiveConfig()
        val (type, id) = HtmlUtils.parseIdInput(input, fallbackType)
        return buildWatchPayload(type, id, season, episode)
    }

    fun buildWatchPayload(type: String, id: Int, season: Int = 1, episode: Int = 1): WatchPayload {
        val safeSeason = season.coerceAtLeast(1)
        val safeEpisode = episode.coerceAtLeast(1)
        val servers = liveConfig.servers.mapIndexed { idx, def ->
            val embedUrl = if (type == "tv") {
                def.buildTvUrl(id, safeSeason, safeEpisode)
            } else {
                def.buildMovieUrl(id)
            }
            ServerLink(index = idx + 1, id = def.id, name = def.name, embedUrl = embedUrl)
        }
        val playUrl = if (type == "tv") {
            "${HtmlUtils.BASE_URL}/tv/$id?play=1&season=$safeSeason&episode=$safeEpisode"
        } else {
            "${HtmlUtils.BASE_URL}/movie/$id?play=1"
        }
        return WatchPayload(
            type = type,
            id = id,
            season = if (type == "tv") safeSeason else null,
            episode = if (type == "tv") safeEpisode else null,
            playUrl = playUrl,
            embedUrl = servers.firstOrNull()?.embedUrl,
            servers = servers
        )
    }

    suspend fun collections(limit: Int = Int.MAX_VALUE): List<CollectionItem> {
        val fromCollections = runCatching {
            JtgFlixHtmlParser.parseCollections(fetchSsrPage("/collections"), limit)
        }.getOrDefault(emptyList())
        return fromCollections.ifEmpty {
            JtgFlixHtmlParser.parseCollections(fetchSsrPage("/"), limit)
        }
    }

    suspend fun collection(input: String): CollectionItem {
        liveConfig.ensureLiveConfig()
        val slug = HtmlUtils.parseCollectionSlug(input)
        if (slug.all { it.isDigit() } && slug.isNotEmpty() && liveConfig.hasTmdbKey()) {
            val obj = tmdbClient.getJson("/collection/$slug")
            val id = obj["id"]?.jsonPrimitive?.intOrNull?.toString() ?: slug
            val parts = obj["parts"]?.jsonArray
                ?.mapNotNull { normalizeTmdbItem(it.jsonObject, "movie") }
                .orEmpty()
            return CollectionItem(
                id = id,
                slug = id,
                name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                filmCount = parts.size,
                overview = obj["overview"]?.jsonPrimitive?.contentOrNull,
                poster = HtmlUtils.imgUrl(obj["poster_path"]?.jsonPrimitive?.contentOrNull),
                backdrop = HtmlUtils.imgUrl(obj["backdrop_path"]?.jsonPrimitive?.contentOrNull, "original"),
                url = "${HtmlUtils.BASE_URL}/collection/$id",
                parts = parts
            )
        }
        return collections().firstOrNull { it.slug == slug || it.id == slug }
            ?: throw IllegalStateException("Collection tidak ditemukan: $slug")
    }

    private suspend fun loadSsrCatalog(): List<MediaItem> = coroutineScope {
        val paths = listOf("/", "/movie", "/tv", "/anime")
        val htmls = paths.map { path ->
            async { runCatching { fetchSsrPage(path) }.getOrNull() }
        }.awaitAll()

        val map = linkedMapOf<String, MediaItem>()
        htmls.filterNotNull().forEach { html ->
            JtgFlixHtmlParser.parseCards(html).forEach { item ->
                map["${item.type}:${item.id}"] = item
            }
        }
        map.values.toList()
    }

    private fun normalizeTmdbItem(obj: JsonObject, forcedType: String? = null): MediaItem? {
        val mediaType = forcedType
            ?: obj["media_type"]?.jsonPrimitive?.contentOrNull
            ?: if (obj.containsKey("title")) "movie" else "tv"
        if (mediaType != "movie" && mediaType != "tv") return null
        val id = obj["id"]?.jsonPrimitive?.intOrNull ?: return null
        val relDate = obj["release_date"]?.jsonPrimitive?.contentOrNull
            ?: obj["first_air_date"]?.jsonPrimitive?.contentOrNull

        return MediaItem(
            id = id,
            type = mediaType,
            title = obj["title"]?.jsonPrimitive?.contentOrNull ?: obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            originalTitle = obj["original_title"]?.jsonPrimitive?.contentOrNull
                ?: obj["original_name"]?.jsonPrimitive?.contentOrNull,
            year = HtmlUtils.yearOf(relDate),
            releaseDate = relDate,
            rating = HtmlUtils.ratingOf(obj["vote_average"]?.jsonPrimitive?.doubleOrNull),
            votes = obj["vote_count"]?.jsonPrimitive?.intOrNull,
            overview = obj["overview"]?.jsonPrimitive?.contentOrNull,
            genreIds = obj["genre_ids"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }.orEmpty(),
            poster = HtmlUtils.imgUrl(obj["poster_path"]?.jsonPrimitive?.contentOrNull, "w500"),
            backdrop = HtmlUtils.imgUrl(obj["backdrop_path"]?.jsonPrimitive?.contentOrNull, "w780"),
            url = "${HtmlUtils.BASE_URL}/$mediaType/$id",
            playUrl = "${HtmlUtils.BASE_URL}/$mediaType/$id?play=1"
        )
    }
}