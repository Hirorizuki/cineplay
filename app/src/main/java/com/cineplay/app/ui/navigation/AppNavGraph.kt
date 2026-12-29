package com.cineplay.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cineplay.app.core.auth.AuthManager
import com.cineplay.app.core.storage.FirestoreUserStore
import com.cineplay.app.core.storage.PrefsStore
import com.cineplay.app.data.repository.JtgFlixRepository
import com.cineplay.app.ui.components.BottomNavBar
import com.cineplay.app.player.Nobar
import com.cineplay.app.ui.screens.NobarScreen
import androidx.compose.runtime.LaunchedEffect
import com.cineplay.app.ui.screens.auth.LoginScreen
import com.cineplay.app.ui.screens.browse.BrowseScreen
import com.cineplay.app.ui.screens.detail.DetailScreen
import com.cineplay.app.ui.screens.home.HomeScreen
import com.cineplay.app.ui.screens.library.LibraryScreen
import com.cineplay.app.ui.screens.search.SearchScreen
import com.cineplay.app.ui.screens.watch.WatchScreen
import com.cineplay.app.ui.theme.BgPrimary

@Composable
fun AppNavGraph(
    repository: JtgFlixRepository,
    authManager: AuthManager,
    userStore: FirestoreUserStore,
    prefsStore: PrefsStore
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()

    // Nobar cuma berlaku selama di player yang dibuka dari tab Nobar.
    LaunchedEffect(currentRoute) {
        if (currentRoute.isNotEmpty() && currentRoute != Routes.WATCH) Nobar.leave()
    }

    val showBottomBar = currentRoute.startsWith(Routes.HOME) ||
        currentRoute == Routes.NOBAR ||
        currentRoute == Routes.PROFILE ||
        currentRoute.startsWith("browse") ||
        currentRoute.startsWith(Routes.SEARCH) ||
        currentRoute.startsWith(Routes.LIBRARY)

    Scaffold(
        containerColor = BgPrimary,
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    currentRoute = currentRoute,
                    onNavigate = { target ->
                        navController.navigate(target) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .background(BgPrimary)
                .padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    repository = repository,
                    onOpenDetail = { type, id ->
                        navController.navigate(Routes.detail(type, id))
                    },
                    onOpenWatch = { type, id ->
                        navController.navigate(Routes.watch(type, id))
                    },
                    onOpenProvider = { providerName ->
                        navController.navigate(
                            Routes.browse(type = "tv", provider = providerName)
                        )
                    }
                )
            }

            composable(Routes.PROFILE) {
                com.cineplay.app.ui.screens.ProfileScreen(
                    authManager = authManager,
                    userStore = userStore,
                    onOpenLogin = { navController.navigate("login") }
                )
            }

            composable(Routes.NOBAR) {
                NobarScreen(
                    repository = repository,
                    onOpenWatch = { type, id, season, episode ->
                        navController.navigate(Routes.watch(type, id, season, episode))
                    }
                )
            }

            composable(
                route = Routes.BROWSE,
                arguments = listOf(
                    navArgument("type") {
                        type = NavType.StringType
                        defaultValue = "movie"
                    },
                    navArgument("provider") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { entry ->
                val initialType = entry.arguments
                    ?.getString("type")
                    .orEmpty()
                    .ifBlank { "movie" }

                val initialProvider = entry.arguments
                    ?.getString("provider")
                    .orEmpty()
                    .ifBlank { null }

                BrowseScreen(
                    repository = repository,
                    initialType = initialType,
                    initialProvider = initialProvider,
                    onOpenDetail = { type, id ->
                        navController.navigate(Routes.detail(type, id))
                    }
                )
            }

            composable(Routes.SEARCH) {
                SearchScreen(
                    repository = repository,
                    onOpenDetail = { type, id ->
                        navController.navigate(Routes.detail(type, id))
                    }
                )
            }

            composable(Routes.LIBRARY) {
                LibraryScreen(
                    authManager = authManager,
                    userStore = userStore,
                    onOpenLogin = {
                        navController.navigate("login")
                    },
                    onOpenWatch = { type, id, season, episode ->
                        navController.navigate(Routes.watch(type, id, season, episode))
                    },
                    onOpenDetail = { type, id ->
                        navController.navigate(Routes.detail(type, id))
                    }
                )
            }

            composable("login") {
                LoginScreen(
                    authManager = authManager,
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(
                    navArgument("type") {
                        type = NavType.StringType
                    },
                    navArgument("id") {
                        type = NavType.IntType
                    }
                )
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val id = entry.arguments?.getInt("id") ?: 0

                DetailScreen(
                    repository = repository,
                    authManager = authManager,
                    userStore = userStore,
                    type = type,
                    id = id,
                    onBack = {
                        navController.popBackStack()
                    },
                    onOpenLogin = {
                        navController.navigate("login")
                    },
                    onOpenDetail = { t, i ->
                        navController.navigate(Routes.detail(t, i))
                    },
                    onOpenWatch = { t, i, s, e ->
                        navController.navigate(Routes.watch(t, i, s, e))
                    }
                )
            }

            composable(
                route = Routes.WATCH,
                arguments = listOf(
                    navArgument("type") {
                        type = NavType.StringType
                    },
                    navArgument("id") {
                        type = NavType.IntType
                    },
                    navArgument("season") {
                        type = NavType.IntType
                        defaultValue = 1
                    },
                    navArgument("episode") {
                        type = NavType.IntType
                        defaultValue = 1
                    }
                )
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val id = entry.arguments?.getInt("id") ?: 0
                val season = entry.arguments?.getInt("season") ?: 1
                val episode = entry.arguments?.getInt("episode") ?: 1

                WatchScreen(
                    repository = repository,
                    authManager = authManager,
                    userStore = userStore,
                    prefsStore = prefsStore,
                    type = type,
                    id = id,
                    initialSeason = season,
                    initialEpisode = episode,
                    onBack = {
                        navController.popBackStack()
                    },
                    onOpenDetail = { targetType, targetId ->
                        navController.navigate(Routes.detail(targetType, targetId))
                    }
                )
            }
        }
    }
}