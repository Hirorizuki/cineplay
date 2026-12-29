package com.cineplay.app.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cinePlayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cineplay_prefs"
)

class PrefsStore(private val context: Context) {

    private object Keys {
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val DEFAULT_SERVER_ID = stringPreferencesKey("default_server_id")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    private val separator = "\u001F"
    private val maxSearchHistory = 15

    val tmdbApiKeyFlow: Flow<String?> = context.cinePlayDataStore.data.map { prefs ->
        prefs[Keys.TMDB_API_KEY]?.takeIf { it.isNotBlank() }
    }

    val defaultServerIdFlow: Flow<String?> = context.cinePlayDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_SERVER_ID]?.takeIf { it.isNotBlank() }
    }

    val searchHistoryFlow: Flow<List<String>> = context.cinePlayDataStore.data.map { prefs ->
        val raw = prefs[Keys.SEARCH_HISTORY].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split(separator).filter { it.isNotBlank() }
    }

    suspend fun setTmdbApiKey(apiKey: String) {
        context.cinePlayDataStore.edit { prefs ->
            prefs[Keys.TMDB_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setDefaultServerId(serverId: String) {
        context.cinePlayDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SERVER_ID] = serverId.trim()
        }
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.cinePlayDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY].orEmpty()
                .split(separator)
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(maxSearchHistory)
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString(separator)
        }
    }

    suspend fun removeSearchQuery(query: String) {
        context.cinePlayDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY].orEmpty()
                .split(separator)
                .filter { it.isNotBlank() && !it.equals(query, ignoreCase = true) }
            prefs[Keys.SEARCH_HISTORY] = current.joinToString(separator)
        }
    }

    suspend fun clearSearchHistory() {
        context.cinePlayDataStore.edit { prefs ->
            prefs.remove(Keys.SEARCH_HISTORY)
        }
    }
}