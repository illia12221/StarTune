package com.fcs.startune.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.CollectionPin
import com.fcs.startune.data.Song
import com.fcs.startune.data.exportM3uToUri
import com.fcs.startune.data.sanitizeM3uFileName
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseBackHeader
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.Bookmark
import com.fcs.startune.ui.icons.DragHandle
import com.fcs.startune.ui.icons.FileDownload
import com.fcs.startune.ui.icons.FileUpload
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.MusicViewModel
import com.fcs.startune.viewmodel.PlayerState

@Composable
internal fun PlaylistArtwork(songs: List<Song>, modifier: Modifier = Modifier) {
    val covers = remember(songs) { songs.asSequence().distinctBy { it.albumId }.take(4).toList() }
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (covers.size < 4) {
            BrowseArtwork(
                uri = covers.firstOrNull()?.albumArtUri,
                icon = Icons.Default.MusicNote,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(14.dp),
                showGrooves = covers.isEmpty(),
            )
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                covers.chunked(2).forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        row.forEach { song ->
                            BrowseArtwork(
                                uri = song.albumArtUri,
                                icon = Icons.Default.MusicNote,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = RectangleShape,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistsScreen(
    viewModel: MusicViewModel,
    songs: List<Song>,
    onOpenPlaylist: (String) -> Unit,
    onRequestCreatePlaylist: (() -> Unit)? = null,
    onRequestImportM3u: (() -> Unit)? = null,
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val pins by viewModel.collectionPins.collectAsStateWithLifecycle()
    val loading by viewModel.playlistsLoading.collectAsStateWithLifecycle()
    val error by viewModel.playlistError.collectAsStateWithLifecycle()
    val byId = remember(songs) { songs.associateBy { it.id } }
    var creatingLocally by rememberSaveable { mutableStateOf(value = false) }
    val haptics = LocalAppHaptics.current
    val colors = MaterialTheme.colorScheme

    val triggerCreate: () -> Unit = {
        haptics.click()
        if (onRequestCreatePlaylist != null) {
            onRequestCreatePlaylist()
        } else {
            creatingLocally = true
        }
    }

    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(156.dp),
        contentPadding = PaddingValues(
            start = BrowseGutter,
            end = BrowseGutter,
            top = 6.dp,
            bottom = LocalPlayerBottomPadding.current + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (playlists.isNotEmpty() || loading || error != null) {
            item(key = "playlists-header", span = { GridItemSpan(maxLineSpan) }, contentType = "heading") {
                BrowseSectionTitle(
                    title = "Your playlists",
                    count = playlists.size.takeIf { it > 0 },
                ) {
                    if (onRequestImportM3u != null) {
                        Surface(
                            onClick = {
                                haptics.click()
                                onRequestImportM3u()
                            },
                            enabled = !loading && (error == null),
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    "Import .m3u",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        when {
            loading -> item(key = "playlists-loading", span = { GridItemSpan(maxLineSpan) }, contentType = "status") {
                BrowseLoading(Modifier.height(140.dp))
            }
            error != null -> item(key = "playlists-error", span = { GridItemSpan(maxLineSpan) }, contentType = "status") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrowseMessage("Couldn't load playlists", Icons.Default.MusicNote, description = error)
                    TextButton(onClick = viewModel::reloadPlaylists) { Text("Retry") }
                }
            }
            playlists.isEmpty() -> item(key = "playlists-empty", span = { GridItemSpan(maxLineSpan) }, contentType = "status") {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = colors.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Text(
                            text = "A playlist for every mood",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Group your favorite tracks into mixes for focus, workouts, or late-night drives.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = triggerCreate,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Create playlist",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (onRequestImportM3u != null) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.click()
                                        onRequestImportM3u()
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Import .m3u",
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> items(playlists, key = { it.id }, contentType = { "playlist" }) { playlist ->
                val tracks = remember(playlist, byId) { playlist.songIds.mapNotNull(byId::get) }
                val isPinned = remember(pins, playlist.id) {
                    CollectionPin(CollectionKind.Playlist, playlist.id) in pins
                }
                val duration = remember(tracks) {
                    if (tracks.isEmpty()) null else collectionDuration(tracks.sumOf { it.duration })
                }
                Surface(
                    onClick = {
                        haptics.mediumClick()
                        onOpenPlaylist(playlist.id)
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    contentColor = colors.onSurface,
                ) {
                    Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                            PlaylistArtwork(tracks, Modifier.matchParentSize())
                            if (isPinned) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                    shape = CircleShape,
                                    color = colors.surfaceContainerHighest.copy(alpha = 0.92f),
                                    contentColor = colors.primary,
                                ) {
                                    Icon(
                                        Icons.Rounded.Bookmark,
                                        contentDescription = "Pinned",
                                        modifier = Modifier.padding(6.dp).size(14.dp),
                                    )
                                }
                            }
                            if (tracks.isNotEmpty()) {
                                FilledIconButton(
                                    onClick = {
                                        haptics.mediumClick()
                                        viewModel.playCollection(tracks, shuffle = false)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(38.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer,
                                    ),
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Play ${playlist.name}",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                            Text(
                                text = if (duration != null) {
                                    "${mediaCount(playlist.songIds.size, "song")} · $duration"
                                } else {
                                    "Empty playlist"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (creatingLocally) {
        PlaylistNameDialog("New playlist", onDismiss = { creatingLocally = false }) { name ->
            val created = viewModel.createPlaylist(name)
            onOpenPlaylist(created.id)
        }
    }
}

@Composable
internal fun PlaylistDetailScreen(
    playlistId: String,
    viewModel: MusicViewModel,
    songs: List<Song>,
    playerState: PlayerState,
    onBack: () -> Unit,
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val loading by viewModel.playlistsLoading.collectAsStateWithLifecycle()
    val libraryLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val pin = CollectionPin(CollectionKind.Playlist, playlistId)
    val pins by viewModel.collectionPins.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedSongIds.collectAsStateWithLifecycle()
    val byId = remember(songs) { songs.associateBy { it.id } }
    val tracks = remember(playlist, byId) { playlist?.songIds.orEmpty().mapNotNull(byId::get) }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showOptions by rememberSaveable { mutableStateOf(value = false) }
    var rename by rememberSaveable { mutableStateOf(value = false) }
    var deleting by rememberSaveable { mutableStateOf(value = false) }
    var adding by rememberSaveable { mutableStateOf(value = false) }
    var editMode by rememberSaveable { mutableStateOf(value = false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var busy by remember { mutableStateOf(value = false) }
    var error by remember { mutableStateOf<String?>(null) }

    val latestPlaylistName by rememberUpdatedState(playlist?.name ?: "Playlist")
    val latestTracks by rememberUpdatedState(tracks)
    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val exportName = latestPlaylistName
        val exportTracks = latestTracks
        scope.launch {
            try {
                exportM3uToUri(
                    context = context,
                    targetUri = uri,
                    playlistName = exportName,
                    songs = exportTracks,
                )
                Toast.makeText(context, "Exported “$exportName” (.m3u)", Toast.LENGTH_SHORT).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn't export .m3u file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val listState = rememberLazyListState()
    val edgePx = with(LocalDensity.current) { 72.dp.toPx() }
    var displayedTracks by remember { mutableStateOf(tracks) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragTop by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(tracks, draggedId) {
        if (draggedId == null) displayedTracks = tracks
    }
    LaunchedEffect(tracks, editMode) {
        if (!editMode) {
            selectedIds = emptySet()
            draggedId = null
        } else {
            val validIds = tracks.mapTo(HashSet()) { it.id }
            selectedIds = selectedIds.filterTo(HashSet()) { it in validIds }
            if (tracks.isEmpty()) editMode = false
        }
    }

    val editBackState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = editBackState,
        isBackEnabled = editMode,
        onBackCompleted = {
            editMode = false
            selectedIds = emptySet()
            draggedId = null
        },
    )

    val latestDisplayed by rememberUpdatedState(displayedTracks)

    fun persistOrder(reordered: List<Song>) {
        val ids = reordered.map { it.id }
        scope.launch {
            error = try {
                viewModel.reorderPlaylistSongs(playlistId, ids)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                "Couldn't save track order. Try again."
            }
        }
    }

    fun moveTrackByStep(index: Int, delta: Int) {
        val target = index + delta
        if (index !in displayedTracks.indices || target !in displayedTracks.indices) return
        val updated = displayedTracks.toMutableList().apply {
            add(target, removeAt(index))
        }
        displayedTracks = updated
        haptics.tick()
        persistOrder(updated)
    }

    fun reorderAtPointer() {
        val id = draggedId ?: return
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return
        val midpoint = dragTop + info.size / 2f
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            item.key is Long && item.key != id && midpoint >= item.offset && midpoint < item.offset + item.size
        } ?: return
        val from = displayedTracks.indexOfFirst { it.id == id }
        val to = displayedTracks.indexOfFirst { it.id == target.key }
        if (from >= 0 && to >= 0 && from != to) {
            displayedTracks = displayedTracks.toMutableList().apply { add(to, removeAt(from)) }
            haptics.tick()
        }
    }

    val latestReorder by rememberUpdatedState(::reorderAtPointer)
    LaunchedEffect(draggedId) {
        if (draggedId != null) {
            while (true) {
                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggedId }
                if (info != null) {
                    val delta = when {
                        dragTop < listState.layoutInfo.viewportStartOffset + edgePx -> -14f
                        dragTop + info.size > listState.layoutInfo.viewportEndOffset - edgePx -> 14f
                        else -> 0f
                    }
                    if (delta != 0f) {
                        listState.scrollBy(delta)
                        latestReorder()
                    }
                }
                delay(16L)
            }
        }
    }

    if (playlist == null) {
        BrowsePage {
            BrowseBackHeader(title = "Playlist", onBack = onBack)
            if (loading) {
                BrowseLoading()
            } else {
                BrowseMessage(
                    title = "Playlist unavailable",
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.padding(BrowseGutter),
                    description = "Return to the library to choose a playlist.",
                )
            }
        }
    } else {
        if (showOptions) {
            CollectionOptionsSheet(
                title = playlist.name,
                kind = CollectionKind.Playlist,
                cover = tracks.firstOrNull()?.albumArtUri,
                subtitle = null,
                tracks = tracks,
                pinned = pin in pins,
                likedSongIds = likedIds,
                onDismiss = { showOptions = false },
                onPlayNext = { viewModel.playNext(tracks) },
                onAddToQueue = { viewModel.addToQueue(tracks) },
                onShuffle = { viewModel.playCollection(tracks, true) },
                onTogglePin = { viewModel.toggleCollectionPin(pin) },
                onSetAllLiked = { liked -> viewModel.setSongsLiked(tracks.map { it.id }, liked) },
                extraActions = buildList {
                    add(
                        CollectionExtraAction(
                            title = "Add songs",
                            subtitle = "Pick tracks from your library",
                            icon = Icons.Default.Add,
                            onClick = { adding = true },
                        ),
                    )
                    if (tracks.isNotEmpty()) {
                        add(
                            CollectionExtraAction(
                                title = if (editMode) "Finish editing tracks" else "Edit tracks",
                                subtitle = "Reorder or remove multiple tracks",
                                icon = Icons.Default.DragHandle,
                                onClick = { editMode = !editMode },
                            ),
                        )
                        add(
                            CollectionExtraAction(
                                title = "Export as .m3u",
                                subtitle = "Save playlist file to device",
                                icon = Icons.Default.FileDownload,
                                onClick = {
                                    exportM3uLauncher.launch(sanitizeM3uFileName(playlist.name))
                                },
                            ),
                        )
                    }
                    add(
                        CollectionExtraAction(
                            title = "Rename playlist",
                            subtitle = playlist.name,
                            icon = Icons.Default.Edit,
                            onClick = { rename = true },
                        ),
                    )
                    add(
                        CollectionExtraAction(
                            title = "Delete playlist",
                            subtitle = "Remove from your library",
                            icon = Icons.Default.Delete,
                            destructive = true,
                            onClick = { deleting = true },
                        ),
                    )
                },
            )
        }

        BrowsePage(fullBleed = true) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalPlayerBottomPadding.current + 20.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                item(key = "header", contentType = "header") {
                    CollectionHeader(
                        title = playlist.name,
                        kind = CollectionKind.Playlist,
                        cover = displayedTracks.firstOrNull()?.albumArtUri,
                        metadata = "${mediaCount(playlist.songIds.size, "track")} • ${collectionDuration(displayedTracks.sumOf { it.duration })}",
                        pinned = pin in pins,
                        canPlay = displayedTracks.isNotEmpty(),
                        onBack = {
                            if (editMode) {
                                editMode = false
                                selectedIds = emptySet()
                            } else {
                                onBack()
                            }
                        },
                        onPin = { viewModel.toggleCollectionPin(pin) },
                        onPlay = { viewModel.playCollection(displayedTracks, false) },
                        onShuffle = { viewModel.playCollection(displayedTracks, true) },
                        onMoreClick = { showOptions = true },
                    )
                }

                item(key = "status", contentType = "status") {
                    Column(Modifier.padding(horizontal = BrowseGutter)) {
                        AnimatedContent(
                            targetState = editMode,
                            label = "playlistActionBar",
                        ) { editing ->
                            if (editing) {
                                PlaylistEditToolbar(
                                    selectedCount = selectedIds.size,
                                    totalCount = displayedTracks.size,
                                    busy = busy,
                                    onToggleSelectAll = {
                                        selectedIds = if (selectedIds.size == displayedTracks.size) {
                                            emptySet()
                                        } else {
                                            displayedTracks.mapTo(HashSet()) { it.id }
                                        }
                                    },
                                    onDeleteSelected = {
                                        if (selectedIds.isEmpty() || busy) return@PlaylistEditToolbar
                                        val toRemove = selectedIds
                                        busy = true
                                        scope.launch {
                                            try {
                                                viewModel.removePlaylistSongs(playlistId, toRemove)
                                                selectedIds = emptySet()
                                                error = null
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                error = "Couldn't remove selected tracks. Try again."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    },
                                    onDone = {
                                        editMode = false
                                        selectedIds = emptySet()
                                        draggedId = null
                                    },
                                    modifier = Modifier.padding(bottom = 10.dp),
                                )
                            } else {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (displayedTracks.isNotEmpty()) {
                                        Surface(
                                            onClick = {
                                                haptics.click()
                                                editMode = true
                                            },
                                            enabled = !libraryLoading,
                                            shape = CircleShape,
                                            color = colors.surfaceContainerHigh,
                                            contentColor = colors.onSurface,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    "Edit",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            adding = true
                                        },
                                        enabled = !libraryLoading,
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Add songs",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }

                        error?.let {
                            Text(
                                text = it,
                                color = colors.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        val missing = playlist.songIds.size - displayedTracks.size
                        if (libraryLoading) {
                            BrowseLoading(Modifier.height(84.dp))
                        } else if (missing > 0) {
                            Text(
                                text = "${mediaCount(missing, "saved song")} currently unavailable on this device",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                                color = colors.onSurfaceVariant,
                            )
                        } else if (playlist.songIds.isEmpty()) {
                            BrowseMessage(
                                title = "No tracks yet",
                                icon = Icons.Default.MusicNote,
                                description = "Tap “Add songs” above or save tracks from any song's menu.",
                            )
                        }
                    }
                }

                if (displayedTracks.isNotEmpty() && !editMode) {
                    item(key = "tracks-heading", contentType = "heading") {
                        BrowseSectionTitle(
                            title = "Tracks",
                            count = displayedTracks.size,
                            modifier = Modifier.padding(horizontal = BrowseGutter),
                        )
                    }
                }

                itemsIndexed(
                    items = displayedTracks,
                    key = { _, song -> song.id },
                    contentType = { _, _ -> if (editMode) "editable-track" else "track" },
                ) { index, song ->
                    if (editMode) {
                        val dragging = draggedId == song.id
                        val isSelected = song.id in selectedIds
                        EditablePlaylistTrackRow(
                            song = song,
                            selected = isSelected,
                            dragging = dragging,
                            canMoveUp = index > 0 && draggedId == null,
                            canMoveDown = index < displayedTracks.lastIndex && draggedId == null,
                            shape = mediaRowShape(index, displayedTracks.lastIndex),
                            onToggleSelect = {
                                haptics.click()
                                selectedIds = if (isSelected) selectedIds - song.id else selectedIds + song.id
                            },
                            onMoveUp = { moveTrackByStep(index, -1) },
                            onMoveDown = { moveTrackByStep(index, 1) },
                            dragHandleModifier = Modifier.draggable(
                                orientation = Orientation.Vertical,
                                startDragImmediately = true,
                                enabled = !busy,
                                state = rememberDraggableState { amount ->
                                    dragTop += amount
                                    reorderAtPointer()
                                },
                                onDragStarted = {
                                    draggedId = song.id
                                    dragTop = listState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.key == song.id }?.offset?.toFloat() ?: 0f
                                    haptics.mediumClick()
                                },
                                onDragStopped = {
                                    val finalOrder = latestDisplayed
                                    draggedId = null
                                    persistOrder(finalOrder)
                                },
                            ),
                            modifier = Modifier
                                .padding(horizontal = BrowseGutter)
                                .zIndex(if (dragging) 1f else 0f)
                                .then(
                                    if (dragging) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                                )
                                .graphicsLayer {
                                    if (dragging) {
                                        val offset = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.key == song.id }?.offset ?: 0
                                        translationY = dragTop - offset
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 14.dp.toPx()
                                    }
                                },
                        )
                    } else {
                        SongItem(
                            song = song,
                            isPlaying = playerState.currentSong?.id == song.id,
                            onClick = { viewModel.playSong(song, displayedTracks) },
                            shape = mediaRowShape(index, displayedTracks.lastIndex),
                            modifier = Modifier.padding(horizontal = BrowseGutter),
                            subtitle = "${song.artist} · ${song.album}",
                            extraAction = SongExtraAction(
                                label = "Remove from playlist",
                                subtitle = "Remove from “${playlist.name}”",
                                icon = Icons.Default.Delete,
                                destructive = true,
                            ) {
                                error = try {
                                    viewModel.removePlaylistSong(playlistId, song.id)
                                    null
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    "Couldn't remove the song. Try again."
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (rename && playlist != null) {
        PlaylistNameDialog("Rename playlist", playlist.name, "Save", { rename = false }) {
            viewModel.renamePlaylist(playlistId, it)
        }
    }
    if (adding && playlist != null) {
        PlaylistSongPicker(songs, playlist.songIds, { adding = false }) {
            viewModel.addPlaylistSongs(playlistId, it)
        }
    }
    if (deleting && playlist != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) deleting = false },
            title = { Text("Delete “${playlist.name}”?") },
            text = { Text("Remove this playlist from your library?") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        haptics.click()
                        busy = true
                        scope.launch {
                            try {
                                viewModel.deletePlaylist(playlistId)
                                deleting = false
                                onBack()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                deleting = false
                                error = "Couldn't delete the playlist. Try again."
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text("Delete", color = colors.error) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { deleting = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistEditToolbar(
    selectedCount: Int,
    totalCount: Int,
    busy: Boolean,
    onToggleSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val allSelected = totalCount > 0 && selectedCount == totalCount

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedCount > 0) "$selectedCount selected" else "Edit tracks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                    Text(
                        text = "Tap to select · drag or use arrows to reorder",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                }

                Surface(
                    onClick = {
                        haptics.click()
                        onDone()
                    },
                    enabled = !busy,
                    shape = CircleShape,
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            "Done",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = {
                        haptics.click()
                        onToggleSelectAll()
                    },
                    enabled = !busy && totalCount > 0,
                    shape = CircleShape,
                    color = colors.surfaceContainerHighest,
                    contentColor = colors.onSurface,
                ) {
                    Text(
                        text = if (allSelected) "Deselect all" else "Select all",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                if (selectedCount > 0) {
                    Surface(
                        onClick = {
                            haptics.mediumClick()
                            onDeleteSelected()
                        },
                        enabled = !busy,
                        shape = CircleShape,
                        color = colors.errorContainer,
                        contentColor = colors.onErrorContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Remove ($selectedCount)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditablePlaylistTrackRow(
    song: Song,
    selected: Boolean,
    dragging: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    shape: Shape,
    onToggleSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val rowColor by animateColorAsState(
        targetValue = when {
            dragging -> colors.surfaceContainerHighest
            selected -> colors.errorContainer.copy(alpha = 0.45f)
            else -> colors.surfaceContainerLow
        },
        animationSpec = tween(160),
        label = "editableTrackBg",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Checkbox, onClick = onToggleSelect),
        shape = shape,
        color = rowColor,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() },
            )

            BrowseArtwork(
                uri = song.albumArtUri,
                icon = Icons.Default.MusicNote,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(8.dp),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Move ${song.title} up",
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Move ${song.title} down",
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                modifier = dragHandleModifier.size(38.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "Drag ${song.title} to reorder",
                    modifier = Modifier.size(20.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}
