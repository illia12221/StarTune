package com.fcs.startune.player

import android.content.res.AssetManager
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * True-stereo 4-channel partitioned overlap-save FFT convolver powered by
 * Joe0Bloggs's MIT-licensed EFOtech_MLV Binaural Room Impulse Responses:
 *   Ch 1 (0): Left speaker  -> Left ear  (hLL)
 *   Ch 2 (1): Left speaker  -> Right ear (hLR)
 *   Ch 3 (2): Right speaker -> Left ear  (hRL)
 *   Ch 4 (3): Right speaker -> Right ear (hRR)
 *
 * Output:
 *   outL = conv(inL, hLL) + conv(inR, hRL)
 *   outR = conv(inL, hLR) + conv(inR, hRR)
 *
 * Uses real-pair FFT packing (L + j*R) so each 512-sample stereo block requires only
 * 1 forward FFT and 1 inverse FFT of size 1024. Dry-path is aligned to each IR's direct
 * peak delay for phase-coherent mix blending and click-free toggling.
 */
@OptIn(UnstableApi::class)
internal class SpatialSurroundAudioProcessor(
    private val assets: AssetManager,
) : BaseAudioProcessor() {

    enum class RoomLevel(
        val id: Int,
        val label: String,
        val samplesLabel: String,
        val asset44k: String,
        val asset48k: String,
    ) {
        NEAR(0, "Near", "512", "efotech_mlv/mlv_00512_44k.wav", "efotech_mlv/mlv_00512_48k.wav"),
        STUDIO(1, "Studio", "2048", "efotech_mlv/mlv_02048_44k.wav", "efotech_mlv/mlv_02048_48k.wav"),
        ROOM(2, "Room", "4096", "efotech_mlv/mlv_04096_44k.wav", "efotech_mlv/mlv_04096_48k.wav"),
        FULL(3, "Full", "22000", "efotech_mlv/mlv_22000_44k.wav", "efotech_mlv/mlv_22000_48k.wav");

        companion object {
            fun fromId(id: Int): RoomLevel = entries.firstOrNull { it.id == id } ?: ROOM
        }
    }

    private data class Params(
        val enabled: Boolean,
        val level: Int,
        val mix: Float,
    )

    private data class IrCacheKey(val level: Int, val sampleRate: Int)

    @Volatile
    private var target = Params(enabled = false, level = DEFAULT_LEVEL, mix = DEFAULT_MIX)

    private val irCache = ConcurrentHashMap<IrCacheKey, PreparedIr>()
    private val loadingKeys = ConcurrentHashMap.newKeySet<IrCacheKey>()
    private val loaderExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "kokos-mlv-loader").apply { isDaemon = true }
    }

    private var convolver: TrueStereoConvolver? = null
    private var currentMix = 0f
    private var swapFade = 1f
    private var activeLevel = -1
    private var configuredSampleRate = 0

    // Staging buffer for incoming stereo PCM frames until a full BLOCK_SIZE block is ready
    private val inBufL = FloatArray(BLOCK_SIZE)
    private val inBufR = FloatArray(BLOCK_SIZE)
    private var inPos = 0

    // Peak-aligned dry delay line for seamless dry/wet mix and click-free transitions
    private val dryDelayBufL = FloatArray(MAX_DRY_DELAY)
    private val dryDelayBufR = FloatArray(MAX_DRY_DELAY)
    private var dryDelayIdx = 0

    // Stereo-linked transparent soft-knee limiter (prevents clipping on brickwalled tracks)
    private var limiterEnv = 0f
    private var limiterReleaseCoef = 0.9995f

    fun setParams(enabled: Boolean, level: Int, mix: Float) {
        val clampedLevel = level.coerceIn(MIN_LEVEL, MAX_LEVEL)
        val clampedMix = mix.coerceIn(MIN_MIX, MAX_MIX)
        target = Params(enabled = enabled, level = clampedLevel, mix = clampedMix)
        val sr = configuredSampleRate
        if (enabled && sr > 0) {
            requestIrLoad(clampedLevel, sr)
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if ((inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) &&
            (inputAudioFormat.channelCount == 2) &&
            (inputAudioFormat.sampleRate > 0)
        ) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }

    override fun onFlush(streamMetadata: StreamMetadata) {
        val sr = inputAudioFormat.sampleRate
        configuredSampleRate = sr
        inPos = 0
        dryDelayBufL.fill(0f)
        dryDelayBufR.fill(0f)
        dryDelayIdx = 0
        limiterEnv = 0f
        swapFade = 1f
        if (sr > 0) {
            limiterReleaseCoef = exp(-1.0 / (0.045 * sr)).toFloat()
            val (enabled, level, mix) = target
            currentMix = if (enabled) mix else 0f
            if (enabled) {
                val cached = irCache[IrCacheKey(level, sr)]
                if (cached != null) {
                    convolver = TrueStereoConvolver(cached)
                    activeLevel = level
                } else {
                    convolver = null
                    activeLevel = -1
                    requestIrLoad(level, sr)
                }
            } else {
                convolver?.clear()
            }
        } else {
            convolver = null
            activeLevel = -1
            currentMix = 0f
        }
    }

    override fun onQueueEndOfStream() {
        val conv = convolver ?: return
        if (inPos <= 0) return
        val remainingFrames = inPos
        for (i in remainingFrames until BLOCK_SIZE) {
            inBufL[i] = 0f
            inBufR[i] = 0f
        }
        val output = replaceOutputBuffer(remainingFrames * 4)
        conv.processBlock(inBufL, inBufR)
        val (enabled, _, mix) = target
        val targetMix = if (enabled) mix else 0f
        val rampStep = 1f / (configuredSampleRate * 0.030f).coerceAtLeast(1f)
        val dryDelay = conv.ir.directPeakDelay.coerceIn(0, MAX_DRY_DELAY - 1)
        emitFrames(
            output = output,
            count = remainingFrames,
            conv = conv,
            dryDelay = dryDelay,
            targetMix = targetMix,
            rampStep = rampStep,
            swapStep = rampStep,
        )
        inPos = 0
        output.flip()
    }

    override fun onReset() {
        convolver = null
        activeLevel = -1
        configuredSampleRate = 0
        inPos = 0
        currentMix = 0f
        swapFade = 1f
        dryDelayBufL.fill(0f)
        dryDelayBufR.fill(0f)
        dryDelayIdx = 0
        limiterEnv = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) {
            val empty = replaceOutputBuffer(0)
            empty.flip()
            return
        }

        val sr = configuredSampleRate
        val (enabled, desiredLevel, desiredMix) = target
        val targetMix = if (enabled) desiredMix else 0f

        if (sr > 0 && enabled && activeLevel != desiredLevel) {
            val ready = irCache[IrCacheKey(desiredLevel, sr)]
            if (ready != null) {
                convolver = TrueStereoConvolver(ready)
                activeLevel = desiredLevel
                swapFade = 0f
            } else {
                requestIrLoad(desiredLevel, sr)
            }
        }

        val conv = convolver
        // Pure zero-copy bypass when disabled (or waiting for initial IR load on first enable)
        if (conv == null || (targetMix == 0f && currentMix == 0f)) {
            if (inPos > 0) {
                val output = replaceOutputBuffer(inPos * 4 + inputBuffer.remaining())
                for (i in 0 until inPos) {
                    output.putShort((inBufL[i] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                    output.putShort((inBufR[i] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                }
                inPos = 0
                conv?.clear()
                dryDelayBufL.fill(0f)
                dryDelayBufR.fill(0f)
                dryDelayIdx = 0
                limiterEnv = 0f
                output.put(inputBuffer)
                output.flip()
                return
            }
            val output = replaceOutputBuffer(inputBuffer.remaining())
            output.put(inputBuffer)
            output.flip()
            return
        }

        val incomingFrames = inputBuffer.remaining() / 4
        val completeBlocks = (inPos + incomingFrames) / BLOCK_SIZE
        val output = replaceOutputBuffer(completeBlocks * BLOCK_SIZE * 4)

        val rampStep = 1f / (sr * 0.030f).coerceAtLeast(1f)
        val swapStep = 1f / (sr * 0.025f).coerceAtLeast(1f)
        val dryDelay = conv.ir.directPeakDelay.coerceIn(0, MAX_DRY_DELAY - 1)

        var remaining = incomingFrames
        while (remaining > 0) {
            val space = BLOCK_SIZE - inPos
            val toCopy = min(remaining, space)
            repeat(toCopy) {
                val rawL = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                val rawR = ((inputBuffer.get().toInt() and 255) or (inputBuffer.get().toInt() shl 8)).toShort().toInt()
                inBufL[inPos] = rawL / 32768f
                inBufR[inPos] = rawR / 32768f
                inPos++
            }
            remaining -= toCopy

            if (inPos == BLOCK_SIZE) {
                conv.processBlock(inBufL, inBufR)
                emitFrames(
                    output = output,
                    count = BLOCK_SIZE,
                    conv = conv,
                    dryDelay = dryDelay,
                    targetMix = targetMix,
                    rampStep = rampStep,
                    swapStep = swapStep,
                )
                inPos = 0
            }
        }

        if (targetMix == 0f && currentMix == 0f) {
            conv.clear()
            dryDelayBufL.fill(0f)
            dryDelayBufR.fill(0f)
            dryDelayIdx = 0
            limiterEnv = 0f
        }
        output.flip()
    }

    private fun emitFrames(
        output: ByteBuffer,
        count: Int,
        conv: TrueStereoConvolver,
        dryDelay: Int,
        targetMix: Float,
        rampStep: Float,
        swapStep: Float,
    ) {
        val wetL = conv.outL
        val wetR = conv.outR
        for (i in 0 until count) {
            currentMix += (targetMix - currentMix).coerceIn(-rampStep, rampStep)
            if (swapFade < 1f) {
                swapFade = (swapFade + swapStep).coerceAtMost(1f)
            }

            val rawDryL = inBufL[i]
            val rawDryR = inBufR[i]
            dryDelayBufL[dryDelayIdx] = rawDryL
            dryDelayBufR[dryDelayIdx] = rawDryR
            var readIdx = dryDelayIdx - dryDelay
            if (readIdx < 0) readIdx += MAX_DRY_DELAY
            val alignedDryL = dryDelayBufL[readIdx]
            val alignedDryR = dryDelayBufR[readIdx]
            if (++dryDelayIdx == MAX_DRY_DELAY) dryDelayIdx = 0

            val effectiveMix = currentMix * swapFade
            val mixedL = alignedDryL + (wetL[i] - alignedDryL) * effectiveMix
            val mixedR = alignedDryR + (wetR[i] - alignedDryR) * effectiveMix

            // Stereo-linked soft-knee headroom limiter (preserves stereo image on hot peaks)
            val peak = max(abs(mixedL), abs(mixedR))
            limiterEnv = if (peak > limiterEnv) {
                peak
            } else {
                limiterReleaseCoef * limiterEnv + (1f - limiterReleaseCoef) * peak
            }

            val finalL: Float
            val finalR: Float
            if (limiterEnv <= LIMITER_THRESHOLD) {
                finalL = mixedL
                finalR = mixedR
            } else {
                val excess = limiterEnv - LIMITER_THRESHOLD
                val headroom = 0.992f - LIMITER_THRESHOLD
                val targetPeak = LIMITER_THRESHOLD + headroom * (excess / (excess + headroom))
                val gain = targetPeak / limiterEnv
                finalL = mixedL * gain
                finalR = mixedR * gain
            }

            output.putShort((finalL * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            output.putShort((finalR * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
        }
    }

    private fun requestIrLoad(level: Int, sampleRate: Int) {
        val key = IrCacheKey(level, sampleRate)
        if (irCache.containsKey(key) || !loadingKeys.add(key)) return
        loaderExecutor.execute {
            try {
                val ir = loadAndPrepareIr(RoomLevel.fromId(level), sampleRate)
                if (ir != null) {
                    irCache[key] = ir
                }
            } catch (_: Exception) {
                // Keep playback uninterrupted if asset loading ever fails.
            } finally {
                loadingKeys.remove(key)
            }
        }
    }

    private fun loadAndPrepareIr(roomLevel: RoomLevel, targetSampleRate: Int): PreparedIr? {
        val files = listIrAssets(assets)
        val resolvedRoom = resolveRoomLevel(assets, roomLevel.id)
        val prefer44k = (targetSampleRate == 44100) || (targetSampleRate == 88200) || (targetSampleRate == 22050)
        val basePath = when {
            prefer44k && hasAsset(files, resolvedRoom.asset44k) -> resolvedRoom.asset44k
            hasAsset(files, resolvedRoom.asset48k) -> resolvedRoom.asset48k
            hasAsset(files, resolvedRoom.asset44k) -> resolvedRoom.asset44k
            else -> return null
        }
        val bytes = readIrAssetBytes(assets, files, basePath)
        val decoded = decodeFourChannelWav(bytes) ?: return null

        val channels: Array<FloatArray> = if (decoded.sampleRate == targetSampleRate) {
            decoded.channels
        } else {
            Array(4) { ch ->
                resampleIrCubic(decoded.channels[ch], decoded.sampleRate, targetSampleRate)
            }
        }

        // Trim near-silent trailing tail (< -86 dB) with a smooth 64-sample cosine fade-out
        val rawLength = channels[0].size
        var lastSignificant = 0
        for (i in rawLength - 1 downTo 0) {
            if (abs(channels[0][i]) > TAIL_TRIM_THRESHOLD ||
                abs(channels[1][i]) > TAIL_TRIM_THRESHOLD ||
                abs(channels[2][i]) > TAIL_TRIM_THRESHOLD ||
                abs(channels[3][i]) > TAIL_TRIM_THRESHOLD
            ) {
                lastSignificant = i
                break
            }
        }
        val trimmedLen = (lastSignificant + 65).coerceIn(BLOCK_SIZE, rawLength)
        val fadeStart = (trimmedLen - 64).coerceAtLeast(0)
        val trimmed = Array(4) { ch ->
            FloatArray(trimmedLen) { i ->
                val sample = channels[ch][i]
                if (i >= fadeStart) {
                    val t = (i - fadeStart).toFloat() / 64f
                    sample * (0.5f + 0.5f * cos(PI * t).toFloat())
                } else {
                    sample
                }
            }
        }

        // Measure direct-sound peak delay (average of LL and RR main peaks) for phase-aligned mix
        var peakIdxL = 0
        var peakValL = 0f
        var peakIdxR = 0
        var peakValR = 0f
        val searchLimit = min(trimmedLen, (targetSampleRate * 0.012f).roundToInt().coerceAtLeast(64))
        for (i in 0 until searchLimit) {
            val vL = abs(trimmed[0][i])
            if (vL > peakValL) {
                peakValL = vL
                peakIdxL = i
            }
            val vR = abs(trimmed[3][i])
            if (vR > peakValR) {
                peakValR = vR
                peakIdxR = i
            }
        }
        val directPeakDelay = ((peakIdxL + peakIdxR) / 2).coerceIn(0, MAX_DRY_DELAY - 1)

        // Precompute FFT spectra for all partitions of the 4 channels: [LL, LR, RL, RR]
        val numPartitions = (trimmedLen + BLOCK_SIZE - 1) / BLOCK_SIZE
        val fft = Radix2Fft(FFT_SIZE)
        val tmpRe = FloatArray(FFT_SIZE)
        val tmpIm = FloatArray(FFT_SIZE)

        val hLLRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hLLIm = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hLRRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hLRIm = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hRLRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hRLIm = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hRRRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        val hRRIm = Array(numPartitions) { FloatArray(FFT_BINS) }

        fun prepareChannelPartition(src: FloatArray, p: Int, dstRe: FloatArray, dstIm: FloatArray) {
            val offset = p * BLOCK_SIZE
            val count = min(BLOCK_SIZE, src.size - offset)
            for (i in 0 until count) tmpRe[i] = src[offset + i]
            for (i in count until FFT_SIZE) tmpRe[i] = 0f
            tmpIm.fill(0f)
            fft.transform(tmpRe, tmpIm, inverse = false)
            System.arraycopy(tmpRe, 0, dstRe, 0, FFT_BINS)
            System.arraycopy(tmpIm, 0, dstIm, 0, FFT_BINS)
        }

        for (p in 0 until numPartitions) {
            prepareChannelPartition(trimmed[0], p, hLLRe[p], hLLIm[p])
            prepareChannelPartition(trimmed[1], p, hLRRe[p], hLRIm[p])
            prepareChannelPartition(trimmed[2], p, hRLRe[p], hRLIm[p])
            prepareChannelPartition(trimmed[3], p, hRRRe[p], hRRIm[p])
        }

        return PreparedIr(
            numPartitions = numPartitions,
            directPeakDelay = directPeakDelay,
            hLLRe = hLLRe,
            hLLIm = hLLIm,
            hLRRe = hLRRe,
            hLRIm = hLRIm,
            hRLRe = hRLRe,
            hRLIm = hRLIm,
            hRRRe = hRRRe,
            hRRIm = hRRIm,
        )
    }

    private class DecodedWav(
        val sampleRate: Int,
        val channels: Array<FloatArray>,
    )

    private fun decodeFourChannelWav(bytes: ByteArray): DecodedWav? {
        if (bytes.size < 44) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null

        var audioFormat = 0
        var numChannels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val c0 = bytes[pos].toInt().toChar()
            val c1 = bytes[pos + 1].toInt().toChar()
            val c2 = bytes[pos + 2].toInt().toChar()
            val c3 = bytes[pos + 3].toInt().toChar()
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize < 0) break

            if (c0 == 'f' && c1 == 'm' && c2 == 't' && c3 == ' ' && pos + 24 <= bytes.size) {
                audioFormat = buf.getShort(pos + 8).toInt() and 0xFFFF
                numChannels = buf.getShort(pos + 10).toInt() and 0xFFFF
                sampleRate = buf.getInt(pos + 12)
                bitsPerSample = buf.getShort(pos + 22).toInt() and 0xFFFF
            } else if (c0 == 'd' && c1 == 'a' && c2 == 't' && c3 == 'a') {
                dataOffset = pos + 8
                dataSize = min(chunkSize, bytes.size - dataOffset)
                break
            }
            pos += 8 + chunkSize + (chunkSize and 1)
        }

        if (numChannels != 4 || sampleRate <= 0 || dataOffset < 0 || dataSize <= 0) return null
        val bytesPerSample = bitsPerSample / 8
        if (bytesPerSample <= 0) return null
        val frameBytes = numChannels * bytesPerSample
        val frameCount = dataSize / frameBytes
        if (frameCount <= 0) return null

        val channels = Array(4) { FloatArray(frameCount) }
        var readPos = dataOffset
        when {
            audioFormat == 1 && bitsPerSample == 32 -> {
                val scale = 1.0f / 2147483648.0f
                for (i in 0 until frameCount) {
                    for (ch in 0 until 4) {
                        channels[ch][i] = buf.getInt(readPos) * scale
                        readPos += 4
                    }
                }
            }
            audioFormat == 3 && bitsPerSample == 32 -> {
                for (i in 0 until frameCount) {
                    for (ch in 0 until 4) {
                        channels[ch][i] = buf.getFloat(readPos)
                        readPos += 4
                    }
                }
            }
            audioFormat == 1 && bitsPerSample == 16 -> {
                val scale = 1.0f / 32768.0f
                for (i in 0 until frameCount) {
                    for (ch in 0 until 4) {
                        channels[ch][i] = buf.getShort(readPos) * scale
                        readPos += 2
                    }
                }
            }
            else -> return null
        }

        return DecodedWav(sampleRate = sampleRate, channels = channels)
    }

    private fun resampleIrCubic(src: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val dstLen = (src.size / ratio).roundToInt().coerceAtLeast(1)
        val gainScale = ratio.toFloat() // Preserve unity convolution gain across sample-rate change
        val dst = FloatArray(dstLen)
        val last = src.size - 1
        for (i in 0 until dstLen) {
            val pos = i * ratio
            val idx = floor(pos).toInt()
            val t = (pos - idx).toFloat()
            val y0 = src[(idx - 1).coerceIn(0, last)]
            val y1 = src[idx.coerceIn(0, last)]
            val y2 = src[(idx + 1).coerceIn(0, last)]
            val y3 = src[(idx + 2).coerceIn(0, last)]
            // Catmull-Rom cubic Hermite interpolation
            val a0 = -0.5f * y0 + 1.5f * y1 - 1.5f * y2 + 0.5f * y3
            val a1 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3
            val a2 = -0.5f * y0 + 0.5f * y2
            val a3 = y1
            dst[i] = (((a0 * t + a1) * t + a2) * t + a3) * gainScale
        }
        return dst
    }

    private class PreparedIr(
        val numPartitions: Int,
        val directPeakDelay: Int,
        val hLLRe: Array<FloatArray>,
        val hLLIm: Array<FloatArray>,
        val hLRRe: Array<FloatArray>,
        val hLRIm: Array<FloatArray>,
        val hRLRe: Array<FloatArray>,
        val hRLIm: Array<FloatArray>,
        val hRRRe: Array<FloatArray>,
        val hRRIm: Array<FloatArray>,
    )

    private class TrueStereoConvolver(val ir: PreparedIr) {
        private val fft = Radix2Fft(FFT_SIZE)
        private val numPartitions = ir.numPartitions

        // Previous block saved for overlap-save input framing
        private val prevInL = FloatArray(BLOCK_SIZE)
        private val prevInR = FloatArray(BLOCK_SIZE)

        // Frequency-domain delay line (FDL) storing past input block spectra
        private val fdlLRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        private val fdlLIm = Array(numPartitions) { FloatArray(FFT_BINS) }
        private val fdlRRe = Array(numPartitions) { FloatArray(FFT_BINS) }
        private val fdlRIm = Array(numPartitions) { FloatArray(FFT_BINS) }
        private var fdlHead = 0

        // Working FFT & frequency-accumulator buffers (zero per-block allocation)
        private val fftRe = FloatArray(FFT_SIZE)
        private val fftIm = FloatArray(FFT_SIZE)
        private val accLRe = FloatArray(FFT_BINS)
        private val accLIm = FloatArray(FFT_BINS)
        private val accRRe = FloatArray(FFT_BINS)
        private val accRIm = FloatArray(FFT_BINS)

        val outL = FloatArray(BLOCK_SIZE)
        val outR = FloatArray(BLOCK_SIZE)

        fun processBlock(blockL: FloatArray, blockR: FloatArray) {
            // 1. Overlap-Save frame: [prevBlock, currentBlock], packed as L + j*R
            System.arraycopy(prevInL, 0, fftRe, 0, BLOCK_SIZE)
            System.arraycopy(blockL, 0, fftRe, BLOCK_SIZE, BLOCK_SIZE)
            System.arraycopy(prevInR, 0, fftIm, 0, BLOCK_SIZE)
            System.arraycopy(blockR, 0, fftIm, BLOCK_SIZE, BLOCK_SIZE)

            System.arraycopy(blockL, 0, prevInL, 0, BLOCK_SIZE)
            System.arraycopy(blockR, 0, prevInR, 0, BLOCK_SIZE)

            // 2. Single complex FFT computes both XL and XR spectra simultaneously
            fft.transform(fftRe, fftIm, inverse = false)

            // 3. Unpack real-pair spectra into current FDL slot
            val curLRe = fdlLRe[fdlHead]
            val curLIm = fdlLIm[fdlHead]
            val curRRe = fdlRRe[fdlHead]
            val curRIm = fdlRIm[fdlHead]

            curLRe[0] = fftRe[0]
            curLIm[0] = 0f
            curRRe[0] = fftIm[0]
            curRIm[0] = 0f

            curLRe[BLOCK_SIZE] = fftRe[BLOCK_SIZE]
            curLIm[BLOCK_SIZE] = 0f
            curRRe[BLOCK_SIZE] = fftIm[BLOCK_SIZE]
            curRIm[BLOCK_SIZE] = 0f

            for (k in 1 until BLOCK_SIZE) {
                val nk = FFT_SIZE - k
                val a = fftRe[k]
                val b = fftIm[k]
                val c = fftRe[nk]
                val d = fftIm[nk]
                curLRe[k] = 0.5f * (a + c)
                curLIm[k] = 0.5f * (b - d)
                curRRe[k] = 0.5f * (b + d)
                curRIm[k] = 0.5f * (c - a)
            }

            // 4. 4-channel true-stereo frequency-domain convolution across all partitions
            accLRe.fill(0f)
            accLIm.fill(0f)
            accRRe.fill(0f)
            accRIm.fill(0f)

            val hLLReAll = ir.hLLRe
            val hLLImAll = ir.hLLIm
            val hLRReAll = ir.hLRRe
            val hLRImAll = ir.hLRIm
            val hRLReAll = ir.hRLRe
            val hRLImAll = ir.hRLIm
            val hRRReAll = ir.hRRRe
            val hRRImAll = ir.hRRIm

            var slot = fdlHead
            for (p in 0 until numPartitions) {
                val xLRe = fdlLRe[slot]
                val xLIm = fdlLIm[slot]
                val xRRe = fdlRRe[slot]
                val xRIm = fdlRIm[slot]

                val hLLRe = hLLReAll[p]
                val hLLIm = hLLImAll[p]
                val hLRRe = hLRReAll[p]
                val hLRIm = hLRImAll[p]
                val hRLRe = hRLReAll[p]
                val hRLIm = hRLImAll[p]
                val hRRRe = hRRReAll[p]
                val hRRIm = hRRImAll[p]

                for (k in 0 until FFT_BINS) {
                    val xlR = xLRe[k]
                    val xlI = xLIm[k]
                    val xrR = xRRe[k]
                    val xrI = xRIm[k]

                    val llR = hLLRe[k]
                    val llI = hLLIm[k]
                    val rlR = hRLRe[k]
                    val rlI = hRLIm[k]
                    accLRe[k] += (xlR * llR - xlI * llI) + (xrR * rlR - xrI * rlI)
                    accLIm[k] += (xlR * llI + xlI * llR) + (xrR * rlI + xrI * rlR)

                    val lrR = hLRRe[k]
                    val lrI = hLRIm[k]
                    val rrR = hRRRe[k]
                    val rrI = hRRIm[k]
                    accRRe[k] += (xlR * lrR - xlI * lrI) + (xrR * rrR - xrI * rrI)
                    accRIm[k] += (xlR * lrI + xlI * lrR) + (xrR * rrI + xrI * rrR)
                }

                if (--slot < 0) slot = numPartitions - 1
            }

            if (++fdlHead == numPartitions) fdlHead = 0

            // 5. Pack YL + j*YR and run single inverse FFT
            fftRe[0] = accLRe[0]
            fftIm[0] = accRRe[0]
            fftRe[BLOCK_SIZE] = accLRe[BLOCK_SIZE]
            fftIm[BLOCK_SIZE] = accRRe[BLOCK_SIZE]

            for (k in 1 until BLOCK_SIZE) {
                val nk = FFT_SIZE - k
                val reL = accLRe[k]
                val imL = accLIm[k]
                val reR = accRRe[k]
                val imR = accRIm[k]
                fftRe[k] = reL - imR
                fftIm[k] = imL + reR
                fftRe[nk] = reL + imR
                fftIm[nk] = reR - imL
            }

            fft.transform(fftRe, fftIm, inverse = true)

            // 6. Overlap-Save valid output is the second half [BLOCK_SIZE .. FFT_SIZE-1]
            System.arraycopy(fftRe, BLOCK_SIZE, outL, 0, BLOCK_SIZE)
            System.arraycopy(fftIm, BLOCK_SIZE, outR, 0, BLOCK_SIZE)
        }

        fun clear() {
            prevInL.fill(0f)
            prevInR.fill(0f)
            for (p in 0 until numPartitions) {
                fdlLRe[p].fill(0f)
                fdlLIm[p].fill(0f)
                fdlRRe[p].fill(0f)
                fdlRIm[p].fill(0f)
            }
            fdlHead = 0
            outL.fill(0f)
            outR.fill(0f)
        }
    }

    private class Radix2Fft(private val n: Int) {
        private val bitRev = IntArray(n)
        private val cosTable = FloatArray(n / 2)
        private val sinTable = FloatArray(n / 2)

        init {
            val bits = Integer.numberOfTrailingZeros(n)
            for (i in 0 until n) {
                bitRev[i] = Integer.reverse(i) ushr (32 - bits)
            }
            val factor = 2.0 * PI / n
            for (i in 0 until n / 2) {
                val angle = i * factor
                cosTable[i] = cos(angle).toFloat()
                sinTable[i] = sin(angle).toFloat()
            }
        }

        fun transform(re: FloatArray, im: FloatArray, inverse: Boolean) {
            for (i in 0 until n) {
                val j = bitRev[i]
                if (j > i) {
                    val tr = re[i]
                    re[i] = re[j]
                    re[j] = tr
                    val ti = im[i]
                    im[i] = im[j]
                    im[j] = ti
                }
            }

            var size = 2
            while (size <= n) {
                val half = size ushr 1
                val tableStep = n / size
                var i = 0
                while (i < n) {
                    var k = 0
                    for (j in i until i + half) {
                        val wr = cosTable[k]
                        val wi = if (inverse) sinTable[k] else -sinTable[k]
                        val idx = j + half
                        val tr = re[idx] * wr - im[idx] * wi
                        val ti = re[idx] * wi + im[idx] * wr
                        re[idx] = re[j] - tr
                        im[idx] = im[j] - ti
                        re[j] += tr
                        im[j] += ti
                        k += tableStep
                    }
                    i += size
                }
                size = size shl 1
            }

            if (inverse) {
                val invN = 1.0f / n.toFloat()
                for (i in 0 until n) {
                    re[i] *= invN
                    im[i] *= invN
                }
            }
        }
    }

    companion object {
        const val MIN_LEVEL = 0
        const val MAX_LEVEL = 3
        const val DEFAULT_LEVEL = 0 // EFOtech MLV-00512 (Near)

        const val MIN_MIX = 0.20f
        const val MAX_MIX = 1.00f
        const val DEFAULT_MIX = 1.00f

        private const val ASSET_DIR = "efotech_mlv"
        private const val BLOCK_SIZE = 512
        private const val FFT_SIZE = BLOCK_SIZE * 2
        private const val FFT_BINS = BLOCK_SIZE + 1
        private const val MAX_DRY_DELAY = 512
        private const val TAIL_TRIM_THRESHOLD = 5e-5f // -86 dB
        private const val LIMITER_THRESHOLD = 0.90f

        @Volatile
        private var cachedAssetFiles: Set<String>? = null

        private fun listIrAssets(assets: AssetManager): Set<String> {
            cachedAssetFiles?.let { return it }
            val files = try {
                assets.list(ASSET_DIR)
                    ?.mapTo(HashSet()) { "$ASSET_DIR/$it" }
                    .orEmpty()
            } catch (_: Exception) {
                emptySet()
            }
            cachedAssetFiles = files
            return files
        }

        private fun hasAsset(files: Set<String>, path: String): Boolean =
            path in files || "${path}z" in files

        private fun readIrAssetBytes(assets: AssetManager, files: Set<String>, path: String): ByteArray {
            val gzPath = "${path}z"
            return if (gzPath in files) {
                assets.open(gzPath).use { raw ->
                    java.util.zip.GZIPInputStream(raw).use { it.readBytes() }
                }
            } else {
                assets.open(path).use { it.readBytes() }
            }
        }

        fun availableRoomLevels(assets: AssetManager): List<RoomLevel> {
            val files = listIrAssets(assets)
            return RoomLevel.entries.filter { hasAsset(files, it.asset48k) || hasAsset(files, it.asset44k) }
        }

        fun resolveRoomLevel(assets: AssetManager, id: Int): RoomLevel {
            val available = availableRoomLevels(assets)
            val requested = RoomLevel.fromId(id)
            return when {
                requested in available -> requested
                available.isNotEmpty() -> available.first()
                else -> requested
            }
        }
    }
}
