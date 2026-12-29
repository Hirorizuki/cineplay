package com.cineplay.app.data.parser

import com.cineplay.app.core.util.HtmlUtils
import com.cineplay.app.data.model.CatalogConstants
import com.cineplay.app.data.model.CollectionItem
import com.cineplay.app.data.model.HomeSection
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.data.model.ProviderItem
import com.cineplay.app.data.model.ServerDef
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object JtgFlixHtmlParser {
    private val json = Json { ignoreUnknownKeys = true }

    private val anchorCardRegex = Regex(
        """<a\b[^>]*href="(/(movie|tv)/(\d+)(?:\?[^"]*)?)"[^>]*>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val imgTagRegex = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val imgSrcRegex = Regex("""<img\b[^>]*src="([^"]+)"[^>]*>""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""\b(19|20)\d{2}\b""")
    private val ratingRegex = Regex("""\b(?:10(?:\.0)?|[0-9]\.\d)\b(?=\s*$|\s)""")
    private val h2SplitRegex = Regex("""<h2\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val providerAnchorRegex = Regex(
        """<a\b[^>]*href="([^"]*[?&]provider=(\d+)[^"]*)"[^>]*>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val collectionAnchorRegex = Regex(
        """<a\b[^>]*href="(/collection/([^"?#]+))"[^>]*>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val filmCountRegex = Regex("""(\d+)\s+films?""", RegexOption.IGNORE_CASE)
    private val h1Regex = Regex("""<h1\b[^>]*>([\s\S]*?)</h1>""", RegexOption.IGNORE_CASE)
    private val playHrefRegex = Regex("""href="(/(movie|tv)/(\d+)\?play=1)"""", RegexOption.IGNORE_CASE)
    private val detailHrefRegex = Regex("""href="(/(movie|tv)/(\d+))"""", RegexOption.IGNORE_CASE)
    private val pTagRegex = Regex("""<p\b[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val chunkPathRegex = Regex("""/_next/static/chunks/[a-zA-Z0-9._-]+\.js""")
    private val serverDefRegex = Regex(
        """\{\s*id\s*:\s*"([a-z0-9_-]+)"\s*,\s*name\s*:\s*"([^"]+)"\s*,\s*build\s*:\s*r\(\s*(?:e\s*)?=>\s*`([^`]+)`\s*,\s*(?:\([^)]*\)\s*)?=>\s*`([^`]+)`\s*\)\s*\}""",
        RegexOption.IGNORE_CASE
    )

    fun extractChunkPaths(html: String): List<String> =
        chunkPathRegex.findAll(html).map { it.value }.distinct().toList()

    fun parseServerDefsFromJs(js: String): List<ServerDef> {
        val defs = mutableListOf<ServerDef>()
        val seen = mutableSetOf<String>()

        for (m in serverDefRegex.findAll(js)) {
            val id = m.groupValues[1]
            if (!seen.add(id)) continue

            val rawName = m.groupValues[2]
            val name = rawName
                .replace(Regex("""^Server\s+\d+\s*\("""), "")
                .replace(Regex("""\)$"""), "")
                .trim()
                .ifEmpty { rawName }

            val movieTpl = m.groupValues[3]
                .replace("\${e}", "{id}")
                .replace(Regex("""\$\{[^}]+\}"""), "{id}")
            val tvTpl = m.groupValues[4]
                .replace("\${e}", "{id}")
                .replace("\${t}", "{s}")
                .replace("\${r}", "{e}")

            if (!movieTpl.startsWith("http")) continue
            defs.add(ServerDef(id = id, name = name, movieTpl = movieTpl, tvTpl = tvTpl))
        }
        return defs
    }

    fun parseCards(html: String, limit: Int = Int.MAX_VALUE): List<MediaItem> {
        val cards = mutableListOf<MediaItem>()
        val seen = mutableSetOf<String>()

        for (match in anchorCardRegex.findAll(html)) {
            val href = match.groupValues[1]
            val type = match.groupValues[2]
            val id = match.groupValues[3].toIntOrNull() ?: continue
            val inner = match.groupValues[4]
            val key = "$type:$id"
            if (!seen.add(key)) continue

            val imgTag = imgTagRegex.find(inner)?.value.orEmpty()
            val image = HtmlUtils.attr(imgTag, "src").ifEmpty { HtmlUtils.attr(imgTag, "data-src") }.ifEmpty { null }
            val alt = HtmlUtils.attr(imgTag, "alt")
            val text = HtmlUtils.textOf(inner)
            val year = yearRegex.find(text)?.value?.toIntOrNull()
            val rating = HtmlUtils.ratingOf(ratingRegex.find(text)?.value?.toDoubleOrNull())
            val title = (alt.ifEmpty { text.replace(Regex("""\b(19|20)\d{2}\b.*$"""), "").trim() })
                .replace(Regex("""\s+"""), " ")
                .trim()

            if ((title.isEmpty() && image == null) || title.equals("play", ignoreCase = true)) {
                seen.remove(key)
                continue
            }

            cards.add(
                MediaItem(
                    id = id,
                    type = type,
                    title = title,
                    year = year,
                    rating = rating,
                    poster = image,
                    backdrop = image,
                    url = HtmlUtils.abs(href.substringBefore("?")),
                    playUrl = "${HtmlUtils.BASE_URL}/$type/$id?play=1"
                )
            )
            if (cards.size >= limit) break
        }
        return cards
    }

    fun parseSections(html: String, limit: Int = 20, rowLimit: Int = Int.MAX_VALUE): List<HomeSection> {
        val parts = html.split(h2SplitRegex).drop(1)
        val rows = mutableListOf<HomeSection>()

        for (part in parts) {
            val endH2 = part.indexOf("</h2>", ignoreCase = true)
            if (endH2 < 0) continue
            val title = HtmlUtils.textOf(part.substring(0, endH2))
            val items = parseCards(part, limit)
            if (title.isNotEmpty() && items.isNotEmpty()) {
                rows.add(HomeSection(title = title, items = items))
            }
            if (rows.size >= rowLimit) break
        }
        return rows.distinctBy { it.title }
    }

    fun parseProviders(html: String): List<ProviderItem> {
        val providers = mutableListOf<ProviderItem>()
        val seen = mutableSetOf<Int>()

        for (match in providerAnchorRegex.findAll(html)) {
            val id = match.groupValues[2].toIntOrNull() ?: continue
            if (!seen.add(id)) continue
            val inner = match.groupValues[3]
            val imgTag = imgTagRegex.find(inner)?.value.orEmpty()
            val known = CatalogConstants.PROVIDERS.firstOrNull { it.id == id }
            providers.add(
                ProviderItem(
                    id = id,
                    name = known?.name ?: HtmlUtils.attr(imgTag, "alt").ifEmpty { HtmlUtils.textOf(inner) },
                    logo = HtmlUtils.attr(imgTag, "src").ifEmpty { null },
                    url = HtmlUtils.abs(HtmlUtils.decode(match.groupValues[1]))
                        ?: "${HtmlUtils.BASE_URL}/tv?provider=$id"
                )
            )
        }
        return providers.ifEmpty { CatalogConstants.PROVIDERS }
    }

    fun parseCollections(html: String, limit: Int = Int.MAX_VALUE): List<CollectionItem> {
        val collections = mutableListOf<CollectionItem>()
        val seen = mutableSetOf<String>()

        for (match in collectionAnchorRegex.findAll(html)) {
            val path = match.groupValues[1]
            val slug = runCatching { java.net.URLDecoder.decode(match.groupValues[2], "UTF-8") }
                .getOrDefault(match.groupValues[2])
            if (!seen.add(slug)) continue

            val inner = match.groupValues[3]
            val imgTag = imgTagRegex.find(inner)?.value.orEmpty()
            val text = HtmlUtils.textOf(inner)
            val filmCount = filmCountRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val name = HtmlUtils.attr(imgTag, "alt")
                .ifEmpty { text.replace(Regex("""\d+\s+films?.*$""", RegexOption.IGNORE_CASE), "").trim() }

            collections.add(
                CollectionItem(
                    id = slug,
                    slug = slug,
                    name = name,
                    filmCount = filmCount,
                    backdrop = HtmlUtils.attr(imgTag, "src").ifEmpty { null },
                    url = HtmlUtils.abs(path)
                )
            )
            if (collections.size >= limit) break
        }
        return collections
    }

    fun parseHeroes(html: String, limit: Int = Int.MAX_VALUE): List<MediaItem> {
        val decoded = HtmlUtils.decode(html)
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
        val marker = "\"allHeroCandidates\":"
        val start = decoded.indexOf(marker)
        if (start < 0) return emptyList()
        val arrayStart = decoded.indexOf('[', start + marker.length)
        if (arrayStart < 0) return emptyList()

        var depth = 0
        var inString = false
        var escaped = false
        var arrayEnd = -1

        for (i in arrayStart until decoded.length) {
            val ch = decoded[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) {
                        arrayEnd = i
                        break
                    }
                }
            }
        }
        if (arrayEnd < 0) return emptyList()

        return runCatching {
            val arr = json.parseToJsonElement(decoded.substring(arrayStart, arrayEnd + 1)).jsonArray
            arr.take(limit).mapNotNull { el ->
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = obj["title"]?.jsonPrimitive?.contentOrNull
                    ?: obj["name"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val relDate = obj["release_date"]?.jsonPrimitive?.contentOrNull
                    ?: obj["first_air_date"]?.jsonPrimitive?.contentOrNull
                MediaItem(
                    id = id,
                    type = type,
                    title = title,
                    year = HtmlUtils.yearOf(relDate),
                    releaseDate = relDate,
                    rating = HtmlUtils.ratingOf(obj["vote_average"]?.jsonPrimitive?.doubleOrNull),
                    overview = obj["overview"]?.jsonPrimitive?.contentOrNull,
                    genreIds = obj["genre_ids"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull } ?: emptyList(),
                    poster = HtmlUtils.imgUrl(obj["poster_path"]?.jsonPrimitive?.contentOrNull, "w500"),
                    backdrop = HtmlUtils.imgUrl(obj["backdrop_path"]?.jsonPrimitive?.contentOrNull, "w1280"),
                    url = "${HtmlUtils.BASE_URL}/$type/$id",
                    playUrl = "${HtmlUtils.BASE_URL}/$type/$id?play=1"
                )
            }
        }.getOrDefault(emptyList())
    }

    fun parseHero(html: String): MediaItem? {
        val h1 = h1Regex.find(html) ?: return null
        val startIdx = (h1.range.first - 5000).coerceAtLeast(0)
        val endIdx = (h1.range.first + 12000).coerceAtMost(html.length)
        val around = html.substring(startIdx, endIdx)

        val playMatch = playHrefRegex.find(around)
        val detailMatch = detailHrefRegex.find(around)
        val type = playMatch?.groupValues?.getOrNull(2) ?: detailMatch?.groupValues?.getOrNull(2) ?: return null
        val id = (playMatch?.groupValues?.getOrNull(3) ?: detailMatch?.groupValues?.getOrNull(3))?.toIntOrNull()
            ?: return null

        val images = imgSrcRegex.findAll(around).map { HtmlUtils.decode(it.groupValues[1]) }.toList()
        val text = HtmlUtils.textOf(around)

        return MediaItem(
            id = id,
            type = type,
            title = HtmlUtils.textOf(h1.groupValues[1]),
            year = yearRegex.find(text)?.value?.toIntOrNull(),
            rating = HtmlUtils.ratingOf(ratingRegex.find(text)?.value?.toDoubleOrNull()),
            overview = HtmlUtils.textOf(pTagRegex.find(around)?.groupValues?.getOrNull(1)).ifEmpty { null },
            backdrop = images.firstOrNull { it.contains("image.tmdb.org") },
            logo = images.firstOrNull { it.contains("image.tmdb.org") && it.contains("/original/") },
            url = "${HtmlUtils.BASE_URL}/$type/$id",
            playUrl = "${HtmlUtils.BASE_URL}/$type/$id?play=1"
        )
    }
}