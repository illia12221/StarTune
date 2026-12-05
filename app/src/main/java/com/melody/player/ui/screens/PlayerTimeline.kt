package com.fcs.startune.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import com.fcs.startune.viewmodel.PlaybackProgress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerTimeline(
    songId: Long,
    playbackProgress: StateFlow<PlaybackProgress>,
    isPlaying: Boolean,
    speed: Float,
    onSeek: (Long) -> Unit,
) {
    val progress by playbackProgress.collectAsStateWithLifecycle()
    val positionMs = progress.positionMs
    val sampleTimeMs = progress.sampleTimeMs
    val duration = progress.durationMs.coerceAtLeast(0L)

    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var frameTimeMs by remember(songId) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var dragPositionMs by remember(songId) { mutableStateOf<Long?>(null) }

    var seekPreviewMs by remember(songId, positionMs, sampleTimeMs) { mutableStateOf<Long?>(null) }

    LaunchedEffect(songId, isPlaying) {
        if (isPlaying) {
            while (isActive) {
                withFrameNanos { frameTimeMs = SystemClock.elapsedRealtime() }
            }
        }
    }

    val position = (dragPositionMs ?: seekPreviewMs ?: if (isPlaying) {
        val elapsedMs = (frameTimeMs - sampleTimeMs).coerceAtLeast(0L)
        positionMs + (elapsedMs * speed).toLong()
    } else {
        positionMs
    }).coerceIn(0L, duration)
    val fraction = if (duration > 0L) (position.toDouble() / duration).toFloat() else 0f

    val displayedSeconds = position / 1000L
    val durationSeconds = duration / 1000L
    val positionLabel = remember(displayedSeconds) { formatSeconds(displayedSeconds) }
    val durationLabel = remember(durationSeconds) { formatSeconds(durationSeconds) }

    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = colors.surfaceContainerHighest,
        disabledActiveTrackColor = colors.onSurface.copy(alpha = 0.25f),
        disabledInactiveTrackColor = colors.surfaceContainerHighest,
    )

    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { dragPositionMs = (it.toDouble() * duration).toLong() },
            onValueChangeFinished = {
                val target = dragPositionMs
                if (target != null) {
                    seekPreviewMs = target
                    dragPositionMs = null
                    onSeek(target)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            enabled = duration > 0L,
            colors = sliderColors,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 24.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    thumbTrackGapSize = 5.dp,
                    trackInsideCornerSize = 3.dp,
                    drawStopIndicator = null,
                    modifier = Modifier.height(8.dp),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Playback position" },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = positionLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = durationLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

private fun formatSeconds(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val minutes = safe / 60L
    val seconds = safe % 60L
    return if (seconds < 10L) "$minutes:0$seconds" else "$minutes:$seconds"
}
