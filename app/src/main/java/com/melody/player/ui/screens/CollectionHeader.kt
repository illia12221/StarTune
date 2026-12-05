package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.MoreHoriz
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.navigation.LocalCollectionTopInset

internal val CollectionKind.icon
    get() = when (this) {
        CollectionKind.Album -> Icons.Default.Album
        CollectionKind.Artist -> Icons.Default.Person
        CollectionKind.Playlist -> Icons.Default.MusicNote
    }

@Composable
internal fun CollectionHeader(
    title: String,
    kind: CollectionKind,
    cover: Uri?,
    metadata: String?,
    pinned: Boolean,
    canPlay: Boolean,
    onBack: () -> Unit,
    onPin: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    artists: List<String> = emptyList(),
    onArtistClick: (String) -> Unit = {},
    onMoreClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val topInset = LocalCollectionTopInset.current

    val sideButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        disabledContainerColor = colors.surfaceContainerLow,
        disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.45f),
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val heroHeight = (maxWidth * 1.16f).coerceIn(390.dp, 540.dp) + topInset
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = heroHeight)
                .background(colors.background),
        ) {
            // Full-bleed cover with offscreen DstIn alpha mask so it melts seamlessly into colors.background
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color.Black,
                                0.36f to Color.Black.copy(alpha = 0.94f),
                                0.56f to Color.Black.copy(alpha = 0.48f),
                                0.72f to Color.Black.copy(alpha = 0.10f),
                                0.84f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 96.dp)
                            .size(156.dp)
                            .clip(if (kind == CollectionKind.Artist) CircleShape else MaterialYouShapes.Cookie12)
                            .background(colors.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = kind.icon,
                            contentDescription = null,
                            modifier = Modifier.size(68.dp),
                            tint = colors.onSecondaryContainer.copy(alpha = 0.75f),
                        )
                    }
                    if (cover != null) {
                        AsyncImage(
                            model = cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            // Subtle top protection scrim so white status bar & top action icons stay legible on bright covers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topInset + 84.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.52f),
                            0.65f to Color.Black.copy(alpha = 0.18f),
                            1f to Color.Transparent,
                        ),
                    ),
            )

            // Top bar: Back arrow on left, working horizontal 3-dots menu on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = topInset + 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.click()
                        onBack()
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }

                if (onMoreClick != null) {
                    IconButton(
                        onClick = {
                            haptics.click()
                            onMoreClick()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "More options",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Centered Title, Underlined Artist(s), Year/Metadata, and [Shuffle] [▶ Play] [+] Row
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = topInset + 116.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    color = colors.onBackground,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = adaptiveTextOverflow(),
                    modifier = Modifier.semantics { heading() },
                )

                if (artists.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        artists.forEach { name ->
                            Text(
                                text = name,
                                color = colors.onBackground,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = adaptiveTextOverflow(),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        haptics.click()
                                        onArtistClick(name)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                metadata?.takeIf { it.isNotBlank() }?.let { meta ->
                    Text(
                        text = meta,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        enabled = canPlay,
                        onClick = {
                            haptics.click()
                            onShuffle()
                        },
                        colors = sideButtonColors,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    Button(
                        enabled = canPlay,
                        onClick = {
                            haptics.mediumClick()
                            onPlay()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(min = 148.dp, max = 196.dp)
                            .heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            haptics.click()
                            onPin()
                        },
                        colors = if (pinned) {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                            )
                        } else {
                            sideButtonColors
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (pinned) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = if (pinned) "Unpin from Home" else "Pin to Home",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

internal fun collectionDuration(milliseconds: Long): String {
    val seconds = milliseconds / 1_000L
    val hours = seconds / 3_600L
    val minutes = (seconds / 60L) % 60L
    return when {
        hours > 0 -> "%d:%02d:%02d".format(hours, minutes, seconds % 60L)
        else -> "%d:%02d".format(minutes, seconds % 60L)
    }
}

internal fun collectionSummaryDuration(milliseconds: Long): String {
    val totalMinutes = ((milliseconds + 30_000L) / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 && minutes > 0 -> "$hours hr $minutes min"
        hours > 0 -> "$hours hr"
        else -> "$totalMinutes ${if (totalMinutes == 1L) "minute" else "minutes"}"
    }
}
