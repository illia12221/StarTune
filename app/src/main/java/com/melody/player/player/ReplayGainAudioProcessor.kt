package com.fcs.startune.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

internal data class ReplayGainTags(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null,
) {
    fun mergeWith(other: ReplayGainTags): ReplayGainTags = ReplayGainTags(
        trackGainDb = trackGainDb ?: other.trackGainDb,
        albumGainDb = albumGainDb ?: other.albumGainDb,
        trackPeak = trackPeak ?: other.trackPeak,
        albumPeak = albumPeak ?: other.albumPeak,
    )
}

/**
 * Software ReplayGain volume normalization stage running in Media3's PCM AudioSink.
 * Supports both attenuation (-dB) and boost (+dB) with peak-based clipping protection
 * and click-free gain ramping.
 */
@OptIn(UnstableApi::class)
internal class ReplayGainAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var targetGainLinear = 1f

    private var currentGainLinear = 1f
    private var sampleRate = 0
    private var channelCount = 0

    fun setTargetGainLinear(gainLinear: Float) {
        val safe = if (gainLinear.isFinite()) gainLinear.coerceIn(MIN_LINEAR_GAIN, MAX_LINEAR_GAIN) else 1f
        targetGainLinear = safe
    }

    fun setTargetGainDb(gainDb: Float?, peak: Float? = null, preventClipping: Boolean = true) {
        if (gainDb == null || !gainDb.isFinite()) {
            targetGainLinear = 1f
            return
        }
        var linear = 10.0.pow(gainDb.toDouble() / 20.0).toFloat()
        if (preventClipping && peak != null && peak.isFinite() && peak > 0f && linear * peak > 1f) {
            linear = 1f / peak
        }
        setTargetGainLinear(linear)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..8 &&
            inputAudioFormat.sampleRate > 0
        ) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }

    override fun onFlush(streamMetadata: StreamMetadata) {
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        currentGainLinear = targetGainLinear
    }

    override fun onReset() {
        sampleRate = 0
        channelCount = 0
        currentGainLinear = 1f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (!inputBuffer.hasRemaining()) {
            output.flip()
            return
        }

        val target = targetGainLinear
        if (sampleRate <= 0 || channelCount <= 0 ||
            (abs(target - 1f) < EPSILON && abs(currentGainLinear - 1f) < EPSILON)
        ) {
            currentGainLinear = 1f
            output.put(inputBuffer)
            output.flip()
            return
        }

        val chCount = channelCount
        val frameBytes = chCount * 2
        // Smooth linear ramp (~15 ms for full unity step) to eliminate clicks on track transitions
        val rampStep = 1f / (sampleRate * 0.015f).coerceAtLeast(1f)

        while (inputBuffer.remaining() >= frameBytes) {
            if (currentGainLinear != target) {
                currentGainLinear += (target - currentGainLinear).coerceIn(-rampStep, rampStep)
            }
            val gain = currentGainLinear
            for (ch in 0 until chCount) {
                val raw = ((inputBuffer.get().toInt() and 0xFF) or (inputBuffer.get().toInt() shl 8))
                    .toShort()
                    .toInt()
                val scaled = (raw / 32768f) * gain
                val limited = softLimit(scaled)
                output.putShort((limited * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }
        output.flip()
    }

    private fun softLimit(x: Float): Float {
        val absX = abs(x)
        if (absX <= SOFT_KNEE) return x
        val excess = absX - SOFT_KNEE
        val headroom = 1f - SOFT_KNEE
        val compressed = SOFT_KNEE + headroom * tanh((excess / headroom).toDouble()).toFloat()
        return if (x >= 0f) compressed else -compressed
    }

    companion object {
        private const val MIN_LINEAR_GAIN = 0.0316f // ~ -30 dB
        private const val MAX_LINEAR_GAIN = 3.981f  // ~ +12 dB
        private const val EPSILON = 0.0005f
        private const val SOFT_KNEE = 0.96f

        fun parseGainDb(raw: String?): Float? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim()
                .removeSuffix("dB")
                .removeSuffix("db")
                .removeSuffix("DB")
                .trim()
                .replace(',', '.')
            return cleaned.toFloatOrNull()?.takeIf { it.isFinite() && it in -40f..40f }
        }

        fun parsePeak(raw: String?): Float? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().replace(',', '.')
            return cleaned.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f && it <= 4f }
        }

        /**
         * Opus R128_*_GAIN tags are stored as Q7.8 signed integer dB relative to -23 LUFS.
         * Standard ReplayGain reference is -18 LUFS (+5 dB difference).
         */
        fun parseR128GainDb(raw: String?): Float? {
            val q78 = raw?.trim()?.toIntOrNull() ?: return null
            val db = (q78 / 256f) + 5f
            return db.takeIf { it.isFinite() && it in -40f..40f }
        }
    }
}
