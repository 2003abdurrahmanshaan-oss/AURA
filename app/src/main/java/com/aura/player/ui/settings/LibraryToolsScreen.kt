package com.aura.player.ui.settings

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraPillTabs
import com.aura.player.domain.model.Song
import com.aura.player.domain.model.formatDuration
import com.aura.player.domain.repository.MusicRepository
import com.aura.player.ui.common.MediaRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class FolderInfo(val path: String, val count: Int, val excluded: Boolean)

data class ToolsUiState(
    val folders: List<FolderInfo> = emptyList(),
    val duplicates: List<List<Song>> = emptyList(),
    val hidden: Set<Long> = emptySet(),
)

@HiltViewModel
class LibraryToolsViewModel @Inject constructor(
    music: MusicRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<ToolsUiState> = combine(music.observeLibrary(), settings.settings) { songs, s ->
        val folders = songs.groupBy { it.folder }
            .map { (path, list) -> FolderInfo(path, list.size, path in s.excludedFolders) }
            .sortedBy { it.path.lowercase() }
        // Same title + artist and nearly the same length (within ~3 s) = probable duplicate.
        val duplicates = songs
            .groupBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}|${it.durationMs / 3000}" }
            .values.filter { it.size > 1 }
            .sortedBy { it.first().title.lowercase() }
        ToolsUiState(folders, duplicates, s.hiddenSongs)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ToolsUiState())

    fun toggleFolder(path: String, exclude: Boolean) = settings.update {
        it.copy(excludedFolders = if (exclude) it.excludedFolders + path else it.excludedFolders - path)
    }

    fun setHidden(id: Long, hide: Boolean) = settings.update {
        it.copy(hiddenSongs = if (hide) it.hiddenSongs + id else it.hiddenSongs - id)
    }

    fun unhideAll() = settings.update { it.copy(hiddenSongs = emptySet()) }
}

@Composable
fun LibraryToolsScreen(onBack: () -> Unit, viewModel: LibraryToolsViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf("Folders") }
    val gutter = Aura.spacing.screen

    Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
            Text("Folders & duplicates", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 14.dp))
        }
        Spacer(Modifier.height(14.dp))
        AuraPillTabs(listOf("Folders", "Duplicates"), tab, { it }, { tab = it }, Modifier.padding(horizontal = gutter))
        Spacer(Modifier.height(8.dp))

        val bottom = LocalBottomBarPadding.current + 24.dp
        if (tab == "Folders") {
            if (s.folders.isEmpty()) {
                AuraEmptyState(Icons.Rounded.Folder, "No folders yet", "Folders appear once your music is scanned.")
            } else {
                LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
                    item {
                        Text(
                            "Turn a folder off to hide all of its songs from AURA. Your files aren't touched.",
                            style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    items(s.folders, key = { it.path }) { f ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.path.ifEmpty { "(unknown folder)" }, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text("${f.count} songs", style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
                            }
                            Switch(
                                checked = !f.excluded, onCheckedChange = { on -> viewModel.toggleFolder(f.path, exclude = !on) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AuraColors.OnAccent, checkedTrackColor = AuraColors.Accent,
                                    uncheckedThumbColor = AuraColors.TextSecondary, uncheckedTrackColor = AuraColors.ElevatedHigh,
                                ),
                            )
                        }
                    }
                }
            }
        } else {
            if (s.duplicates.isEmpty()) {
                AuraEmptyState(Icons.Rounded.ContentCopy, "No duplicates found", "Songs with the same title, artist and length would show up here.")
            } else {
                LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = bottom)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${s.duplicates.size} groups. Hide the copies you don't want; files aren't deleted.",
                                style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary, modifier = Modifier.weight(1f),
                            )
                            if (s.hidden.isNotEmpty()) TextButton(viewModel::unhideAll) { Text("Unhide all", color = AuraColors.Accent) }
                        }
                    }
                    s.duplicates.forEach { group ->
                        items(group, key = { "d${it.id}" }) { song ->
                            val hidden = song.id in s.hidden
                            MediaRow(
                                song.artworkUri, song.title,
                                "${song.artist} · ${formatDuration(song.durationMs)} · ${song.folder.ifEmpty { "unknown folder" }}",
                                trailing = {
                                    TextButton({ viewModel.setHidden(song.id, !hidden) }) {
                                        Text(if (hidden) "Unhide" else "Hide", color = if (hidden) AuraColors.Accent else AuraColors.TextSecondary)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
