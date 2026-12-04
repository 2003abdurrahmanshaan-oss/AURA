package com.aura.player.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.domain.model.Album
import com.aura.player.domain.model.Artist
import com.aura.player.domain.model.Song
import com.aura.player.domain.model.toAlbums
import com.aura.player.domain.model.toArtists
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class LibraryTab(val label: String) { Songs("Songs"), Albums("Albums"), Artists("Artists") }
enum class ViewMode { List, Grid }
enum class SongSort(val label: String) {
    Title("Title"), Artist("Artist"), RecentlyAdded("Recently added"), Duration("Duration")
}

data class LibraryUiState(
    val loaded: Boolean = false,
    val tab: LibraryTab = LibraryTab.Songs,
    val query: String = "",
    val viewMode: ViewMode = ViewMode.List,
    val sort: SongSort = SongSort.Title,
    val totalSongs: Int = 0,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    repository: MusicRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val tab = MutableStateFlow(
        runCatching { LibraryTab.valueOf(settings.settings.value.libraryTab) }.getOrDefault(LibraryTab.Songs),
    )
    private val query = MutableStateFlow("")
    private val viewMode = MutableStateFlow(if (settings.settings.value.libraryGrid) ViewMode.Grid else ViewMode.List)
    private val sort = MutableStateFlow(SongSort.Title)

    val state: StateFlow<LibraryUiState> = combine(
        repository.observeSongs(), tab, query, viewMode, sort,
    ) { all, tab, q, mode, sort ->
        val needle = q.trim()
        val songs = if (needle.isEmpty()) all else all.filter {
            it.title.contains(needle, true) || it.artist.contains(needle, true) || it.album.contains(needle, true)
        }
        LibraryUiState(
            loaded = true, tab = tab, query = q, viewMode = mode, sort = sort, totalSongs = all.size,
            songs = when (sort) {
                SongSort.Title -> songs.sortedBy { it.title.lowercase() }
                SongSort.Artist -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
                SongSort.RecentlyAdded -> songs.sortedByDescending { it.dateAddedSec }
                SongSort.Duration -> songs.sortedByDescending { it.durationMs }
            },
            albums = songs.toAlbums().sortedBy { it.title.lowercase() },
            artists = songs.toArtists().sortedBy { it.name.lowercase() },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setTab(value: LibraryTab) = tab.update { value }
    fun setQuery(value: String) = query.update { value }
    fun setSort(value: SongSort) = sort.update { value }
    fun toggleViewMode() {
        val next = if (viewMode.value == ViewMode.List) ViewMode.Grid else ViewMode.List
        viewMode.value = next
        settings.update { it.copy(libraryGrid = next == ViewMode.Grid) }
    }
}
