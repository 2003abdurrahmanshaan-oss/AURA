package com.aura.player.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.domain.model.Song
import com.aura.player.ui.common.MediaRow
import com.aura.player.ui.common.SongMenuButton

@Composable
fun SearchScreen(
    onPlay: (List<Song>, Int) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val gutter = Aura.spacing.screen

    LaunchedEffect(Unit) {
        viewModel.setQuery(text)
        if (text.isEmpty()) runCatching { focus.requestFocus() }
    }

    Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)) {
        Text("Search", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = gutter))
        Spacer(Modifier.height(14.dp))
        TextField(
            value = text,
            onValueChange = { text = it; viewModel.setQuery(it) },
            singleLine = true,
            placeholder = { Text("Songs, albums, artists, playlists", color = AuraColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = AuraColors.TextSecondary) },
            trailingIcon = {
                if (text.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close, "Clear search", tint = AuraColors.TextSecondary,
                        modifier = Modifier.padding(8.dp).clickable { text = ""; viewModel.setQuery("") },
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.commit() }),
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = AuraColors.Elevated,
                unfocusedContainerColor = AuraColors.Elevated,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = AuraColors.Accent,
            ),
            modifier = Modifier.padding(horizontal = gutter).fillMaxWidth().focusRequester(focus),
        )
        Spacer(Modifier.height(8.dp))

        val bottom = LocalBottomBarPadding.current + 24.dp
        when {
            text.isBlank() -> RecentSearches(state.recent, bottom, { text = it; viewModel.setQuery(it) }, viewModel::clearHistory)
            !state.hasResults -> AuraEmptyState(
                Icons.Rounded.Search, "No results",
                "Nothing matches “${text.trim()}”. Genres and folders can't be searched yet.",
            )
            else -> LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
                if (state.songs.isNotEmpty()) {
                    item { Header("Songs") }
                    itemsIndexed(state.songs, key = { _, s -> "s${s.id}" }) { i, song ->
                        MediaRow(
                            song.artworkUri, song.title, "${song.artist} · ${song.album}",
                            onClick = { viewModel.commit(); onPlay(state.songs, i) },
                            trailing = { SongMenuButton(song) },
                        )
                    }
                }
                if (state.albums.isNotEmpty()) {
                    item { Header("Albums") }
                    items(state.albums, key = { "a${it.id}" }) { album ->
                        MediaRow(
                            album.artworkUri, album.title, "${album.artist} · ${album.songCount} songs",
                            onClick = { viewModel.commit(); onPlay(state.allSongs.filter { it.albumId == album.id }, 0) },
                        )
                    }
                }
                if (state.artists.isNotEmpty()) {
                    item { Header("Artists") }
                    items(state.artists, key = { "r${it.name}" }) { artist ->
                        MediaRow(
                            artist.artworkUri, artist.name, "${artist.songCount} songs", circular = true,
                            onClick = { viewModel.commit(); onPlay(state.allSongs.filter { it.artist == artist.name }, 0) },
                        )
                    }
                }
                if (state.playlists.isNotEmpty()) {
                    item { Header("Playlists") }
                    items(state.playlists, key = { "p${it.id}" }) { p ->
                        MediaRow(
                            null, p.name, "${p.tracks.size} songs",
                            onClick = { viewModel.commit(); onOpenPlaylist(p.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String) {
    Text(
        title.uppercase(), style = MaterialTheme.typography.labelSmall, color = AuraColors.Accent,
        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
    )
}

@Composable
private fun RecentSearches(
    recent: List<String>,
    bottom: androidx.compose.ui.unit.Dp,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) {
        AuraEmptyState(Icons.Rounded.Search, "Search your library", "Find songs, albums, artists and playlists instantly.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = Aura.spacing.screen, end = Aura.spacing.screen, bottom = bottom)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("RECENT SEARCHES", style = MaterialTheme.typography.labelSmall, color = AuraColors.Accent, modifier = Modifier.weight(1f))
                Text("Clear", style = MaterialTheme.typography.labelLarge, color = AuraColors.TextSecondary, modifier = Modifier.clickable(onClick = onClear))
            }
        }
        items(recent, key = { it }) { term ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(term) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Rounded.History, null, tint = AuraColors.TextSecondary)
                Text(term, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
