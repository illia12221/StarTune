package com.fcs.startune.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.*
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.viewmodel.MusicViewModel

@Composable
internal fun PlaylistNameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Create",
    onDismiss: () -> Unit,
    onSave: suspend (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); error = null },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    enabled = !saving,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !saving, onClick = {
                haptics.click()
                saving = true
                scope.launch {
                    try {
                        onSave(name.trim())
                        onDismiss()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (problem: IllegalArgumentException) {
                        error = problem.message
                    } catch (_: Exception) {
                        error = "Couldn't save the playlist. Try again."
                    } finally { saving = false }
                }
            }) { Text(if (saving) "Saving…" else confirmLabel) }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
internal fun AddToPlaylistSheet(song: Song, viewModel: MusicViewModel, onDismiss: () -> Unit) {
    AddSongsToPlaylistSheet(
        subtitle = song.title,
        songIds = listOf(song.id),
        viewModel = viewModel,
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSongsToPlaylistSheet(
    subtitle: String,
    songIds: List<Long>,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit,
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val loading by viewModel.playlistsLoading.collectAsStateWithLifecycle()
    val loadError by viewModel.playlistError.collectAsStateWithLifecycle()
    val byId = remember(songs) { songs.associateBy { it.id } }
    val targetIds = remember(songIds) { songIds.distinct() }
    var creating by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Add to playlist", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = if (targetIds.size > 1) "$subtitle · ${mediaCount(targetIds.size, "track")}" else subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            )
            FilledTonalButton(
                enabled = !loading && loadError == null && !saving && targetIds.isNotEmpty(),
                onClick = { haptics.click(); creating = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("New playlist") }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
            (error ?: loadError)?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                if (loadError != null) TextButton(onClick = viewModel::reloadPlaylists) { Text("Retry") }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    val existingSet = playlist.songIds.toSet()
                    val missingIds = targetIds.filter { it !in existingSet }
                    val allAdded = missingIds.isEmpty()
                    Surface(
                        onClick = {
                            haptics.click()
                            saving = true
                            scope.launch {
                                try {
                                    viewModel.addPlaylistSongs(playlist.id, missingIds)
                                    onDismiss()
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    error = "Couldn't add tracks. Try again."
                                } finally { saving = false }
                            }
                        },
                        enabled = !allAdded && !saving,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PlaylistArtwork(playlist.songIds.mapNotNull(byId::get), Modifier.size(52.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = adaptiveMaxLines(),
                                    overflow = adaptiveTextOverflow(),
                                )
                                val statusText = when {
                                    allAdded -> if (targetIds.size > 1) "All already added" else "Already added"
                                    missingIds.size < targetIds.size -> "Add ${mediaCount(missingIds.size, "new track")}"
                                    else -> mediaCount(playlist.songIds.size, "song")
                                }
                                Text(
                                    statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (allAdded) Icon(Icons.Default.Check, "Already added")
                        }
                    }
                }
            }
        }
    }
    if (creating) PlaylistNameDialog(
        title = "New playlist",
        onDismiss = { creating = false },
        onSave = { name -> viewModel.createPlaylist(name, targetIds); onDismiss() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistSongPicker(
    songs: List<Song>,
    existingIds: List<Long>,
    onDismiss: () -> Unit,
    onSave: suspend (List<Long>) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current
    val existing = remember(existingIds) { existingIds.toSet() }
    val results = remember(songs, query) {
        val term = query.trim()
        songs.filter { it.title.contains(term, true) || it.artist.contains(term, true) }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Add songs", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(enabled = selected.isNotEmpty() && !saving, onClick = {
                    haptics.click()
                    saving = true
                    scope.launch {
                        try {
                            onSave(selected)
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = "Couldn't add songs. Try again."
                        } finally { saving = false }
                    }
                }) { Text(if (saving) "Saving…" else "Add (${selected.size})") }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search songs or artists") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                shape = RoundedCornerShape(24.dp),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (results.isEmpty()) Text("No matching songs", modifier = Modifier.padding(16.dp))
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(results, key = { it.id }) { song ->
                    val added = song.id in existing
                    val checked = added || song.id in selected
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(
                            value = checked, enabled = !added && !saving, role = Role.Checkbox,
                            onValueChange = { value ->
                                haptics.click()
                                selected = if (value) selected + song.id else selected - song.id
                            },
                        ).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BrowseArtwork(song.albumArtUri, Icons.Default.MusicNote, Modifier.size(48.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.title,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (added) "Already added" else song.artist,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Checkbox(checked = checked, onCheckedChange = null, enabled = !added && !saving)
                    }
                }
            }
        }
    }
}
