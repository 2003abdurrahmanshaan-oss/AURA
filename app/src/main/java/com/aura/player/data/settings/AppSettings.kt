package com.aura.player.data.settings

import androidx.compose.runtime.staticCompositionLocalOf

enum class ThemeChoice(val label: String) {
    AmoledBlack("AMOLED Black"), Midnight("Midnight"), Charcoal("Charcoal"), Lavender("Lavender"),
    OceanBlue("Ocean Blue"), Sunset("Sunset"), Light("Light"), Custom("Custom"),
}
enum class FontChoice(val label: String) { Sans("Sans"), Serif("Serif"), Mono("Mono") }
enum class ArtShape(val label: String) { Rounded("Rounded"), Square("Square"), Circle("Circle") }
enum class NowPlayingLayout(val label: String) { Classic("Classic"), Cover("Cover") }
enum class DoubleTapAction(val label: String) { Favorite("Favorite"), PlayPause("Play / pause"), None("Nothing") }

/** Every user preference. Persisted as one JSON document in DataStore (also used by backup/restore). */
data class AppSettings(
    // Appearance
    val theme: ThemeChoice = ThemeChoice.AmoledBlack,
    val customHue: Float = 260f,
    /** ARGB override of the theme accent; null = the theme's own accent. */
    val accentArgb: Int? = null,
    val dynamicColors: Boolean = false,
    val font: FontChoice = FontChoice.Sans,
    val artShape: ArtShape = ArtShape.Rounded,
    val blurBackground: Boolean = true,
    val animations: Boolean = true,
    // Library
    val libraryTab: String = "Songs",
    val libraryGrid: Boolean = false,
    val excludedFolders: Set<String> = emptySet(),
    val hiddenSongs: Set<Long> = emptySet(),
    // Player
    val layout: NowPlayingLayout = NowPlayingLayout.Classic,
    val doubleTap: DoubleTapAction = DoubleTapAction.Favorite,
    val swipeTracks: Boolean = true,
    val swipeDownMinimize: Boolean = true,
    val miniProgress: Boolean = true,
    val miniNext: Boolean = true,
    val visualizerOn: Boolean = false,
    val visualizerStyle: Int = 0,
    // Playback
    val trackFadeSec: Int = 0,
    val sleepFadeSec: Int = 15,
)

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }
