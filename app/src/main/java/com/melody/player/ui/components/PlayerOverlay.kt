package com.fcs.startune.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import coil.transform.Transformation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.screens.PlayerScreen
import com.fcs.startune.ui.theme.rememberAnimatedPlayerColorScheme
import kotlinx.coroutines.flow.StateFlow
import com.fcs.startune.viewmodel.PlaybackProgress
import com.fcs.startune.viewmodel.PlayerState

private val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

private class PlayerRevealShape(private val anchor: Rect, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = Rect(0f, 0f, size.width, size.height)
        val start = if (anchor.isEmpty) {
            Rect(0f, size.height * 0.9f, size.width, size.height)
        } else {
            anchor
        }
        val radius = with(density) { 24.dp.toPx() } * (1f - progress)
        return Outline.Rounded(RoundRect(lerp(start, full, progress), CornerRadius(radius)))
    }
}

private class BackGestureMemory {
    var startTouchY: Float = Float.NaN
    var lastPreview: Float = 0f
    var lastDeltaY: Float = 0f
}

@Composable
fun PlayerOverlay(
    visible: Boolean,
    miniPlayerBounds: Rect,
    playerState: PlayerState,
    playbackProgress: StateFlow<PlaybackProgress>,
    blurPlayerBackground: Boolean = true,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetSleepTimerFadeOut: (Boolean) -> Unit,
    onSelectQueueSong: (Long) -> Unit,
    onMoveQueueSong: (Long, Long) -> Unit,
    onRemoveQueueSong: (Long) -> Unit,
    isLiked: Boolean,
    onToggleLiked: (Long) -> Unit,
    onOpenAudioEffects: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
) {
    val playerColorScheme = rememberAnimatedPlayerColorScheme(playerState.currentSong?.albumArtUri)
    val haptic = LocalAppHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val reveal = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val cancelPreviewAnim = remember { Animatable(0f) }
    val cancelDeltaYAnim = remember { Animatable(0f) }
    val memory = remember { BackGestureMemory() }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var pendingCancelPreview by remember { mutableFloatStateOf(0f) }
    var pendingCancelDeltaY by remember { mutableFloatStateOf(0f) }
    var cancelGeneration by remember { mutableIntStateOf(0) }

    var closingViaBack by remember { mutableStateOf(false) }
    var closingViaSwipe by remember { mutableStateOf(false) }
    var releasePreview by remember { mutableFloatStateOf(0f) }
    var releaseDeltaY by remember { mutableFloatStateOf(0f) }
    var swipeReleaseOffsetPx by remember { mutableFloatStateOf(0f) }
    var swipeReleaseVelocity by remember { mutableFloatStateOf(0f) }

    val latestOnClose by rememberUpdatedState(onClose)
    val dismissThresholdPx = with(density) { 92.dp.toPx() }
    val flingVelocityPx = with(density) { 720.dp.toPx() }
    val fallbackHeightPx = with(density) { 760.dp.toPx() }

    fun effectiveHeight(): Float = if (containerHeightPx > 1f) containerHeightPx else fallbackHeightPx

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = visible,
        onBackCancelled = {
            pendingCancelPreview = memory.lastPreview
            pendingCancelDeltaY = memory.lastDeltaY
            memory.startTouchY = Float.NaN
            memory.lastPreview = 0f
            memory.lastDeltaY = 0f
            cancelGeneration++
        },
        onBackCompleted = {
            haptic.click()
            closingViaBack = memory.lastPreview > 0f
            closingViaSwipe = false
            releasePreview = memory.lastPreview
            releaseDeltaY = memory.lastDeltaY
            memory.startTouchY = Float.NaN
            memory.lastPreview = 0f
            memory.lastDeltaY = 0f
            pendingCancelPreview = 0f
            pendingCancelDeltaY = 0f
            latestOnClose()
        },
    )

    val activeBackEvent = if (visible) {
        (backState.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent
    } else {
        null
    }

    if (activeBackEvent != null) {
        closingViaBack = false
        pendingCancelPreview = 0f
        if (memory.startTouchY.isNaN()) {
            memory.startTouchY = activeBackEvent.touchY
        }
        memory.lastPreview = LinearOutSlowInEasing.transform(activeBackEvent.progress.coerceIn(0f, 1f))
        memory.lastDeltaY = activeBackEvent.touchY - memory.startTouchY
    }

    LaunchedEffect(cancelGeneration) {
        if (cancelGeneration > 0) {
            val startP = pendingCancelPreview
            val startY = pendingCancelDeltaY
            cancelPreviewAnim.snapTo(startP)
            cancelDeltaYAnim.snapTo(startY)
            pendingCancelPreview = 0f
            pendingCancelDeltaY = 0f
            if (startP > 0f) {
                val spec = spring<Float>(dampingRatio = 0.80f, stiffness = 780f)
                coroutineScope {
                    launch { cancelPreviewAnim.animateTo(0f, spec) }
                    launch { cancelDeltaYAnim.animateTo(0f, spec) }
                }
            }
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            closingViaBack = false
            closingViaSwipe = false
            releasePreview = 0f
            releaseDeltaY = 0f
            swipeReleaseOffsetPx = 0f
            swipeReleaseVelocity = 0f
            dragOffsetY.snapTo(0f)
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 270, easing = EmphasizedDecelerateEasing),
            )
        } else {
            when {
                closingViaSwipe -> {
                    val height = effectiveHeight()
                    val normalizedVel = -(swipeReleaseVelocity / height).coerceIn(0.4f, 9f)
                    reveal.animateTo(
                        targetValue = 0f,
                        initialVelocity = normalizedVel,
                        animationSpec = spring(
                            dampingRatio = 0.90f,
                            stiffness = 380f,
                            visibilityThreshold = 0.001f,
                        ),
                    )
                }
                closingViaBack -> {
                    reveal.animateTo(
                        targetValue = 0f,
                        initialVelocity = -1.6f,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = 410f,
                            visibilityThreshold = 0.001f,
                        ),
                    )
                }
                else -> {
                    reveal.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.92f,
                            stiffness = 440f,
                            visibilityThreshold = 0.001f,
                        ),
                    )
                }
            }
            closingViaBack = false
            closingViaSwipe = false
            releasePreview = 0f
            releaseDeltaY = 0f
            swipeReleaseOffsetPx = 0f
            swipeReleaseVelocity = 0f
            dragOffsetY.snapTo(0f)
            cancelPreviewAnim.snapTo(0f)
            cancelDeltaYAnim.snapTo(0f)
        }
    }

    val isRevealing by remember { derivedStateOf { reveal.value > 0.001f } }
    if (visible || isRevealing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { containerHeightPx = it.height.toFloat() },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val height = effectiveHeight()
                        val dragFrac = (dragOffsetY.value.coerceAtLeast(0f) / (height * 0.65f)).coerceIn(0f, 1f)
                        val preview = when {
                            activeBackEvent != null -> memory.lastPreview
                            closingViaBack -> releasePreview
                            else -> maxOf(pendingCancelPreview, cancelPreviewAnim.value)
                        }
                        alpha = (reveal.value * (1f - 0.55f * preview) * (1f - 0.72f * dragFrac)).coerceIn(0f, 1f)
                    }
                    .background(Color.Black.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose,
                    ),
            )
            MaterialTheme(colorScheme = playerColorScheme) {
                val colors = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(visible, dismissThresholdPx, flingVelocityPx) {
                            if (!visible) return@pointerInput
                            val tracker = VelocityTracker()
                            var thresholdCrossed = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    tracker.resetTracking()
                                    thresholdCrossed = false
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                    if (next >= dismissThresholdPx && !thresholdCrossed) {
                                        thresholdCrossed = true
                                        haptic.tick()
                                    } else if (next < dismissThresholdPx * 0.85f && thresholdCrossed) {
                                        thresholdCrossed = false
                                    }
                                    scope.launch { dragOffsetY.snapTo(next) }
                                },
                                onDragEnd = {
                                    val velY = tracker.calculateVelocity().y
                                    val current = dragOffsetY.value
                                    if (current >= dismissThresholdPx || (velY > flingVelocityPx && current > 20f)) {
                                        haptic.mediumClick()
                                        closingViaSwipe = true
                                        closingViaBack = false
                                        swipeReleaseOffsetPx = current.coerceAtLeast(0f)
                                        swipeReleaseVelocity = velY.coerceAtLeast(0f)
                                        latestOnClose()
                                    } else {
                                        scope.launch {
                                            dragOffsetY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.72f,
                                                    stiffness = 460f,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.72f,
                                                stiffness = 460f,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                        .graphicsLayer {
                            val progress = reveal.value
                            val direction = 1f
                            val pivotX = 0.88f

                            if (closingViaSwipe) {
                                val exit = (1f - progress).coerceIn(0f, 1f)
                                val height = size.height.coerceAtLeast(1f)
                                val startFrac = (swipeReleaseOffsetPx / height).coerceIn(0f, 0.55f)
                                val startScale = 1f - 0.10f * (startFrac / 0.35f).coerceIn(0f, 1f)
                                val anchorY = if (miniPlayerBounds.isEmpty) height * 0.86f else miniPlayerBounds.top
                                val targetDrop = (anchorY - swipeReleaseOffsetPx).coerceAtLeast(height * 0.32f)

                                val currentScale = (startScale - 0.14f * exit).coerceAtLeast(0.76f)
                                scaleX = currentScale
                                scaleY = currentScale
                                transformOrigin = TransformOrigin(0.5f, 0.18f)
                                translationX = 0f
                                translationY = swipeReleaseOffsetPx + targetDrop * exit
                                val cornerRadius = (30.dp.toPx() * maxOf(startFrac * 3f, 0.65f + 0.35f * exit))
                                    .coerceAtMost(32.dp.toPx())
                                shape = RoundedCornerShape(cornerRadius)
                                clip = true
                                shadowElevation = 24.dp.toPx() * progress
                                alpha = ((progress - 0.06f) / 0.55f).coerceIn(0f, 1f)
                            } else if (closingViaBack) {
                                val exit = 1f - progress
                                val p = releasePreview
                                val baseScale = 1f - 0.15f * p
                                val baseTx = direction * (size.width * 0.12f) * p
                                val baseTy = 18.dp.toPx() * p +
                                    (releaseDeltaY * 0.22f).coerceIn(-32.dp.toPx(), 56.dp.toPx()) * p

                                val finalScale = (baseScale - 0.14f * exit).coerceAtLeast(0.70f)
                                scaleX = finalScale
                                scaleY = finalScale
                                transformOrigin = TransformOrigin(pivotX, 0.5f)
                                translationX = baseTx + direction * (size.width * 0.28f) * exit
                                translationY = baseTy + 92.dp.toPx() * exit
                                val cornerDp = (36.dp * p + 28.dp * exit).coerceAtMost(36.dp)
                                shape = RoundedCornerShape(cornerDp)
                                clip = true
                                shadowElevation = 24.dp.toPx() * progress
                                alpha = ((progress - 0.02f) / 0.88f).coerceIn(0f, 1f)
                            } else {
                                val drag = dragOffsetY.value
                                val preview = if (activeBackEvent != null) {
                                    memory.lastPreview
                                } else {
                                    maxOf(pendingCancelPreview, cancelPreviewAnim.value)
                                }
                                val rawDeltaY = if (activeBackEvent != null) {
                                    memory.lastDeltaY
                                } else if (pendingCancelPreview > 0f) {
                                    pendingCancelDeltaY
                                } else {
                                    cancelDeltaYAnim.value
                                }

                                val positiveDrag = drag.coerceAtLeast(0f)
                                if (positiveDrag > 0f && progress >= 0.999f) {
                                    val dragFrac = (positiveDrag / (size.height.coerceAtLeast(1f) * 0.42f)).coerceIn(0f, 1f)
                                    val scale = 1f - 0.10f * dragFrac
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0.5f, 0.18f)
                                    translationX = 0f
                                    translationY = positiveDrag
                                    shape = RoundedCornerShape(30.dp * dragFrac)
                                    clip = positiveDrag > 0.5f
                                    shadowElevation = 22.dp.toPx() * dragFrac
                                    alpha = 1f
                                } else if ((preview > 0.001f) && (progress >= 0.999f)) {
                                    val scale = 1f - 0.15f * preview
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(pivotX, 0.5f)
                                    translationX = direction * (size.width * 0.12f) * preview
                                    translationY = 18.dp.toPx() * preview +
                                        (rawDeltaY * 0.22f).coerceIn(-32.dp.toPx(), 56.dp.toPx()) * preview
                                    shape = RoundedCornerShape(36.dp * preview)
                                    clip = true
                                    shadowElevation = 24.dp.toPx() * preview
                                    alpha = 1f
                                } else {
                                    scaleX = 1f
                                    scaleY = 1f
                                    translationX = 0f
                                    translationY = 0f
                                    shape = if (progress >= 1f) RectangleShape else PlayerRevealShape(miniPlayerBounds, progress)
                                    clip = progress < 1f
                                    shadowElevation = 0f
                                    alpha = (progress * 4.5f).coerceIn(0f, 1f)
                                }
                            }
                        }
                        .semantics { paneTitle = "Now playing" },
                    color = colors.surfaceContainerLow,
                    contentColor = colors.onSurface,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val artworkUri = playerState.currentSong?.albumArtUri
                        if (blurPlayerBackground && artworkUri != null) {
                            BlurredPlayerArtworkBackdrop(
                                artworkUri = artworkUri,
                                fallback = {
                                    PlayerBackgroundShapes()
                                },
                            )
                        } else {
                            PlayerBackgroundShapes()
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .graphicsLayer {
                                    if (!closingViaBack && !closingViaSwipe) {
                                        val progress = reveal.value
                                        translationY = size.height * 0.12f * (1f - progress)
                                        alpha = ((progress - 0.08f) / 0.92f).coerceIn(0f, 1f)
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(colors.onSurfaceVariant.copy(alpha = 0.30f)),
                                )
                            }

                            PlayerScreen(
                                playerState = playerState,
                                playbackProgress = playbackProgress,
                                onBack = onClose,
                                onPlayPause = onPlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onSeek = onSeek,
                                onToggleShuffle = onToggleShuffle,
                                onToggleRepeat = onToggleRepeat,
                                onSetSleepTimer = onSetSleepTimer,
                                onSetSleepTimerFadeOut = onSetSleepTimerFadeOut,
                                onSelectQueueSong = onSelectQueueSong,
                                onMoveQueueSong = onMoveQueueSong,
                                onRemoveQueueSong = onRemoveQueueSong,
                                isLiked = isLiked,
                                onToggleLiked = onToggleLiked,
                                onOpenAudioEffects = onOpenAudioEffects,
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNext,
                                onOpenAlbum = onOpenAlbum,
                                onOpenArtist = onOpenArtist,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerBackgroundShapes() {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 64.dp, y = (-48).dp)
                .size(240.dp)
                .clip(MaterialYouShapes.Cookie12)
                .background(colors.primaryContainer.copy(alpha = 0.42f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-54).dp, y = 56.dp)
                .size(180.dp)
                .clip(MaterialYouShapes.Clover4)
                .background(colors.secondaryContainer.copy(alpha = 0.36f)),
        )
    }
}

@Composable
private fun BlurredPlayerArtworkBackdrop(
    artworkUri: Uri,
    fallback: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surfaceContainerLow.luminance() < 0.5f
    val blurTransform = remember { FastBlurTransformation(radius = 12, passes = 3) }
    var currentArtLoaded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        fallback()

        Crossfade(
            targetState = artworkUri,
            animationSpec = tween(durationMillis = 420),
            modifier = Modifier.fillMaxSize(),
            label = "playerBlurredBg",
        ) { uri ->
            val request = remember(uri) {
                ImageRequest.Builder(context)
                    .data(uri)
                    .size(160, 160)
                    .allowHardware(false)
                    .transformations(blurTransform)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = {
                    if (uri == artworkUri) currentArtLoaded = true
                },
                onError = {
                    if (uri == artworkUri) currentArtLoaded = false
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.15f
                        scaleY = 1.15f
                    },
            )
        }

        if (currentArtLoaded) {
            val topScrim = colors.surfaceContainerLow.copy(alpha = if (isDark) 0.34f else 0.50f)
            val midScrim = colors.surfaceContainerLow.copy(alpha = if (isDark) 0.46f else 0.60f)
            val bottomScrim = colors.surfaceContainerLow.copy(alpha = if (isDark) 0.64f else 0.74f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to topScrim,
                                0.55f to midScrim,
                                1.0f to bottomScrim,
                            ),
                        ),
                    ),
            )
        }
    }
}

private class FastBlurTransformation(
    private val radius: Int,
    private val passes: Int = 3,
) : Transformation {

    override val cacheKey: String = "fast_blur_r${radius}_p$passes"

    override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
        if (input.isRecycled) return input
        val width = input.width
        val height = input.height
        if (width <= 1 || height <= 1 || radius <= 0) return input

        val src = if (input.config == Bitmap.Config.ARGB_8888 && input.isMutable) {
            input
        } else {
            input.copy(Bitmap.Config.ARGB_8888, true) ?: return input
        }

        val pixelCount = width * height
        val pixels = IntArray(pixelCount)
        val temp = IntArray(pixelCount)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        val r = radius.coerceAtMost(maxOf(width, height))
        repeat(passes) {
            boxBlurHorizontal(pixels, temp, width, height, r)
            boxBlurVertical(temp, pixels, width, height, r)
        }

        src.setPixels(pixels, 0, width, 0, 0, width, height)
        return src
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        val maxX = width - 1
        for (y in 0 until height) {
            val rowOffset = y * width
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -radius..radius) {
                val px = src[rowOffset + i.coerceIn(0, maxX)]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (x in 0 until width) {
                dst[rowOffset + x] = ((aSum / window) shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)

                val outIdx = (x - radius).coerceIn(0, maxX)
                val inIdx = (x + radius + 1).coerceIn(0, maxX)
                val outPx = src[rowOffset + outIdx]
                val inPx = src[rowOffset + inIdx]

                aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        val maxY = height - 1
        for (x in 0 until width) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -radius..radius) {
                val px = src[i.coerceIn(0, maxY) * width + x]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (y in 0 until height) {
                dst[y * width + x] = ((aSum / window) shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)

                val outIdx = (y - radius).coerceIn(0, maxY) * width + x
                val inIdx = (y + radius + 1).coerceIn(0, maxY) * width + x
                val outPx = src[outIdx]
                val inPx = src[inIdx]

                aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }
}
