package com.aura.player.ui.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.aura.player.ui.common.rememberDragReorder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraPrimaryButton
import com.aura.player.design.components.AuraSecondaryButton
import com.aura.player.domain.model.Song
import com.aura.player.ui.common.ConfirmDialog
import com.aura.player.ui.common.MediaRow
import com.aura.player.ui.common.SongMenuButton
import com.aura.player.ui.common.TextInputDialog
import androidx.compose.material.icons.rounded.QueueMusic

@Composable
fun PlaylistDetailScreen(
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val gutter = Aura.spacing.screen
    val songs = state.items.map { it.song }
    val listState = rememberLazyListState()
    // Local copy so rows move live while dragging; saved to the database once on drop.
    var order by remember(state.items) { mutableStateOf(state.items) }
    val reorder = rememberDragReorder(
        listState = listState,
        onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
        onDrop = { _, end -> order.getOrNull(end)?.trackId?.let { viewModel.moveTo(it, end) } },
    )

    // The playlist was deleted (here or elsewhere): leave the screen.
    LaunchedEffect(state.loaded, state.exists) { if (state.loaded && !state.exists) onBack() }

    Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(state.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${songs.size} songs", style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
            }
            if (state.editable) {
                Box {
                    AuraIconButton(Icons.Rounded.MoreVert, "Playlist options", { menuOpen = true })
                    DropdownMenu(menuOpen, { menuOpen = false }, containerColor = AuraColors.ElevatedHigh) {
                        DropdownMenuItem({ Text("Rename", color = AuraColors.TextPrimary) }, { menuOpen = false; renaming = true })
                        DropdownMenuItem({ Text("Duplicate", color = AuraColors.TextPrimary) }, { menuOpen = false; viewModel.duplicate() })
                        DropdownMenuItem({ Text("Delete", color = AuraColors.TextPrimary) }, { menuOpen = false; deleting = true })
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        if (songs.isEmpty()) {
            AuraEmptyState(
                Icons.Rounded.QueueMusic, "Nothing here yet",
                if (state.editable) "Add songs from any song's “Add to playlist” menu." else "Songs will appear here as you use AURA.",
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = gutter)) {
                AuraPrimaryButton("Play", { onPlay(songs, 0) }, Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                AuraSecondaryButton("Shuffle", { onPlay(songs.shuffled(), 0) }, Modifier.weight(1f))
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = gutter, end = gutter, top = 10.dp, bottom = LocalBottomBarPadding.current + 24.dp),
            ) {
                itemsIndexed(order, key = { _, it -> it.trackId ?: -it.song.id }) { index, item ->
                    val extras = if (item.trackId != null) {
                        buildList {
                            if (index > 0) add("Move up" to { viewModel.move(item.trackId, -1) })
                            if (index < state.items.lastIndex) add("Move down" to { viewModel.move(item.trackId, 1) })
                            add("Remove from playlist" to { viewModel.remove(item.trackId) })
                        }
                    } else emptyList()
                    val dragging = reorder.draggingIndex == index
                    MediaRow(
                        modifier = reorder.rowModifier(index).then(if (dragging) Modifier.background(AuraColors.Elevated) else Modifier),
                        artwork = item.song.artworkUri, title = item.song.title, subtitle = "${item.song.artist} · ${item.song.album}",
                        onClick = { onPlay(order.map { it.song }, index) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (item.trackId != null) {
                                    Box(Modifier.size(40.dp).then(reorder.handleModifier(index)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.DragHandle, "Drag to reorder", tint = AuraColors.TextSecondary)
                                    }
                                }
                                SongMenuButton(item.song, extraItems = extras)
                            }
                        },
                    )
                }
            }
        }
    }

    if (renaming) {
        TextInputDialog("Rename playlist", state.title, "Rename", { renaming = false }) {
            renaming = false; viewModel.rename(it)
        }
    }
    if (deleting) {
        ConfirmDialog("Delete playlist?", "“${state.title}” will be deleted. Your songs stay on the device.", "Delete",
            { deleting = false }) { deleting = false; viewModel.delete() }
    }
}
