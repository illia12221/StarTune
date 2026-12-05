package com.fcs.startune.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.fcs.startune.data.AppColorPalette

val KokosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val KokosTypography = Typography(
    displayMedium = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.8).sp,
    ),
    displaySmall = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.05.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)

private data class AccentTriad(
    val main: Color,
    val onMain: Color,
    val container: Color,
    val onContainer: Color,
)

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val wrappedHue = ((hue % 360f) + 360f) % 360f
    return Color(
        ColorUtils.HSLToColor(
            floatArrayOf(
                wrappedHue,
                saturation.coerceIn(0f, 1f),
                lightness.coerceIn(0f, 1f),
            ),
        ),
    )
}

private fun seedToHsl(argb: Int): FloatArray {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb or 0xFF000000.toInt(), hsl)
    return hsl
}

private fun lightAccentTriad(hue: Float, sat: Float, achromatic: Boolean): AccentTriad {
    if (achromatic) {
        val main = hslColor(0f, 0f, 0.24f)
        return AccentTriad(
            main = main,
            onMain = Color.White,
            container = hslColor(0f, 0f, 0.89f),
            onContainer = hslColor(0f, 0f, 0.12f),
        )
    }
    val mainSat = sat.coerceIn(0.30f, 0.90f)
    var mainLightness = if (hue in 42f..172f) 0.34f else 0.43f
    var main = hslColor(hue, mainSat, mainLightness)
    while (ColorUtils.calculateContrast(Color.White.toArgb(), main.toArgb()) < 4.5 && mainLightness > 0.25f) {
        mainLightness -= 0.02f
        main = hslColor(hue, mainSat, mainLightness)
    }
    val container = hslColor(hue, (sat * 0.85f).coerceIn(0.24f, 0.76f), 0.90f)
    val onContainer = hslColor(hue, (sat * 0.85f).coerceIn(0.28f, 0.78f), 0.14f)
    return AccentTriad(
        main = main,
        onMain = Color.White,
        container = container,
        onContainer = onContainer,
    )
}

private fun darkAccentTriad(hue: Float, sat: Float, achromatic: Boolean): AccentTriad {
    if (achromatic) {
        return AccentTriad(
            main = hslColor(0f, 0f, 0.86f),
            onMain = hslColor(0f, 0f, 0.12f),
            container = hslColor(0f, 0f, 0.24f),
            onContainer = hslColor(0f, 0f, 0.93f),
        )
    }
    val mainSat = sat.coerceIn(0.32f, 0.88f)
    val onMain = hslColor(hue, (sat * 0.65f).coerceIn(0.20f, 0.62f), 0.14f)
    var mainLightness = 0.77f
    var main = hslColor(hue, mainSat, mainLightness)
    while (ColorUtils.calculateContrast(onMain.toArgb(), main.toArgb()) < 6.5 && mainLightness < 0.86f) {
        mainLightness += 0.02f
        main = hslColor(hue, mainSat, mainLightness)
    }
    val container = hslColor(hue, (sat * 0.70f).coerceIn(0.22f, 0.64f), 0.24f)
    val onContainer = hslColor(hue, (sat * 0.85f).coerceIn(0.26f, 0.78f), 0.92f)
    return AccentTriad(
        main = main,
        onMain = onMain,
        container = container,
        onContainer = onContainer,
    )
}

fun autoSecondaryArgb(primaryArgb: Int): Int {
    val hsl = seedToHsl(primaryArgb)
    if (hsl[1] < 0.08f) return hslColor(0f, 0f, 0.45f).toArgb()
    return hslColor(hsl[0], (hsl[1] * 0.42f).coerceIn(0.14f, 0.42f), 0.44f).toArgb()
}

fun autoTertiaryArgb(primaryArgb: Int): Int {
    val hsl = seedToHsl(primaryArgb)
    if (hsl[1] < 0.08f) return hslColor(0f, 0f, 0.34f).toArgb()
    return hslColor((hsl[0] + 60f) % 360f, (hsl[1] * 0.68f).coerceIn(0.26f, 0.78f), 0.46f).toArgb()
}

fun buildSeedColorScheme(
    primaryArgb: Int,
    secondaryArgb: Int? = null,
    tertiaryArgb: Int? = null,
    darkTheme: Boolean,
    isMonochrome: Boolean = false,
): ColorScheme {
    val pHsl = seedToHsl(primaryArgb)
    val primaryAchromatic = isMonochrome || pHsl[1] < 0.08f

    val sHsl = if (secondaryArgb != null) {
        seedToHsl(secondaryArgb)
    } else {
        floatArrayOf(pHsl[0], if (primaryAchromatic) 0f else (pHsl[1] * 0.42f).coerceIn(0.14f, 0.45f), 0.44f)
    }
    val secondaryAchromatic = isMonochrome || sHsl[1] < 0.08f

    val tHsl = if (tertiaryArgb != null) {
        seedToHsl(tertiaryArgb)
    } else {
        floatArrayOf((pHsl[0] + 60f) % 360f, if (primaryAchromatic) 0f else (pHsl[1] * 0.68f).coerceIn(0.26f, 0.78f), 0.46f)
    }
    val tertiaryAchromatic = isMonochrome || tHsl[1] < 0.08f

    val neutralHue = pHsl[0]
    val neutralSat = if (primaryAchromatic) 0f else (pHsl[1] * 0.14f).coerceIn(0.04f, 0.12f)
    val neutralVariantSat = if (primaryAchromatic) 0f else (pHsl[1] * 0.22f).coerceIn(0.06f, 0.20f)

    return if (darkTheme) {
        val primary = darkAccentTriad(pHsl[0], pHsl[1], primaryAchromatic)
        val secondary = darkAccentTriad(sHsl[0], sHsl[1], secondaryAchromatic)
        val tertiary = darkAccentTriad(tHsl[0], tHsl[1], tertiaryAchromatic)
        val inversePrimary = lightAccentTriad(pHsl[0], pHsl[1], primaryAchromatic).main

        darkColorScheme(
            primary = primary.main,
            onPrimary = primary.onMain,
            primaryContainer = primary.container,
            onPrimaryContainer = primary.onContainer,
            inversePrimary = inversePrimary,
            secondary = secondary.main,
            onSecondary = secondary.onMain,
            secondaryContainer = secondary.container,
            onSecondaryContainer = secondary.onContainer,
            tertiary = tertiary.main,
            onTertiary = tertiary.onMain,
            tertiaryContainer = tertiary.container,
            onTertiaryContainer = tertiary.onContainer,
            background = hslColor(neutralHue, neutralSat, 0.080f),
            onBackground = hslColor(neutralHue, neutralSat, 0.92f),
            surface = hslColor(neutralHue, neutralSat, 0.080f),
            onSurface = hslColor(neutralHue, neutralSat, 0.92f),
            surfaceVariant = hslColor(neutralHue, neutralVariantSat, 0.26f),
            onSurfaceVariant = hslColor(neutralHue, neutralVariantSat, 0.76f),
            surfaceTint = primary.main,
            inverseSurface = hslColor(neutralHue, neutralSat, 0.90f),
            inverseOnSurface = hslColor(neutralHue, neutralSat, 0.18f),
            outline = hslColor(neutralHue, neutralVariantSat, 0.56f),
            outlineVariant = hslColor(neutralHue, neutralVariantSat, 0.28f),
            surfaceBright = hslColor(neutralHue, neutralSat, 0.24f),
            surfaceDim = hslColor(neutralHue, neutralSat, 0.080f),
            surfaceContainerLowest = hslColor(neutralHue, neutralSat, 0.055f),
            surfaceContainerLow = hslColor(neutralHue, neutralSat, 0.108f),
            surfaceContainer = hslColor(neutralHue, neutralSat, 0.132f),
            surfaceContainerHigh = hslColor(neutralHue, neutralSat, 0.165f),
            surfaceContainerHighest = hslColor(neutralHue, neutralSat, 0.205f),
        )
    } else {
        val primary = lightAccentTriad(pHsl[0], pHsl[1], primaryAchromatic)
        val secondary = lightAccentTriad(sHsl[0], sHsl[1], secondaryAchromatic)
        val tertiary = lightAccentTriad(tHsl[0], tHsl[1], tertiaryAchromatic)
        val inversePrimary = darkAccentTriad(pHsl[0], pHsl[1], primaryAchromatic).main

        lightColorScheme(
            primary = primary.main,
            onPrimary = primary.onMain,
            primaryContainer = primary.container,
            onPrimaryContainer = primary.onContainer,
            inversePrimary = inversePrimary,
            secondary = secondary.main,
            onSecondary = secondary.onMain,
            secondaryContainer = secondary.container,
            onSecondaryContainer = secondary.onContainer,
            tertiary = tertiary.main,
            onTertiary = tertiary.onMain,
            tertiaryContainer = tertiary.container,
            onTertiaryContainer = tertiary.onContainer,
            background = hslColor(neutralHue, neutralSat, 0.985f),
            onBackground = hslColor(neutralHue, neutralSat, 0.11f),
            surface = hslColor(neutralHue, neutralSat, 0.985f),
            onSurface = hslColor(neutralHue, neutralSat, 0.11f),
            surfaceVariant = hslColor(neutralHue, neutralVariantSat, 0.90f),
            onSurfaceVariant = hslColor(neutralHue, neutralVariantSat, 0.30f),
            surfaceTint = primary.main,
            inverseSurface = hslColor(neutralHue, neutralSat, 0.19f),
            inverseOnSurface = hslColor(neutralHue, neutralSat, 0.95f),
            outline = hslColor(neutralHue, neutralVariantSat, 0.48f),
            outlineVariant = hslColor(neutralHue, neutralVariantSat, 0.80f),
            surfaceBright = hslColor(neutralHue, neutralSat, 0.985f),
            surfaceDim = hslColor(neutralHue, neutralSat, 0.87f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(neutralHue, neutralSat, 0.962f),
            surfaceContainer = hslColor(neutralHue, neutralSat, 0.942f),
            surfaceContainerHigh = hslColor(neutralHue, neutralSat, 0.920f),
            surfaceContainerHighest = hslColor(neutralHue, neutralSat, 0.898f),
        )
    }
}

@Composable
fun KokosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    colorPalette: AppColorPalette = AppColorPalette.KokosExpress,
    customPrimaryColor: Int = AppColorPalette.KokosExpress.primaryArgb,
    customSecondaryColor: Int? = null,
    customTertiaryColor: Int? = null,
    content: @Composable () -> Unit,
) {
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val fallbackScheme = remember(darkTheme, colorPalette, customPrimaryColor, customSecondaryColor, customTertiaryColor) {
        if (colorPalette == AppColorPalette.Custom) {
            buildSeedColorScheme(
                primaryArgb = customPrimaryColor,
                secondaryArgb = customSecondaryColor,
                tertiaryArgb = customTertiaryColor,
                darkTheme = darkTheme,
            )
        } else {
            buildSeedColorScheme(
                primaryArgb = colorPalette.primaryArgb,
                secondaryArgb = colorPalette.secondaryArgb,
                tertiaryArgb = colorPalette.tertiaryArgb,
                darkTheme = darkTheme,
                isMonochrome = colorPalette.isMonochrome,
            )
        }
    }
    val colorScheme = if (useDynamic) {
        val context = LocalContext.current
        runCatching {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }.getOrElse { fallbackScheme }
    } else {
        fallbackScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KokosTypography,
        shapes = KokosShapes,
        content = content,
    )
}
