package com.cineplay.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

class HttpClient {
    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/127.0.0.0 Safari/537.36"
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun getText(
        url: String,
        headers: Map<String, String> = emptyMap(),
        language: String = "en-US,en;q=0.9",
        timeoutMs: Long? = null,
        maxRetries: Int = 3
    ): String = withContext(Dispatchers.IO) {
        val client = if (timeoutMs != null) {
            okHttp.newBuilder()
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build()
        } else {
            okHttp
        }

        var lastError: Throwable? = null
        repeat(maxRetries) { attempt ->
            try {
                val requestBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", language)

                headers.forEach { (k, v) -> requestBuilder.header(k, v) }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val host = runCatching { URI(url).host ?: url }.getOrDefault(url)
                        throw IOException("HTTP ${response.code} dari $host")
                    }
                    return@withContext body
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxRetries - 1) {
                    delay(700L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException("Request gagal ke $url")
    }
}