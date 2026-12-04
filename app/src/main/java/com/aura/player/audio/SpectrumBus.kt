package com.aura.player.audio

import javax.inject.Inject
import javax.inject.Singleton

/** Hands live spectrum data from the audio thread to the UI. Analysis only runs while [enabled]. */
@Singleton
class SpectrumBus @Inject constructor() {
    @Volatile var enabled: Boolean = false
    val bands: Int = 32
    private val values = FloatArray(bands)

    fun write(src: FloatArray) { System.arraycopy(src, 0, values, 0, bands) }
    fun read(dst: FloatArray) { System.arraycopy(values, 0, dst, 0, bands) }
    fun clear() { values.fill(0f) }
}
