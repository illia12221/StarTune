package com.fcs.startune.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.theme.autoSecondaryArgb
import com.fcs.startune.ui.theme.autoTertiaryArgb
import com.fcs.startune.ui.theme.buildSeedColorScheme

private enum class CustomColorRole(val label: String) {
    Primary("Primary"),
    Secondary("Secondary"),
    Tertiary("Tertiary"),
}

private val QuickPickSwatches = listOf(
    0xFF1BD78A.toInt(),
    0xFF6750A4.toInt(),
    0xFF2563EB.toInt(),
    0xFF06B6D4.toInt(),
    0xFF84CC16.toInt(),
    0xFFF59E0B.toInt(),
    0xFFEC4899.toInt(),
    0xFF8B5CF6.toInt(),
    0xFF52525B.toInt(),
)

private val RainbowStops = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000),
)

internal fun formatHexRgb(argb: Int): String = String.format("%06X", argb and 0x00FFFFFF)

private fun parseHexRgb(input: String): Int? {
    val clean = input.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return (0xFF000000.toInt()) or rgb
}

@Composable
internal fun CustomColorThemeDialog(
    initialPrimary: Int,
    initialSecondary: Int?,
    initialTertiary: Int?,
    onApply: (primary: Int, secondary: Int?, tertiary: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalAppHaptics.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var selectedRole by remember { mutableStateOf(CustomColorRole.Primary) }
    var draftPrimary by remember { mutableIntStateOf(initialPrimary or 0xFF000000.toInt()) }
    var draftSecondary by remember { mutableStateOf(initialSecondary?.let { it or 0xFF000000.toInt() }) }
    var draftTertiary by remember { mutableStateOf(initialTertiary?.let { it or 0xFF000000.toInt() }) }

    val effectiveSecondary = draftSecondary ?: autoSecondaryArgb(draftPrimary)
    val effectiveTertiary = draftTertiary ?: autoTertiaryArgb(draftPrimary)

    val activeColorArgb = when (selectedRole) {
        CustomColorRole.Primary -> draftPrimary
        CustomColorRole.Secondary -> effectiveSecondary
        CustomColorRole.Tertiary -> effectiveTertiary
    }

    val initialHsv = remember(initialPrimary) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialPrimary or 0xFF000000.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember { mutableStateOf(formatHexRgb(initialPrimary)) }

    fun syncPickerFromArgb(argb: Int) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb or 0xFF000000.toInt(), hsv)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
        hexInput = formatHexRgb(argb)
    }

    fun updateActiveRoleColor(argb: Int) {
        val opaque = argb or 0xFF000000.toInt()
        when (selectedRole) {
            CustomColorRole.Primary -> draftPrimary = opaque
            CustomColorRole.Secondary -> draftSecondary = opaque
            CustomColorRole.Tertiary -> draftTertiary = opaque
        }
    }

    fun updateFromHsv(newHue: Float, newSat: Float, newVal: Float) {
        hue = newHue.coerceIn(0f, 359.9f)
        saturation = newSat.coerceIn(0f, 1f)
        value = newVal.coerceIn(0f, 1f)
        val argb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))
        updateActiveRoleColor(argb)
        hexInput = formatHexRgb(argb)
    }

    val previewScheme = remember(draftPrimary, draftSecondary, draftTertiary, isDark) {
        buildSeedColorScheme(
            primaryArgb = draftPrimary,
            secondaryArgb = draftSecondary,
            tertiaryArgb = draftTertiary,
            darkTheme = isDark,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Custom color theme",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Applies only inside StarTune",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Live theme preview card using the draft ColorScheme
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = previewScheme.background,
                    border = BorderStroke(1.dp, previewScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = previewScheme.primaryContainer,
                            contentColor = previewScheme.onPrimaryContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "StarTune",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = previewScheme.secondaryContainer,
                                            contentColor = previewScheme.onSecondaryContainer,
                                        ) {
                                            Text(
                                                text = "Secondary",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = previewScheme.tertiaryContainer,
                                            contentColor = previewScheme.onTertiaryContainer,
                                        ) {
                                            Text(
                                                text = "Accent",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = previewScheme.primary,
                                    contentColor = previewScheme.onPrimary,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        // Mini progress preview bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(previewScheme.surfaceContainerHighest),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.58f)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.primary),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(previewScheme.tertiary),
                            )
                        }
                    }
                }

                // Role selector (Primary, Secondary, Tertiary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CustomColorRole.entries.forEach { role ->
                        val isSelected = selectedRole == role
                        val roleArgb = when (role) {
                            CustomColorRole.Primary -> draftPrimary
                            CustomColorRole.Secondary -> effectiveSecondary
                            CustomColorRole.Tertiary -> effectiveTertiary
                        }
                        val isAuto = when (role) {
                            CustomColorRole.Primary -> false
                            CustomColorRole.Secondary -> draftSecondary == null
                            CustomColorRole.Tertiary -> draftTertiary == null
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.click()
                                    selectedRole = role
                                    syncPickerFromArgb(roleArgb)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = if (isSelected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(roleArgb))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = role.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                    if (isAuto) {
                                        Text(
                                            text = "Auto",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2D Saturation / Brightness canvas
                SaturationValuePad(
                    hue = hue,
                    saturation = saturation,
                    value = value,
                    onChange = { s, v -> updateFromHsv(hue, s, v) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp),
                )

                // Hue rainbow bar
                HueSliderBar(
                    hue = hue,
                    onChange = { h -> updateFromHsv(h, saturation, value) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                )

                // Quick color dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickPickSwatches.forEach { swatchArgb ->
                        val isMatch = (activeColorArgb and 0x00FFFFFF) == (swatchArgb and 0x00FFFFFF)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(swatchArgb))
                                .border(
                                    width = if (isMatch) 2.dp else 1.dp,
                                    color = if (isMatch) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    },
                                    shape = CircleShape,
                                )
                                .clickable {
                                    haptic.click()
                                    updateActiveRoleColor(swatchArgb)
                                    syncPickerFromArgb(swatchArgb)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isMatch) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (Color(swatchArgb).luminance() > 0.55f) Color.Black else Color.White,
                                )
                            }
                        }
                    }
                }

                // Hex input + optional Reset to Auto for Secondary / Tertiary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val filtered = raw.uppercase().filter { it in "0123456789ABCDEF#" }.take(7)
                            hexInput = filtered.removePrefix("#").take(6)
                            parseHexRgb(hexInput)?.let { parsed ->
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(parsed, hsv)
                                hue = hsv[0]
                                saturation = hsv[1]
                                value = hsv[2]
                                updateActiveRoleColor(parsed)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("HEX color") },
                        prefix = { Text("#") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeColorArgb))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )

                    val canResetAuto = (selectedRole == CustomColorRole.Secondary && draftSecondary != null) ||
                        (selectedRole == CustomColorRole.Tertiary && draftTertiary != null)
                    if (canResetAuto) {
                        TextButton(
                            onClick = {
                                haptic.click()
                                when (selectedRole) {
                                    CustomColorRole.Secondary -> {
                                        draftSecondary = null
                                        syncPickerFromArgb(autoSecondaryArgb(draftPrimary))
                                    }
                                    CustomColorRole.Tertiary -> {
                                        draftTertiary = null
                                        syncPickerFromArgb(autoTertiaryArgb(draftPrimary))
                                    }
                                    CustomColorRole.Primary -> Unit
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text("Auto", maxLines = 1, softWrap = false)
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            haptic.click()
                            onDismiss()
                        },
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            haptic.mediumClick()
                            onApply(draftPrimary, draftSecondary, draftTertiary)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = previewScheme.primary,
                            contentColor = previewScheme.onPrimary,
                        ),
                    ) {
                        Text("Apply theme", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun SaturationValuePad(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onChange)
    val pureHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    }
    val selectedColor = remember(hue, saturation, value) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val s = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    latestOnChange(s, v)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val s = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = (1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    latestOnChange(s, v)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                ),
            )

            val cx = (saturation * size.width).coerceIn(0f, size.width)
            val cy = ((1f - value) * size.height).coerceIn(0f, size.height)
            val radius = 10.dp.toPx()

            drawCircle(
                color = selectedColor,
                radius = radius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = radius + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun HueSliderBar(
    hue: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onChange)
    val thumbColor = remember(hue) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val h = ((offset.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 359.9f)
                    latestOnChange(h)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val h = ((change.position.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 359.9f)
                    latestOnChange(h)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(brush = Brush.horizontalGradient(colors = RainbowStops))

            val radius = (size.height * 0.42f).coerceAtLeast(8.dp.toPx())
            val cx = ((hue / 360f) * size.width).coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
            val cy = size.height / 2f

            drawCircle(
                color = thumbColor,
                radius = radius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.32f),
                radius = radius + 1.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}
