package com.aura.player.player

import androidx.media3.common.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class NowPlaying(
    val mediaId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String,
    val durationMs: Long,
)

data class PlaybackUiState(
    val current: NowPlaying? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<NowPlaying> = emptyList(),
    val currentIndex: Int = 0,
    val speed: Float = 1f,
) {
    val durationMs: Long get() = current?.durationMs ?: 0L
    /** 0f..1f */
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** UI-facing playback state, published by [PlayerController] from the Media3 session. */
@Singleton
class PlayerStateHolder @Inject constructor() {
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()
    fun update(transform: (PlaybackUiState) -> PlaybackUiState) = _state.update(transform)
}
