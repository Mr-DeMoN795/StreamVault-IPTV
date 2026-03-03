package com.demon.streamvault.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : BottomNavItem("home", "Home", Icons.Rounded.Home)
    object Browse : BottomNavItem("browse", "Browse", Icons.Rounded.Explore)
    object Favorites : BottomNavItem("favorites", "Favorites", Icons.Rounded.Favorite)
    object Library : BottomNavItem("library", "Library", Icons.Rounded.LibraryBooks)
    object Settings : BottomNavItem("settings", "Settings", Icons.Rounded.Settings)
}


