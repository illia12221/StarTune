package com.fcs.startune.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import com.fcs.startune.player.EqualizerAudioProcessor
import com.fcs.startune.player.SpatialSurroundAudioProcessor
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.MorphingIconBadge
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Equalizer
import com.fcs.startune.ui.icons.Remove
import com.fcs.startune.ui.icons.Sensors
import com.fcs.startune.ui.icons.SpatialAudio
import com.fcs.startune.ui.icons.Speed
import com.fcs.startune.ui.icons.Tune
import com.fcs.startune.ui.icons.VolumeUp
import java.util.Locale
import kotlin.math.roundToInt

private val SheetExitEasing = CubicBezierEasing(0.32f, 0.0f, 0.20f, 1.0f)

private data class SoundPreset(
    val label: String,
    val bassEnabled: Boolean,
    val bassGainDb: Int,
    val reverbPercent: Int,
    val speedPercent: Int,
    val pitchPercent: Int,
    val midPercent: Int,
    val sidePercent: Int,
    val spatialEnabled: Boolean = false,
    val spatialLevel: Int = SpatialSurroundAudioProcessor.DEFAULT_LEVEL,
    val spatialPercent: Int = 100,
)

private val soundPresets = listOf(
    SoundPreset("Original", bassEnabled = false, bassGainDb = 5, reverbPercent = 0, speedPercent = 100, pitchPercent = 100, midPercent = 100, sidePercent = 100),
    SoundPreset("Spatial Stage", bassEnabled = false, bassGainDb = 5, reverbPercent = 0, speedPercent = 100, pitchPercent = 100, midPercent = 100, sidePercent = 100, spatialEnabled = true, spatialLevel = SpatialSurroundAudioProcessor.RoomLevel.ROOM.id, spatialPercent = 100),
    SoundPreset("Deep Bass", bassEnabled = true, bassGainDb = 8, reverbPercent = 0, speedPercent = 100, pitchPercent = 100, midPercent = 100, sidePercent = 100),
    SoundPreset("Club", bassEnabled = true, bassGainDb = 11, reverbPercent = 18, speedPercent = 100, pitchPercent = 100, midPercent = 100, sidePercent = 100),
    SoundPreset("Slowed + Reverb", bassEnabled = true, bassGainDb = 5, reverbPercent = 32, speedPercent = 85, pitchPercent = 85, midPercent = 100, sidePercent = 100),
    SoundPreset("Nightcore", bassEnabled = false, bassGainDb = 5, reverbPercent = 0, speedPercent = 120, pitchPercent = 120, midPercent = 100, sidePercent = 100),
    SoundPreset("Mono", bassEnabled = false, bassGainDb = 5, reverbPercent = 0, speedPercent = 100, pitchPercent = 100, midPercent = 100, sidePercent = 0),
)

private val bassGainPresets = listOf("Low" to 5, "Mid" to 9, "High" to 13)

private val stereoPresets = listOf(
    Triple("Stereo", 100, 100),
    Triple("Mono", 100, 0),
    Triple("Sides", 0, 100),
)

@Composable
internal fun AudioEffectsSheet(
    visible: Boolean,
    speed: Float,
    pitch: Float,
    midGain: Float,
    sideGain: Float,
    reverbAmount: Float,
    bassBoostEnabled: Boolean,
    bassBoostMaxGain: Float,
    spatialEnabled: Boolean,
    spatialLevel: Int,
    spatialStrength: Float,
    equalizerEnabled: Boolean,
    equalizerPreampDb: Float,
    equalizerBandGains: List<Float>,
    onDynamicBassChange: (Boolean, Float) -> Unit,
    onSpatialSurroundChange: (Boolean, Int, Float) -> Unit,
    onEqualizerToggle: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onReverbChange: (Float) -> Unit,
    onMidSideChange: (Float, Float) -> Unit,
    onEffectsChange: (Float, Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val context = LocalContext.current
    val availableRooms = remember(context) {
        SpatialSurroundAudioProcessor.availableRoomLevels(context.assets)
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val openProgress = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffset = remember { Animatable(0f) }
    val backPreview = remember { Animatable(0f) }

    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var pendingCloseStartProgress by remember { mutableFloatStateOf(Float.NaN) }
    var pendingCloseVelocity by remember { mutableFloatStateOf(0f) }
    var lastLiveBackProgress by remember { mutableFloatStateOf(0f) }

    val fallbackOffscreenPx = with(density) { 720.dp.toPx() }
    val backSlidePx = with(density) { 76.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 18.dp.toPx() }
    val minDismissDragPx = with(density) { 112.dp.toPx() }
    val dismissVelocityPx = with(density) { 820.dp.toPx() }

    val latestOnDismiss by rememberUpdatedState(onDismiss)

    fun currentOffscreenY(): Float = if (sheetHeightPx > 1f) sheetHeightPx else fallbackOffscreenPx

    fun dismissSmoothly(velocityYPx: Float = 0f, extraOffsetPx: Float = 0f) {
        val offscreenY = currentOffscreenY()
        val currentY = (1f - openProgress.value) * offscreenY + dragOffset.value.coerceAtLeast(0f) + extraOffsetPx
        pendingCloseStartProgress = (1f - currentY / offscreenY).coerceIn(0f, 1f)
        pendingCloseVelocity = -(velocityYPx / offscreenY).coerceIn(0f, 10f)
        latestOnDismiss()
    }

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
            val captured = lastLiveBackProgress
            dismissSmoothly(extraOffsetPx = captured * backSlidePx)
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
            pendingCloseStartProgress = Float.NaN
            pendingCloseVelocity = 0f
            lastLiveBackProgress = 0f
            backPreview.snapTo(0f)
            dragOffset.snapTo(0f)
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 340f,
                    visibilityThreshold = 0.0005f,
                ),
            )
        } else {
            val startProgress = pendingCloseStartProgress
            val initialVel = pendingCloseVelocity
            pendingCloseStartProgress = Float.NaN
            pendingCloseVelocity = 0f
            if (!startProgress.isNaN()) {
                openProgress.snapTo(startProgress)
                dragOffset.snapTo(0f)
                backPreview.snapTo(0f)
                lastLiveBackProgress = 0f
            }
            if (initialVel < -0.25f) {
                openProgress.animateTo(
                    targetValue = 0f,
                    initialVelocity = initialVel,
                    animationSpec = spring(
                        dampingRatio = 1.0f,
                        stiffness = 320f,
                        visibilityThreshold = 0.0005f,
                    ),
                )
            } else {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 300, easing = SheetExitEasing),
                )
            }
            dragOffset.snapTo(0f)
            backPreview.snapTo(0f)
            lastLiveBackProgress = 0f
        }
    }

    val isShown by remember { derivedStateOf { visible || openProgress.value > 0.001f } }
    if (!isShown) return

    var bassEnabled by remember { mutableStateOf(bassBoostEnabled) }
    var bassGainDb by remember { mutableIntStateOf(bassBoostMaxGain.roundToInt().coerceIn(3, 15)) }
    var spatialOn by remember { mutableStateOf(spatialEnabled) }
    var spatialRoomLevel by remember { mutableIntStateOf(spatialLevel.coerceIn(0, 3)) }
    var spatialPercent by remember { mutableIntStateOf((spatialStrength * 100).roundToInt().coerceIn(20, 100)) }
    var speedPercent by remember { mutableIntStateOf((speed * 100).roundToInt().coerceIn(50, 200)) }
    var pitchPercent by remember { mutableIntStateOf((pitch * 100).roundToInt().coerceIn(50, 200)) }
    var reverbPercent by remember { mutableIntStateOf((reverbAmount * 100).roundToInt().coerceIn(0, 100)) }
    var midPercent by remember { mutableIntStateOf((midGain * 100).roundToInt().coerceIn(0, 100)) }
    var sidePercent by remember { mutableIntStateOf((sideGain * 100).roundToInt().coerceIn(0, 100)) }

    LaunchedEffect(visible) {
        if (visible) {
            bassEnabled = bassBoostEnabled
            bassGainDb = bassBoostMaxGain.roundToInt().coerceIn(3, 15)
            spatialOn = spatialEnabled
            spatialRoomLevel = spatialLevel.coerceIn(0, 3)
            spatialPercent = (spatialStrength * 100).roundToInt().coerceIn(20, 100)
            speedPercent = (speed * 100).roundToInt().coerceIn(50, 200)
            pitchPercent = (pitch * 100).roundToInt().coerceIn(50, 200)
            reverbPercent = (reverbAmount * 100).roundToInt().coerceIn(0, 100)
            midPercent = (midGain * 100).roundToInt().coerceIn(0, 100)
            sidePercent = (sideGain * 100).roundToInt().coerceIn(0, 100)
        }
    }

    fun updateSpeedPitch(newSpeed: Int, newPitch: Int) {
        if ((newSpeed == speedPercent) && (newPitch == pitchPercent)) return
        speedPercent = newSpeed
        pitchPercent = newPitch
        onEffectsChange(newSpeed / 100f, newPitch / 100f)
    }

    fun updateBass(enabled: Boolean, gainDb: Int) {
        val clamped = gainDb.coerceIn(3, 15)
        if ((enabled == bassEnabled) && (clamped == bassGainDb)) return
        bassEnabled = enabled
        bassGainDb = clamped
        onDynamicBassChange(enabled, clamped.toFloat())
    }

    fun updateSpatial(enabled: Boolean, level: Int, percent: Int) {
        val clampedLevel = level.coerceIn(0, 3)
        val clampedPercent = percent.coerceIn(20, 100)
        if ((enabled == spatialOn) && (clampedLevel == spatialRoomLevel) && (clampedPercent == spatialPercent)) return
        spatialOn = enabled
        spatialRoomLevel = clampedLevel
        spatialPercent = clampedPercent
        onSpatialSurroundChange(enabled, clampedLevel, clampedPercent / 100f)
    }

    fun updateReverb(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        if (clamped == reverbPercent) return
        reverbPercent = clamped
        onReverbChange(clamped / 100f)
    }

    fun updateMidSide(mid: Int, side: Int) {
        val clampedMid = mid.coerceIn(0, 100)
        val clampedSide = side.coerceIn(0, 100)
        if ((clampedMid == midPercent) && (clampedSide == sidePercent)) return
        midPercent = clampedMid
        sidePercent = clampedSide
        onMidSideChange(clampedMid / 100f, clampedSide / 100f)
    }

    fun applyPreset(preset: SoundPreset) {
        haptic.mediumClick()
        val resolvedSpatialLevel = if (availableRooms.any { it.id == preset.spatialLevel }) {
            preset.spatialLevel
        } else {
            availableRooms.firstOrNull()?.id ?: preset.spatialLevel
        }
        updateBass(preset.bassEnabled, preset.bassGainDb)
        updateSpatial(preset.spatialEnabled, resolvedSpatialLevel, preset.spatialPercent)
        updateReverb(preset.reverbPercent)
        updateSpeedPitch(preset.speedPercent, preset.pitchPercent)
        updateMidSide(preset.midPercent, preset.sidePercent)
    }

    val activeCount = (if (equalizerEnabled) 1 else 0) +
        (if (bassEnabled) 1 else 0) +
        (if (spatialOn) 1 else 0) +
        (if (reverbPercent > 0) 1 else 0) +
        (if (speedPercent != 100 || pitchPercent != 100) 1 else 0) +
        (if (midPercent != 100 || sidePercent != 100) 1 else 0)

    val listState = rememberLazyListState()
    val hasScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6 }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val current = dragOffset.value
                if (current > 0f && available.y < 0f) {
                    val next = (current + available.y).coerceAtLeast(0f)
                    val consumedY = next - current
                    scope.launch { dragOffset.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    val next = (dragOffset.value + available.y).coerceAtLeast(0f)
                    scope.launch { dragOffset.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val current = dragOffset.value
                if (current > 0f) {
                    val threshold = maxOf(minDismissDragPx, currentOffscreenY() * 0.22f)
                    if (current > threshold || available.y > dismissVelocityPx) {
                        haptic.click()
                        dismissSmoothly(velocityYPx = available.y.coerceAtLeast(0f))
                    } else {
                        dragOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { paneTitle = "Audio effects" },
    ) {
        // GPU-driven scrim synchronized with open, close, swipe drag & predictive back
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offscreenY = currentOffscreenY()
                    val dragFrac = (dragOffset.value.coerceAtLeast(0f) / offscreenY).coerceIn(0f, 1f)
                    val backFrac = when {
                        activeBackEvent != null -> lastLiveBackProgress
                        !pendingCloseStartProgress.isNaN() -> lastLiveBackProgress
                        else -> backPreview.value
                    }
                    alpha = (openProgress.value * (1f - dragFrac) * (1f - 0.35f * backFrac)).coerceIn(0f, 1f)
                }
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(
                    enabled = visible,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptic.click()
                        dismissSmoothly()
                    },
                ),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 48.dp)
                .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    val p = openProgress.value
                    val offscreenY = currentOffscreenY()
                    val backFrac = when {
                        activeBackEvent != null -> lastLiveBackProgress
                        !pendingCloseStartProgress.isNaN() -> lastLiveBackProgress
                        else -> backPreview.value
                    }
                    translationY = (1f - p) * offscreenY + dragOffset.value + backFrac * backSlidePx
                    val scaleBoost = p * (1f - 0.04f * backFrac)
                    scaleX = 0.96f + 0.04f * scaleBoost
                    scaleY = 0.97f + 0.03f * scaleBoost
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    alpha = (p * 3f).coerceIn(0f, 1f)
                }
                .pointerInput(Unit) {
                    detectTapGestures { /* keep taps inside sheet from falling through to scrim */ }
                }
                .nestedScroll(nestedScrollConnection),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = colors.surface,
            tonalElevation = 1.dp,
            shadowElevation = 12.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Drag handle & pinned header (always draggable to dismiss smoothly)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(visible) {
                            if (!visible) return@pointerInput
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val nextRaw = dragOffset.value + dragAmount
                                    val next = if (nextRaw < 0f) {
                                        (dragOffset.value + dragAmount * 0.18f).coerceAtLeast(-maxUpwardOverdragPx)
                                    } else {
                                        nextRaw
                                    }
                                    scope.launch { dragOffset.snapTo(next) }
                                },
                                onDragEnd = {
                                    val velY = tracker.calculateVelocity().y
                                    val threshold = maxOf(minDismissDragPx, currentOffscreenY() * 0.22f)
                                    if (dragOffset.value > threshold || velY > dismissVelocityPx) {
                                        haptic.click()
                                        dismissSmoothly(velocityYPx = velY.coerceAtLeast(0f))
                                    } else {
                                        scope.launch {
                                            dragOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffset.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                                        )
                                    }
                                },
                            )
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.onSurfaceVariant.copy(alpha = 0.34f)),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MorphingIconBadge(
                            icon = Icons.Default.Tune,
                            active = activeCount > 0,
                            size = 46.dp,
                            iconSize = 22.dp,
                            inactiveContainerColor = colors.surfaceContainerHigh,
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audio effects",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                            Text(
                                text = if (activeCount == 0) {
                                    "Original sound for now"
                                } else {
                                    "$activeCount ${if (activeCount == 1) "effect" else "effects"} active"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activeCount > 0) colors.primary else colors.onSurfaceVariant,
                            )
                        }

                        Surface(
                            onClick = {
                                applyPreset(soundPresets.first())
                                if (equalizerEnabled) onEqualizerToggle(false)
                            },
                            enabled = activeCount > 0,
                            shape = CircleShape,
                            color = if (activeCount > 0) colors.secondaryContainer else colors.surfaceContainerLow,
                            contentColor = if (activeCount > 0) {
                                colors.onSecondaryContainer
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }

                    val dividerColor by animateColorAsState(
                        targetValue = if (hasScrolled) colors.outlineVariant.copy(alpha = 0.45f) else Color.Transparent,
                        animationSpec = tween(180),
                        label = "effectsHeaderDivider",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(dividerColor),
                    )
                }


                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    item(key = "presets") {
                        LazyRow(
                            modifier = Modifier.padding(bottom = 11.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(soundPresets, key = SoundPreset::label) { preset ->
                                val activeRoomId = availableRooms.firstOrNull { it.id == spatialRoomLevel }?.id
                                    ?: availableRooms.firstOrNull()?.id
                                    ?: spatialRoomLevel
                                val isSelected = bassEnabled == preset.bassEnabled &&
                                    (!preset.bassEnabled || bassGainDb == preset.bassGainDb) &&
                                    spatialOn == preset.spatialEnabled &&
                                    (!preset.spatialEnabled || ((availableRooms.size <= 1 || activeRoomId == preset.spatialLevel) && spatialPercent == preset.spatialPercent)) &&
                                    reverbPercent == preset.reverbPercent &&
                                    speedPercent == preset.speedPercent &&
                                    pitchPercent == preset.pitchPercent &&
                                    midPercent == preset.midPercent &&
                                    sidePercent == preset.sidePercent

                                Surface(
                                    onClick = { applyPreset(preset) },
                                    shape = CircleShape,
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                                    contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                        }
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dedicated 10-band biquad Equalizer entry (opens separate full-screen window)
                    item(key = "equalizer_entry") {
                        val eqPresetLabel = remember(equalizerBandGains, equalizerPreampDb) {
                            EqualizerAudioProcessor.findMatchingPreset(equalizerBandGains, equalizerPreampDb)?.label
                        }
                        val eqSubtitle = when {
                            equalizerEnabled && eqPresetLabel != null -> "On · $eqPresetLabel · 31 Hz – 16 kHz"
                            equalizerEnabled -> "On · Custom curve · 31 Hz – 16 kHz"
                            else -> "10-band biquad DSP · Open screen"
                        }
                        Surface(
                            onClick = {
                                haptic.click()
                                onOpenEqualizer()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 11.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MorphingIconBadge(
                                    icon = Icons.Default.Equalizer,
                                    active = equalizerEnabled,
                                    size = 42.dp,
                                    iconSize = 20.dp,
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "10-band Equalizer",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                    Text(
                                        text = eqSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (equalizerEnabled) colors.primary else colors.onSurfaceVariant,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                }

                                Switch(
                                    checked = equalizerEnabled,
                                    onCheckedChange = { checked ->
                                        haptic.mediumClick()
                                        onEqualizerToggle(checked)
                                    },
                                )

                                BrowseChevron()
                            }
                        }
                    }

                    // Spotlight card: JamesDSP-inspired Dynamic Bass Boost
                    item(key = "dynamic_bass") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 11.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MorphingIconBadge(
                                        icon = Icons.Default.Equalizer,
                                        active = bassEnabled,
                                        size = 42.dp,
                                        iconSize = 20.dp,
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Dynamic Bass Boost",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = adaptiveMaxLines(),
                                            overflow = adaptiveTextOverflow(),
                                        )
                                        Text(
                                            text = if (bassEnabled) {
                                                "Auto-tracking bass · up to +$bassGainDb dB"
                                            } else {
                                                "Adaptive frequency-tracking bass boost"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = adaptiveMaxLines(),
                                            overflow = adaptiveTextOverflow(),
                                        )
                                    }

                                    Switch(
                                        checked = bassEnabled,
                                        onCheckedChange = { checked ->
                                            haptic.mediumClick()
                                            updateBass(checked, bassGainDb)
                                        },
                                    )
                                }

                                AnimatedVisibility(
                                    visible = bassEnabled,
                                    enter = expandVertically(
                                        animationSpec = spring<IntSize>(dampingRatio = 0.88f, stiffness = 400f),
                                    ) + fadeIn(tween(220)),
                                    exit = shrinkVertically(
                                        animationSpec = spring<IntSize>(dampingRatio = 0.95f, stiffness = 440f),
                                    ) + fadeOut(tween(160)),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Maximum gain",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.onSurfaceVariant,
                                            )
                                            ValuePill(
                                                text = "+$bassGainDb dB",
                                                highlighted = true,
                                            )
                                        }

                                        Slider(
                                            value = bassGainDb.toFloat(),
                                            onValueChange = { value ->
                                                val next = value.roundToInt().coerceIn(3, 15)
                                                if (next != bassGainDb) {
                                                    haptic.tick()
                                                    updateBass(enabled = true, gainDb = next)
                                                }
                                            },
                                            valueRange = 3f..15f,
                                            steps = 11,
                                            colors = SliderDefaults.colors(
                                                inactiveTrackColor = colors.surfaceContainerHighest,
                                            ),
                                            modifier = Modifier.semantics { contentDescription = "Dynamic bass boost max gain" },
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            bassGainPresets.forEach { (label, db) ->
                                                val selected = bassGainDb == db
                                                Surface(
                                                    onClick = {
                                                        haptic.click()
                                                        updateBass(enabled = true, gainDb = db)
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    shape = CircleShape,
                                                    color = if (selected) {
                                                        colors.primaryContainer
                                                    } else {
                                                        colors.surfaceContainerHigh
                                                    },
                                                    contentColor = if (selected) {
                                                        colors.onPrimaryContainer
                                                    } else {
                                                        colors.onSurfaceVariant
                                                    },
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = "$label · ${db}dB",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            maxLines = adaptiveMaxLines(),
                                                            overflow = adaptiveTextOverflow(),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Spotlight card: EFOtech MLV true-stereo room convolver
                    item(key = "spatial_surround") {
                        val activeRoom = availableRooms.firstOrNull { it.id == spatialRoomLevel }
                            ?: availableRooms.firstOrNull()
                            ?: SpatialSurroundAudioProcessor.RoomLevel.fromId(spatialRoomLevel)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 11.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MorphingIconBadge(
                                        icon = Icons.Default.SpatialAudio,
                                        active = spatialOn,
                                        size = 42.dp,
                                        iconSize = 20.dp,
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Spatial Surround",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = adaptiveMaxLines(),
                                            overflow = adaptiveTextOverflow(),
                                        )
                                        Text(
                                            text = if (spatialOn) {
                                                "EFOtech MLV · ${activeRoom.label} (${activeRoom.samplesLabel}) · $spatialPercent%"
                                            } else {
                                                "True-stereo EFOtech MLV room"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = adaptiveMaxLines(),
                                            overflow = adaptiveTextOverflow(),
                                        )
                                    }

                                    Switch(
                                        checked = spatialOn,
                                        onCheckedChange = { checked ->
                                            haptic.mediumClick()
                                            updateSpatial(checked, activeRoom.id, spatialPercent)
                                        },
                                    )
                                }

                                AnimatedVisibility(
                                    visible = spatialOn,
                                    enter = expandVertically(
                                        animationSpec = spring<IntSize>(dampingRatio = 0.88f, stiffness = 400f),
                                    ) + fadeIn(tween(220)),
                                    exit = shrinkVertically(
                                        animationSpec = spring<IntSize>(dampingRatio = 0.95f, stiffness = 440f),
                                    ) + fadeOut(tween(160)),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (availableRooms.size > 1) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                availableRooms.forEach { room ->
                                                    val selected = activeRoom.id == room.id
                                                    Surface(
                                                        onClick = {
                                                            haptic.click()
                                                            updateSpatial(enabled = true, level = room.id, percent = spatialPercent)
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (selected) {
                                                            colors.primaryContainer
                                                        } else {
                                                            colors.surfaceContainerHigh
                                                        },
                                                        contentColor = if (selected) {
                                                            colors.onPrimaryContainer
                                                        } else {
                                                            colors.onSurfaceVariant
                                                        },
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                        ) {
                                                            Text(
                                                                text = room.label,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = adaptiveMaxLines(),
                                                                overflow = adaptiveTextOverflow(),
                                                            )
                                                            Text(
                                                                text = room.samplesLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (selected) {
                                                                    colors.onPrimaryContainer.copy(alpha = 0.78f)
                                                                } else {
                                                                    colors.onSurfaceVariant.copy(alpha = 0.72f)
                                                                },
                                                                maxLines = 1,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Room mix",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.onSurfaceVariant,
                                            )
                                            ValuePill(
                                                text = "$spatialPercent%",
                                                highlighted = true,
                                            )
                                        }

                                        Slider(
                                            value = spatialPercent.toFloat(),
                                            onValueChange = { value ->
                                                val next = value.roundToInt().coerceIn(20, 100)
                                                if (next / 5 != spatialPercent / 5) haptic.tick()
                                                updateSpatial(enabled = true, level = spatialRoomLevel, percent = next)
                                            },
                                            valueRange = 20f..100f,
                                            colors = SliderDefaults.colors(
                                                inactiveTrackColor = colors.surfaceContainerHighest,
                                            ),
                                            modifier = Modifier.semantics { contentDescription = "Spatial surround mix" },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Segmented M3 Expressive DSP sections (individual lazy items for 120fps first frame)
                    item(key = "reverb") {
                        val reverbActive = reverbPercent > 0

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = mediaRowShape(0, 2),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EffectSectionHeader(
                                    title = "Room Reverb",
                                    subtitle = "Makes hall effect and creates space.",
                                    icon = Icons.Default.Sensors,
                                    active = reverbActive,
                                    trailing = {
                                        ValuePill(
                                            text = if (reverbPercent == 0) "Off" else "$reverbPercent%",
                                            highlighted = reverbActive,
                                            onClick = if (reverbActive) {
                                                {
                                                    haptic.click()
                                                    updateReverb(0)
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    },
                                )

                                Slider(
                                    value = reverbPercent.toFloat(),
                                    onValueChange = { value ->
                                        val next = value.roundToInt()
                                        if (next / 5 != reverbPercent / 5) haptic.tick()
                                        updateReverb(next)
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        inactiveTrackColor = colors.surfaceContainerHighest,
                                    ),
                                    modifier = Modifier.semantics { contentDescription = "Reverb amount" },
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Dry", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    Text("Hall", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    item(key = "speed_pitch") {
                        val speedPitchActive = speedPercent != 100 || pitchPercent != 100
                        val sliderColors = SliderDefaults.colors(
                            inactiveTrackColor = colors.surfaceContainerHighest,
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = mediaRowShape(1, 2),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                EffectSectionHeader(
                                    title = "Speed & Pitch",
                                    subtitle = "Increases the speed and pitch of track.",
                                    icon = Icons.Default.Speed,
                                    active = speedPitchActive,
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    StepperSliderHeader(
                                        label = "Speed",
                                        valueText = String.format(Locale.ROOT, "%.2f×", speedPercent / 100f),
                                        isModified = speedPercent != 100,
                                        canDecrease = speedPercent > 50,
                                        canIncrease = speedPercent < 200,
                                        onDecrease = { updateSpeedPitch((speedPercent - 1).coerceAtLeast(50), pitchPercent) },
                                        onIncrease = { updateSpeedPitch((speedPercent + 1).coerceAtMost(200), pitchPercent) },
                                    ) {
                                        updateSpeedPitch(100, pitchPercent)
                                    }
                                    Slider(
                                        value = speedPercent.toFloat(),
                                        onValueChange = { value ->
                                            val next = value.roundToInt()
                                            if (next / 5 != speedPercent / 5) haptic.tick()
                                            updateSpeedPitch(next, pitchPercent)
                                        },
                                        valueRange = 50f..200f,
                                        colors = sliderColors,
                                        modifier = Modifier.semantics { contentDescription = "Playback speed" },
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    StepperSliderHeader(
                                        label = "Pitch",
                                        valueText = String.format(Locale.ROOT, "%.2f×", pitchPercent / 100f),
                                        isModified = pitchPercent != 100,
                                        canDecrease = pitchPercent > 50,
                                        canIncrease = pitchPercent < 200,
                                        onDecrease = { updateSpeedPitch(speedPercent, (pitchPercent - 1).coerceAtLeast(50)) },
                                        onIncrease = { updateSpeedPitch(speedPercent, (pitchPercent + 1).coerceAtMost(200)) },
                                    ) {
                                        updateSpeedPitch(speedPercent, 100)
                                    }
                                    Slider(
                                        value = pitchPercent.toFloat(),
                                        onValueChange = { value ->
                                            val next = value.roundToInt()
                                            if (next / 5 != pitchPercent / 5) haptic.tick()
                                            updateSpeedPitch(speedPercent, next)
                                        },
                                        valueRange = 50f..200f,
                                        colors = sliderColors,
                                        modifier = Modifier.semantics { contentDescription = "Pitch multiplier" },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "stereo_field") {
                        val stereoActive = midPercent != 100 || sidePercent != 100
                        val sliderColors = SliderDefaults.colors(
                            inactiveTrackColor = colors.surfaceContainerHighest,
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = mediaRowShape(2, 2),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                EffectSectionHeader(
                                    title = "Stereo Field",
                                    subtitle = "Balance between mid and side audio.",
                                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                                    active = stereoActive,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    stereoPresets.forEach { (label, m, s) ->
                                        val selected = midPercent == m && sidePercent == s
                                        Surface(
                                            onClick = {
                                                haptic.click()
                                                updateMidSide(m, s)
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = CircleShape,
                                            color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                                            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = adaptiveMaxLines(),
                                                    overflow = adaptiveTextOverflow(),
                                                )
                                            }
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Center · Mid",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.onSurface,
                                        )
                                        ValuePill(
                                            text = "$midPercent%",
                                            highlighted = midPercent != 100,
                                            onClick = if (midPercent != 100) {
                                                {
                                                    haptic.click()
                                                    updateMidSide(100, sidePercent)
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                    Slider(
                                        value = midPercent.toFloat(),
                                        onValueChange = { value ->
                                            val next = value.roundToInt()
                                            if (next / 5 != midPercent / 5) haptic.tick()
                                            updateMidSide(next, sidePercent)
                                        },
                                        valueRange = 0f..100f,
                                        colors = sliderColors,
                                        modifier = Modifier.semantics { contentDescription = "Mid level" },
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Width · Side",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.onSurface,
                                        )
                                        ValuePill(
                                            text = "$sidePercent%",
                                            highlighted = sidePercent != 100,
                                            onClick = if (sidePercent != 100) {
                                                {
                                                    haptic.click()
                                                    updateMidSide(midPercent, 100)
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                    Slider(
                                        value = sidePercent.toFloat(),
                                        onValueChange = { value ->
                                            val next = value.roundToInt()
                                            if (next / 5 != sidePercent / 5) haptic.tick()
                                            updateMidSide(midPercent, next)
                                        },
                                        valueRange = 0f..100f,
                                        colors = sliderColors,
                                        modifier = Modifier.semantics { contentDescription = "Side level" },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectSectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MorphingIconBadge(
            icon = icon,
            active = active,
            size = 40.dp,
            iconSize = 19.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun StepperSliderHeader(
    label: String,
    valueText: String,
    isModified: Boolean,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
        )

        Surface(
            shape = CircleShape,
            color = if (isModified) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (isModified) colors.onPrimaryContainer else colors.onSurfaceVariant,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canDecrease, role = Role.Button) {
                            haptic.click()
                            onDecrease()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = "Decrease $label",
                        modifier = Modifier.size(16.dp),
                    )
                }

                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = isModified, role = Role.Button) {
                            haptic.click()
                            onReset()
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canIncrease, role = Role.Button) {
                            haptic.click()
                            onIncrease()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Increase $label",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ValuePill(
    text: String,
    highlighted: Boolean,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val bg = if (highlighted) colors.primaryContainer else colors.surfaceContainerHigh
    val fg = if (highlighted) colors.onPrimaryContainer else colors.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        modifier = if (onClick != null) {
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}
