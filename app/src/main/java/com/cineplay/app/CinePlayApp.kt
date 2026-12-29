package com.cineplay.app

import android.annotation.SuppressLint
import android.app.Application
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.config.LiveConfigManager
import com.cineplay.app.core.network.HttpClient
import com.cineplay.app.core.network.TmdbClient
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.core.storage.PrefsStore
import com.cineplay.app.data.repository.JtgFlixRepository

class CinePlayApp : Application() {
    lateinit var repository: JtgFlixRepository
        private set

    lateinit var authManager: AuthManager
        private set

    lateinit var userStore: FirestoreUserStore
        private set

    lateinit var prefsStore: PrefsStore
        private set

    override fun onCreate() {
        super.onCreate()
        prefsStore = PrefsStore(this)
        authManager = AuthManager(this, defaultWebClientId())
        userStore = FirestoreUserStore()

        val httpClient = HttpClient()
        val liveConfig = LiveConfigManager(httpClient)
        repository = JtgFlixRepository(httpClient, liveConfig, TmdbClient(httpClient, liveConfig))
    }

    // Resource ini dibuat plugin google-services, jadi tidak ada kalau google-services.json
    // belum dipasang. Dibaca by-name supaya build tetap lolos.
    @SuppressLint("DiscouragedApi")
    private fun defaultWebClientId(): String {
        val resId = resources.getIdentifier("default_web_client_id", "string", packageName)
        return if (resId != 0) getString(resId) else ""
    }
}