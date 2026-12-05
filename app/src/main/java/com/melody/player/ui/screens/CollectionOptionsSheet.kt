package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Bookmark
import com.fcs.startune.ui.icons.BookmarkBorder
import com.fcs.startune.ui.icons.PlaylistAdd
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.icons.Tune

internal enum class CollectionTrackSort(val label: String) {
    Default("Default"),
    TrackOrder("Track order"),
    Title("Title A–Z"),
    Newest("Newest"),
    Duration("Duration"),
}

internal data class CollectionExtraAction(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionOptionsSheet(
    title: String,
    kind: CollectionKind,
    cover: Uri?,
    subtitle: String?,
    tracks: List<Song>,
    pinned: Boolean,
    likedSongIds: Set<Long>,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onShuffle: () -> Unit,
    onTogglePin: () -> Unit,
    onSetAllLiked: (Boolean) -> Unit,
    onAddToPlaylist: (() -> Unit)? = null,
    artists: List<String> = emptyList(),
    onArtistClick: (String) -> Unit = {},
    year: Int? = null,
    albumCount: Int = 0,
    sortOptions: List<CollectionTrackSort> = emptyList(),
    selectedSort: CollectionTrackSort = CollectionTrackSort.Default,
    onSelectSort: (CollectionTrackSort) -> Unit = {},
    extraActions: List<CollectionExtraAction> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showDetails by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val canPlay = tracks.isNotEmpty()
    val totalDurationMs = remember(tracks) { tracks.sumOf { it.duration } }
    val likedCount = remember(tracks, likedSongIds) { tracks.count { it.id in likedSongIds } }
    val allLiked = tracks.isNotEmpty() && likedCount == tracks.size

    fun dismissThen(action: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                busy = false
                onDismiss()
                action()
            }
        }
    }

    val kindLabel = when (kind) {
        CollectionKind.Album -> "Album"
        CollectionKind.Artist -> "Artist"
        CollectionKind.Playlist -> "Playlist"
    }

    val artworkShape = when (kind) {
        CollectionKind.Artist -> CircleShape
        CollectionKind.Album, CollectionKind.Playlist -> RoundedCornerShape(10.dp)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Expressive collection header card matching SongOptionsSheet & PlayerOptionsSheet
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = colors.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BrowseArtwork(
                        uri = cover,
                        icon = kind.icon,
                        modifier = Modifier.size(64.dp),
                        shape = artworkShape,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = adaptiveTextOverflow(),
                        )
                        subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                        if (tracks.isNotEmpty()) {
                            Text(
                                text = "${mediaCount(tracks.size, "track")} · ${collectionSummaryDuration(totalDurationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = {
                            haptics.mediumClick()
                            onTogglePin()
                        },
                        modifier = Modifier.size(46.dp),
                        shape = if (pinned) MaterialYouShapes.Cookie9 else CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (pinned) colors.primaryContainer else colors.surfaceContainerHighest,
                            contentColor = if (pinned) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            imageVector = if (pinned) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (pinned) "Unpin from Home" else "Pin to Home",
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // 3-tile bento quick-actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CollectionQuickTile(
                    label = "Play next",
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    enabled = canPlay,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.mediumClick()
                        dismissThen(onPlayNext)
                    },
                )
                CollectionQuickTile(
                    label = "Add to queue",
                    icon = Icons.Default.Add,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    enabled = canPlay,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.click()
                        dismissThen(onAddToQueue)
                    },
                )
                if (onAddToPlaylist != null) {
                    CollectionQuickTile(
                        label = "Add to playlist",
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        enabled = canPlay,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.click()
                            dismissThen(onAddToPlaylist)
                        },
                    )
                } else {
                    CollectionQuickTile(
                        label = "Shuffle",
                        icon = Icons.Default.Shuffle,
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        enabled = canPlay,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.click()
                            dismissThen(onShuffle)
                        },
                    )
                }
            }

            // Expressive sort order pill selector for Album / Artist tracklists
            if (sortOptions.size > 1 && tracks.size > 1) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Track order",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            sortOptions.forEach { option ->
                                val selected = option == selectedSort
                                Surface(
                                    onClick = {
                                        if (!selected) {
                                            haptics.click()
                                            onSelectSort(option)
                                        }
                                    },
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
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Build segmented M3 Expressive options rows
            val showLikeAll = tracks.isNotEmpty()
            val artistLinks = if (kind == CollectionKind.Album) artists else emptyList()
            val totalRows = (if (showLikeAll) 1 else 0) +
                1 + // Pin to Home
                artistLinks.size +
                1 + // Collection details
                extraActions.size
            val lastIdx = (totalRows - 1).coerceAtLeast(0)
            var rowIndex = 0

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (showLikeAll) {
                    val likeSubtitle = when {
                        allLiked -> "All ${mediaCount(tracks.size, "track")} saved in favorites"
                        likedCount > 0 -> "$likedCount of ${tracks.size} already saved"
                        else -> "Save all ${mediaCount(tracks.size, "track")} to favorites"
                    }
                    CollectionOptionRow(
                        title = if (allLiked) "Remove all from Liked" else "Save all to Liked",
                        subtitle = likeSubtitle,
                        icon = if (allLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        shape = mediaRowShape(rowIndex++, lastIdx),
                        onClick = {
                            haptics.mediumClick()
                            onSetAllLiked(!allLiked)
                        },
                    )
                }

                CollectionOptionRow(
                    title = if (pinned) "Unpin from Home" else "Pin to Home",
                    subtitle = if (pinned) "Pinned to your Home shelf" else "Quick access from Home",
                    icon = if (pinned) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    shape = mediaRowShape(rowIndex++, lastIdx),
                    onClick = {
                        haptics.click()
                        dismissThen(onTogglePin)
                    },
                )

                artistLinks.forEach { artistName ->
                    CollectionOptionRow(
                        title = if (artistLinks.size > 1) "Go to $artistName" else "Go to artist",
                        subtitle = artistName,
                        icon = Icons.Default.Person,
                        shape = mediaRowShape(rowIndex++, lastIdx),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            dismissThen { onArtistClick(artistName) }
                        },
                    )
                }

                CollectionOptionRow(
                    title = "$kindLabel details",
                    subtitle = if (showDetails) "Tap to hide summary" else "Tracks, duration & library info",
                    icon = Icons.Default.Tune,
                    shape = mediaRowShape(rowIndex++, lastIdx),
                    onClick = {
                        haptics.click()
                        showDetails = !showDetails
                    },
                )

                AnimatedVisibility(
                    visible = showDetails,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerHighest,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = buildString {
                                    append(mediaCount(tracks.size, "track"))
                                    if (tracks.isNotEmpty()) {
                                        append("  •  ${collectionDuration(totalDurationMs)}")
                                    }
                                    if (kind == CollectionKind.Album && year != null && year > 0) {
                                        append("  •  $year")
                                    } else if (kind == CollectionKind.Artist && albumCount > 0) {
                                        append("  •  ${mediaCount(albumCount, "album")}")
                                    }
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                            )
                            Text(
                                text = buildString {
                                    if (artists.isNotEmpty()) {
                                        append("Artist: ${artists.joinToString(", ")}")
                                        append("  •  ")
                                    }
                                    append("Liked: $likedCount/${tracks.size}")
                                    if (pinned) {
                                        append("  •  Pinned")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                extraActions.forEach { extra ->
                    CollectionOptionRow(
                        title = extra.title,
                        subtitle = extra.subtitle,
                        icon = extra.icon,
                        shape = mediaRowShape(rowIndex++, lastIdx),
                        destructive = extra.destructive,
                        onClick = {
                            if (extra.destructive) haptics.mediumClick() else haptics.click()
                            dismissThen(extra.onClick)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionQuickTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (enabled) containerColor else colors.surfaceContainerLow,
        contentColor = if (enabled) contentColor else colors.onSurfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
        }
    }
}

@Composable
private fun CollectionOptionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    shape: Shape,
    onClick: () -> Unit,
    showChevron: Boolean = false,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (destructive) colors.errorContainer.copy(alpha = 0.55f) else colors.surfaceContainerLow
    val content = if (destructive) colors.onErrorContainer else colors.onSurface
    val subColor = if (destructive) colors.onErrorContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (destructive) colors.errorContainer else colors.surfaceContainerHigh,
                contentColor = if (destructive) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                }
            }
            if (showChevron) {
                BrowseChevron()
            }
        }
    }
}
