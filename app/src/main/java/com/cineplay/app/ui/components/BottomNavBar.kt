package com.cineplay.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.cineplay.app.ui.navigation.Routes
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgSurface
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary

private data class NavTab(
    val label: String,
    val route: String,
    val matchPrefix: String,
    val icon: ImageVector
)

private val tabs = listOf(
    NavTab("Home", Routes.HOME, Routes.HOME, Icons.Outlined.Home),
    NavTab("Browse", Routes.browse(), "browse", Icons.Outlined.Explore),
    NavTab("Nobar", Routes.NOBAR, Routes.NOBAR, Icons.Outlined.Groups),
    NavTab("Search", Routes.SEARCH, Routes.SEARCH, Icons.Outlined.Search),
    NavTab("Library", Routes.LIBRARY, Routes.LIBRARY, Icons.Outlined.Bookmarks),
    NavTab("Profile", Routes.PROFILE, Routes.PROFILE, Icons.Outlined.Person)
)

@Composable
fun BottomNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    NavigationBar(containerColor = BgSurface) {
        tabs.forEach { tab ->
            val selected = currentRoute.startsWith(tab.matchPrefix)
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(tab.route) },
                icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                label = { Text(text = tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AccentRed,
                    selectedTextColor = TextPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                    indicatorColor = AccentRed.copy(alpha = 0.16f)
                )
            )
        }
    }
}