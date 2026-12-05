package com.fcs.startune.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.icons.Forward5
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Replay5
import com.fcs.startune.ui.icons.SkipNext
import com.fcs.startune.ui.icons.SkipPrevious
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private val SeekEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
internal fun PlayerArtwork(
    song: Song,
    transitionDirection: Int,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val seekBy by rememberUpdatedState(onSeekBy)
    val next by rememberUpdatedState(onSkipNext)
    val previous by rememberUpdatedState(onSkipPrevious)

    val swipeThresholdPx = with(density) { 72.dp.toPx() }
    val maxDragPx = with(density) { 148.dp.toPx() }

    Box(modifier, contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = song,
            contentKey = { it.id },
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                val dir = if (transitionDirection >= 0) 1 else -1
                val enter = slideInHorizontally(
                    animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> (fullWidth * 0.45f * dir).roundToInt() },
                ) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(durationMillis = 200))

                val exit = slideOutHorizontally(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> (-fullWidth * 0.40f * dir).roundToInt() },
                ) + scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(durationMillis = 180),
                ) + fadeOut(animationSpec = tween(durationMillis = 150))

                enter.togetherWith(exit).using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "playerArtworkTransition",
        ) { targetSong ->
            var feedbackId by remember(targetSong.id) { mutableIntStateOf(0) }
            var forward by remember(targetSong.id) { mutableStateOf(true) }
            var accumulatedSeconds by remember(targetSong.id) { mutableIntStateOf(5) }
            var tapPoint by remember(targetSong.id) { mutableStateOf(Offset.Unspecified) }

            val badgeAlpha = remember(targetSong.id) { Animatable(0f) }
            val badgeScale = remember(targetSong.id) { Animatable(0.75f) }
            val badgeSlide = remember(targetSong.id) { Animatable(0f) }
            val iconSpin = remember(targetSong.id) { Animatable(0f) }
            val rippleProgress = remember(targetSong.id) { Animatable(0f) }
            val rippleAlpha = remember(targetSong.id) { Animatable(0f) }

            var dragOffsetX by remember(targetSong.id) { mutableFloatStateOf(0f) }
            var settleJob by remember(targetSong.id) { mutableStateOf<Job?>(null) }

            fun springBack(delayMs: Long = 0L) {
                settleJob?.cancel()
                settleJob = coroutineScope.launch {
                    if (delayMs > 0L) delay(delayMs.milliseconds)
                    val start = dragOffsetX
                    if (abs(start) < 0.5f) {
                        dragOffsetX = 0f
                        return@launch
                    }
                    animate(
                        initialValue = start,
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) { value, _ ->
                        dragOffsetX = value
                    }
                }
            }

            LaunchedEffect(targetSong.id, feedbackId) {
                if (feedbackId == 0) return@LaunchedEffect
                val dir = if (forward) 1f else -1f
                coroutineScope {
                    launch {
                        rippleProgress.snapTo(0.20f)
                        rippleProgress.animateTo(1f, tween(durationMillis = 300, easing = SeekEaseOut))
                    }
                    launch {
                        rippleAlpha.snapTo(0.80f)
                        rippleAlpha.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
                    }
                    launch {
                        iconSpin.snapTo(dir * 26f)
                        iconSpin.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.58f,
                                stiffness = 560f,
                            ),
                        )
                    }
                    launch {
                        badgeSlide.snapTo(-dir * 8f)
                        badgeSlide.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = 580f,
                            ),
                        )
                    }
                    launch {
                        badgeScale.snapTo(0.84f)
                        badgeScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = 620f,
                            ),
                        )
                    }
                    launch {
                        badgeAlpha.animateTo(1f, tween(durationMillis = 80, easing = FastOutSlowInEasing))
                    }
                }
                delay(180.milliseconds)
                coroutineScope {
                    launch {
                        badgeAlpha.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                    }
                    launch {
                        badgeScale.animateTo(0.92f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                    }
                    launch {
                        badgeSlide.animateTo(dir * 6f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                    }
                }
            }

            val dragFraction = (dragOffsetX / maxDragPx).coerceIn(-1f, 1f)
            val dragProgress = (abs(dragOffsetX) / swipeThresholdPx).coerceIn(0f, 1f)
            val thresholdReached = abs(dragOffsetX) >= swipeThresholdPx

            Box(contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                            translationX = dragOffsetX
                            rotationZ = dragFraction * 4.5f
                            val scale = 1f - (abs(dragFraction) * 0.05f)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (abs(dragFraction) * 0.20f)
                        }
                        .pointerInput(targetSong.id, swipeThresholdPx, maxDragPx) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    settleJob?.cancel()
                                },
                                onHorizontalDrag = { change, amount ->
                                    change.consume()
                                    dragOffsetX = (dragOffsetX + amount * 0.85f)
                                        .coerceIn(-maxDragPx, maxDragPx)
                                },
                                onDragEnd = {
                                    if (abs(dragOffsetX) >= swipeThresholdPx) {
                                        haptic.mediumClick()
                                        if (dragOffsetX < 0f) next() else previous()
                                        // If already at first/last track with repeat off, spring cleanly back.
                                        springBack(delayMs = 110L)
                                    } else {
                                        springBack()
                                    }
                                },
                                onDragCancel = { springBack() },
                            )
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics {
                                contentDescription = "Album artwork. Double tap left or right to seek 5 seconds."
                            }
                            .pointerInput(targetSong.id) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val isForward = offset.x >= size.width / 2f
                                        haptic.tick()
                                        val chainSameSide = badgeAlpha.value > 0.08f && forward == isForward
                                        accumulatedSeconds = if (chainSameSide) {
                                            (accumulatedSeconds + 5).coerceAtMost(95)
                                        } else {
                                            5
                                        }
                                        forward = isForward
                                        tapPoint = offset
                                        feedbackId++
                                        seekBy(if (isForward) 5000L else -5000L)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.56f)
                                .clip(MaterialYouShapes.Cookie9)
                                .background(colors.onSecondaryContainer.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = colors.onSecondaryContainer.copy(alpha = 0.72f),
                            )
                        }

                        AsyncImage(
                            model = targetSong.albumArtUri,
                            contentDescription = "Album artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Soft directional wash & radial burst on double-tap seek
                        if (rippleAlpha.value > 0.005f || badgeAlpha.value > 0.01f) {
                            val glowTint = colors.primary
                            val scrimTint = Color.Black
                            Canvas(Modifier.fillMaxSize()) {
                                val sideCenter = if (forward) {
                                    Offset(size.width * 0.92f, size.height * 0.5f)
                                } else {
                                    Offset(size.width * 0.08f, size.height * 0.5f)
                                }
                                if (badgeAlpha.value > 0.01f) {
                                    val washRadius = size.maxDimension * 0.72f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                scrimTint.copy(alpha = 0.34f * badgeAlpha.value),
                                                scrimTint.copy(alpha = 0.14f * badgeAlpha.value),
                                                Color.Transparent,
                                            ),
                                            center = sideCenter,
                                            radius = washRadius,
                                        ),
                                        radius = washRadius,
                                        center = sideCenter,
                                    )
                                }
                                if (rippleAlpha.value > 0.005f) {
                                    val origin = if (tapPoint != Offset.Unspecified) tapPoint else sideCenter
                                    val radius = (size.maxDimension * 0.62f) * rippleProgress.value
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                glowTint.copy(alpha = 0.36f * rippleAlpha.value),
                                                Color.White.copy(alpha = 0.18f * rippleAlpha.value),
                                                Color.Transparent,
                                            ),
                                            center = origin,
                                            radius = radius.coerceAtLeast(1f),
                                        ),
                                        radius = radius.coerceAtLeast(1f),
                                        center = origin,
                                    )
                                }
                            }
                        }

                        if (badgeAlpha.value > 0.01f) {
                            Surface(
                                modifier = Modifier
                                    .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                                    .padding(horizontal = 22.dp)
                                    .graphicsLayer {
                                        alpha = badgeAlpha.value
                                        scaleX = badgeScale.value
                                        scaleY = badgeScale.value
                                        translationX = badgeSlide.value.dp.toPx()
                                    },
                                shape = RoundedCornerShape(24.dp),
                                color = colors.surfaceContainerHighest.copy(alpha = 0.88f),
                                contentColor = colors.onSurface,
                                shadowElevation = 6.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = if (forward) Icons.Default.Forward5 else Icons.Default.Replay5,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .graphicsLayer {
                                                rotationZ = iconSpin.value
                                            },
                                    )
                                    Text(
                                        text = if (forward) "+$accumulatedSeconds s" else "−$accumulatedSeconds s",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Directional skip indicator peeking while interactively swiping the artwork
                if (dragProgress > 0.18f) {
                    val isSkipNext = dragOffsetX < 0f
                    val badgeVisAlpha = ((dragProgress - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    val badgeBg by animateColorAsState(
                        targetValue = if (thresholdReached) colors.primary else colors.surfaceContainerHighest,
                        animationSpec = tween(120),
                        label = "swipeBadgeBg",
                    )
                    val badgeFg by animateColorAsState(
                        targetValue = if (thresholdReached) colors.onPrimary else colors.onSurface,
                        animationSpec = tween(120),
                        label = "swipeBadgeFg",
                    )
                    Surface(
                        modifier = Modifier
                            .align(if (isSkipNext) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = 12.dp)
                            .size(48.dp)
                            .graphicsLayer {
                                alpha = badgeVisAlpha
                                val s = 0.72f + (badgeVisAlpha * 0.28f)
                                scaleX = s
                                scaleY = s
                            },
                        shape = if (thresholdReached) MaterialYouShapes.Cookie9 else CircleShape,
                        color = badgeBg,
                        contentColor = badgeFg,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSkipNext) Icons.Default.SkipNext else Icons.Default.SkipPrevious,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
