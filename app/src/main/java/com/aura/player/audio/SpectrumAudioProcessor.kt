package com.aura.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pass-through processor that measures the real decoded audio (FFT) for the visualizer.
 * It needs no microphone permission. While the visualizer is off it does no analysis at all.
 */
@OptIn(UnstableApi::class)
class SpectrumAudioProcessor(private val bus: SpectrumBus) : BaseAudioProcessor() {

    private val n = 1024
    private val window = FloatArray(n) { (0.5f - 0.5f * cos(2.0 * PI * it / (n - 1))).toFloat() }
    private val samples = FloatArray(n)
    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val out = FloatArray(bus.bands)
    private var fill = 0
    private var channels = 2
    private var lowBin = IntArray(bus.bands)
    private var highBin = IntArray(bus.bands)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        // 32 log-spaced bands between 40 Hz and 16 kHz (or Nyquist).
        val sr = inputAudioFormat.sampleRate.toFloat()
        val fMin = 40f
        val fMax = minOf(16_000f, sr / 2f - 1f)
        for (b in 0 until bus.bands) {
            val f0 = fMin * (fMax / fMin).pow(b / bus.bands.toFloat())
            val f1 = fMin * (fMax / fMin).pow((b + 1) / bus.bands.toFloat())
            val lo = floor(f0 * n / sr).toInt().coerceIn(1, n / 2 - 1)
            lowBin[b] = lo
            highBin[b] = max(lo + 1, ceil(f1 * n / sr).toInt()).coerceAtMost(n / 2)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        if (bus.enabled) {
            val read = inputBuffer.duplicate().order(inputBuffer.order())
            while (read.remaining() >= 2 * channels) {
                var sum = 0f
                repeat(channels) { sum += read.short.toFloat() }
                samples[fill++] = sum / channels / 32768f
                if (fill == n) { analyze(); fill = 0 }
            }
        }
        output.put(inputBuffer) // consumes the input unchanged
        output.flip()
    }

    override fun onFlush() { fill = 0 }
    override fun onReset() { fill = 0; bus.clear() }

    private fun analyze() {
        for (i in 0 until n) { re[i] = samples[i] * window[i]; im[i] = 0f }
        fft()
        for (b in 0 until bus.bands) {
            var peak = 0f
            for (k in lowBin[b] until highBin[b]) peak = max(peak, sqrt(re[k] * re[k] + im[k] * im[k]))
            val db = 20f * log10(peak / (n / 4f) + 1e-6f)
            out[b] = ((db + 75f) / 65f).coerceIn(0f, 1f)
        }
        bus.write(out)
    }

    /** In-place radix-2 FFT. */
    private fun fft() {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var cr = 1f
                var ci = 0f
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
