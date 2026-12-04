package com.aura.player.audio

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.roundToInt

/** All user-adjustable audio settings. Persisted in DataStore. */
data class EqSettings(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    /** User band curve in millibels, one entry per device EQ band (empty = flat). */
    val bandLevelsMb: List<Int> = emptyList(),
    val preampDb: Float = 0f,
    /** 0..1000 (system BassBoost strength). */
    val bassBoost: Int = 0,
    val subBassDb: Float = 0f,
    val midBassDb: Float = 0f,
    val trebleDb: Float = 0f,
    /** 0..1000 (system Virtualizer strength). */
    val stereoWidth: Int = 0,
    /** -1 (left) .. +1 (right). */
    val balance: Float = 0f,
    val limiter: Boolean = true,
)

/** What this device actually supports, probed from the real audio-effect framework. */
data class EqCapabilities(
    val probed: Boolean = false,
    val equalizer: Boolean = false,
    val bandFreqsHz: List<Int> = emptyList(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bassBoost: Boolean = false,
    val virtualizer: Boolean = false,
    val loudness: Boolean = false,
    val limiter: Boolean = false,
)

/** Which effects the playback service has really created and switched on right now. */
data class EffectStatus(
    val engineRunning: Boolean = false,
    val equalizer: Boolean = false,
    val bassBoost: Boolean = false,
    val virtualizer: Boolean = false,
    val preampBoost: Boolean = false,
    val limiter: Boolean = false,
)

data class CustomPreset(val name: String, val levelsMb: List<Int>, val bassBoost: Int)

data class BuiltInPreset(val name: String, val dbAtRef: List<Float>, val bassBoost: Int = 0)

object EqPresets {
    /** Reference frequencies the built-in curves are defined at; interpolated to the device's real bands. */
    private val refHz = listOf(60f, 230f, 910f, 3600f, 14000f)

    val builtIn = listOf(
        BuiltInPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
        BuiltInPreset("Deep Bass", listOf(8f, 6f, 0f, -1f, -1f), bassBoost = 600),
        BuiltInPreset("Bass Punch", listOf(5f, 7f, 1f, 0f, 0f), bassBoost = 300),
        BuiltInPreset("Rock", listOf(4f, 2f, -2f, 2f, 4f)),
        BuiltInPreset("Pop", listOf(-1f, 2f, 4f, 2f, -1f)),
        BuiltInPreset("Classical", listOf(2f, 1f, -1f, 1f, 2f)),
        BuiltInPreset("Jazz", listOf(2f, 0f, -1f, 2f, 3f)),
        BuiltInPreset("Electronic", listOf(5f, 3f, 0f, 3f, 4f)),
        BuiltInPreset("Vocal", listOf(-2f, 0f, 3f, 3f, 1f)),
        BuiltInPreset("Acoustic", listOf(3f, 1f, 1f, 2f, 2f)),
    )

    fun builtInByName(name: String) = builtIn.firstOrNull { it.name == name }

    private fun dbAt(preset: BuiltInPreset, hz: Float): Float {
        val db = preset.dbAtRef
        if (hz <= refHz.first()) return db.first()
        if (hz >= refHz.last()) return db.last()
        for (i in 0 until refHz.size - 1) {
            if (hz <= refHz[i + 1]) {
                val t = (ln(hz) - ln(refHz[i])) / (ln(refHz[i + 1]) - ln(refHz[i]))
                return db[i] + (db[i + 1] - db[i]) * t
            }
        }
        return db.last()
    }

    /** Band levels (mB) for a built-in preset on a device with the given band centre frequencies. */
    fun levelsFor(preset: BuiltInPreset, freqsHz: List<Int>, minMb: Int, maxMb: Int): List<Int> =
        freqsHz.map { (dbAt(preset, it.toFloat()) * 100).roundToInt().coerceIn(minMb, maxMb) }

    /**
     * The levels actually sent to the system equalizer: the user's curve plus the sub-bass,
     * mid-bass and treble offsets (each weighted by how close the band is to its target range).
     */
    fun effectiveLevels(freqsHz: List<Int>, minMb: Int, maxMb: Int, s: EqSettings): List<Int> =
        freqsHz.mapIndexed { i, hz ->
            val f = hz.toFloat().coerceAtLeast(1f)
            val subW = when { f <= 80f -> 1f; f >= 160f -> 0f; else -> (160f - f) / 80f }
            val midW = exp(-(log2(f / 200f) * log2(f / 200f)) / 0.5f)
            val trebW = when { f <= 2500f -> 0f; f >= 6000f -> 1f; else -> (f - 2500f) / 3500f }
            val extraDb = s.subBassDb * subW + s.midBassDb * midW + s.trebleDb * trebW
            ((s.bandLevelsMb.getOrElse(i) { 0 } + extraDb * 100f).roundToInt()).coerceIn(minMb, maxMb)
        }
}
