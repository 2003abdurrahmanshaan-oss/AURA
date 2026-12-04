package com.aura.player.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AuraDestination(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Rounded.Home),
    Library("library", "Library", Icons.Rounded.LibraryMusic),
    Playlists("playlists", "Playlists", Icons.Rounded.QueueMusic),
    Equalizer("equalizer", "Equalizer", Icons.Rounded.GraphicEq),
    Settings("settings", "Settings", Icons.Rounded.Settings);

    companion object {
        fun fromRoute(route: String?): AuraDestination = when {
            route == null -> Home
            route.startsWith("detail") -> Playlists
            route.startsWith("settings") -> Settings
            else -> entries.firstOrNull { it.route == route } ?: Home
        }
    }
}
