package com.aura.player.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.pow

/**
 * Lives inside the playback service. Attaches the real Android audio effects to the player's
 * audio session, keeps them in sync with the user's settings, and releases them with the service.
 * Every effect is optional: if the device refuses one, it is simply left out and reported as inactive.
 */
class AudioEffectsEngine(
    private val controller: AudioEffectsController,
    private val balance: BalanceAudioProcessor,
    private val scope: CoroutineScope,
) {
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var limiter: DynamicsProcessing? = null
    private var eqFreqsHz: List<Int> = emptyList()
    private var eqMinMb = -1500
    private var eqMaxMb = 1500
    private var job: Job? = null
    private var fadeJob: Job? = null

    fun start(player: ExoPlayer) {
        this.player = player
        val session = controller.audioSessionId
        equalizer = tryCreate { Equalizer(0, session) }?.also { eq ->
            eqFreqsHz = (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()) / 1000 }
            eqMinMb = eq.bandLevelRange[0].toInt()
            eqMaxMb = eq.bandLevelRange[1].toInt()
        }
        bassBoost = tryCreate { BassBoost(0, session) }?.let { if (it.strengthSupported) it else { it.release(); null } }
        virtualizer = tryCreate { Virtualizer(0, session) }?.let { if (it.strengthSupported) it else { it.release(); null } }
        loudness = tryCreate { LoudnessEnhancer(session) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) limiter = createLimiter(session)

        job = scope.launch {
            controller.settings.combine(controller.capabilities) { s, _ -> s }.collect { apply(it) }
        }
        fadeJob = scope.launch { controller.fade.collect { applyVolume() } }
    }

    fun stop() {
        job?.cancel()
        job = null
        fadeJob?.cancel()
        fadeJob = null
        listOf(equalizer, bassBoost, virtualizer, loudness, limiter).forEach { e -> runCatching { e?.release() } }
        equalizer = null; bassBoost = null; virtualizer = null; loudness = null; limiter = null
        player?.volume = 1f
        player = null
        controller.reportStatus(EffectStatus())
    }

    private fun apply(s: EqSettings) {
        val on = s.enabled
        var eqActive = false
        var bassActive = false
        var virtActive = false
        var boostActive = false
        var limiterActive = false

        equalizer?.let { eq ->
            runCatching {
                val levels = EqPresets.effectiveLevels(eqFreqsHz, eqMinMb, eqMaxMb, s)
                levels.forEachIndexed { i, mb -> eq.setBandLevel(i.toShort(), mb.toShort()) }
                eq.enabled = on
                eqActive = on && eq.enabled
            }
        }
        bassBoost?.let { b ->
            runCatching {
                b.setStrength(s.bassBoost.coerceIn(0, 1000).toShort())
                b.enabled = on && s.bassBoost > 0
                bassActive = b.enabled
            }
        }
        virtualizer?.let { v ->
            runCatching {
                v.setStrength(s.stereoWidth.coerceIn(0, 1000).toShort())
                v.enabled = on && s.stereoWidth > 0
                virtActive = v.enabled
            }
        }

        // Preamp: positive gain through LoudnessEnhancer, negative gain by scaling the player volume.
        val boostMb = if (on) (max(0f, s.preampDb) * 100f).toInt() else 0
        loudness?.let { l ->
            runCatching {
                l.setTargetGain(boostMb)
                l.enabled = boostMb > 0
                boostActive = l.enabled
            }
        }
        applyVolume(s)

        limiter?.let { dp ->
            runCatching {
                dp.enabled = s.limiter
                limiterActive = s.limiter
            }
        }

        balance.setBalance(s.balance)

        controller.reportStatus(
            EffectStatus(
                engineRunning = true,
                equalizer = eqActive,
                bassBoost = bassActive,
                virtualizer = virtActive,
                preampBoost = boostActive || (on && s.preampDb < 0f),
                limiter = limiterActive,
            ),
        )
    }

    /** Player volume = preamp cut (negative preamp) x fade factor (sleep timer / track fade). */
    private fun applyVolume(s: EqSettings = controller.settings.value) {
        val cut = if (s.enabled && s.preampDb < 0f) 10f.pow(s.preampDb / 20f) else 1f
        player?.volume = (cut * controller.fade.value).coerceIn(0f, 1f)
    }

    private fun createLimiter(session: Int): DynamicsProcessing? = tryCreate {
        val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, false, 0, false, 0, false, 0, true,
        ).build()
        val dp = DynamicsProcessing(0, session, cfg)
        // Fast, transparent brick-wall style limiter that stops boosted bass from clipping.
        dp.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -2f, 0f))
        dp
    }

    private inline fun <T : AudioEffect> tryCreate(block: () -> T): T? = try { block() } catch (_: Throwable) { null }
}
