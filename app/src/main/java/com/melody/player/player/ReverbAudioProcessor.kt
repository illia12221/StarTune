package com.fcs.startune.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.withSign

/** Damped room reflections added to the original signal with a smoothed effect level. */
@OptIn(UnstableApi::class)
internal class ReverbAudioProcessor : BaseAudioProcessor() {
    @Volatile private var targetAmount = 0f
    private var amount = 0f
    private var channels = emptyArray<ReverbChannel>()

    fun setAmount(amount: Float) {
        targetAmount = amount.coerceIn(0f, 1f)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..2
        ) inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush(streamMetadata: StreamMetadata) {
        val rate = inputAudioFormat.sampleRate
        val channelCount = inputAudioFormat.channelCount
        channels = if (rate > 0 && channelCount in 1..2) {
            Array(channelCount) { ReverbChannel(rate, it) }
        } else {
            emptyArray()
        }
        amount = targetAmount
    }

    override fun onReset() {
        channels = emptyArray()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (!inputBuffer.hasRemaining()) {
            output.flip()
            return
        }
        val target = targetAmount
        if (target == 0f && amount == 0f) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val step = 1f / (inputAudioFormat.sampleRate * 0.025f).coerceAtLeast(1f)
        val frameBytes = channels.size * 2
        while (frameBytes > 0 && inputBuffer.remaining() >= frameBytes) {
            amount += (target - amount).coerceIn(-step, step)
            for (channel in channels) {
                val sample = ((inputBuffer.get().toInt() and 255) or
                    (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                val dry = sample / 32768f
                val reflection = channel.process(dry) * amount
                val value = dry + limitReflection(dry, reflection)
                output.putShort((value * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }
        if (target == 0f && amount == 0f) {
            channels.forEach { it.clear() }
        }
        output.flip()
    }

    private fun limitReflection(dry: Float, reflection: Float): Float {
        // Compress only the added signal as the sum approaches full scale.
        val headroom = if (reflection >= 0f) 32767f / 32768f - dry else 1f + dry
        val knee = headroom * 0.75f
        val excess = abs(reflection) - knee
        if (excess <= 0f) return reflection
        val remaining = headroom - knee
        return (knee + remaining * excess / (remaining + excess)).withSign(reflection)
    }

    private class ReverbChannel(rate: Int, channel: Int) {
        private val lowCutCoefficient = (1.0 - exp(-2.0 * PI * 150.0 / rate)).toFloat()
        private var lowFrequency = 0f
        private val combs = floatArrayOf(0.0297f, 0.0371f, 0.0411f, 0.0437f).map { delay ->
            val seconds = delay + channel * 0.0007f
            val feedback = 0.001f.pow(seconds / 1.25f)
            Comb((seconds * rate).roundToInt().coerceAtLeast(1), feedback)
        }.toTypedArray()
        private val diffusers = floatArrayOf(0.0073f, 0.005f, 0.0017f).map { delay ->
            Diffuser(((delay + channel * 0.0002f) * rate).roundToInt().coerceAtLeast(1))
        }.toTypedArray()

        fun process(input: Float): Float {
            lowFrequency += (input - lowFrequency) * lowCutCoefficient
            val filteredInput = input - lowFrequency
            var value = 0f
            for (comb in combs) value += comb.process(filteredInput)
            value *= 0.25f
            for (diffuser in diffusers) value = diffuser.process(value)
            return value
        }

        fun clear() {
            lowFrequency = 0f
            combs.forEach { it.clear() }
            diffusers.forEach { it.clear() }
        }
    }

    private class Comb(size: Int, private val feedback: Float) {
        private val buffer = FloatArray(size)
        private var index = 0
        private var filtered = 0f

        fun process(input: Float): Float {
            val delayed = buffer[index]
            filtered += (delayed - filtered) * 0.65f
            buffer[index] = input + filtered * feedback
            if (++index == buffer.size) index = 0
            return delayed
        }

        fun clear() {
            buffer.fill(0f)
            index = 0
            filtered = 0f
        }
    }

    private class Diffuser(size: Int) {
        private val buffer = FloatArray(size)
        private var index = 0

        fun process(input: Float): Float {
            val delayed = buffer[index]
            val output = delayed - input * 0.5f
            buffer[index] = input + output * 0.5f
            if (++index == buffer.size) index = 0
            return output
        }

        fun clear() {
            buffer.fill(0f)
            index = 0
        }
    }
}
