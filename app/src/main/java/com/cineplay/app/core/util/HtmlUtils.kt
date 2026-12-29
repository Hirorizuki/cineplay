package com.cineplay.app.core.util

import kotlin.math.round

object HtmlUtils {
    const val BASE_URL = "https://jtgflix.xyz"
    const val TMDB_BASE_URL = "https://api.themoviedb.org/3"
    const val TMDB_IMG_BASE = "https://image.tmdb.org/t/p"

    private val scriptRegex = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
    private val styleRegex = Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)
    private val svgRegex = Regex("<svg[\\s\\S]*?</svg>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")
    private val hexEntityRegex = Regex("&#x([0-9a-f]+);", RegexOption.IGNORE_CASE)
    private val decEntityRegex = Regex("&#(\\d+);")
    private val idPathRegex = Regex("/(movie|tv)/(\\d+)")
    private val collectionSlugRegex = Regex("/collection/([^/?#]+)")

    fun decode(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        var s = input
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#039;", "'", ignoreCase = true)
            .replace("&#39;", "'", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&nbsp;", " ", ignoreCase = true)

        s = hexEntityRegex.replace(s) { m ->
            runCatching { String(Character.toChars(m.groupValues[1].toInt(16))) }.getOrDefault(m.value)
        }
        s = decEntityRegex.replace(s) { m ->
            runCatching { String(Character.toChars(m.groupValues[1].toInt())) }.getOrDefault(m.value)
        }
        return s
    }

    fun textOf(html: String?): String {
        if (html.isNullOrEmpty()) return ""
        val stripped = html
            .replace(scriptRegex, " ")
            .replace(styleRegex, " ")
            .replace(svgRegex, " ")
            .replace(tagRegex, " ")
        return decode(stripped).replace(whitespaceRegex, " ").trim()
    }

    fun attr(tag: String, name: String): String {
        val re = Regex("""$name="([^"]*)"""", RegexOption.IGNORE_CASE)
        return decode(re.find(tag)?.groupValues?.getOrNull(1))
    }

    fun abs(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return when {
            url.startsWith("http://") || url.startsWith("https://") -> url
            url.startsWith("/") -> "$BASE_URL$url"
            else -> "$BASE_URL/$url"
        }
    }

    fun imgUrl(path: String?, size: String = "w500"): String? {
        if (path.isNullOrBlank()) return null
        return if (path.startsWith("http")) path else "$TMDB_IMG_BASE/$size$path"
    }

    fun yearOf(date: String?): Int? {
        if (date.isNullOrBlank() || date.length < 4) return null
        return date.take(4).toIntOrNull()
    }

    fun ratingOf(value: Double?): Double? {
        if (value == null || value <= 0.0) return null
        return round(value * 10.0) / 10.0
    }

    fun parseIdInput(input: String, fallbackType: String? = null): Pair<String, Int> {
        idPathRegex.find(input)?.let { m ->
            return m.groupValues[1] to m.groupValues[2].toInt()
        }
        if (input.all { it.isDigit() } && input.isNotEmpty() && !fallbackType.isNullOrBlank()) {
            val normalized = if (fallbackType == "series") "tv" else fallbackType
            if (normalized == "movie" || normalized == "tv") {
                return normalized to input.toInt()
            }
        }
        throw IllegalArgumentException("Detail/watch membutuhkan URL JtgFlix atau ID + type movie/tv.")
    }

    fun parseCollectionSlug(input: String): String {
        return collectionSlugRegex.find(input)?.groupValues?.getOrNull(1) ?: input
    }
}