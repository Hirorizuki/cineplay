package com.cineplay.app.core.network

import com.cineplay.app.core.config.LiveConfigManager
import com.cineplay.app.core.util.HtmlUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder

class TmdbClient(
    private val httpClient: HttpClient,
    private val liveConfig: LiveConfigManager
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getJson(
        path: String,
        params: Map<String, String?> = emptyMap(),
        language: String = "en-US"
    ): JsonObject {
        val token = liveConfig.tmdbAccessToken
        val apiKey = liveConfig.tmdbApiKey
        require(token.isNotBlank() || apiKey.isNotBlank()) {
            "TMDB_API_KEY atau TMDB_ACCESS_TOKEN tidak tersedia."
        }

        val queryParts = mutableListOf("language=${enc(language)}")
        params.forEach { (k, v) ->
            if (!v.isNullOrBlank()) queryParts.add("${enc(k)}=${enc(v)}")
        }
        if (token.isBlank() && apiKey.isNotBlank()) {
            queryParts.add("api_key=${enc(apiKey)}")
        }

        val url = "${HtmlUtils.TMDB_BASE_URL}$path?${queryParts.joinToString("&")}"
        val headers = if (token.isNotBlank()) mapOf("Authorization" to "Bearer $token") else emptyMap()
        val text = httpClient.getText(url, headers = headers, language = language)
        return json.parseToJsonElement(text).jsonObject
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}