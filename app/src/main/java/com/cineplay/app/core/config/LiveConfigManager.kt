package com.cineplay.app.core.config

import com.cineplay.app.BuildConfig
import com.cineplay.app.core.network.HttpClient
import com.cineplay.app.core.util.HtmlUtils
import com.cineplay.app.data.model.DefaultServers
import com.cineplay.app.data.model.ServerDef
import com.cineplay.app.data.parser.JtgFlixHtmlParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LiveConfigManager(private val httpClient: HttpClient) {
    private val mutex = Mutex()
    private var initialized = false

    @Volatile
    var tmdbApiKey: String = BuildConfig.TMDB_API_KEY
        private set

    @Volatile
    var tmdbAccessToken: String = BuildConfig.TMDB_ACCESS_TOKEN
        private set

    @Volatile
    var servers: List<ServerDef> = DefaultServers.LIST
        private set

    fun hasTmdbKey(): Boolean = tmdbApiKey.isNotBlank() || tmdbAccessToken.isNotBlank()

    suspend fun ensureLiveConfig() {
        if (initialized) return
        mutex.withLock {
            if (initialized) return
            runCatching { refreshFromFrontend() }
            initialized = true
        }
    }

    suspend fun refreshFromFrontend(): Int {
        val html = httpClient.getText("${HtmlUtils.BASE_URL}/", timeoutMs = 15000, maxRetries = 2)
        val chunks = JtgFlixHtmlParser.extractChunkPaths(html)

        var bestServers: List<ServerDef> = emptyList()

        for (chunkPath in chunks) {
            val url = HtmlUtils.abs(chunkPath) ?: continue
            val js = runCatching {
                httpClient.getText(url, timeoutMs = 15000, maxRetries = 1)
            }.getOrNull() ?: continue

            if (bestServers.size < 8 && Regex("vidlink|vidfast|cinezo|multiembed", RegexOption.IGNORE_CASE).containsMatchIn(js)) {
                val parsed = JtgFlixHtmlParser.parseServerDefsFromJs(js)
                if (parsed.size > bestServers.size) bestServers = parsed
            }

            if (bestServers.size >= 8) break
        }

        if (bestServers.isNotEmpty()) {
            servers = bestServers
        }
        return servers.size
    }
}