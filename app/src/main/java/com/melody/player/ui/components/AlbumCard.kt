package com.fcs.startune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fcs.startune.data.Album
import com.fcs.startune.data.AppSettings
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.icons.Album

internal fun albumGridSpacing(columns: Int): Dp = when (columns) {
    1 -> 4.dp
    2 -> 12.dp
    3 -> 10.dp
    else -> 8.dp
}

internal fun albumGridGutter(columns: Int): Dp = when (columns) {
    1 -> BrowseGutter
    2 -> BrowseGutter
    3 -> 16.dp
    else -> 12.dp
}

@Composable
internal fun AlbumGridColumnPicker(
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppSettings.ALBUM_GRID_COLUMN_OPTIONS.forEach { option ->
                val selected = columns == option
                val isList = option == 1
                val containerColor by animateColorAsState(
                    targetValue = if (selected) colors.primaryContainer else Color.Transparent,
                    animationSpec = tween(160),
                    label = "gridColBg_$option",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    animationSpec = tween(160),
                    label = "gridColFg_$option",
                )
                Surface(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            haptics.click()
                            onColumnsChange(option)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        contentDescription = if (isList) "List view" else "$option columns"
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isList) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        } else {
                            Text(
                                text = option.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSongCount: Boolean = true,
    tonalContainer: Boolean = false,
    showYearBadge: Boolean = false,
    gridColumns: Int = 3,
) {
    if (gridColumns <= 1) {
        val subtitleParts = buildList {
            add(album.artist)
            if (album.year > 0) add(album.year.toString())
            if (showSongCount && album.songCount > 0) add(mediaCount(album.songCount, "track"))
        }
        BrowseMediaRow(
            title = album.title,
            subtitle = subtitleParts.joinToString(" · "),
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            modifier = modifier,
            artwork = {
                BrowseArtwork(
                    uri = album.artUri,
                    icon = Icons.Default.Album,
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(12.dp),
                )
            },
            trailing = { BrowseChevron() },
        )
        return
    }

    val haptic = LocalAppHaptics.current
    val colors = MaterialTheme.colorScheme
    val maxLines = adaptiveMaxLines()
    val overflow = adaptiveTextOverflow()

    val compact = gridColumns >= 3
    val dense = gridColumns >= 4
    val cardCorner = when {
        dense -> 12.dp
        gridColumns == 3 -> 14.dp
        else -> 18.dp
    }
    val artCorner = when {
        dense -> 10.dp
        gridColumns == 3 -> 12.dp
        else -> 14.dp
    }
    val cardPadding = when {
        tonalContainer && dense -> 6.dp
        tonalContainer -> 10.dp
        dense -> 2.dp
        gridColumns == 3 -> 3.dp
        else -> 4.dp
    }
    val textTopPadding = when {
        dense -> 6.dp
        gridColumns == 3 -> 7.dp
        else -> 8.dp
    }
    val textSidePadding = if (compact) 2.dp else 4.dp
    val titleStyle = when {
        dense -> MaterialTheme.typography.labelMedium.copy(lineHeight = 15.sp)
        gridColumns == 3 -> MaterialTheme.typography.labelLarge
        else -> MaterialTheme.typography.titleSmall
    }
    val artistStyle = when {
        dense -> MaterialTheme.typography.labelSmall
        gridColumns == 3 -> MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp)
        else -> MaterialTheme.typography.bodySmall
    }

    Surface(
        onClick = {
            haptic.mediumClick()
            onClick()
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        color = if (tonalContainer) colors.surfaceContainerLow else Color.Transparent,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(cardPadding)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                BrowseArtwork(
                    uri = album.artUri,
                    icon = Icons.Default.Album,
                    modifier = Modifier.matchParentSize(),
                    shape = RoundedCornerShape(artCorner),
                    showGrooves = false,
                )
                if (showYearBadge && !compact && album.year > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = colors.surfaceContainerHighest.copy(alpha = 0.92f),
                        contentColor = colors.onSurface,
                    ) {
                        Text(
                            text = album.year.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(
                    start = textSidePadding,
                    end = textSidePadding,
                    top = textTopPadding,
                    bottom = 2.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = album.title,
                    style = titleStyle,
                    fontWeight = FontWeight.Bold,
                    maxLines = maxLines,
                    overflow = overflow,
                )
                Text(
                    text = album.artist,
                    style = artistStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = maxLines,
                    overflow = overflow,
                )
                if (showSongCount && !compact) {
                    Text(
                        text = mediaCount(album.songCount, "song"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        maxLines = maxLines,
                        overflow = overflow,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
