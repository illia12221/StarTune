package com.fcs.startune.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private sealed interface ArtworkSeedCacheEntry {
    data object Unavailable : ArtworkSeedCacheEntry
    data object Monochrome : ArtworkSeedCacheEntry
    data class Chromatic(val hue: Float, val saturation: Float) : ArtworkSeedCacheEntry
}

private val artworkSeedCache = LruCache<String, ArtworkSeedCacheEntry>(96)

@Composable
private fun rememberArtworkSeed(artworkUri: Uri?): ArtworkSeedCacheEntry? {
    val context = LocalContext.current
    val cacheKey = artworkUri?.toString()

    val seedEntry by produceState<ArtworkSeedCacheEntry?>(
        initialValue = cacheKey?.let { artworkSeedCache.get(it) },
        key1 = cacheKey,
    ) {
        if (artworkUri == null || cacheKey == null) {
            value = ArtworkSeedCacheEntry.Unavailable
            return@produceState
        }
        val cached = artworkSeedCache.get(cacheKey)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val extracted = extractArtworkSeed(context, artworkUri)
        if (extracted != ArtworkSeedCacheEntry.Unavailable) {
            artworkSeedCache.put(cacheKey, extracted)
        }
        value = extracted
    }
    return seedEntry
}

@Composable
internal fun rememberAnimatedPlayerColorScheme(artworkUri: Uri?): ColorScheme {
    val baseScheme = MaterialTheme.colorScheme
    val isDark = baseScheme.background.luminance() < 0.5f
    val seedEntry = rememberArtworkSeed(artworkUri)

    val target = remember(seedEntry, isDark, baseScheme) {
        when (seedEntry) {
            is ArtworkSeedCacheEntry.Chromatic -> {
                val seedArgb = ColorUtils.HSLToColor(floatArrayOf(seedEntry.hue, seedEntry.saturation, 0.50f))
                buildSeedColorScheme(
                    primaryArgb = seedArgb,
                    darkTheme = isDark,
                    isMonochrome = false,
                )
            }
            ArtworkSeedCacheEntry.Monochrome -> buildSeedColorScheme(
                primaryArgb = 0xFF808080.toInt(),
                darkTheme = isDark,
                isMonochrome = true,
            )
            ArtworkSeedCacheEntry.Unavailable, null -> baseScheme
        }
    }

    val spec = tween<Color>(durationMillis = 380)
    val primary by animateColorAsState(target.primary, spec, label = "plPrimary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "plOnPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "plPrimaryCont")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "plOnPrimaryCont")
    val inversePrimary by animateColorAsState(target.inversePrimary, spec, label = "plInvPrimary")
    val secondary by animateColorAsState(target.secondary, spec, label = "plSecondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "plOnSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "plSecondaryCont")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "plOnSecondaryCont")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "plTertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "plOnTertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "plTertiaryCont")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, spec, label = "plOnTertiaryCont")
    val background by animateColorAsState(target.background, spec, label = "plBg")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "plOnBg")
    val surface by animateColorAsState(target.surface, spec, label = "plSurface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "plOnSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "plSurfaceVar")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "plOnSurfaceVar")
    val surfaceTint by animateColorAsState(target.surfaceTint, spec, label = "plSurfaceTint")
    val inverseSurface by animateColorAsState(target.inverseSurface, spec, label = "plInvSurface")
    val inverseOnSurface by animateColorAsState(target.inverseOnSurface, spec, label = "plInvOnSurface")
    val outline by animateColorAsState(target.outline, spec, label = "plOutline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "plOutlineVar")
    val surfaceBright by animateColorAsState(target.surfaceBright, spec, label = "plSurfaceBright")
    val surfaceDim by animateColorAsState(target.surfaceDim, spec, label = "plSurfaceDim")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, spec, label = "plScLowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "plScLow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "plSc")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "plScHigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "plScHighest")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

@Immutable
internal data class MiniPlayerColors(
    val container: Color,
    val title: Color,
    val subtitle: Color,
    val actionIcon: Color,
    val playContainer: Color,
    val playContent: Color,
    val progressActive: Color,
    val progressTrack: Color,
    val artworkPlaceholder: Color,
)

@Composable
internal fun rememberAnimatedMiniPlayerColors(artworkUri: Uri?): MiniPlayerColors {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val seedEntry = rememberArtworkSeed(artworkUri)

    val target = deriveMiniPlayerColors(
        seed = seedEntry,
        scheme = scheme,
        isDark = isDark,
    )

    val spec = tween<Color>(durationMillis = 360)
    val container by animateColorAsState(target.container, spec, label = "miniBg")
    val title by animateColorAsState(target.title, spec, label = "miniTitle")
    val subtitle by animateColorAsState(target.subtitle, spec, label = "miniSubtitle")
    val actionIcon by animateColorAsState(target.actionIcon, spec, label = "miniAction")
    val playContainer by animateColorAsState(target.playContainer, spec, label = "miniPlayBg")
    val playContent by animateColorAsState(target.playContent, spec, label = "miniPlayFg")
    val progressActive by animateColorAsState(target.progressActive, spec, label = "miniProgActive")
    val progressTrack by animateColorAsState(target.progressTrack, spec, label = "miniProgTrack")
    val artworkPlaceholder by animateColorAsState(target.artworkPlaceholder, spec, label = "miniArtBg")

    return MiniPlayerColors(
        container = container,
        title = title,
        subtitle = subtitle,
        actionIcon = actionIcon,
        playContainer = playContainer,
        playContent = playContent,
        progressActive = progressActive,
        progressTrack = progressTrack,
        artworkPlaceholder = artworkPlaceholder,
    )
}

private fun deriveMiniPlayerColors(
    seed: ArtworkSeedCacheEntry?,
    scheme: ColorScheme,
    isDark: Boolean,
): MiniPlayerColors {
    if (seed == null || seed == ArtworkSeedCacheEntry.Unavailable) {
        return MiniPlayerColors(
            container = scheme.surfaceContainerHigh,
            title = scheme.onSurface,
            subtitle = scheme.onSurfaceVariant,
            actionIcon = scheme.onSurfaceVariant,
            playContainer = scheme.primary,
            playContent = scheme.onPrimary,
            progressActive = scheme.primary,
            progressTrack = scheme.surfaceContainerHighest,
            artworkPlaceholder = scheme.secondaryContainer,
        )
    }

    if (seed == ArtworkSeedCacheEntry.Monochrome) {
        return if (isDark) {
            val title = hslColor(0f, 0f, 0.94f)
            MiniPlayerColors(
                container = hslColor(0f, 0f, 0.19f),
                title = title,
                subtitle = hslColor(0f, 0f, 0.74f),
                actionIcon = hslColor(0f, 0f, 0.86f),
                playContainer = hslColor(0f, 0f, 0.86f),
                playContent = hslColor(0f, 0f, 0.12f),
                progressActive = hslColor(0f, 0f, 0.86f),
                progressTrack = title.copy(alpha = 0.18f),
                artworkPlaceholder = hslColor(0f, 0f, 0.27f),
            )
        } else {
            val title = hslColor(0f, 0f, 0.13f)
            MiniPlayerColors(
                container = hslColor(0f, 0f, 0.90f),
                title = title,
                subtitle = hslColor(0f, 0f, 0.34f),
                actionIcon = hslColor(0f, 0f, 0.24f),
                playContainer = hslColor(0f, 0f, 0.24f),
                playContent = Color.White,
                progressActive = hslColor(0f, 0f, 0.24f),
                progressTrack = title.copy(alpha = 0.14f),
                artworkPlaceholder = hslColor(0f, 0f, 0.82f),
            )
        }
    }

    val chromatic = seed as ArtworkSeedCacheEntry.Chromatic
    val hue = chromatic.hue
    val sat = chromatic.saturation

    return if (isDark) {
        val containerSat = (sat * 0.56f).coerceIn(0.24f, 0.48f)
        val container = hslColor(hue, containerSat, 0.20f)
        val title = hslColor(hue, 0.24f, 0.95f)
        val subtitle = hslColor(hue, 0.22f, 0.77f)
        val actionIcon = hslColor(hue, 0.22f, 0.88f)
        val playContainer = hslColor(hue, (sat * 0.84f).coerceIn(0.48f, 0.82f), 0.77f)
        val playContent = hslColor(hue, (sat * 0.65f).coerceIn(0.28f, 0.60f), 0.14f)
        MiniPlayerColors(
            container = container,
            title = title,
            subtitle = subtitle,
            actionIcon = actionIcon,
            playContainer = playContainer,
            playContent = playContent,
            progressActive = playContainer,
            progressTrack = title.copy(alpha = 0.18f),
            artworkPlaceholder = hslColor(hue, (sat * 0.48f).coerceIn(0.20f, 0.42f), 0.28f),
        )
    } else {
        val containerSat = (sat * 0.58f).coerceIn(0.24f, 0.52f)
        val container = hslColor(hue, containerSat, 0.88f)
        val title = hslColor(hue, 0.30f, 0.14f)
        val subtitle = hslColor(hue, 0.24f, 0.33f)
        val actionIcon = hslColor(hue, 0.28f, 0.24f)
        // Yellow/lime hues need slightly lower lightness to keep crisp contrast with white play icon.
        val playLightness = if (hue in 45f..110f) 0.31f else 0.38f
        val playContainer = hslColor(hue, (sat * 0.82f).coerceIn(0.44f, 0.76f), playLightness)
        MiniPlayerColors(
            container = container,
            title = title,
            subtitle = subtitle,
            actionIcon = actionIcon,
            playContainer = playContainer,
            playContent = Color.White,
            progressActive = playContainer,
            progressTrack = title.copy(alpha = 0.14f),
            artworkPlaceholder = hslColor(hue, (sat * 0.48f).coerceIn(0.20f, 0.44f), 0.80f),
        )
    }
}

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    return Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, lightness)))
}

private suspend fun extractArtworkSeed(context: Context, uri: Uri): ArtworkSeedCacheEntry {
    return try {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(48)
            .allowHardware(false)
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult
            ?: return ArtworkSeedCacheEntry.Unavailable
        val drawable = result.drawable
        val rawBitmap = (drawable as? BitmapDrawable)?.bitmap
            ?: drawable.toBitmap(width = 48, height = 48, config = Bitmap.Config.ARGB_8888)
        if (rawBitmap.isRecycled) return ArtworkSeedCacheEntry.Unavailable
        val bitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
            rawBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return ArtworkSeedCacheEntry.Unavailable
        } else {
            rawBitmap
        }

        withContext(Dispatchers.Default) {
            sampleDominantHue(bitmap)
        }
    } catch (_: Exception) {
        ArtworkSeedCacheEntry.Unavailable
    }
}

private fun sampleDominantHue(bitmap: Bitmap): ArtworkSeedCacheEntry {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return ArtworkSeedCacheEntry.Unavailable

    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val binCount = 24
    val binWeight = FloatArray(binCount)
    val binCos = DoubleArray(binCount)
    val binSin = DoubleArray(binCount)
    val binSat = FloatArray(binCount)
    val hsl = FloatArray(3)
    var opaqueCount = 0

    for (pixel in pixels) {
        if ((pixel ushr 24) < 128) continue
        opaqueCount++
        ColorUtils.colorToHSL(pixel, hsl)
        val hue = hsl[0]
        val sat = hsl[1]
        val light = hsl[2]
        if (sat < 0.14f || light < 0.08f || light > 0.94f) continue

        val lightFactor = (1f - (abs(light - 0.50f) * 1.4f)).coerceAtLeast(0.15f)
        val weight = sat * sat * lightFactor
        val bin = ((hue / 360f) * binCount).toInt().coerceIn(0, binCount - 1)
        val rad = hue * (PI / 180.0)
        binWeight[bin] += weight
        binCos[bin] += cos(rad) * weight
        binSin[bin] += sin(rad) * weight
        binSat[bin] += sat * weight
    }

    if (opaqueCount == 0) return ArtworkSeedCacheEntry.Unavailable

    var bestBin = -1
    var bestWeight = 0f
    for (i in 0 until binCount) {
        if (binWeight[i] > bestWeight) {
            bestWeight = binWeight[i]
            bestBin = i
        }
    }

    if (bestBin < 0 || bestWeight < (opaqueCount * 0.008f)) {
        return ArtworkSeedCacheEntry.Monochrome
    }

    var avgHue = Math.toDegrees(atan2(binSin[bestBin], binCos[bestBin])).toFloat()
    if (avgHue < 0f) avgHue += 360f
    val avgSat = (binSat[bestBin] / bestWeight).coerceIn(0.25f, 1f)
    return ArtworkSeedCacheEntry.Chromatic(hue = avgHue, saturation = avgSat)
}
