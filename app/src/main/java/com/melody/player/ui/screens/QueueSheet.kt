package com.fcs.startune.ui.screens

import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.fcs.startune.ui.icons.QueueMusic
import androidx.compose.material.icons.filled.Close
import com.fcs.startune.ui.icons.DragHandle
import com.fcs.startune.ui.icons.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(
    current: Song?,
    songs: List<Song>,
    onSelect: (Long) -> Unit,
    onMove: (Long, Long) -> Unit,
    onRemove: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val edgePx = with(LocalDensity.current) { 64.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var displayed by remember { mutableStateOf(songs) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragTop by remember { mutableFloatStateOf(0f) }
    var originalOrder by remember { mutableStateOf(songs) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(songs) {
        if (draggedId == null) displayed = songs
    }
    val latestDisplayed by rememberUpdatedState(displayed)
    fun reorderAtPointer() {
        val id = draggedId ?: return
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return
        val midpoint = dragTop + info.size / 2f
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != id && midpoint >= it.offset && midpoint < it.offset + it.size
        } ?: return
        val from = displayed.indexOfFirst { it.id == id }
        val to = displayed.indexOfFirst { it.id == target.key }
        if (from >= 0 && to >= 0 && from != to) {
            val firstIndex = listState.firstVisibleItemIndex
            val firstOffset = listState.firstVisibleItemScrollOffset
            displayed = displayed.toMutableList().apply { add(to, removeAt(from)) }
            if (from == firstIndex || to == firstIndex) {
                scope.launch { listState.scrollToItem(firstIndex, firstOffset) }
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val reorder by rememberUpdatedState({ reorderAtPointer() })
    LaunchedEffect(draggedId) {
        if (draggedId != null) {
            while (true) {
                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggedId }
                if (info != null) {
                    val delta = when {
                        dragTop < listState.layoutInfo.viewportStartOffset + edgePx -> -12f
                        dragTop + info.size > listState.layoutInfo.viewportEndOffset - edgePx -> 12f
                        else -> 0f
                    }
                    if (delta != 0f) { listState.scrollBy(delta); reorder() }
                }
                delay(16L)
            }
        }
    }
    fun select(id: Long) {
        if (closing) return
        closing = true
        scope.launch {
            sheetState.hide()
            onSelect(id)
            onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.75f).padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, null, Modifier.padding(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Column {
                    Text("Queue", style = MaterialTheme.typography.headlineMedium)
                    Text("${displayed.size} up next", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            if (current != null) {
                Text(
                    "Now Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(10.dp))
                QueueSong(current, onClick = { select(current.id) }, shape = RoundedCornerShape(12.dp), isCurrent = true)
                Spacer(Modifier.height(20.dp))
            }
            if (displayed.isEmpty()) {
                Text("No more tracks in the queue", Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    "Drag the handle to reorder",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(displayed, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
                        val dragging = draggedId == song.id
                        QueueSong(
                            song = song,
                            shape = RoundedCornerShape(12.dp),
                            isDragging = dragging,
                            divider = index < displayed.lastIndex && !dragging,
                            onClick = { if (!closing) select(song.id) },
                            modifier = Modifier.zIndex(if (dragging) 1f else 0f)
                                .then(if (dragging) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                                .graphicsLayer {
                                    if (dragging) {
                                        val offset = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == song.id }?.offset ?: 0
                                        translationY = dragTop - offset
                                        shadowElevation = 12.dp.toPx()
                                    }
                                },
                            trailing = {
                                IconButton(onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRemove(song.id)
                                }, enabled = draggedId == null && !closing) {
                                    Icon(Icons.Default.Close, "Remove ${song.title} from queue")
                                }
                                Icon(Icons.Default.DragHandle, "Drag ${song.title} to reorder",
                                    Modifier.size(48.dp)
                                        .draggable(
                                            orientation = Orientation.Vertical,
                                            startDragImmediately = true,
                                            enabled = !closing,
                                            state = rememberDraggableState { amount ->
                                                dragTop += amount
                                                reorder()
                                            },
                                            onDragStarted = {
                                                originalOrder = latestDisplayed
                                                draggedId = song.id
                                                dragTop = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == song.id }?.offset?.toFloat() ?: 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragStopped = {
                                                val targetIndex = latestDisplayed.indexOfFirst { it.id == song.id }
                                                val target = originalOrder.getOrNull(targetIndex)
                                                if (target != null && target.id != song.id) onMove(song.id, target.id)
                                                draggedId = null
                                            },
                                        ).padding(12.dp))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSong(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    isCurrent: Boolean = false,
    isDragging: Boolean = false,
    divider: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val secondary = if (isCurrent) colors.onPrimaryContainer else colors.onSurfaceVariant
    val containerColor = when {
        isCurrent -> colors.primaryContainer
        isDragging -> colors.surfaceContainerHigh
        else -> Color.Transparent
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        contentColor = if (isCurrent) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrowseArtwork(
                    uri = song.albumArtUri,
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(9.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        song.title,
                        maxLines = 2,
                        overflow = adaptiveTextOverflow(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                song.artist,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondary,
                            )
                            if (trailing != null) {
                                Text(
                                    " · ${song.durationText}",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondary,
                                )
                            }
                        }
                        if (song.source == MediaSource.MIUI) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) {
                                    colors.onPrimaryContainer.copy(alpha = 0.14f)
                                } else {
                                    colors.secondaryContainer
                                },
                                contentColor = if (isCurrent) {
                                    colors.onPrimaryContainer
                                } else {
                                    colors.onSecondaryContainer
                                },
                            ) {
                                Text(
                                    text = "YaNEGR Music",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                if (trailing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
                } else {
                    Text(
                        song.durationText,
                        modifier = Modifier.padding(end = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary,
                    )
                }
            }
            if (divider) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    color = colors.outlineVariant.copy(alpha = 0.34f),
                )
            }
        }
    }
}
