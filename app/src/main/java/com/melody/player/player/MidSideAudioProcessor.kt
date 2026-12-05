package com.fcs.startune.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** Stereo M/S matrix with a short gain ramp to avoid clicks during live adjustments. */
@OptIn(UnstableApi::class)
internal class MidSideAudioProcessor : BaseAudioProcessor() {
    private data class Gains(val mid: Float, val side: Float)

    @Volatile private var target = Gains(1f, 1f)
    private var currentMid = 1f
    private var currentSide = 1f

    fun setGains(mid: Float, side: Float) {
        target = Gains(mid.coerceIn(0f, 1f), side.coerceIn(0f, 1f))
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }

    override fun onFlush() {
        val gains = target
        currentMid = gains.mid
        currentSide = gains.side
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val gains = target
        val rampStep = 1f / (inputAudioFormat.sampleRate * 0.015f).coerceAtLeast(1f)
        while (inputBuffer.remaining() >= 4) {
            currentMid += (gains.mid - currentMid).coerceIn(-rampStep, rampStep)
            currentSide += (gains.side - currentSide).coerceIn(-rampStep, rampStep)
            // PCM is little endian regardless of the caller's buffer byte order.
            val left = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
            val right = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
            val mid = (left + right) * 0.5f * currentMid
            val side = (left - right) * 0.5f * currentSide
            output.putShort((mid + side).roundToInt().coerceIn(-32768, 32767).toShort())
            output.putShort((mid - side).roundToInt().coerceIn(-32768, 32767).toShort())
        }
        output.flip()
    }
}
