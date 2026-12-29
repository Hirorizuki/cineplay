package com.cineplay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cineplay.app.ui.navigation.AppNavGraph
import com.cineplay.app.ui.theme.CinePlayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CinePlayApp
        setContent {
            CinePlayTheme {
                AppNavGraph(
                    repository = app.repository,
                    authManager = app.authManager,
                    userStore = app.userStore,
                    prefsStore = app.prefsStore
                )
            }
        }
    }
}