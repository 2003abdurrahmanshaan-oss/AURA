package com.aura.player.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.UserDataRepository
import com.aura.player.domain.model.Album
import com.aura.player.domain.model.Artist
import com.aura.player.domain.model.Song
import com.aura.player.domain.model.toAlbums
import com.aura.player.domain.model.toArtists
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val loaded: Boolean = false,
    val songCount: Int = 0,
    val songs: List<Song> = emptyList(),
    val featured: Album? = null,
    val recentlyAdded: List<Song> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val mostPlayed: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    /** Top artists by plays once there is listening history, otherwise artists by library size. */
    val artists: List<Artist> = emptyList(),
    val artistsFromHistory: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: MusicRepository,
    userData: UserDataRepository,
) : ViewModel() {

    val state: StateFlow<HomeUiState> = combine(
        repository.observeSongs(), userData.recentlyPlayedIds, userData.playCounts,
    ) { songs, recentIds, counts ->
        val byId = songs.associateBy { it.id }
        val albums = songs.toAlbums().sortedByDescending { it.latestAddedSec }
        val allArtists = songs.toArtists()

        val playsByArtist = HashMap<String, Int>()
        counts.forEach { c -> byId[c.songId]?.let { playsByArtist.merge(it.artist, c.plays, Int::plus) } }
        val fromHistory = playsByArtist.isNotEmpty()
        val artists = if (fromHistory) {
            allArtists.filter { it.name in playsByArtist }.sortedByDescending { playsByArtist[it.name] ?: 0 }
        } else {
            allArtists.sortedByDescending { it.songCount }
        }

        HomeUiState(
            loaded = true,
            songCount = songs.size,
            songs = songs,
            featured = albums.firstOrNull(),
            recentlyAdded = songs.sortedByDescending { it.dateAddedSec }.take(20),
            recentlyPlayed = recentIds.mapNotNull { byId[it] }.take(20),
            mostPlayed = counts.mapNotNull { byId[it.songId] }.take(20),
            albums = albums.take(20),
            artists = artists.take(15),
            artistsFromHistory = fromHistory,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
