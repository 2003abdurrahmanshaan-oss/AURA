package com.aura.player.player

import android.os.SystemClock
import com.aura.player.audio.AudioEffectsController
import com.aura.player.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.min

data class SleepState(val active: Boolean = false, val endOfTrack: Boolean = false, val remainingMs: Long = 0L)

/**
 * Sleep timer (with fade-out) and fade between tracks.
 *
 * Note: this is a fade-out followed by a fade-in on the next track, not an overlapping crossfade
 * (a single ExoPlayer can't play two tracks at once).
 */
@Singleton
class PlaybackTimers @Inject constructor(
    private val controller: PlayerController,
    private val holder: PlayerStateHolder,
    private val effects: AudioEffectsController,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var endAt = 0L
    private var endOfTrackId: String? = null
    private var lastFactor = 1f

    private val _sleep = MutableStateFlow(SleepState())
    val sleep: StateFlow<SleepState> = _sleep.asStateFlow()

    fun startMinutes(minutes: Int) {
        endAt = SystemClock.elapsedRealtime() + minutes * 60_000L
        _sleep.value = SleepState(active = true, endOfTrack = false, remainingMs = minutes * 60_000L)
    }

    fun startEndOfTrack() {
        endOfTrackId = holder.state.value.current?.mediaId
        _sleep.value = SleepState(active = true, endOfTrack = true, remainingMs = 0L)
    }

    fun cancel() { _sleep.value = SleepState() }

    /** Idempotent. Runs fast only while something needs it, to save battery. */
    fun start() {
        if (loop != null) return
        loop = scope.launch {
            while (true) {
                val needFast = tick()
                delay(if (needFast) 100 else 1000)
            }
        }
    }

    private fun tick(): Boolean {
        val s = settings.settings.value
        val st = holder.state.value
        val fadeMs = s.trackFadeSec * 1000L
        var factor = 1f
        var fast = false

        if (fadeMs > 0 && st.isPlaying && st.durationMs > fadeMs * 2) {
            val pos = controller.livePosition()
            val edge = min(pos, st.durationMs - pos).toFloat() / fadeMs
            factor = edge.coerceIn(0f, 1f)
            fast = true
        }

        val sl = _sleep.value
        if (sl.active) {
            fast = true
            val remaining = if (sl.endOfTrack) {
                if (st.current?.mediaId != endOfTrackId) 0L else st.durationMs - controller.livePosition() - 200L
            } else {
                endAt - SystemClock.elapsedRealtime()
            }
            _sleep.value = sl.copy(remainingMs = remaining.coerceAtLeast(0L))
            val sleepFadeMs = s.sleepFadeSec * 1000L
            if (sleepFadeMs > 0 && remaining < sleepFadeMs) factor = min(factor, (remaining.toFloat() / sleepFadeMs).coerceIn(0f, 1f))
            if (remaining <= 0L) {
                controller.pause()
                _sleep.value = SleepState()
                // Restore the volume only after the pause has taken effect.
                scope.launch { delay(600); effects.setFade(1f); lastFactor = 1f }
                return true
            }
        }

        if (abs(factor - lastFactor) > 0.005f) {
            lastFactor = factor
            effects.setFade(factor)
        }
        return fast
    }
}
