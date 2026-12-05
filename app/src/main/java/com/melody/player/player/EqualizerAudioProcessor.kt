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
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class EqualizerPreset(
    val id: String,
    val label: String,
    val bandGainsDb: List<Float>,
    val preampDb: Float = 0f,
)

/**
 * Software 10-band parametric/graphic biquad equalizer running directly in Media3's PCM
 * AudioSink pipeline (independent of Android's system Equalizer effect).
 *
 * Uses double-precision Direct Form II Transposed biquads for numerical stability at
 * sub-bass frequencies (31 Hz / 62 Hz):
 *  - Band 0 (31 Hz): Low-shelf (Q = 0.7071)
 *  - Bands 1..8 (62 Hz .. 8 kHz): Peaking EQ (Q = 1.414)
 *  - Band 9 (16 kHz): High-shelf (Q = 0.7071)
 */
@OptIn(UnstableApi::class)
internal class EqualizerAudioProcessor : BaseAudioProcessor() {

    private data class Params(
        val enabled: Boolean,
        val preampDb: Float,
        val bandGainsDb: FloatArray,
        val revision: Long,
    )

    @Volatile
    private var target = Params(
        enabled = false,
        preampDb = 0f,
        bandGainsDb = FloatArray(BAND_COUNT),
        revision = 0L,
    )

    private var appliedRevision = -1L
    private var sampleRate = 0
    private var channelCount = 0
    private var mix = 0f
    private var currentPreampLinear = 1.0
    private var targetPreampLinear = 1.0
    private var hasNonZeroBands = false

    // Per-band biquad coefficients (normalized so a0 == 1)
    private val b0 = DoubleArray(BAND_COUNT) { 1.0 }
    private val b1 = DoubleArray(BAND_COUNT)
    private val b2 = DoubleArray(BAND_COUNT)
    private val a1 = DoubleArray(BAND_COUNT)
    private val a2 = DoubleArray(BAND_COUNT)
    private val bandActive = BooleanArray(BAND_COUNT)

    // Per-channel, per-band Direct Form II Transposed state: [channel * BAND_COUNT + band]
    private var z1 = DoubleArray(0)
    private var z2 = DoubleArray(0)

    fun setParams(enabled: Boolean, preampDb: Float, bandGainsDb: FloatArray) {
        val clampedPreamp = preampDb.takeIf { it.isFinite() }?.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) ?: 0f
        val copy = FloatArray(BAND_COUNT) { index ->
            val raw = bandGainsDb.getOrNull(index) ?: 0f
            if (raw.isFinite()) raw.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) else 0f
        }
        val nextRev = target.revision + 1L
        target = Params(
            enabled = enabled,
            preampDb = clampedPreamp,
            bandGainsDb = copy,
            revision = nextRev,
        )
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
        val stateSize = (channelCount * BAND_COUNT).coerceAtLeast(0)
        if (z1.size != stateSize) {
            z1 = DoubleArray(stateSize)
            z2 = DoubleArray(stateSize)
        } else {
            z1.fill(0.0)
            z2.fill(0.0)
        }
        appliedRevision = -1L
        val current = target
        updateCoefficientsIfNeeded(current)
        mix = if (current.enabled && (hasNonZeroBands || abs(current.preampDb) >= EPSILON_DB)) 1f else 0f
        currentPreampLinear = targetPreampLinear
    }

    override fun onReset() {
        sampleRate = 0
        channelCount = 0
        appliedRevision = -1L
        mix = 0f
        currentPreampLinear = 1.0
        targetPreampLinear = 1.0
        z1 = DoubleArray(0)
        z2 = DoubleArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (!inputBuffer.hasRemaining()) {
            output.flip()
            return
        }

        val current = target
        if (sampleRate <= 0 || channelCount <= 0) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        updateCoefficientsIfNeeded(current)
        val shouldProcess = current.enabled && (hasNonZeroBands || abs(current.preampDb) >= EPSILON_DB)
        val targetMix = if (shouldProcess) 1f else 0f

        if (targetMix == 0f && mix <= 0f) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val chCount = channelCount
        val frameBytes = chCount * 2
        val rampStep = 1f / (sampleRate * 0.020f).coerceAtLeast(1f)
        val preampSmooth = 1.0 - kotlin.math.exp(-1.0 / (0.015 * sampleRate))

        while (inputBuffer.remaining() >= frameBytes) {
            if (mix != targetMix) {
                mix += (targetMix - mix).coerceIn(-rampStep, rampStep)
            }
            currentPreampLinear += (targetPreampLinear - currentPreampLinear) * preampSmooth
            val wetMix = mix.toDouble()
            val dryMix = 1.0 - wetMix

            for (ch in 0 until chCount) {
                val raw = ((inputBuffer.get().toInt() and 0xFF) or (inputBuffer.get().toInt() shl 8))
                    .toShort()
                    .toInt()
                val dry = raw / 32768.0
                var y = dry * currentPreampLinear
                val base = ch * BAND_COUNT

                if (hasNonZeroBands) {
                    for (band in 0 until BAND_COUNT) {
                        if (!bandActive[band]) continue
                        val idx = base + band
                        val x = y
                        val out = b0[band] * x + z1[idx]
                        z1[idx] = b1[band] * x - a1[band] * out + z2[idx]
                        z2[idx] = b2[band] * x - a2[band] * out
                        y = out
                    }
                }

                val blended = if (wetMix >= 0.9999) y else (dry * dryMix + y * wetMix)
                val limited = softLimit(blended)
                output.putShort((limited * 32768.0).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }

        if (targetMix == 0f && mix <= 0f) {
            z1.fill(0.0)
            z2.fill(0.0)
        }
        output.flip()
    }

    private fun updateCoefficientsIfNeeded(params: Params) {
        if (params.revision == appliedRevision) return
        appliedRevision = params.revision
        targetPreampLinear = 10.0.pow(params.preampDb.toDouble() / 20.0)

        val fs = sampleRate.toDouble()
        if (fs <= 0.0) return

        var anyBand = false
        for (i in 0 until BAND_COUNT) {
            val gainDb = params.bandGainsDb[i].toDouble()
            if (abs(gainDb) < EPSILON_DB) {
                bandActive[i] = false
                b0[i] = 1.0
                b1[i] = 0.0
                b2[i] = 0.0
                a1[i] = 0.0
                a2[i] = 0.0
                continue
            }
            anyBand = true
            bandActive[i] = true

            val fc = BAND_FREQUENCIES_HZ[i].toDouble().coerceAtMost(fs * 0.45)
            val w0 = 2.0 * PI * fc / fs
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val amp = 10.0.pow(gainDb / 40.0)

            when (i) {
                0 -> {
                    // Low-shelf filter for 31 Hz
                    val q = 0.7071067811865476
                    val alpha = sinW0 / (2.0 * q)
                    val twoSqrtAAlpha = 2.0 * sqrt(amp) * alpha
                    val rb0 = amp * ((amp + 1.0) - (amp - 1.0) * cosW0 + twoSqrtAAlpha)
                    val rb1 = 2.0 * amp * ((amp - 1.0) - (amp + 1.0) * cosW0)
                    val rb2 = amp * ((amp + 1.0) - (amp - 1.0) * cosW0 - twoSqrtAAlpha)
                    val ra0 = (amp + 1.0) + (amp - 1.0) * cosW0 + twoSqrtAAlpha
                    val ra1 = -2.0 * ((amp - 1.0) + (amp + 1.0) * cosW0)
                    val ra2 = (amp + 1.0) + (amp - 1.0) * cosW0 - twoSqrtAAlpha
                    val invA0 = 1.0 / ra0
                    b0[i] = rb0 * invA0
                    b1[i] = rb1 * invA0
                    b2[i] = rb2 * invA0
                    a1[i] = ra1 * invA0
                    a2[i] = ra2 * invA0
                }
                BAND_COUNT - 1 -> {
                    // High-shelf filter for 16 kHz
                    val q = 0.7071067811865476
                    val alpha = sinW0 / (2.0 * q)
                    val twoSqrtAAlpha = 2.0 * sqrt(amp) * alpha
                    val rb0 = amp * ((amp + 1.0) + (amp - 1.0) * cosW0 + twoSqrtAAlpha)
                    val rb1 = -2.0 * amp * ((amp - 1.0) + (amp + 1.0) * cosW0)
                    val rb2 = amp * ((amp + 1.0) + (amp - 1.0) * cosW0 - twoSqrtAAlpha)
                    val ra0 = (amp + 1.0) - (amp - 1.0) * cosW0 + twoSqrtAAlpha
                    val ra1 = 2.0 * ((amp - 1.0) - (amp + 1.0) * cosW0)
                    val ra2 = (amp + 1.0) - (amp - 1.0) * cosW0 - twoSqrtAAlpha
                    val invA0 = 1.0 / ra0
                    b0[i] = rb0 * invA0
                    b1[i] = rb1 * invA0
                    b2[i] = rb2 * invA0
                    a1[i] = ra1 * invA0
                    a2[i] = ra2 * invA0
                }
                else -> {
                    // Peaking EQ filter (1-octave bandwidth: Q = 1.414)
                    val q = 1.4142135623730951
                    val alpha = sinW0 / (2.0 * q)
                    val rb0 = 1.0 + alpha * amp
                    val rb1 = -2.0 * cosW0
                    val rb2 = 1.0 - alpha * amp
                    val ra0 = 1.0 + alpha / amp
                    val ra1 = -2.0 * cosW0
                    val ra2 = 1.0 - alpha / amp
                    val invA0 = 1.0 / ra0
                    b0[i] = rb0 * invA0
                    b1[i] = rb1 * invA0
                    b2[i] = rb2 * invA0
                    a1[i] = ra1 * invA0
                    a2[i] = ra2 * invA0
                }
            }
        }
        hasNonZeroBands = anyBand
    }

    private fun softLimit(x: Double): Double {
        val absX = abs(x)
        if (absX <= SOFT_KNEE_THRESHOLD) return x
        val excess = absX - SOFT_KNEE_THRESHOLD
        val headroom = 1.0 - SOFT_KNEE_THRESHOLD
        val compressed = SOFT_KNEE_THRESHOLD + headroom * tanh(excess / headroom)
        return if (x >= 0.0) compressed else -compressed
    }

    companion object {
        const val BAND_COUNT = 10
        const val MIN_GAIN_DB = -12f
        const val MAX_GAIN_DB = 12f
        private const val EPSILON_DB = 0.05
        private const val SOFT_KNEE_THRESHOLD = 0.94

        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
        )

        val BAND_LABELS = listOf(
            "31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k",
        )

        val FLAT_GAINS: List<Float> = List(BAND_COUNT) { 0f }

        val PRESETS: List<EqualizerPreset> = listOf(
            EqualizerPreset(
                id = "flat",
                label = "Flat",
                bandGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            ),
            EqualizerPreset(
                id = "bass_boost",
                label = "Bass Boost",
                bandGainsDb = listOf(5.5f, 4.5f, 3.0f, 1.5f, 0f, 0f, 0f, 0f, 0.5f, 0.5f),
                preampDb = -1.5f,
            ),
            EqualizerPreset(
                id = "treble_boost",
                label = "Treble",
                bandGainsDb = listOf(0f, 0f, 0f, 0f, 0.5f, 1.5f, 3.0f, 4.5f, 5.5f, 5.0f),
                preampDb = -1.5f,
            ),
            EqualizerPreset(
                id = "vocal",
                label = "Vocal",
                bandGainsDb = listOf(-2.0f, -1.5f, -0.5f, 1.0f, 3.0f, 4.0f, 3.5f, 1.5f, 0f, -1.0f),
                preampDb = -1.0f,
            ),
            EqualizerPreset(
                id = "rock",
                label = "Rock",
                bandGainsDb = listOf(4.0f, 3.0f, 1.5f, 0f, -1.0f, 0.5f, 2.0f, 3.5f, 4.0f, 3.5f),
                preampDb = -1.5f,
            ),
            EqualizerPreset(
                id = "pop",
                label = "Pop",
                bandGainsDb = listOf(-1.0f, 1.5f, 3.0f, 3.5f, 2.0f, 0f, -1.0f, 0.5f, 2.0f, 2.5f),
                preampDb = -1.0f,
            ),
            EqualizerPreset(
                id = "electronic",
                label = "Electronic",
                bandGainsDb = listOf(4.5f, 3.5f, 1.5f, 0f, -1.5f, 1.0f, 2.5f, 3.5f, 4.5f, 4.0f),
                preampDb = -2.0f,
            ),
            EqualizerPreset(
                id = "jazz",
                label = "Jazz",
                bandGainsDb = listOf(2.5f, 1.5f, 0.5f, 1.5f, -1.0f, -1.0f, 0.5f, 1.5f, 2.5f, 3.0f),
                preampDb = -1.0f,
            ),
            EqualizerPreset(
                id = "classical",
                label = "Classical",
                bandGainsDb = listOf(3.0f, 2.0f, 1.0f, 0f, 0f, 0f, -0.5f, 1.5f, 2.5f, 3.5f),
                preampDb = -1.0f,
            ),
            EqualizerPreset(
                id = "acoustic",
                label = "Acoustic",
                bandGainsDb = listOf(3.0f, 2.0f, 1.0f, 0.5f, 1.5f, 1.5f, 2.5f, 3.0f, 2.0f, 1.5f),
                preampDb = -1.0f,
            ),
            EqualizerPreset(
                id = "loudness",
                label = "Loudness",
                bandGainsDb = listOf(5.0f, 3.5f, 1.0f, 0f, -1.5f, -1.0f, 0.5f, 2.5f, 4.0f, 3.5f),
                preampDb = -2.0f,
            ),
        )

        fun findMatchingPreset(bandGainsDb: List<Float>, preampDb: Float): EqualizerPreset? {
            if (bandGainsDb.size != BAND_COUNT) return null
            return PRESETS.firstOrNull { preset ->
                abs(preset.preampDb - preampDb) <= 0.25f &&
                    preset.bandGainsDb.indices.all { i ->
                        abs(preset.bandGainsDb[i] - bandGainsDb[i]) <= 0.25f
                    }
            }
        }
    }
}
