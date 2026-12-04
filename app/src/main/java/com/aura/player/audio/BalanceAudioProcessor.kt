package com.aura.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/** Real left/right balance applied to the decoded PCM stream (16-bit stereo; other formats pass through untouched). */
@OptIn(UnstableApi::class)
class BalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile private var left = 1f
    @Volatile private var right = 1f

    fun setBalance(balance: Float) {
        val b = balance.coerceIn(-1f, 1f)
        left = if (b > 0f) 1f - b else 1f
        right = if (b < 0f) 1f + b else 1f
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val l = left
        val r = right
        while (inputBuffer.remaining() >= 4) {
            val a = inputBuffer.short
            val b = inputBuffer.short
            out.putShort((a * l).toInt().coerceIn(-32768, 32767).toShort())
            out.putShort((b * r).toInt().coerceIn(-32768, 32767).toShort())
        }
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }
}
