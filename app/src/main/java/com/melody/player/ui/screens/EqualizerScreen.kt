package com.fcs.startune.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import com.fcs.startune.player.EqualizerAudioProcessor
import com.fcs.startune.player.EqualizerPreset
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.components.BrowseBackHeader
import com.fcs.startune.ui.components.BrowseGutter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val EqEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EqExitEasing = CubicBezierEasing(0.35f, 0.0f, 1.0f, 1.0f)

@Composable
internal fun EqualizerScreen(
    visible: Boolean,
    enabled: Boolean,
    preampDb: Float,
    bandGains: List<Float>,
    onEqualizerChange: (Boolean, Float, List<Float>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val openProgress = remember { Animatable(if (visible) 1f else 0f) }
    val backPreview = remember { Animatable(0f) }
    var lastLiveBackProgress by remember { mutableFloatStateOf(0f) }
    var screenWidthPx by remember { mutableFloatStateOf(0f) }
    val fallbackWidthPx = with(density) { 400.dp.toPx() }
    val maxCornerPx = with(density) { 28.dp.toPx() }

    val latestOnDismiss by rememberUpdatedState(onDismiss)

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = visible,
        onBackCancelled = {
            val start = lastLiveBackProgress
            lastLiveBackProgress = 0f
            scope.launch {
                backPreview.snapTo(start)
                backPreview.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 680f),
                )
            }
        },
        onBackCompleted = {
            latestOnDismiss()
        },
    )

    val activeBackEvent = if (visible) {
        (backState.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent
    } else {
        null
    }
    if (activeBackEvent != null) {
        lastLiveBackProgress = LinearOutSlowInEasing.transform(activeBackEvent.progress.coerceIn(0f, 1f))
    }

    LaunchedEffect(visible) {
        if (visible) {
            lastLiveBackProgress = 0f
            backPreview.snapTo(0f)
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = EqEnterEasing),
            )
        } else {
            val start = (1f - lastLiveBackProgress * 0.55f).coerceIn(0f, 1f)
            if (lastLiveBackProgress > 0.001f) {
                openProgress.snapTo(start)
                backPreview.snapTo(0f)
                lastLiveBackProgress = 0f
            }
            openProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = EqExitEasing),
            )
            backPreview.snapTo(0f)
            lastLiveBackProgress = 0f
        }
    }

    val isShown by remember { derivedStateOf { visible || openProgress.value > 0.001f } }
    if (!isShown) return

    var eqEnabled by remember { mutableStateOf(enabled) }
    var eqPreamp by remember { mutableFloatStateOf(preampDb) }
    val eqBands = remember {
        mutableStateListOf<Float>().apply {
            for (i in 0 until EqualizerAudioProcessor.BAND_COUNT) {
                add(bandGains.getOrElse(i) { 0f })
            }
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            eqEnabled = enabled
            eqPreamp = preampDb
            for (i in 0 until EqualizerAudioProcessor.BAND_COUNT) {
                eqBands[i] = bandGains.getOrElse(i) { 0f }
            }
        }
    }

    fun emitChange(
        nextEnabled: Boolean = eqEnabled,
        nextPreamp: Float = eqPreamp,
        nextBands: List<Float> = eqBands.toList(),
    ) {
        eqEnabled = nextEnabled
        eqPreamp = nextPreamp
        onEqualizerChange(nextEnabled, nextPreamp, nextBands)
    }

    fun applyPreset(preset: EqualizerPreset) {
        haptic.mediumClick()
        for (i in 0 until EqualizerAudioProcessor.BAND_COUNT) {
            eqBands[i] = preset.bandGainsDb.getOrElse(i) { 0f }
        }
        emitChange(
            nextEnabled = true,
            nextPreamp = preset.preampDb,
            nextBands = eqBands.toList(),
        )
    }

    fun resetFlat() {
        haptic.mediumClick()
        for (i in 0 until EqualizerAudioProcessor.BAND_COUNT) {
            eqBands[i] = 0f
        }
        emitChange(
            nextEnabled = eqEnabled,
            nextPreamp = 0f,
            nextBands = EqualizerAudioProcessor.FLAT_GAINS,
        )
    }

    val currentSnapshot = eqBands.toList()
    val matchedPreset = EqualizerAudioProcessor.findMatchingPreset(currentSnapshot, eqPreamp)
    val isModified = abs(eqPreamp) >= 0.05f || currentSnapshot.any { abs(it) >= 0.05f }

    val subtitleText = when {
        !eqEnabled -> "10-band biquad DSP · Off"
        matchedPreset != null -> "10-band biquad DSP · ${matchedPreset.label}"
        else -> "10-band biquad DSP · Custom"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { screenWidthPx = it.width.toFloat() }
            .semantics { paneTitle = "Equalizer" },
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val width = if (screenWidthPx > 1f) screenWidthPx else fallbackWidthPx
                    val backFrac = if (activeBackEvent != null) lastLiveBackProgress else backPreview.value
                    val open = openProgress.value
                    val dismiss = (1f - open).coerceIn(0f, 1f)
                    val combinedBack = maxOf(backFrac, dismiss)
                    transformOrigin = TransformOrigin(0.85f, 0.5f)
                    val scale = 1f - 0.12f * backFrac
                    scaleX = scale
                    scaleY = scale
                    translationX = width * (0.20f * dismiss + 0.16f * backFrac)
                    val corner = maxCornerPx * combinedBack
                    if (corner > 0.5f) {
                        shape = RoundedCornerShape(corner)
                        clip = true
                    }
                    alpha = open.coerceIn(0f, 1f)
                },
            color = colors.background,
            contentColor = colors.onBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Header row with Back, Title/Subtitle, Reset & Master Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = BrowseGutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        BrowseBackHeader(
                            title = "Equalizer",
                            subtitle = subtitleText,
                            onBack = onDismiss,
                        )
                    }
                    Surface(
                        onClick = { resetFlat() },
                        enabled = isModified,
                        shape = CircleShape,
                        color = if (isModified) colors.secondaryContainer else colors.surfaceContainerLow,
                        contentColor = if (isModified) {
                            colors.onSecondaryContainer
                        } else {
                            colors.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                    ) {
                        Text(
                            text = "Flat",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = eqEnabled,
                        onCheckedChange = { checked ->
                            haptic.mediumClick()
                            emitChange(nextEnabled = checked)
                        },
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Presets strip
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BrowseGutter),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(EqualizerAudioProcessor.PRESETS, key = EqualizerPreset::id) { preset ->
                            val selected = eqEnabled && matchedPreset?.id == preset.id
                            Surface(
                                onClick = { applyPreset(preset) },
                                shape = CircleShape,
                                color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (selected) {
                                        Icon(Icons.Default.Check, null, Modifier.size(15.dp))
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    // Frequency response curve preview
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BrowseGutter),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surfaceContainerLow,
                    ) {
                        EqualizerCurveGraph(
                            bandGains = currentSnapshot,
                            enabled = eqEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        )
                    }

                    // 10-band vertical faders
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BrowseGutter),
                        shape = RoundedCornerShape(26.dp),
                        color = colors.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "10-Band Graphic EQ",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Double-tap band to zero",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(238.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                for (i in 0 until EqualizerAudioProcessor.BAND_COUNT) {
                                    val bandGain = eqBands[i]
                                    EqualizerBandFader(
                                        freqLabel = EqualizerAudioProcessor.BAND_LABELS[i],
                                        gainDb = bandGain,
                                        enabled = eqEnabled,
                                        onGainChange = { nextGain ->
                                            val snapped = (nextGain * 2f).roundToInt() / 2f
                                            val clamped = snapped.coerceIn(
                                                EqualizerAudioProcessor.MIN_GAIN_DB,
                                                EqualizerAudioProcessor.MAX_GAIN_DB,
                                            )
                                            if (clamped != eqBands[i]) {
                                                if (clamped.roundToInt() != eqBands[i].roundToInt() || clamped == 0f) {
                                                    haptic.tick()
                                                }
                                                eqBands[i] = clamped
                                                emitChange(
                                                    nextEnabled = true,
                                                    nextBands = eqBands.toList(),
                                                )
                                            }
                                        },
                                        onResetBand = {
                                            if (eqBands[i] != 0f) {
                                                haptic.click()
                                                eqBands[i] = 0f
                                                emitChange(nextBands = eqBands.toList())
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                }
                            }
                        }
                    }

                    // Preamp headroom control
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BrowseGutter),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Preamp",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Adjust overall gain & headroom before EQ filters",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (eqEnabled && abs(eqPreamp) >= 0.05f) {
                                        colors.primaryContainer
                                    } else {
                                        colors.surfaceContainerHigh
                                    },
                                    contentColor = if (eqEnabled && abs(eqPreamp) >= 0.05f) {
                                        colors.onPrimaryContainer
                                    } else {
                                        colors.onSurfaceVariant
                                    },
                                    modifier = Modifier.clickable {
                                        if (eqPreamp != 0f) {
                                            haptic.click()
                                            emitChange(nextPreamp = 0f)
                                        }
                                    },
                                ) {
                                    Text(
                                        text = formatSignedDb(eqPreamp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "-12",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Slider(
                                    value = eqPreamp,
                                    onValueChange = { raw ->
                                        val snapped = (raw * 2f).roundToInt() / 2f
                                        val clamped = snapped.coerceIn(
                                            EqualizerAudioProcessor.MIN_GAIN_DB,
                                            EqualizerAudioProcessor.MAX_GAIN_DB,
                                        )
                                        if (clamped != eqPreamp) {
                                            if (clamped.roundToInt() != eqPreamp.roundToInt() || clamped == 0f) {
                                                haptic.tick()
                                            }
                                            emitChange(nextEnabled = true, nextPreamp = clamped)
                                        }
                                    },
                                    valueRange = EqualizerAudioProcessor.MIN_GAIN_DB..EqualizerAudioProcessor.MAX_GAIN_DB,
                                    colors = SliderDefaults.colors(
                                        inactiveTrackColor = colors.surfaceContainerHighest,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { contentDescription = "Equalizer preamp" },
                                )
                                Text(
                                    text = "+12",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualizerCurveGraph(
    bandGains: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val lineColor by animateColorAsState(
        targetValue = if (enabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(220),
        label = "eqCurveLine",
    )
    val fillTopColor by animateColorAsState(
        targetValue = if (enabled) colors.primary.copy(alpha = 0.24f) else colors.onSurfaceVariant.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "eqCurveFill",
    )
    val gridColor = colors.outlineVariant.copy(alpha = 0.45f)
    val zeroLineColor = colors.onSurfaceVariant.copy(alpha = 0.35f)
    val dotHalo = colors.surfaceContainerLow

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(1f)
            val centerY = padTop + usableH * 0.5f

            // Reference lines (+12, +6, 0, -6, -12 dB)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            drawLine(
                color = gridColor,
                start = Offset(0f, padTop),
                end = Offset(w, padTop),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, padTop + usableH),
                end = Offset(w, padTop + usableH),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = zeroLineColor,
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dashEffect,
            )

            val count = bandGains.size.coerceAtLeast(2)
            val padX = 12.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val points = List(count) { idx ->
                val x = padX + usableW * (idx.toFloat() / (count - 1).toFloat())
                val norm = (bandGains[idx] / EqualizerAudioProcessor.MAX_GAIN_DB).coerceIn(-1f, 1f)
                val y = centerY - norm * (usableH * 0.5f)
                Offset(x, y)
            }

            // Smooth cubic Bezier path through the 10 band control points
            val curvePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) * 0.5f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(curvePath)
                lineTo(points.last().x, centerY)
                lineTo(points.first().x, centerY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fillTopColor, fillTopColor.copy(alpha = 0.04f)),
                    startY = padTop,
                    endY = padTop + usableH,
                ),
            )

            drawPath(
                path = curvePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            )

            val dotR = 3.6.dp.toPx()
            val haloR = 5.4.dp.toPx()
            points.forEach { pt ->
                drawCircle(color = dotHalo, radius = haloR, center = pt)
                drawCircle(color = lineColor, radius = dotR, center = pt)
            }
        }

        // Subtle +12 / 0 / -12 dB labels on the left
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("+12 dB", fontSize = 9.sp, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
            Text("0 dB", fontSize = 9.sp, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
            Text("-12 dB", fontSize = 9.sp, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun EqualizerBandFader(
    freqLabel: String,
    gainDb: Float,
    enabled: Boolean,
    onGainChange: (Float) -> Unit,
    onResetBand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val latestOnGainChange by rememberUpdatedState(onGainChange)
    val latestOnResetBand by rememberUpdatedState(onResetBand)

    val activeColor by animateColorAsState(
        targetValue = if (enabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "eqBandColor",
    )
    val trackBg = colors.surfaceContainerHighest
    val zeroTickColor = colors.onSurfaceVariant.copy(alpha = 0.35f)
    val thumbHalo = colors.surfaceContainerLow

    val valueLabel = when {
        abs(gainDb) < 0.05f -> "0"
        gainDb > 0f -> "+${formatCompactDb(gainDb)}"
        else -> formatCompactDb(gainDb)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = valueLabel,
            fontSize = 10.sp,
            fontWeight = if (enabled && abs(gainDb) >= 0.05f) FontWeight.Bold else FontWeight.Medium,
            color = if (enabled && abs(gainDb) >= 0.05f) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { latestOnResetBand() },
                        onTap = { pos ->
                            val pad = 10.dp.toPx()
                            val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                            val frac = 1f - ((pos.y - pad) / usable).coerceIn(0f, 1f)
                            val db = EqualizerAudioProcessor.MIN_GAIN_DB +
                                frac * (EqualizerAudioProcessor.MAX_GAIN_DB - EqualizerAudioProcessor.MIN_GAIN_DB)
                            latestOnGainChange(db)
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pad = 10.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        fun applyY(y: Float) {
                            val frac = 1f - ((y - pad) / usable).coerceIn(0f, 1f)
                            val db = EqualizerAudioProcessor.MIN_GAIN_DB +
                                frac * (EqualizerAudioProcessor.MAX_GAIN_DB - EqualizerAudioProcessor.MIN_GAIN_DB)
                            latestOnGainChange(db)
                        }
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dy = abs(change.position.y - down.position.y)
                            if (dragged || dy > 4f) {
                                dragged = true
                                change.consume()
                                applyY(change.position.y)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 10.dp.toPx()
                val trackW = 5.dp.toPx()
                val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
                val cx = size.width * 0.5f
                val centerY = pad + usableH * 0.5f

                // Track background
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(cx - trackW * 0.5f, pad),
                    size = Size(trackW, usableH),
                    cornerRadius = CornerRadius(trackW * 0.5f, trackW * 0.5f),
                )

                // Center 0 dB tick
                drawLine(
                    color = zeroTickColor,
                    start = Offset(cx - 7.dp.toPx(), centerY),
                    end = Offset(cx + 7.dp.toPx(), centerY),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val norm = (gainDb / EqualizerAudioProcessor.MAX_GAIN_DB).coerceIn(-1f, 1f)
                val thumbY = centerY - norm * (usableH * 0.5f)

                // Active fill from 0 dB center to thumb
                val topY = minOf(centerY, thumbY)
                val fillH = abs(thumbY - centerY)
                if (fillH > 0.5f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(cx - trackW * 0.5f, topY),
                        size = Size(trackW, fillH),
                        cornerRadius = CornerRadius(trackW * 0.5f, trackW * 0.5f),
                    )
                }

                // Thumb
                drawCircle(
                    color = thumbHalo,
                    radius = 8.dp.toPx(),
                    center = Offset(cx, thumbY),
                )
                drawCircle(
                    color = activeColor,
                    radius = 6.dp.toPx(),
                    center = Offset(cx, thumbY),
                )
            }
        }

        Text(
            text = freqLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatCompactDb(db: Float): String {
    val rounded = (db * 2f).roundToInt() / 2f
    return if (abs(rounded - rounded.roundToInt()) < 0.01f) {
        rounded.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

private fun formatSignedDb(db: Float): String {
    val rounded = (db * 2f).roundToInt() / 2f
    return when {
        abs(rounded) < 0.05f -> "0.0 dB"
        rounded > 0f -> "+${String.format(Locale.US, "%.1f", rounded)} dB"
        else -> "${String.format(Locale.US, "%.1f", rounded)} dB"
    }
}
