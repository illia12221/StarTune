package com.fcs.startune.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.fcs.startune.data.AudioFileInfo
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.Song
import com.fcs.startune.data.readAudioFileInfo
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.PlaylistAdd
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Tune

internal data class SongExtraAction(
    val label: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onAction: suspend () -> Unit,
)

internal data class SongOptionsRequest(
    val song: Song,
    val extraAction: SongExtraAction? = null,
)

internal val LocalSongOptions = staticCompositionLocalOf<((Song, SongExtraAction?) -> Unit)?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongOptionsSheet(
    request: SongOptionsRequest,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onToggleLiked: (Long) -> Unit,
    onOpenAlbum: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
) {
    val song = request.song
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showDetails by remember(song.id) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val audioInfo by produceState<AudioFileInfo?>(initialValue = null, song.id, showDetails) {
        if (showDetails && value == null) {
            value = readAudioFileInfo(context, song)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Track header (no card background shape)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrowseArtwork(
                    uri = song.albumArtUri,
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(10.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = adaptiveTextOverflow(),
                    )
                    Text(
                        text = "${song.artist} · ${song.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                    Text(
                        text = song.durationText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                    )
                }
                IconButton(
                    onClick = {
                        haptics.mediumClick()
                        onToggleLiked(song.id)
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isLiked) "Remove from Liked" else "Save to Liked",
                        modifier = Modifier.size(22.dp),
                        tint = if (isLiked) colors.tertiary else colors.onSurfaceVariant,
                    )
                }
            }

            val isLocal = song.source == MediaSource.LOCAL

            // Compact, distinct top quick-actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLocal) {
                    QuickOptionTile(
                        label = "Playlist",
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.click()
                            dismissThen { onAddToPlaylist(song) }
                        },
                    )
                }
                QuickOptionTile(
                    label = "Add to queue",
                    icon = Icons.Default.Add,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.click()
                        dismissThen { onAddToQueue(song) }
                    },
                )
                QuickOptionTile(
                    label = "Play next",
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.mediumClick()
                        dismissThen { onPlayNext(song) }
                    },
                )
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

            // Clean borderless options list
            val extra = request.extraAction

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SongOptionRow(
                    title = if (isLiked) "Remove from Liked songs" else "Save to Liked songs",
                    subtitle = if (isLiked) "Saved in your favorites" else "Add to your favorites",
                    icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    onClick = {
                        haptics.click()
                        dismissThen { onToggleLiked(song.id) }
                    },
                )
                SongOptionRow(
                    title = "Go to album",
                    subtitle = song.album,
                    icon = Icons.Default.Album,
                    showChevron = true,
                    onClick = {
                        haptics.click()
                        dismissThen { onOpenAlbum(song) }
                    },
                )
                SongOptionRow(
                    title = "Go to artist",
                    subtitle = song.artist,
                    icon = Icons.Default.Person,
                    showChevron = true,
                    onClick = {
                        haptics.click()
                        dismissThen { onOpenArtist(song) }
                    },
                )
                SongOptionRow(
                    title = "Track details",
                    subtitle = if (showDetails) "Tap to hide audio info" else "Format, bitrate & sample rate",
                    icon = Icons.Default.Tune,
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = audioInfo?.displayText ?: "Reading audio properties…",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                        Text(
                            text = buildString {
                                append("Album: ${song.album}")
                                if (song.trackNumber > 0) {
                                    append("  •  Track #${song.trackNumber % 1000}")
                                }
                                append("  •  ${song.durationText}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                SongOptionRow(
                    title = "Share audio file",
                    subtitle = "Send via nearby or apps",
                    icon = Icons.Default.Share,
                    onClick = {
                        if (!busy) {
                            haptics.click()
                            busy = true
                            scope.launch {
                                try {
                                    shareTrack(context, song)
                                    sheetState.hide()
                                    onDismiss()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                )

                if (extra != null) {
                    SongOptionRow(
                        title = extra.label,
                        subtitle = extra.subtitle,
                        icon = extra.icon,
                        destructive = extra.destructive,
                        onClick = {
                            if (!busy) {
                                haptics.mediumClick()
                                busy = true
                                scope.launch {
                                    try {
                                        extra.onAction()
                                        sheetState.hide()
                                        onDismiss()
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickOptionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
        }
    }
}

@Composable
private fun SongOptionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    showChevron: Boolean = false,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (destructive) colors.error else colors.onSurface
    val iconTint = if (destructive) colors.error else colors.onSurfaceVariant
    val subColor = if (destructive) colors.error.copy(alpha = 0.78f) else colors.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = iconTint)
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
