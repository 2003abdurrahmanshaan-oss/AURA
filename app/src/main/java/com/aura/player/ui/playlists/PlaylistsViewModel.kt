package com.aura.player.ui.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.UserDataRepository
import com.aura.player.domain.model.Song
import com.aura.player.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaylistCard(val id: Long, val name: String, val count: Int, val artworkUri: String?)

data class PlaylistsUiState(
    val favorites: Int = 0,
    val recent: Int = 0,
    val top: Int = 0,
    val added: Int = 0,
    val playlists: List<PlaylistCard> = emptyList(),
)

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    repository: MusicRepository,
    private val userData: UserDataRepository,
) : ViewModel() {

    val state: StateFlow<PlaylistsUiState> = combine(
        repository.observeSongs(), userData.playlists, userData.favoriteIds,
        userData.recentlyPlayedIds, userData.playCounts,
    ) { songs, playlists, favs, recent, counts ->
        val byId = songs.associateBy { it.id }
        PlaylistsUiState(
            favorites = favs.count { it in byId },
            recent = recent.count { it in byId },
            top = counts.count { it.songId in byId },
            added = minOf(100, songs.size),
            playlists = playlists.map { p ->
                val present = p.tracks.mapNotNull { byId[it.songId] }
                PlaylistCard(p.id, p.name, present.size, present.firstOrNull()?.artworkUri)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistsUiState())

    fun create(name: String) {
        viewModelScope.launch { userData.createPlaylist(name, emptyList()) }
    }
}

// ---------------- Detail (smart playlists + user playlists) ----------------

data class DetailItem(val trackId: Long?, val song: Song)

data class DetailUiState(
    val loaded: Boolean = false,
    val exists: Boolean = true,
    val title: String = "",
    val editable: Boolean = false,
    val playlistId: Long = 0,
    val items: List<DetailItem> = emptyList(),
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: MusicRepository,
    private val userData: UserDataRepository,
) : ViewModel() {

    /** "fav", "recent", "top", "added" (smart playlists) or "p-<id>" (user playlist). */
    private val key: String = savedStateHandle["key"] ?: "fav"

    val state: StateFlow<DetailUiState> = combine(
        repository.observeSongs(), userData.playlists, userData.favoriteIds,
        userData.recentlyPlayedIds, userData.playCounts,
    ) { songs, playlists, favs, recent, counts ->
        val byId = songs.associateBy { it.id }
        fun smart(title: String, list: List<Song>) =
            DetailUiState(loaded = true, title = title, items = list.map { DetailItem(null, it) })
        when {
            key == "fav" -> smart("Favorites", favs.mapNotNull { byId[it] })
            key == "recent" -> smart("Recently played", recent.mapNotNull { byId[it] })
            key == "top" -> smart("Most played", counts.mapNotNull { byId[it.songId] })
            key == "added" -> smart("Recently added", songs.sortedByDescending { it.dateAddedSec }.take(100))
            key.startsWith("p-") -> {
                val id = key.removePrefix("p-").toLongOrNull() ?: -1L
                val playlist = playlists.firstOrNull { it.id == id }
                if (playlist == null) {
                    DetailUiState(loaded = true, exists = false)
                } else {
                    DetailUiState(
                        loaded = true, title = playlist.name, editable = true, playlistId = id,
                        items = playlist.tracks.mapNotNull { t -> byId[t.songId]?.let { DetailItem(t.trackId, it) } },
                    )
                }
            }
            else -> DetailUiState(loaded = true, exists = false)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState())

    fun rename(name: String) { viewModelScope.launch { userData.renamePlaylist(state.value.playlistId, name) } }
    fun delete() { viewModelScope.launch { userData.deletePlaylist(state.value.playlistId) } }
    fun duplicate() { viewModelScope.launch { userData.duplicatePlaylist(state.value.playlistId) } }
    fun remove(trackId: Long) { viewModelScope.launch { userData.removeTrack(trackId) } }
    fun moveTo(trackId: Long, toIndex: Int) {
        viewModelScope.launch { userData.moveTrackTo(state.value.playlistId, trackId, toIndex) }
    }
    fun move(trackId: Long, delta: Int) {
        viewModelScope.launch { userData.moveTrack(state.value.playlistId, trackId, delta) }
    }
}
