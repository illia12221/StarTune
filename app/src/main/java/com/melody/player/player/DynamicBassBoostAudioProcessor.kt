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
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Frequency-tracking Dynamic Bass Boost inspired by JamesDSP's DBB algorithm:
 * decimates mono input to ~500 Hz via a Butterworth anti-aliasing filter, analyzes
 * low-frequency bins with a 16-point Fast Hartley Transform, smoothly tracks the
 * dominant bass peak and prominence, and applies a delay-compensated 2nd-order
 * TPT State-Variable peak filter with soft-knee output headroom protection.
 */
@OptIn(UnstableApi::class)
internal class DynamicBassBoostAudioProcessor : BaseAudioProcessor() {

    private data class Params(val enabled: Boolean, val maxGainDb: Float)

    @Volatile
    private var target = Params(enabled = false, maxGainDb = DEFAULT_MAX_GAIN_DB)

    private var mix = 0f
    private var engine: DbbEngine? = null

    fun setParams(enabled: Boolean, maxGainDb: Float) {
        val clamped = maxGainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        target = Params(enabled = enabled, maxGainDb = clamped)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..2 &&
            inputAudioFormat.sampleRate > 0
        ) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }

    override fun onFlush(streamMetadata: StreamMetadata) {
        val rate = inputAudioFormat.sampleRate
        val channels = inputAudioFormat.channelCount
        val current = target
        engine = if (rate > 0 && channels in 1..2) {
            DbbEngine(rate.toDouble(), channels).also { it.maxGainDb = current.maxGainDb }
        } else {
            null
        }
        mix = if (current.enabled) 1f else 0f
    }

    override fun onReset() {
        engine = null
        mix = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (!inputBuffer.hasRemaining()) {
            output.flip()
            return
        }

        val current = target
        val targetMix = if (current.enabled) 1f else 0f
        val dbb = engine
        if (dbb == null || (targetMix == 0f && mix == 0f)) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        dbb.maxGainDb = current.maxGainDb
        val channelCount = dbb.channelCount
        val frameBytes = channelCount * 2
        val rampStep = 1f / (inputAudioFormat.sampleRate * 0.025f).coerceAtLeast(1f)

        while (inputBuffer.remaining() >= frameBytes) {
            mix += (targetMix - mix).coerceIn(-rampStep, rampStep)
            if (channelCount == 2) {
                val rawL = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                val rawR = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                val dryL = rawL / 32768f
                val dryR = rawR / 32768f
                dbb.processStereo(dryL, dryR)
                val outL = dbb.limitSample(dbb.delayedL + (dbb.outL - dbb.delayedL) * mix)
                val outR = dbb.limitSample(dbb.delayedR + (dbb.outR - dbb.delayedR) * mix)
                output.putShort((outL * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                output.putShort((outR * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            } else {
                val raw = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                val dry = raw / 32768f
                dbb.processMono(dry)
                val out = dbb.limitSample(dbb.delayedL + (dbb.outL - dbb.delayedL) * mix)
                output.putShort((out * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }

        if (targetMix == 0f && mix == 0f) {
            dbb.clear()
        }
        output.flip()
    }

    private class DbbEngine(
        private val fs: Double,
        val channelCount: Int,
    ) {
        var maxGainDb: Float = DEFAULT_MAX_GAIN_DB

        // Decimation down to ~500 Hz matching JamesDSP's DBBParam
        private val factor = (fs / 500.0).roundToInt().coerceIn(1, 512)
        private val trueTargetFs = fs / factor
        private val downsampler = ButterworthDownsampler(factor)
        private var downsamplerPos = 0

        // 16-sample decimated ring & 16-point Hartley transform scratch buffer
        private val decimatedLine = FloatArray(16)
        private val fhtBuf = FloatArray(16)
        private val binFreq = FloatArray(9) { i -> (i * (trueTargetFs / 16.0)).toFloat() }

        // Exponential smoothing coefficients (matching JamesDSP's 0.5 ms / 2.0 ms factors per hop)
        private val maxSmoothingFactor = (1.0 - exp(-1.0 / (0.0005 * fs))).toFloat()
        private val minusMaxSmoothingFactor = 1f - maxSmoothingFactor
        private val gainSmoothingFactor = (1.0 - exp(-1.0 / (0.0020 * fs))).toFloat()
        private val minusGainSmoothingFactor = 1f - gainSmoothingFactor

        private var smoothMaxFreq = 60f
        private var boostDb = 0f

        // Delay compensation so detected bass peak aligns with SVF boost
        private val delayLag = factor + (0.0020 * fs).roundToInt()
        private val delayL = IntegerDelayLine((delayLag + 16).coerceAtLeast(1024), delayLag)
        private val delayR = IntegerDelayLine((delayLag + 16).coerceAtLeast(1024), delayLag)

        // 2nd-order Topology-Preserving Transform State Variable Peak Filter (Q = resonanceToQ(0.75) = 2.0)
        private val svfL = StateVariablePeakFilter()
        private val svfR = StateVariablePeakFilter()

        // Transparent soft-knee output limiter (prevents digital clipping at high dB boosts)
        private val limiterThreshold = 0.90f
        private val limiterReleaseCoef = exp(-1.0 / (0.065 * fs)).toFloat()
        private var limiterEnv = 0f

        var delayedL = 0f
            private set
        var delayedR = 0f
            private set
        var outL = 0f
            private set
        var outR = 0f
            private set

        init {
            refreshFilter(smoothMaxFreq, 0f)
        }

        fun processStereo(xL: Float, xR: Float) {
            analyzeMono((xL + xR) * 0.5f)
            delayedL = delayL.process(xL)
            delayedR = delayR.process(xR)
            outL = svfL.process(delayedL)
            outR = svfR.process(delayedR)
        }

        fun processMono(x: Float) {
            analyzeMono(x)
            delayedL = delayL.process(x)
            outL = svfL.process(delayedL)
        }

        fun limitSample(sample: Float): Float {
            val mag = abs(sample)
            val over = (mag - limiterThreshold).coerceAtLeast(0f)
            limiterEnv = if (over > limiterEnv) {
                over
            } else {
                limiterEnv * limiterReleaseCoef
            }
            val gain = if (limiterEnv > 1e-6f) {
                limiterThreshold / (limiterThreshold + limiterEnv)
            } else {
                1f
            }
            val scaled = sample * gain
            // Soft saturation safety net near full scale
            return if (abs(scaled) > 0.985f) {
                val sign = if (scaled >= 0f) 1f else -1f
                val excess = abs(scaled) - 0.985f
                sign * (0.985f + 0.014f * (excess / (0.014f + excess)))
            } else {
                scaled
            }
        }

        fun clear() {
            downsampler.clear()
            downsamplerPos = 0
            decimatedLine.fill(0f)
            fhtBuf.fill(0f)
            smoothMaxFreq = 60f
            boostDb = 0f
            delayL.clear()
            delayR.clear()
            svfL.clear()
            svfR.clear()
            limiterEnv = 0f
            refreshFilter(smoothMaxFreq, 0f)
        }

        private fun analyzeMono(monoSample: Float) {
            val decimated = downsampler.push(monoSample)
            downsamplerPos++
            if (downsamplerPos < factor) return
            downsamplerPos = 0

            for (i in 15 downTo 1) {
                decimatedLine[i] = decimatedLine[i - 1]
            }
            decimatedLine[0] = decimated

            // Bit-reversed ordering for 16-point FHT
            fhtBuf[0] = decimatedLine[0]
            fhtBuf[8] = decimatedLine[1]
            fhtBuf[4] = decimatedLine[2]
            fhtBuf[12] = decimatedLine[3]
            fhtBuf[2] = decimatedLine[4]
            fhtBuf[10] = decimatedLine[5]
            fhtBuf[6] = decimatedLine[6]
            fhtBuf[14] = decimatedLine[7]
            fhtBuf[1] = decimatedLine[8]
            fhtBuf[9] = decimatedLine[9]
            fhtBuf[5] = decimatedLine[10]
            fhtBuf[13] = decimatedLine[11]
            fhtBuf[3] = decimatedLine[12]
            fhtBuf[11] = decimatedLine[13]
            fhtBuf[7] = decimatedLine[14]
            fhtBuf[15] = decimatedLine[15]

            fht16(fhtBuf)

            // Inspect bass bins 1..8 (~31 Hz .. ~250 Hz), ignoring DC bin 0 for center frequency
            var peakMax = -1f
            var peakMin = Float.MAX_VALUE
            var currentMaxFreq = binFreq[2]
            var maxDb = -120f
            var minDb = -120f

            for (i in 1..8) {
                val symIdx = 16 - i
                val lr = (fhtBuf[i] + fhtBuf[symIdx]) * 0.5f
                val li = (fhtBuf[i] - fhtBuf[symIdx]) * 0.5f
                val magnitude = sqrt(lr * lr + li * li)
                if (magnitude > peakMax) {
                    peakMax = magnitude
                    currentMaxFreq = binFreq[i]
                    maxDb = 20f * log10(magnitude + 1e-7f)
                }
                if (magnitude < peakMin) {
                    peakMin = magnitude
                    minDb = 20f * log10(magnitude + 1e-7f)
                }
            }

            // Ignore near-silence noise floor so silent passages stay flat
            val rawGain = if (peakMax < 1e-4f) {
                0f
            } else {
                (maxDb - minDb).coerceIn(0f, maxGainDb)
            }

            boostDb = rawGain * gainSmoothingFactor + boostDb * minusGainSmoothingFactor
            val clampedFreq = currentMaxFreq.coerceIn(28f, 220f)
            smoothMaxFreq = clampedFreq * maxSmoothingFactor + smoothMaxFreq * minusMaxSmoothingFactor
            refreshFilter(smoothMaxFreq, boostDb)
        }

        private fun refreshFilter(cutoffHz: Float, gainDb: Float) {
            val gainLinear = 10.0.pow(gainDb / 20.0)
            svfL.update(fs, cutoffHz.toDouble(), SVF_Q, gainLinear)
            svfR.copyCoeffsFrom(svfL)
        }
    }

    /** 4th-order Butterworth cascaded SOS anti-aliasing low-pass filter (Double precision). */
    private class ButterworthDownsampler(factor: Int) {
        private val a1 = DoubleArray(STAGES)
        private val a2 = DoubleArray(STAGES)
        private val yn = DoubleArray(STAGES)
        private val yn1 = DoubleArray(STAGES)
        private val yn2 = DoubleArray(STAGES)
        private var xn1 = 0.0
        private var xn2 = 0.0
        private val overallGain: Double

        init {
            // Exact bilinear-transform Butterworth design matching JamesDSP's digitalFilters.c
            val fs = 2.0 * factor
            val cutoff = 0.89
            val wc = 2.0 * tan(PI * cutoff / fs)
            val order = STAGES * 2
            val poleRe = DoubleArray(order)
            val poleIm = DoubleArray(order)

            var idx = 0
            for (k in 0 until STAGES) {
                val theta = (2 * k + 1) * PI / (2 * order)
                val r = -sin(theta) * wc
                val im = cos(theta) * wc
                poleRe[idx] = r
                poleIm[idx] = im
                poleRe[idx + 1] = r
                poleIm[idx + 1] = -im
                idx += 2
            }

            val preBltGain = wc.pow(order)
            var gain = preBltGain
            for (i in 0 until order) {
                val sRe = poleRe[i]
                val sIm = poleIm[i]
                val numRe = 2.0 + sRe
                val numIm = sIm
                val denRe = 2.0 - sRe
                val denIm = -sIm
                val denMagSq = denRe * denRe + denIm * denIm
                poleRe[i] = (numRe * denRe + numIm * denIm) / denMagSq
                poleIm[i] = (numIm * denRe - numRe * denIm) / denMagSq
                gain *= sqrt(denMagSq)
            }
            overallGain = preBltGain * (preBltGain / gain)

            for (s in 0 until STAGES) {
                val i = s * 2
                val b1 = -(poleRe[i] + poleRe[i + 1])
                val b2 = poleRe[i] * poleRe[i + 1] - poleIm[i] * poleIm[i + 1]
                a1[s] = -b1
                a2[s] = -b2
            }
        }

        fun push(sample: Float): Float {
            val xn = sample.toDouble()
            val y0 = xn + 2.0 * xn1 + xn2 + a1[0] * yn1[0] + a2[0] * yn2[0]
            val y1 = y0 + 2.0 * yn1[0] + yn2[0] + a1[1] * yn1[1] + a2[1] * yn2[1]
            yn[0] = y0
            yn[1] = y1
            yn2[0] = yn1[0]
            yn1[0] = y0
            yn2[1] = yn1[1]
            yn1[1] = y1
            xn2 = xn1
            xn1 = xn
            return (y1 * overallGain).toFloat()
        }

        fun clear() {
            yn.fill(0.0)
            yn1.fill(0.0)
            yn2.fill(0.0)
            xn1 = 0.0
            xn2 = 0.0
        }

        companion object {
            private const val STAGES = 2
        }
    }

    private class IntegerDelayLine(size: Int, lag: Int) {
        private val buf = FloatArray(size)
        private var inPoint = 0
        private var outPoint = 0

        init {
            val clampedLag = lag.coerceIn(0, size - 1)
            outPoint = (inPoint - clampedLag + size) % size
        }

        fun process(sample: Float): Float {
            buf[inPoint] = sample
            if (++inPoint == buf.size) inPoint = 0
            val out = buf[outPoint]
            if (++outPoint == buf.size) outPoint = 0
            return out
        }

        fun clear() {
            buf.fill(0f)
        }
    }

    /** 2nd-order Topology-Preserving Transform State Variable Peak Filter (time-varying safe). */
    private class StateVariablePeakFilter {
        private var gCoeff = 0f
        private var kCoeff = 0f
        private var pre1 = 0f
        private var pre2 = 1f
        private var pre3 = 0f
        private var z1 = 0f
        private var z2 = 0f

        fun update(fs: Double, cutoffFreq: Double, q: Double, linearGain: Double) {
            val g = tan(PI * cutoffFreq / fs)
            val r = 1.0 / (2.0 * q)
            gCoeff = g.toFloat()
            kCoeff = (linearGain - 1.0).toFloat()
            pre1 = (2.0 * r + g).toFloat()
            pre2 = (1.0 / (1.0 + 2.0 * r * g + g * g)).toFloat()
            pre3 = (2.0 * r).toFloat()
        }

        fun copyCoeffsFrom(other: StateVariablePeakFilter) {
            gCoeff = other.gCoeff
            kCoeff = other.kCoeff
            pre1 = other.pre1
            pre2 = other.pre2
            pre3 = other.pre3
        }

        fun process(x: Float): Float {
            val hp = (x - pre1 * z1 - z2) * pre2
            val bp = hp * gCoeff + z1
            val lp = bp * gCoeff + z2
            val ubp = pre3 * bp
            val peak = x + ubp * kCoeff
            z1 = gCoeff * hp + bp
            z2 = gCoeff * bp + lp
            return peak
        }

        fun clear() {
            z1 = 0f
            z2 = 0f
        }
    }

    companion object {
        const val MIN_GAIN_DB = 3f
        const val MAX_GAIN_DB = 15f
        const val DEFAULT_MAX_GAIN_DB = 5f
        private const val SVF_Q = 2.0 // resonanceToQ(0.75) from JamesDSP

        private fun fht16(a: FloatArray) {
            var alpha = a[0]; var beta = a[1]; var beta2 = a[2]; var alpha1 = a[3]
            var alpha2 = alpha + beta; var y1 = alpha - beta; var y2 = beta2 + alpha1; var y3 = beta2 - alpha1
            a[0] = alpha2 + y2; a[2] = alpha2 - y2; a[1] = y1 + y3; a[3] = y1 - y3

            alpha = a[4]; beta = a[5]; beta2 = a[6]; alpha1 = a[7]
            alpha2 = alpha + beta; y1 = alpha - beta; y2 = beta2 + alpha1; y3 = beta2 - alpha1
            a[4] = alpha2 + y2; a[6] = alpha2 - y2; a[5] = y1 + y3; a[7] = y1 - y3

            alpha = a[8]; beta = a[9]; beta2 = a[10]; alpha1 = a[11]
            alpha2 = alpha + beta; y1 = alpha - beta; y2 = beta2 + alpha1; y3 = beta2 - alpha1
            a[8] = alpha2 + y2; a[10] = alpha2 - y2; a[9] = y1 + y3; a[11] = y1 - y3

            alpha = a[12]; beta = a[13]; beta2 = a[14]; alpha1 = a[15]
            alpha2 = alpha + beta; y1 = alpha - beta; y2 = beta2 + alpha1; y3 = beta2 - alpha1
            a[12] = alpha2 + y2; a[14] = alpha2 - y2; a[13] = y1 + y3; a[15] = y1 - y3

            alpha = a[0]; beta = a[4]; a[0] = alpha + beta; a[4] = alpha - beta
            alpha = a[2]; beta = a[6]; a[2] = alpha + beta; a[6] = alpha - beta
            alpha = a[1]; beta = 0.707106769f * (a[5] + a[7]); beta2 = 0.707106769f * (a[5] - a[7])
            a[1] = alpha + beta; a[5] = alpha - beta
            alpha = a[3]; a[3] = alpha + beta2; a[7] = alpha - beta2

            alpha = a[8]; beta = a[12]; a[8] = alpha + beta; a[12] = alpha - beta
            alpha = a[10]; beta = a[14]; a[10] = alpha + beta; a[14] = alpha - beta
            alpha = a[9]; beta = 0.707106769f * (a[13] + a[15]); beta2 = 0.707106769f * (a[13] - a[15])
            a[9] = alpha + beta; a[13] = alpha - beta
            alpha = a[11]; a[11] = alpha + beta2; a[15] = alpha - beta2

            alpha = a[0]; beta = a[8]; a[0] = alpha + beta; a[8] = alpha - beta
            alpha = a[4]; beta = a[12]; a[4] = alpha + beta; a[12] = alpha - beta

            alpha1 = a[1]; alpha2 = a[7]
            beta = a[9] * 0.923879504f + a[15] * 0.382683426f
            beta2 = a[9] * 0.382683426f - a[15] * 0.923879504f
            a[1] = alpha1 + beta; a[9] = alpha1 - beta
            a[7] = alpha2 + beta2; a[15] = alpha2 - beta2

            alpha1 = a[10] * 0.707106769f; alpha2 = a[14] * 0.707106769f
            beta = alpha1 + alpha2; beta2 = alpha1 - alpha2
            alpha1 = a[2]; alpha2 = a[6]
            a[2] = alpha1 + beta; a[10] = alpha1 - beta
            a[6] = alpha2 + beta2; a[14] = alpha2 - beta2

            alpha1 = a[3]; alpha2 = a[5]
            beta = a[11] * 0.382683426f + a[13] * 0.923879504f
            beta2 = a[11] * 0.923879504f - a[13] * 0.382683426f
            a[3] = alpha1 + beta; a[11] = alpha1 - beta
            a[5] = alpha2 + beta2; a[13] = alpha2 - beta2
        }
    }
}
