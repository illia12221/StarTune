package com.fcs.startune.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.fcs.startune.R
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.icons.Bedtime
import com.fcs.startune.ui.icons.Pause
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Repeat
import com.fcs.startune.ui.icons.RepeatOne
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.icons.SkipNext
import com.fcs.startune.ui.icons.SkipPrevious
import com.fcs.startune.ui.icons.Tune
import com.fcs.startune.viewmodel.PlaybackProgress
import com.fcs.startune.viewmodel.PlayerState
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    playerState: PlayerState,
    playbackProgress: StateFlow<PlaybackProgress>,
    onBack: () -> Unit,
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
    modifier: Modifier = Modifier,
) {
    val song = playerState.currentSong ?: return
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current

    val latestOnSeek by rememberUpdatedState(onSeek)

    var showOptions by rememberSaveable { mutableStateOf(false) }
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }

    if (showQueue) {
        QueueSheet(
            current = song,
            songs = playerState.upNext,
            onSelect = onSelectQueueSong,
            onMove = onMoveQueueSong,
            onRemove = onRemoveQueueSong,
            onDismiss = { showQueue = false },
        )
    }

    if (showOptions) {
        PlayerOptionsSheet(
            song = song,
            onDismiss = { showOptions = false },
            onAddToPlaylist = {
                showOptions = false
                onAddToPlaylist(song)
            },
            onPlayNext = {
                showOptions = false
                onPlayNext(song)
            },
            onOpenAlbum = {
                showOptions = false
                onOpenAlbum()
            },
            onOpenArtist = {
                showOptions = false
                onOpenArtist()
            },
        )
    }

    if (showSleepTimer) {
        SleepTimerSheet(
            remainingMs = playerState.sleepTimerRemainingMs,
            fadeOutEnabled = playerState.sleepTimerFadeOut,
            onFadeOutChange = onSetSleepTimerFadeOut,
            onDismiss = { showSleepTimer = false },
            onSetTimer = onSetSleepTimer,
        )
    }

    val effectsActive = playerState.bassBoostEnabled ||
        playerState.spatialEnabled ||
        (playerState.playbackSpeed != 1f) ||
        (playerState.playbackPitch != 1f) ||
        (playerState.midGain != 1f) ||
        (playerState.sideGain != 1f) ||
        (playerState.reverbAmount > 0f)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val horizontalPadding = if (maxWidth < 330.dp) 14.dp else 22.dp
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = horizontalPadding),
        ) {
            // Top bar: Collapse, Playing From Album, Options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptic.click()
                        onBack()
                    },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        modifier = Modifier.size(26.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = "Open album") {
                            haptic.click()
                            onOpenAlbum()
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Playing from album",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                    AnimatedContent(
                        targetState = song.album.ifBlank { song.artist },
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                        transitionSpec = {
                            val dir = if (playerState.trackTransitionDirection >= 0) 1 else -1
                            (slideInHorizontally(tween(210, easing = FastOutSlowInEasing)) { (it * 0.14f * dir).roundToInt() } +
                                fadeIn(tween(200)))
                                .togetherWith(
                                    slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { (-it * 0.12f * dir).roundToInt() } +
                                        fadeOut(tween(110)),
                                )
                                .using(SizeTransform(clip = false) { _, _ -> snap() })
                        },
                        label = "playerAlbumLabel",
                    ) { albumLabel ->
                        Text(
                            text = albumLabel,
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = adaptiveMaxLines(),
                            overflow = adaptiveTextOverflow(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(modifier = Modifier.size(44.dp))
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxHeight < 520.dp
                val narrowTransport = maxWidth < 276.dp

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 12.dp))

                    PlayerArtwork(
                        song = song,
                        transitionDirection = playerState.trackTransitionDirection,
                        onSeekBy = { delta ->
                            val progress = playbackProgress.value
                            latestOnSeek((progress.positionMs + delta).coerceIn(0L, progress.durationMs.coerceAtLeast(0L)))
                        },
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompact) 16.dp else 2.dp),
                    )

                    Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 20.dp))

                    // Song title, artist, stable audio quality badge, and favorite button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            AnimatedContent(
                                targetState = song,
                                contentKey = { it.id },
                                modifier = Modifier.fillMaxWidth(),
                                transitionSpec = {
                                    val dir = if (playerState.trackTransitionDirection >= 0) 1 else -1
                                    val enter = slideInHorizontally(
                                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                        initialOffsetX = { (it * 0.20f * dir).roundToInt() },
                                    ) + fadeIn(tween(durationMillis = 210, delayMillis = 20))
                                    val exit = slideOutHorizontally(
                                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                                        targetOffsetX = { (-it * 0.16f * dir).roundToInt() },
                                    ) + fadeOut(tween(durationMillis = 110))
                                    enter.togetherWith(exit).using(SizeTransform(clip = false) { _, _ -> snap() })
                                },
                                label = "playerTrackMeta",
                            ) { currentTrack ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = currentTrack.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(role = Role.Button, onClickLabel = "Open album") {
                                                haptic.click()
                                                onOpenAlbum()
                                            },
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                    Text(
                                        text = currentTrack.artist,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(role = Role.Button, onClickLabel = "Open artist") {
                                                haptic.click()
                                                onOpenArtist()
                                            },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurfaceVariant,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .heightIn(min = 18.dp)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                val audioBadge = playerState.audioInfo?.displayText
                                if (audioBadge != null) {
                                    Text(
                                        text = audioBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.80f),
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                }
                            }
                        }

                        PlayerFavoriteButton(
                            isLiked = isLiked,
                            onClick = { onToggleLiked(song.id) },
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompact) 10.dp else 16.dp))

                    PlayerTimeline(
                        songId = song.id,
                        playbackProgress = playbackProgress,
                        speed = playerState.playbackSpeed,
                        isPlaying = playerState.isPlaying,
                        onSeek = onSeek,
                    )

                    Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 18.dp))

                    // Connected Split-Capsule Transport Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToggleTransportButton(
                            icon = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            active = playerState.shuffleEnabled,
                            narrow = narrowTransport,
                            onClick = onToggleShuffle,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SecondaryTransportButton(
                                icon = Icons.Default.SkipPrevious,
                                contentDescription = "Previous track",
                                kickDirection = -1,
                                narrow = narrowTransport,
                                onClick = onSkipPrevious,
                            )

                            PlayPauseCapsuleButton(
                                isPlaying = playerState.isPlaying,
                                narrow = narrowTransport,
                                onClick = onPlayPause,
                            )

                            SecondaryTransportButton(
                                icon = Icons.Default.SkipNext,
                                contentDescription = "Next track",
                                kickDirection = 1,
                                narrow = narrowTransport,
                                onClick = onSkipNext,
                            )
                        }

                        ToggleTransportButton(
                            icon = when (playerState.repeatMode) {
                                Player.REPEAT_MODE_ONE -> Icons.Default.RepeatOne
                                else -> Icons.Default.Repeat
                            },
                            contentDescription = "Repeat",
                            active = playerState.repeatMode != Player.REPEAT_MODE_OFF,
                            narrow = narrowTransport,
                            onClick = onToggleRepeat,
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 22.dp))

                    // Bottom M3 Expressive Dock: Queue, Sleep Timer, Effects, kokos 'k' options button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                haptic.click()
                                showQueue = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Up next",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = adaptiveMaxLines(),
                                    overflow = adaptiveTextOverflow(),
                                )
                                if (playerState.upNext.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer,
                                    ) {
                                        Text(
                                            text = playerState.upNext.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }

                        val timerActive = playerState.sleepTimerRemainingMs > 0L
                        Surface(
                            onClick = {
                                haptic.click()
                                showSleepTimer = true
                            },
                            modifier = Modifier.height(48.dp),
                            shape = CircleShape,
                            color = if (timerActive) colors.tertiaryContainer else colors.surfaceContainerHigh,
                            contentColor = if (timerActive) colors.onTertiaryContainer else colors.onSurfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = "Sleep timer",
                                    modifier = Modifier.size(20.dp),
                                )
                                if (timerActive) {
                                    Text(
                                        text = formatSleepTimer(playerState.sleepTimerRemainingMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                haptic.click()
                                onOpenAudioEffects()
                            },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = if (effectsActive) colors.primaryContainer else colors.surfaceContainerHigh,
                            contentColor = if (effectsActive) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Tune, "Audio effects", Modifier.size(20.dp))
                            }
                        }

                        Surface(
                            onClick = {
                                haptic.click()
                                showOptions = true
                            },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurfaceVariant,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_kokos_k),
                                    contentDescription = "More options",
                                    modifier = Modifier.size(22.dp),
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
private fun PlayerFavoriteButton(isLiked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 650f),
        label = "favoritePress",
    )
    val background by animateColorAsState(
        targetValue = if (isLiked) colors.tertiaryContainer else colors.surfaceContainerHigh,
        animationSpec = tween(160),
        label = "favoriteBackground",
    )
    val foreground by animateColorAsState(
        targetValue = if (isLiked) colors.tertiary else colors.onSurfaceVariant,
        animationSpec = tween(160),
        label = "favoriteForeground",
    )
    Surface(
        onClick = {
            haptic.mediumClick()
            onClick()
        },
        interactionSource = interactions,
        modifier = Modifier
            .size(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = if (isLiked) MaterialYouShapes.Cookie12 else CircleShape,
        color = background,
        contentColor = foreground,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Crossfade(targetState = isLiked, animationSpec = tween(120), label = "favoriteIcon") { liked ->
                Icon(
                    imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (liked) "Remove from favorites" else "Add to favorites",
                    modifier = Modifier
                        .size(22.dp)
                        .offset(y = 0.5.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayPauseCapsuleButton(
    isPlaying: Boolean,
    narrow: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 600f),
        label = "playCircleScale",
    )

    Surface(
        onClick = {
            haptic.mediumClick()
            onClick()
        },
        interactionSource = interactions,
        modifier = Modifier
            .size(if (narrow) 60.dp else 66.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        color = colors.primary,
        contentColor = colors.onPrimary,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(durationMillis = 170),
                label = "playPauseCrossfade",
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    modifier = Modifier.size(if (narrow) 30.dp else 34.dp),
                )
            }
        }
    }
}

@Composable
private fun SecondaryTransportButton(
    icon: ImageVector,
    contentDescription: String,
    kickDirection: Int,
    narrow: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 620f),
        label = "skipPress",
    )
    val iconKick = remember { Animatable(0f) }
    var kickJob by remember { mutableStateOf<Job?>(null) }

    Surface(
        onClick = {
            haptic.mediumClick()
            kickJob?.cancel()
            kickJob = scope.launch {
                iconKick.snapTo(0f)
                iconKick.animateTo(6.5f * kickDirection, tween(durationMillis = 75))
                iconKick.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
                )
            }
            onClick()
        },
        interactionSource = interactions,
        modifier = Modifier
            .size(width = if (narrow) 48.dp else 54.dp, height = if (narrow) 54.dp else 58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = colors.onSurface,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(if (narrow) 26.dp else 28.dp)
                    .graphicsLayer {
                        translationX = iconKick.value.dp.toPx()
                    },
            )
        }
    }
}

@Composable
private fun ToggleTransportButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    narrow: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val bg by animateColorAsState(
        targetValue = if (active) colors.secondaryContainer else colors.surfaceContainerHigh.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "toggleBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
        animationSpec = tween(160),
        label = "toggleFg",
    )
    Surface(
        onClick = {
            haptic.click()
            onClick()
        },
        modifier = Modifier.size(if (narrow) 40.dp else 44.dp),
        shape = CircleShape,
        color = bg,
        contentColor = fg,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (narrow) 18.dp else 20.dp),
            )
            if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 5.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                )
            }
        }
    }
}
