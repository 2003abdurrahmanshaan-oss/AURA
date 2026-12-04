package com.aura.player.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.aura.player.design.AuraColors
import com.aura.player.domain.model.PlaylistInfo
import com.aura.player.domain.model.Song

/** Everything a song menu can do, provided once at the app root. */
@Immutable
class SongActions(
    val favoriteIds: Set<Long>,
    val playlists: List<PlaylistInfo>,
    val onPlayNext: (Song) -> Unit,
    val onAddToQueue: (Song) -> Unit,
    val onToggleFavorite: (Long) -> Unit,
    val onAddToPlaylist: (Long, List<Long>) -> Unit,
    val onCreatePlaylist: (String, List<Long>) -> Unit,
) {
    companion object {
        val Empty = SongActions(emptySet(), emptyList(), {}, {}, {}, { _, _ -> }, { _, _ -> })
    }
}

val LocalSongActions = staticCompositionLocalOf { SongActions.Empty }

@Composable
fun SongMenuButton(
    song: Song,
    modifier: Modifier = Modifier,
    extraItems: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val actions = LocalSongActions.current
    var open by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val isFavorite = song.id in actions.favoriteIds

    Box(modifier) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MoreVert, "More options", tint = AuraColors.TextSecondary)
        }
        DropdownMenu(open, { open = false }, containerColor = AuraColors.ElevatedHigh) {
            MenuEntry("Play next") { open = false; actions.onPlayNext(song) }
            MenuEntry("Add to queue") { open = false; actions.onAddToQueue(song) }
            MenuEntry(if (isFavorite) "Remove from favorites" else "Add to favorites") {
                open = false; actions.onToggleFavorite(song.id)
            }
            MenuEntry("Add to playlist…") { open = false; picker = true }
            MenuEntry("Edit info…") { open = false; editing = true }
            extraItems.forEach { (label, action) -> MenuEntry(label) { open = false; action() } }
        }
    }

    if (editing) EditSongDialog(song, onDismiss = { editing = false })
    if (picker) {
        AddToPlaylistDialog(
            playlists = actions.playlists,
            onPick = { picker = false; actions.onAddToPlaylist(it, listOf(song.id)) },
            onCreate = { name -> picker = false; actions.onCreatePlaylist(name, listOf(song.id)) },
            onDismiss = { picker = false },
        )
    }
}

@Composable
private fun MenuEntry(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, color = AuraColors.TextPrimary) }, onClick = onClick)
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistInfo>,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        TextInputDialog(
            title = "New playlist", initial = "", confirmLabel = "Create",
            onDismiss = { creating = false }, onConfirm = onCreate,
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.ElevatedHigh,
        title = { Text("Add to playlist") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "+ New playlist", color = AuraColors.Accent, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth().clickable { creating = true }.padding(vertical = 12.dp),
                )
                playlists.forEach { p ->
                    Text(
                        "${p.name} · ${p.tracks.size}", color = AuraColors.TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(p.id) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel", color = AuraColors.TextSecondary) } },
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.ElevatedHigh,
        title = { Text(title) },
        text = {
            TextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("Name", color = AuraColors.TextSecondary) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = AuraColors.Elevated,
                    unfocusedContainerColor = AuraColors.Elevated,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = AuraColors.Accent,
                ),
            )
        },
        confirmButton = {
            TextButton({ onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirmLabel, color = AuraColors.Accent) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = AuraColors.TextSecondary) } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.ElevatedHigh,
        title = { Text(title) },
        text = { Text(message, color = AuraColors.TextSecondary) },
        confirmButton = { TextButton(onConfirm) { Text(confirmLabel, color = AuraColors.Accent) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = AuraColors.TextSecondary) } },
    )
}
