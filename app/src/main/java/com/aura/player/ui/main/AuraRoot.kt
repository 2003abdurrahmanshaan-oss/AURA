package com.aura.player.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aura.player.data.settings.LocalAppSettings
import com.aura.player.design.AuraPalettes
import com.aura.player.design.AuraThemeScope
import com.aura.player.design.LocalAuraPalette
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.ui.common.rememberArtworkAccent
import com.aura.player.ui.settings.LibraryToolsScreen
import com.aura.player.ui.settings.StatsScreen
import com.aura.player.design.components.AuraBackground
import com.aura.player.domain.model.Song
import com.aura.player.navigation.AuraDestination
import com.aura.player.ui.common.LocalSongActions
import com.aura.player.ui.common.SongActions
import com.aura.player.ui.common.rememberAudioPermission
import com.aura.player.ui.equalizer.EqualizerScreen
import com.aura.player.ui.home.HomeScreen
import com.aura.player.ui.library.LibraryScreen
import com.aura.player.ui.playlists.PlaylistDetailScreen
import com.aura.player.ui.playlists.PlaylistsScreen
import com.aura.player.ui.search.SearchScreen
import com.aura.player.ui.settings.SettingsScreen

private const val ROUTE_SEARCH = "search"
private const val ROUTE_DETAIL = "detail/{key}"
private const val ROUTE_STATS = "settings/stats"
private const val ROUTE_LIBRARY_TOOLS = "settings/library"

@Composable
fun AuraRoot(vm: AppViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = AuraDestination.fromRoute(backStack?.destination?.route)
    val playback by vm.playback.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val permission = rememberAudioPermission(onGranted = vm::rescan)
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }

    // Android 13+: the playback notification needs this permission. Playback works either way.
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val playSongs: (List<Song>, Int) -> Unit = { songs, index ->
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.controller.playQueue(songs, index)
    }

    val songActions = remember(favoriteIds, playlists) {
        SongActions(
            favoriteIds = favoriteIds,
            playlists = playlists,
            onPlayNext = { vm.controller.playNext(it) },
            onAddToQueue = { vm.controller.addToQueue(it) },
            onToggleFavorite = { vm.toggleFavorite(it) },
            onAddToPlaylist = { id, songs -> vm.addToPlaylist(id, songs) },
            onCreatePlaylist = { name, songs -> vm.createPlaylist(name, songs) },
        )
    }

    val settings = LocalAppSettings.current
    val basePalette = LocalAuraPalette.current
    val artAccent = rememberArtworkAccent(playback.current?.artworkUri, settings.dynamicColors)
    // The full-screen player is always dark and can follow the artwork colour.
    val playerPalette = remember(basePalette, artAccent) {
        val dark = if (basePalette.isLight) AuraPalettes.AmoledBlack else basePalette
        artAccent?.let { AuraPalettes.withAccent(dark, it) } ?: dark
    }
    val enterSpec = tween<Float>(if (settings.animations) 220 else 0)
    val exitSpec = tween<Float>(if (settings.animations) 120 else 0)

    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    val playerVisible = showPlayer && playback.current != null
    val queueVisible = showQueue && playerVisible
    val lyricsVisible = showLyrics && playerVisible
    BackHandler(enabled = playerVisible) { showPlayer = false; showQueue = false; showLyrics = false }
    BackHandler(enabled = queueVisible) { showQueue = false }
    BackHandler(enabled = lyricsVisible) { showLyrics = false }

    AuraBackground {
        CompositionLocalProvider(
            LocalBottomBarPadding provides barHeight,
            LocalSongActions provides songActions,
        ) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = nav,
                    startDestination = AuraDestination.Home.route,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { fadeIn(enterSpec) },
                    exitTransition = { fadeOut(exitSpec) },
                    popEnterTransition = { fadeIn(enterSpec) },
                    popExitTransition = { fadeOut(exitSpec) },
                ) {
                    composable(AuraDestination.Home.route) {
                        HomeScreen(
                            permission = permission,
                            onRescan = vm::rescan,
                            onSearch = { nav.navigate(ROUTE_SEARCH) { launchSingleTop = true } },
                            onOpenSettings = { nav.navigateTopLevel(AuraDestination.Settings) },
                            onOpenDetail = { key -> nav.navigate("detail/$key") },
                            onPlay = playSongs,
                        )
                    }
                    composable(AuraDestination.Library.route) {
                        LibraryScreen(permission = permission, onRescan = vm::rescan, onPlay = playSongs)
                    }
                    composable(AuraDestination.Playlists.route) {
                        PlaylistsScreen(onOpen = { key -> nav.navigate("detail/$key") })
                    }
                    composable(
                        ROUTE_DETAIL,
                        arguments = listOf(navArgument("key") { type = NavType.StringType }),
                    ) {
                        PlaylistDetailScreen(onBack = { nav.popBackStack() }, onPlay = playSongs)
                    }
                    composable(ROUTE_SEARCH) {
                        SearchScreen(
                            onPlay = playSongs,
                            onOpenPlaylist = { id -> nav.navigate("detail/p-$id") },
                        )
                    }
                    composable(AuraDestination.Equalizer.route) {
                        EqualizerScreen()
                    }
                    composable(AuraDestination.Settings.route) {
                        SettingsScreen(
                            permission = permission,
                            onRescan = vm::rescan,
                            onOpenStats = { nav.navigate(ROUTE_STATS) { launchSingleTop = true } },
                            onOpenLibraryTools = { nav.navigate(ROUTE_LIBRARY_TOOLS) { launchSingleTop = true } },
                        )
                    }
                    composable(ROUTE_STATS) { StatsScreen(onBack = { nav.popBackStack() }) }
                    composable(ROUTE_LIBRARY_TOOLS) { LibraryToolsScreen(onBack = { nav.popBackStack() }) }
                }

                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                        .navigationBarsPadding(),
                ) {
                    MiniPlayer(
                        state = playback,
                        onTogglePlay = vm.controller::togglePlay,
                        onNext = vm.controller::next,
                        onOpen = { showPlayer = true },
                        showProgress = settings.miniProgress,
                        showNext = settings.miniNext,
                    )
                    AuraNavBar(current = current, onSelect = { nav.navigateTopLevel(it) })
                }

                AnimatedVisibility(
                    visible = playerVisible,
                    enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200)),
                ) {
                    AuraThemeScope(playerPalette) {
                    NowPlayingScreen(
                        state = playback,
                        controller = vm.controller,
                        spectrum = vm.spectrum,
                        isFavorite = playback.current?.mediaId?.toLongOrNull() in favoriteIds,
                        onToggleFavorite = { playback.current?.mediaId?.toLongOrNull()?.let { vm.toggleFavorite(it) } },
                        onOpenQueue = { showQueue = true },
                        onOpenLyrics = { showLyrics = true },
                        onOpenEqualizer = {
                            showPlayer = false
                            showQueue = false
                            showLyrics = false
                            nav.navigateTopLevel(AuraDestination.Equalizer)
                        },
                        onClose = { showPlayer = false; showQueue = false; showLyrics = false },
                        onUpdateSettings = vm::updateSettings,
                    )
                    }
                }

                AnimatedVisibility(
                    visible = lyricsVisible,
                    enter = slideInVertically(tween(300)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160)),
                ) {
                    AuraThemeScope(playerPalette) {
                        LyricsScreen(state = playback, controller = vm.controller, onClose = { showLyrics = false })
                    }
                }

                AnimatedVisibility(
                    visible = queueVisible,
                    enter = slideInVertically(tween(300)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160)),
                ) {
                    AuraThemeScope(playerPalette) {
                        QueueScreen(
                            state = playback,
                            controller = vm.controller,
                            onClose = { showQueue = false },
                            onSaveAsPlaylist = { name, ids -> vm.createPlaylist(name, ids) },
                        )
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(dest: AuraDestination) {
    navigate(dest.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
