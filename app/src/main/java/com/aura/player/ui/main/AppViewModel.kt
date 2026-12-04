package com.aura.player.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.audio.SpectrumBus
import com.aura.player.data.UserDataRepository
import com.aura.player.data.settings.AppSettings
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.player.PlaybackTimers
import com.aura.player.domain.model.PlaylistInfo
import com.aura.player.domain.repository.MusicRepository
import com.aura.player.player.PlaybackUiState
import com.aura.player.player.PlayerController
import com.aura.player.player.PlayerStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val userData: UserDataRepository,
    playerState: PlayerStateHolder,
    val controller: PlayerController,
    val spectrum: SpectrumBus,
    private val timers: PlaybackTimers,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val playback: StateFlow<PlaybackUiState> = playerState.state

    val favoriteIds: StateFlow<Set<Long>> = userData.favoriteIds
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val playlists: StateFlow<List<PlaylistInfo>> = userData.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        timers.start()
        // Bring back the queue from the last session once the library is available.
        viewModelScope.launch {
            val songs = repository.observeSongs().first { it.isNotEmpty() }
            controller.restoreQueue(songs)
        }
    }

    fun rescan() = repository.refresh()
    fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsRepository.update(transform)
    fun toggleFavorite(songId: Long) = viewModelScope.launch { userData.toggleFavorite(songId) }
    fun createPlaylist(name: String, songIds: List<Long>) = viewModelScope.launch { userData.createPlaylist(name, songIds) }
    fun addToPlaylist(playlistId: Long, songIds: List<Long>) = viewModelScope.launch { userData.addToPlaylist(playlistId, songIds) }
}
