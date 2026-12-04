package com.aura.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraArtwork
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraSectionHeader
import com.aura.player.domain.model.Album
import com.aura.player.domain.model.Artist
import com.aura.player.domain.model.Song
import com.aura.player.ui.common.AudioPermissionState
import java.time.LocalTime

@Composable
fun HomeScreen(
    permission: AudioPermissionState,
    onRescan: () -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spacing = Aura.spacing
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
            bottom = LocalBottomBarPadding.current + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.screen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(greeting, style = MaterialTheme.typography.displaySmall)
                    Text(
                        text = if (state.loaded && permission.granted) "${state.songCount} songs in your library" else "Feel every frequency",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraColors.TextSecondary,
                    )
                }
                AuraIconButton(Icons.Rounded.Search, "Search library", onSearch)
                Spacer(Modifier.width(10.dp))
                AuraIconButton(Icons.Rounded.Settings, "Settings", onOpenSettings)
            }
        }

        when {
            !permission.granted -> item {
                AuraEmptyState(
                    icon = Icons.Rounded.Lock,
                    title = "Let AURA find your music",
                    message = "AURA needs access to audio files on this device to build your library. Nothing leaves your phone.",
                    primaryAction = "Allow access" to permission.request,
                    secondaryAction = "Open app settings" to permission.openAppSettings,
                )
            }
            state.loaded && state.songCount == 0 -> item {
                AuraEmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "No music found",
                    message = "Add audio files to your device, then rescan to see them here.",
                    primaryAction = "Rescan library" to onRescan,
                )
            }
            else -> {
                state.featured?.let { album -> item(key = "featured") { FeaturedCard(album) } }
                item(key = "quick") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = spacing.screen),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickTile(Icons.Rounded.Favorite, "Favorites", Modifier.weight(1f)) { onOpenDetail("fav") }
                        QuickTile(Icons.Rounded.History, "Recently played", Modifier.weight(1f)) { onOpenDetail("recent") }
                    }
                }
                if (state.recentlyPlayed.isNotEmpty()) item(key = "played") {
                    Section("Recently played") {
                        itemsIndexed(state.recentlyPlayed, key = { _, s -> "p${s.id}" }) { i, s ->
                            SongCard(s) { onPlay(state.recentlyPlayed, i) }
                        }
                    }
                }
                if (state.mostPlayed.isNotEmpty()) item(key = "top") {
                    Section("Most played") {
                        itemsIndexed(state.mostPlayed, key = { _, s -> "m${s.id}" }) { i, s ->
                            SongCard(s) { onPlay(state.mostPlayed, i) }
                        }
                    }
                }
                if (state.recentlyAdded.isNotEmpty()) item(key = "recent") {
                    Section("Recently added") {
                        itemsIndexed(state.recentlyAdded, key = { _, s -> "r${s.id}" }) { i, s ->
                            SongCard(s) { onPlay(state.recentlyAdded, i) }
                        }
                    }
                }
                if (state.albums.isNotEmpty()) item(key = "albums") {
                    Section("Albums") {
                        items(state.albums, key = { it.id }) { a ->
                            AlbumCard(a) { onPlay(state.songs.filter { it.albumId == a.id }, 0) }
                        }
                    }
                }
                if (state.artists.isNotEmpty()) item(key = "artists") {
                    Section(if (state.artistsFromHistory) "Top artists" else "Artists") {
                        items(state.artists, key = { it.name }) { a ->
                            ArtistCard(a) { onPlay(state.songs.filter { it.artist == a.name }, 0) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AuraSectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = Aura.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
private fun FeaturedCard(album: Album) {
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        Modifier
            .padding(horizontal = Aura.spacing.screen)
            .fillMaxWidth()
            .aspectRatio(1.3f)
            .clip(shape),
    ) {
        AuraArtwork(album.artworkUri, Modifier.fillMaxSize(), RectangleShape, album.title)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.4f to Color.Transparent, 1f to AuraColors.Scrim),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
            Text("FEATURED · RECENTLY ADDED", style = MaterialTheme.typography.labelSmall, color = AuraColors.Accent)
            Spacer(Modifier.height(6.dp))
            Text(album.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${album.artist} · ${album.songCount} ${if (album.songCount == 1) "song" else "songs"}",
                style = MaterialTheme.typography.bodyMedium,
                color = AuraColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) =
    ArtworkCard(song.artworkUri, song.title, song.artist, circular = false, onClick = onClick)

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit) =
    ArtworkCard(album.artworkUri, album.title, album.artist, circular = false, onClick = onClick)

@Composable
private fun ArtistCard(artist: Artist, onClick: () -> Unit) =
    ArtworkCard(
        artist.artworkUri, artist.name,
        "${artist.songCount} ${if (artist.songCount == 1) "song" else "songs"}", circular = true, onClick = onClick,
    )

/** Tapping a card plays it (song, whole album or all songs by the artist). */
@Composable
private fun ArtworkCard(
    artwork: String, title: String, subtitle: String, circular: Boolean, onClick: (() -> Unit)? = null,
) {
    Column(Modifier.width(148.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        AuraArtwork(
            model = artwork,
            modifier = Modifier.size(148.dp),
            shape = if (circular) CircleShape else MaterialTheme.shapes.large,
            contentDescription = title,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start, modifier = Modifier.fillMaxWidth(),
        )
        Text(
            subtitle, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QuickTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(AuraColors.Elevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(icon, null, tint = AuraColors.Accent)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
