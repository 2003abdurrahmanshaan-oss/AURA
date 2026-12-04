package com.aura.player.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.audioStore: DataStore<Preferences> by preferencesDataStore(name = "aura_audio")

/**
 * Holds the equalizer / audio-effect settings (persisted), what the device supports, and what is
 * really active. The playback service applies these to the actual player audio session.
 */
@OptIn(FlowPreview::class)
@Singleton
class AudioEffectsController @Inject constructor(@ApplicationContext private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = context.audioStore
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** One fixed audio session for the player, so effects can be attached before playback starts. */
    val audioSessionId: Int = audioManager.generateAudioSessionId()

    private val _settings = MutableStateFlow(EqSettings())
    val settings: StateFlow<EqSettings> = _settings.asStateFlow()
    private val _capabilities = MutableStateFlow(EqCapabilities())
    val capabilities: StateFlow<EqCapabilities> = _capabilities.asStateFlow()
    private val _status = MutableStateFlow(EffectStatus())
    val status: StateFlow<EffectStatus> = _status.asStateFlow()
    /** 0..1 volume multiplier used by sleep-timer fade-out and fade between tracks. */
    private val _fade = MutableStateFlow(1f)
    val fade: StateFlow<Float> = _fade.asStateFlow()
    fun setFade(factor: Float) { _fade.value = factor.coerceIn(0f, 1f) }

    private val _customPresets = MutableStateFlow<List<CustomPreset>>(emptyList())
    val customPresets: StateFlow<List<CustomPreset>> = _customPresets.asStateFlow()

    private object K {
        val enabled = booleanPreferencesKey("enabled")
        val preset = stringPreferencesKey("preset")
        val levels = stringPreferencesKey("levels")
        val preamp = floatPreferencesKey("preamp")
        val bass = intPreferencesKey("bass")
        val subBass = floatPreferencesKey("subbass")
        val midBass = floatPreferencesKey("midbass")
        val treble = floatPreferencesKey("treble")
        val width = intPreferencesKey("width")
        val balance = floatPreferencesKey("balance")
        val limiter = booleanPreferencesKey("limiter")
        val custom = stringPreferencesKey("custom_presets")
    }

    init {
        scope.launch {
            val p = store.data.first()
            _settings.value = EqSettings(
                enabled = p[K.enabled] ?: false,
                presetName = p[K.preset] ?: "Flat",
                bandLevelsMb = p[K.levels]?.split(",")?.mapNotNull { it.toIntOrNull() } ?: emptyList(),
                preampDb = p[K.preamp] ?: 0f,
                bassBoost = p[K.bass] ?: 0,
                subBassDb = p[K.subBass] ?: 0f,
                midBassDb = p[K.midBass] ?: 0f,
                trebleDb = p[K.treble] ?: 0f,
                stereoWidth = p[K.width] ?: 0,
                balance = p[K.balance] ?: 0f,
                limiter = p[K.limiter] ?: true,
            )
            _customPresets.value = decodeCustom(p[K.custom])
            // Save changes shortly after the user stops dragging a slider.
            _settings.debounce(400).collect { s -> save(s) }
        }
        scope.launch { probe() }
    }

    // ---- Public API ----

    fun update(transform: (EqSettings) -> EqSettings) = _settings.update(transform)

    fun applyBuiltIn(preset: BuiltInPreset) {
        val caps = _capabilities.value
        val levels = if (caps.equalizer) EqPresets.levelsFor(preset, caps.bandFreqsHz, caps.minLevelMb, caps.maxLevelMb) else emptyList()
        update { it.copy(presetName = preset.name, bandLevelsMb = levels, bassBoost = preset.bassBoost) }
    }

    fun applyCustom(preset: CustomPreset) =
        update { it.copy(presetName = preset.name, bandLevelsMb = preset.levelsMb, bassBoost = preset.bassBoost) }

    fun saveCurrentAsPreset(name: String) {
        val clean = name.filter { !it.isISOControl() }.trim().ifEmpty { return }
        val s = _settings.value
        val preset = CustomPreset(clean, s.bandLevelsMb, s.bassBoost)
        _customPresets.update { list -> list.filterNot { it.name == clean } + preset }
        update { it.copy(presetName = clean) }
        scope.launch { store.edit { it[K.custom] = encodeCustom(_customPresets.value) } }
    }

    fun deleteCustom(name: String) {
        _customPresets.update { list -> list.filterNot { it.name == name } }
        if (_settings.value.presetName == name) update { it.copy(presetName = "Custom") }
        scope.launch { store.edit { it[K.custom] = encodeCustom(_customPresets.value) } }
    }

    /** Back to flat / neutral. Keeps the on/off switch as it is. */
    fun reset() = update { EqSettings(enabled = it.enabled) }

    /** Called by the playback service so the UI can show what is really running. */
    fun reportStatus(status: EffectStatus) { _status.value = status }

    // ---- Internals ----

    private suspend fun save(s: EqSettings) {
        store.edit {
            it[K.enabled] = s.enabled
            it[K.preset] = s.presetName
            it[K.levels] = s.bandLevelsMb.joinToString(",")
            it[K.preamp] = s.preampDb
            it[K.bass] = s.bassBoost
            it[K.subBass] = s.subBassDb
            it[K.midBass] = s.midBassDb
            it[K.treble] = s.trebleDb
            it[K.width] = s.stereoWidth
            it[K.balance] = s.balance
            it[K.limiter] = s.limiter
        }
    }

    private fun encodeCustom(list: List<CustomPreset>): String =
        list.joinToString("\u001E") { "${it.name}\u001F${it.levelsMb.joinToString(",")}\u001F${it.bassBoost}" }

    private fun decodeCustom(raw: String?): List<CustomPreset> =
        raw?.takeIf { it.isNotEmpty() }?.split("\u001E")?.mapNotNull { rec ->
            val f = rec.split("\u001F")
            if (f.size < 3) null
            else CustomPreset(f[0], f[1].split(",").mapNotNull { it.toIntOrNull() }, f[2].toIntOrNull() ?: 0)
        } ?: emptyList()

    /** Creates each effect on a throwaway session just to read what the device really offers. */
    private fun probe() {
        val session = audioManager.generateAudioSessionId()
        var caps = EqCapabilities(probed = true)

        runCatching {
            val eq = Equalizer(0, session)
            val n = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            caps = caps.copy(
                equalizer = n > 0,
                bandFreqsHz = (0 until n).map { eq.getCenterFreq(it.toShort()) / 1000 },
                minLevelMb = range[0].toInt(),
                maxLevelMb = range[1].toInt(),
            )
            eq.release()
        }
        runCatching {
            val b = BassBoost(0, session)
            caps = caps.copy(bassBoost = b.strengthSupported)
            b.release()
        }
        runCatching {
            val v = Virtualizer(0, session)
            caps = caps.copy(virtualizer = v.strengthSupported)
            v.release()
        }
        runCatching {
            val l = LoudnessEnhancer(session)
            caps = caps.copy(loudness = true)
            l.release()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, false, 0, false, 0, false, 0, true,
                ).build()
                val dp = DynamicsProcessing(0, session, cfg)
                caps = caps.copy(limiter = true)
                dp.release()
            }
        }
        _capabilities.value = caps
    }
}
