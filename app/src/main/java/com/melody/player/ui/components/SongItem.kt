package com.fcs.startune.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.icons.Equalizer
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.screens.LocalSongOptions
import com.fcs.startune.ui.screens.SongExtraAction

@Composable
internal fun SongItem(
    song: Song,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = mediaRowShape(0, 0),
    subtitle: String = song.artist,
    trackIndex: Int? = null,
    extraAction: SongExtraAction? = null,
    onOptionsClick: (() -> Unit)? = null,
) {
    val songOptions = LocalSongOptions.current
    val haptics = LocalAppHaptics.current
    val openOptions: (() -> Unit)? = onOptionsClick ?: songOptions?.let { handler ->
        { handler(song, extraAction) }
    }

    val effectiveSubtitle = if (trackIndex != null) {
        "$subtitle • ${song.durationText}"
    } else {
        subtitle
    }

    BrowseMediaRow(
        title = song.title,
        subtitle = effectiveSubtitle,
        onClick = onClick,
        onLongClick = openOptions,
        modifier = modifier,
        shape = shape,
        isCurrent = isPlaying,
        artwork = {
            if (trackIndex != null) {
                Box(
                    modifier = Modifier.widthIn(min = 36.dp).size(width = 36.dp, height = 42.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPlaying) {
                        Icon(
                            imageVector = Icons.Default.Equalizer,
                            contentDescription = "Current song",
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = trackIndex.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                BrowseArtwork(song.albumArtUri, Icons.Default.MusicNote, Modifier.size(48.dp))
            }
        },
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trackIndex == null) {
                    if (isPlaying) {
                        Icon(Icons.Default.Equalizer, "Current song", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = song.durationText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPlaying) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (openOptions != null) {
                    IconButton(
                        onClick = {
                            haptics.click()
                            openOptions()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options for ${song.title}",
                            modifier = Modifier.size(20.dp),
                            tint = if (isPlaying) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}
