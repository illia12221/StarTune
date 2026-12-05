package com.fcs.startune.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseCategories
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.PlayerState

private enum class SongSortOrder(val label: String) {
    TITLE("Title"),
    RECENT("Recent"),
    ARTIST("Artist"),
    DURATION("Length"),
}

private val songSortLabels = SongSortOrder.entries.map { it.label }

@Composable
fun SongsScreen(
    songs: List<Song>,
    playerState: PlayerState,
    onSongClick: (Song) -> Unit,
    onPlayAll: ((List<Song>) -> Unit)? = null,
    onShuffle: ((List<Song>) -> Unit)? = null,
    onSongClickWithQueue: ((Song, List<Song>) -> Unit)? = null,
    allowSorting: Boolean = false,
) {
    if (songs.isEmpty()) {
        BrowseMessage(
            title = "No songs found",
            icon = Icons.Default.MusicNote,
            description = "Add audio files to your device to start listening.",
            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 10.dp),
        )
        return
    }

    val haptics = LocalAppHaptics.current
    var sortOrder by rememberSaveable { mutableStateOf(SongSortOrder.TITLE) }
    val displayedSongs = remember(songs, sortOrder, allowSorting) {
        if (!allowSorting) {
            songs
        } else {
            when (sortOrder) {
                SongSortOrder.TITLE -> songs.sortedBy { it.title.lowercase() }
                SongSortOrder.RECENT -> songs.sortedWith(
                    compareByDescending<Song> { it.dateAdded }.thenByDescending { it.id }
                )
                SongSortOrder.ARTIST -> songs.sortedWith(
                    compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
                )
                SongSortOrder.DURATION -> songs.sortedByDescending { it.duration }
            }
        }
    }
    val totalDurationText = remember(displayedSongs) {
        collectionDuration(displayedSongs.sumOf { it.duration })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 6.dp,
            bottom = 20.dp + LocalPlayerBottomPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if ((onPlayAll != null) || (onShuffle != null)) {
            item(key = "songs-actions", contentType = "actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BrowseGutter, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onPlayAll != null) {
                        Button(
                            onClick = {
                                haptics.mediumClick()
                                onPlayAll(displayedSongs)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Play all",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                    }
                    if (onShuffle != null) {
                        FilledTonalButton(
                            onClick = {
                                haptics.click()
                                onShuffle(displayedSongs)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Shuffle",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                    }
                }
            }
        }

        if (allowSorting) {
            item(key = "songs-sort", contentType = "sort") {
                Column(modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)) {
                    BrowseCategories(
                        labels = songSortLabels,
                        selectedIndex = sortOrder.ordinal,
                        showCheckIcon = true,
                    ) { index ->
                        sortOrder = SongSortOrder.entries[index]
                    }
                    Text(
                        text = "${mediaCount(displayedSongs.size, "song")} · $totalDurationText",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = BrowseGutter,
                            end = BrowseGutter,
                            top = 6.dp,
                            bottom = 2.dp,
                        ),
                    )
                }
            }
        } else if (displayedSongs.isNotEmpty()) {
            item(key = "songs-heading", contentType = "heading") {
                BrowseSectionTitle(
                    title = "Tracks",
                    count = displayedSongs.size,
                    modifier = Modifier.padding(horizontal = BrowseGutter),
                )
            }
        }

        itemsIndexed(
            items = displayedSongs,
            key = { _, song -> song.id },
            contentType = { _, _ -> "song" },
        ) { index, song ->
            SongItem(
                song = song,
                isPlaying = playerState.currentSong?.id == song.id,
                onClick = {
                    if (onSongClickWithQueue != null) {
                        onSongClickWithQueue(song, displayedSongs)
                    } else {
                        onSongClick(song)
                    }
                },
                modifier = Modifier.padding(horizontal = BrowseGutter),
                shape = mediaRowShape(index, displayedSongs.lastIndex),
                subtitle = "${song.artist} · ${song.album}",
            )
        }
    }
}
