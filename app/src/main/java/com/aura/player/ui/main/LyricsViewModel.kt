package com.aura.player.ui.main

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.player.data.LyricsData
import com.aura.player.data.LyricsRepository
import com.aura.player.player.PlayerStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LyricsViewModel @Inject constructor(
    playerState: PlayerStateHolder,
    private val repository: LyricsRepository,
) : ViewModel() {

    private val songId: StateFlow<Long?> = playerState.state
        .map { it.current?.mediaId?.toLongOrNull() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null while loading / when nothing is playing. */
    val lyrics: StateFlow<LyricsData?> = songId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observe(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(text: String) {
        val id = songId.value ?: return
        val offset = lyrics.value?.offsetMs ?: 0L
        viewModelScope.launch { repository.save(id, text, offset) }
    }

    fun adjustOffset(deltaMs: Long) {
        val id = songId.value ?: return
        val current = lyrics.value ?: return
        viewModelScope.launch { repository.setOffset(id, current, current.offsetMs + deltaMs) }
    }

    fun delete() {
        val id = songId.value ?: return
        viewModelScope.launch { repository.delete(id) }
    }

    fun import(uri: Uri, onResult: (Boolean) -> Unit) {
        val id = songId.value ?: return onResult(false)
        viewModelScope.launch { onResult(repository.importFrom(id, uri, 0L)) }
    }

    fun export(uri: Uri, onResult: (Boolean) -> Unit) {
        val raw = lyrics.value?.raw ?: return onResult(false)
        viewModelScope.launch { onResult(repository.exportTo(uri, raw)) }
    }
}
