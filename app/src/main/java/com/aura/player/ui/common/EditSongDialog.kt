package com.aura.player.ui.common

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.MetadataRepository
import com.aura.player.design.AuraColors
import com.aura.player.domain.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MetadataViewModel @Inject constructor(private val repository: MetadataRepository) : ViewModel() {
    fun save(id: Long, title: String, artist: String, album: String) { viewModelScope.launch { repository.saveInfo(id, title, artist, album) } }
    fun resetInfo(id: Long) { viewModelScope.launch { repository.resetInfo(id) } }
    fun setArtwork(albumId: Long, uri: android.net.Uri) { viewModelScope.launch { repository.setArtwork(albumId, uri) } }
    fun clearArtwork(albumId: Long) { viewModelScope.launch { repository.clearArtwork(albumId) } }
}

/** Edit title / artist / album and the album cover. Edits live inside AURA; the audio file isn't changed. */
@Composable
fun EditSongDialog(song: Song, onDismiss: () -> Unit, viewModel: MetadataViewModel = hiltViewModel()) {
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(song.artist) }
    var album by remember { mutableStateOf(song.album) }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.setArtwork(song.albumId, uri)
    }
    val colors = TextFieldDefaults.colors(
        focusedContainerColor = AuraColors.Elevated, unfocusedContainerColor = AuraColors.Elevated,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        cursorColor = AuraColors.Accent,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.ElevatedHigh,
        title = { Text("Edit info") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(title, { title = it }, label = { Text("Title") }, singleLine = true, colors = colors)
                TextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true, colors = colors)
                TextField(album, { album = it }, label = { Text("Album") }, singleLine = true, colors = colors)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton({ pickCover.launch("image/*") }) { Text("Change cover", color = AuraColors.Accent) }
                    TextButton({ viewModel.clearArtwork(song.albumId) }) { Text("Reset cover", color = AuraColors.TextSecondary) }
                }
                Text(
                    "Saved inside AURA. The audio file itself isn't modified. The cover applies to the whole album.",
                    style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                )
            }
        },
        confirmButton = {
            TextButton({
                viewModel.save(song.id, title.ifBlank { song.title }, artist.ifBlank { song.artist }, album.ifBlank { song.album })
                onDismiss()
            }) { Text("Save", color = AuraColors.Accent) }
        },
        dismissButton = {
            Row {
                TextButton({ viewModel.resetInfo(song.id); onDismiss() }) { Text("Reset info", color = AuraColors.TextSecondary) }
                TextButton(onDismiss) { Text("Cancel", color = AuraColors.TextSecondary) }
            }
        },
    )
}
