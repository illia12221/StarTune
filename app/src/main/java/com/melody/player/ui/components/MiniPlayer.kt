package com.fcs.startune.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Pause
import com.fcs.startune.ui.icons.SkipNext
import com.fcs.startune.ui.icons.SkipPrevious
import com.fcs.startune.ui.theme.rememberAnimatedMiniPlayerColors
import com.fcs.startune.viewmodel.PlaybackProgress
import com.fcs.startune.viewmodel.PlayerState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MiniPlayer(
    playerState: PlayerState,
    playbackProgress: StateFlow<PlaybackProgress>,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipPrevious: () -> Unit = {},
    playerExpanded: Boolean = false,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
) {
    AnimatedVisibility(
        visible = (playerState.currentSong != null) && !playerState.miniPlayerHidden,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        ) + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        val song = playerState.currentSong ?: return@AnimatedVisibility
        val miniColors = rememberAnimatedMiniPlayerColors(song.albumArtUri)
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val haptic = LocalAppHaptics.current
        val coroutineScope = rememberCoroutineScope()

        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.975f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 550f),
            label = "miniPlayerPressScale",
        )
        val landingScale = remember { Animatable(1f) }
        val landingDipY = remember { Animatable(0f) }
        var wasExpanded by remember { mutableStateOf(playerExpanded) }
        LaunchedEffect(playerExpanded) {
            if (wasExpanded && !playerExpanded) {
                kotlinx.coroutines.delay(110L)
                launch {
                    landingScale.animateTo(0.964f, tween(durationMillis = 65))
                    landingScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.50f, stiffness = 460f),
                    )
                }
                launch {
                    landingDipY.animateTo(3.5f, tween(durationMillis = 65))
                    landingDipY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = 460f),
                    )
                }
            }
            wasExpanded = playerExpanded
        }

        val playCorner by animateDpAsState(
            targetValue = if (playerState.isPlaying) 14.dp else 22.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "miniPlayShape",
        )

        var swipeOffset by remember { mutableStateOf(Offset.Zero) }
        var returnAnimation by remember { mutableStateOf<Job?>(null) }
        val latestOpen by rememberUpdatedState(onClick)
        val latestDismiss by rememberUpdatedState(onDismiss)
        val latestNext by rememberUpdatedState(onSkipNext)
        val latestPrevious by rememberUpdatedState(onSkipPrevious)
        val density = LocalDensity.current
        val verticalThreshold = with(density) { 36.dp.toPx() }
        val horizontalThreshold = with(density) { 52.dp.toPx() }
        val maxHorizontal = with(density) { 54.dp.toPx() }

        fun settleOffset() {
            returnAnimation?.cancel()
            val start = swipeOffset
            returnAnimation = coroutineScope.launch {
                animate(
                    initialValue = 1f,
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                ) { fraction, _ ->
                    swipeOffset = start * fraction
                }
            }
        }

        LaunchedEffect(playerState.miniPlayerHidden) {
            if (!playerState.miniPlayerHidden && swipeOffset.y > 0f) settleOffset()
        }

        Surface(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .fillMaxWidth()
                .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
                .offset {
                    IntOffset(swipeOffset.x.roundToInt(), swipeOffset.y.roundToInt())
                }
                .graphicsLayer {
                    val combinedScale = pressScale * landingScale.value
                    scaleX = combinedScale
                    scaleY = combinedScale
                    translationY = landingDipY.value.dp.toPx()
                }
                .pointerInput(verticalThreshold, horizontalThreshold, maxHorizontal, playerState.miniPlayerHidden) {
                    if (playerState.miniPlayerHidden) return@pointerInput
                    var drag = Offset.Zero
                    detectDragGestures(
                        onDragStart = {
                            returnAnimation?.cancel()
                            drag = Offset.Zero
                            swipeOffset = Offset.Zero
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag += amount
                            swipeOffset = if (abs(drag.x) > abs(drag.y)) {
                                Offset((drag.x * 0.55f).coerceIn(-maxHorizontal, maxHorizontal), 0f)
                            } else {
                                Offset(0f, drag.y.coerceIn(0f, size.height.toFloat()) * 0.65f)
                            }
                        },
                        onDragEnd = endDrag@{
                            val vertical = abs(drag.y) > abs(drag.x) * 1.2f
                            when {
                                vertical && drag.y >= verticalThreshold -> {
                                    haptic.click()
                                    latestDismiss()
                                    return@endDrag
                                }
                                vertical && drag.y <= -verticalThreshold -> {
                                    haptic.click()
                                    latestOpen()
                                }
                                !vertical && (abs(drag.x) > abs(drag.y)) && (abs(drag.x) >= horizontalThreshold) -> {
                                    haptic.click()
                                    if (drag.x < 0f) latestNext() else latestPrevious()
                                }
                            }
                            settleOffset()
                        },
                        onDragCancel = { settleOffset() },
                    )
                },
            shape = RoundedCornerShape(22.dp),
            color = miniColors.container,
            contentColor = miniColors.title,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        if (!playerState.miniPlayerHidden) {
                            customActions = listOf(
                                CustomAccessibilityAction("Hide mini-player") {
                                    haptic.click()
                                    onDismiss()
                                    true
                                },
                                CustomAccessibilityAction("Previous track") {
                                    haptic.click()
                                    onSkipPrevious()
                                    true
                                },
                            )
                        }
                    }
                    .clickable(
                        enabled = !playerState.miniPlayerHidden,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Open player",
                        onClick = {
                            haptic.click()
                            onClick()
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 8.dp, top = 9.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.id },
                        transitionSpec = {
                            val dir = if (playerState.trackTransitionDirection >= 0) 1 else -1
                            val enter = slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 450f),
                                initialOffsetX = { (it * 0.30f * dir).roundToInt() },
                            ) + fadeIn(tween(durationMillis = 190))
                            val exit = slideOutHorizontally(
                                animationSpec = tween(durationMillis = 140),
                                targetOffsetX = { (-it * 0.24f * dir).roundToInt() },
                            ) + fadeOut(tween(durationMillis = 110))
                            enter.togetherWith(exit).using(SizeTransform(clip = true))
                        },
                        modifier = Modifier.weight(1f),
                        label = "miniPlayerTrackTransition",
                    ) { currentTrack ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(miniColors.artworkPlaceholder),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = miniColors.title.copy(alpha = 0.72f),
                                    modifier = Modifier.size(22.dp),
                                )
                                AsyncImage(
                                    model = currentTrack.albumArtUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = currentTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = miniColors.title,
                                    maxLines = adaptiveMaxLines(),
                                    overflow = adaptiveTextOverflow(),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveEqualizer(
                                        playing = playerState.isPlaying,
                                        color = miniColors.progressActive,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = currentTrack.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = miniColors.subtitle,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        val prevKick = remember { Animatable(0f) }
                        var prevKickJob by remember { mutableStateOf<Job?>(null) }

                        IconButton(
                            onClick = {
                                haptic.click()
                                prevKickJob?.cancel()
                                prevKickJob = coroutineScope.launch {
                                    prevKick.snapTo(0f)
                                    prevKick.animateTo(-5f, tween(durationMillis = 70))
                                    prevKick.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                                    )
                                }
                                onSkipPrevious()
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = miniColors.actionIcon,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        translationX = prevKick.value.dp.toPx()
                                    },
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                haptic.click()
                                onPlayPause()
                            },
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = miniColors.playContainer,
                                contentColor = miniColors.playContent,
                            ),
                        ) {
                            Crossfade(
                                targetState = playerState.isPlaying,
                                animationSpec = tween(durationMillis = 160),
                                label = "miniPlayerPlayPauseCrossfade",
                            ) { isPlaying ->
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }

                        val nextKick = remember { Animatable(0f) }
                        var nextKickJob by remember { mutableStateOf<Job?>(null) }

                        IconButton(
                            onClick = {
                                haptic.click()
                                nextKickJob?.cancel()
                                nextKickJob = coroutineScope.launch {
                                    nextKick.snapTo(0f)
                                    nextKick.animateTo(5f, tween(durationMillis = 70))
                                    nextKick.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                                    )
                                }
                                onSkipNext()
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next track",
                                tint = miniColors.actionIcon,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        translationX = nextKick.value.dp.toPx()
                                    },
                            )
                        }
                    }
                }

                MiniPlayerProgressBar(
                    playbackProgress = playbackProgress,
                    trackColor = miniColors.progressTrack,
                    activeColor = miniColors.progressActive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 5.dp)
                        .height(2.5.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    playbackProgress: StateFlow<PlaybackProgress>,
    trackColor: Color,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val progressState by playbackProgress.collectAsStateWithLifecycle()
    val progress = if (progressState.durationMs > 0L) {
        (progressState.positionMs.toFloat() / progressState.durationMs).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 250, easing = LinearEasing),
        label = "miniPlayerProgress",
    )

    Canvas(modifier = modifier) {
        val stroke = size.height
        val y = size.height * 0.5f
        drawLine(
            color = trackColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        if (animatedProgress > 0f) {
            drawLine(
                color = activeColor,
                start = Offset(0f, y),
                end = Offset(size.width * animatedProgress, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun ExpressiveEqualizer(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val activity by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "equalizerActivity",
    )
    var phase by remember { mutableFloatStateOf(0f) }
    val animateWave = playing || activity > 0.005f

    LaunchedEffect(animateWave) {
        if (!animateWave) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val dtSeconds = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val speedScale = 0.25f + 0.75f * activity
                    phase = (phase + dtSeconds * 6.981317f * speedScale) % 6.2831855f
                }
                lastFrameNanos = frameTimeNanos
            }
        }
    }

    Canvas(modifier = modifier.size(width = 12.dp, height = 11.dp)) {
        val barCount = 3
        val barWidth = 2.4.dp.toPx()
        val spacing = (size.width - barCount * barWidth) / (barCount - 1)
        val currentPhase = phase
        val currentActivity = activity

        for (i in 0 until barCount) {
            val restFraction = if (i % 2 == 0) 0.34f else 0.24f
            val waveFraction = 0.28f + 0.72f * ((sin(currentPhase + i * 1.8f) + 1f) / 2f)
            val fraction = restFraction + (waveFraction - restFraction) * currentActivity
            val barHeight = size.height * fraction
            val x = i * (barWidth + spacing) + barWidth / 2f
            drawLine(
                color = color,
                start = Offset(x, size.height),
                end = Offset(x, size.height - barHeight),
                strokeWidth = barWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}
