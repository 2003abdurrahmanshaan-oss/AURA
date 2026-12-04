package com.aura.player.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.UserDataRepository
import com.aura.player.domain.model.Album
import com.aura.player.domain.model.Artist
import com.aura.player.domain.model.PlaylistInfo
import com.aura.player.domain.model.Song
import com.aura.player.domain.model.toAlbums
import com.aura.player.domain.model.toArtists
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val allSongs: List<Song> = emptyList(),
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<PlaylistInfo> = emptyList(),
    val recent: List<String> = emptyList(),
) {
    val hasResults get() = songs.isNotEmpty() || albums.isNotEmpty() || artists.isNotEmpty() || playlists.isNotEmpty()
}

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    repository: MusicRepository,
    private val userData: UserDataRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val state: StateFlow<SearchUiState> = combine(
        repository.observeSongs(),
        userData.playlists,
        userData.recentSearches,
        query.debounce(120),
    ) { all, playlists, recent, q ->
        val needle = q.trim()
        if (needle.isEmpty()) {
            SearchUiState(query = q, allSongs = all, recent = recent)
        } else {
            val songs = all.filter {
                it.title.contains(needle, true) || it.artist.contains(needle, true) || it.album.contains(needle, true)
            }
            SearchUiState(
                query = q,
                allSongs = all,
                songs = songs.take(40),
                albums = all.filter { it.album.contains(needle, true) }.toAlbums().take(15),
                artists = all.filter { it.artist.contains(needle, true) }.toArtists().take(15),
                playlists = playlists.filter { it.name.contains(needle, true) },
                recent = recent,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(value: String) = query.update { value }

    /** Remember the current query in the search history. */
    fun commit() {
        val q = query.value
        viewModelScope.launch { userData.addSearch(q) }
    }

    fun clearHistory() {
        viewModelScope.launch { userData.clearSearches() }
    }
}
