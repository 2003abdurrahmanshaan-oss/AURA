package com.aura.player.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraArtwork
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraPillTabs
import com.aura.player.design.components.AuraTitleSubtitle
import com.aura.player.domain.model.Album
import com.aura.player.domain.model.Artist
import com.aura.player.domain.model.Song
import com.aura.player.domain.model.formatDuration
import com.aura.player.ui.common.AudioPermissionState
import com.aura.player.ui.common.SongMenuButton

@Composable
fun LibraryScreen(
    permission: AudioPermissionState,
    onRescan: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spacing = Aura.spacing
    val bottom = LocalBottomBarPadding.current + 24.dp

    Column(
        Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = spacing.screen), verticalAlignment = Alignment.CenterVertically) {
            Text("Library", style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            if (state.tab != LibraryTab.Songs) {
                AuraIconButton(
                    icon = if (state.viewMode == ViewMode.List) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                    contentDescription = if (state.viewMode == ViewMode.List) "Switch to grid" else "Switch to list",
                    onClick = viewModel::toggleViewMode,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SearchField(state.query, viewModel::setQuery, Modifier.padding(horizontal = spacing.screen))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = spacing.screen), verticalAlignment = Alignment.CenterVertically) {
            AuraPillTabs(LibraryTab.entries, state.tab, { it.label }, viewModel::setTab, Modifier.weight(1f))
            if (state.tab == LibraryTab.Songs) SortMenu(state.sort, viewModel::setSort)
        }
        Spacer(Modifier.height(10.dp))

        when {
            !permission.granted -> AuraEmptyState(
                icon = Icons.Rounded.Lock,
                title = "Audio access needed",
                message = "Allow access to audio files so AURA can build your library.",
                primaryAction = "Allow access" to permission.request,
                secondaryAction = "Open app settings" to permission.openAppSettings,
            )
            state.loaded && state.totalSongs == 0 -> AuraEmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = "No music found",
                message = "Add audio files to your device, then rescan.",
                primaryAction = "Rescan library" to onRescan,
            )
            state.loaded && state.query.isNotBlank() && state.songs.isEmpty() -> AuraEmptyState(
                icon = Icons.Rounded.Search,
                title = "No results",
                message = "Nothing in your library matches “${state.query.trim()}”.",
            )
            else -> LibraryContent(state, bottom, onPlay)
        }
    }
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    bottom: androidx.compose.ui.unit.Dp,
    onPlay: (List<Song>, Int) -> Unit,
) {
    val gutter = Aura.spacing.screen
    when (state.tab) {
        LibraryTab.Songs -> LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
            itemsIndexed(state.songs, key = { _, s -> s.id }) { i, s -> SongRow(s) { onPlay(state.songs, i) } }
        }
        LibraryTab.Albums ->
            if (state.viewMode == ViewMode.Grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(state.albums, key = { it.id }) { album ->
                        GridCell(album.artworkUri, album.title, "${album.artist} · ${album.songCount}", false) {
                            onPlay(state.songs.filter { it.albumId == album.id }, 0)
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
                    items(state.albums, key = { it.id }) { album ->
                        ListRow(
                            album.artworkUri, album.title, "${album.artist} · ${album.songCount} songs", false, null,
                            onClick = { onPlay(state.songs.filter { it.albumId == album.id }, 0) },
                        )
                    }
                }
            }
        LibraryTab.Artists ->
            if (state.viewMode == ViewMode.Grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(state.artists, key = { it.name }) { artist ->
                        GridCell(artist.artworkUri, artist.name, "${artist.songCount} songs", true) {
                            onPlay(state.songs.filter { it.artist == artist.name }, 0)
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
                    items(state.artists, key = { it.name }) { artist ->
                        ListRow(
                            artist.artworkUri, artist.name, "${artist.songCount} songs", true, null,
                            onClick = { onPlay(state.songs.filter { it.artist == artist.name }, 0) },
                        )
                    }
                }
            }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text("Search songs, albums, artists", color = AuraColors.TextSecondary) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = AuraColors.TextSecondary) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close, "Clear search", tint = AuraColors.TextSecondary,
                    modifier = Modifier.size(40.dp).padding(8.dp).clickable { onChange("") },
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AuraColors.Elevated,
            unfocusedContainerColor = AuraColors.Elevated,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            cursorColor = AuraColors.Accent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun SortMenu(current: SongSort, onSelect: (SongSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AuraIconButton(Icons.Rounded.Sort, "Sort songs", { open = true })
        DropdownMenu(open, { open = false }, containerColor = AuraColors.ElevatedHigh) {
            SongSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(option.label, color = if (option == current) AuraColors.Accent else AuraColors.TextPrimary)
                    },
                    onClick = { onSelect(option); open = false },
                )
            }
        }
    }
}

@Composable
private fun SongRow(song: Song, onClick: () -> Unit) =
    ListRow(song.artworkUri, song.title, "${song.artist} · ${song.album}", false, formatDuration(song.durationMs), onClick) { SongMenuButton(song) }

/** Tapping plays the song, album or artist. */
@Composable
private fun ListRow(
    artwork: String, title: String, subtitle: String, circular: Boolean, trailing: String?,
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        AuraArtwork(
            artwork, Modifier.size(54.dp),
            if (circular) CircleShape else MaterialTheme.shapes.small, title,
        )
        AuraTitleSubtitle(title, subtitle, Modifier.weight(1f).padding(horizontal = 14.dp))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun GridCell(artwork: String, title: String, subtitle: String, circular: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        AuraArtwork(
            artwork, Modifier.fillMaxWidth().aspectRatio(1f),
            if (circular) CircleShape else MaterialTheme.shapes.large, title,
        )
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
