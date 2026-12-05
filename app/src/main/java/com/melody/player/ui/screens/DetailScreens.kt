package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import com.fcs.startune.data.Album
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.CollectionPin
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.components.AlbumCard
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.MusicViewModel
import com.fcs.startune.viewmodel.PlayerState

@Composable
fun AlbumDetailScreen(
    albumId: Long,
    albumTitle: String,
    album: Album?,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onArtistClick: (String) -> Unit,
    onBack: () -> Unit,
) {
    CollectionDetail(
        title = album?.title ?: albumTitle,
        kind = CollectionKind.Album,
        pin = CollectionPin(CollectionKind.Album, albumId.toString()),
        viewModel = viewModel,
        artwork = album?.artUri,
        artist = album?.artist,
        year = album?.year,
        playerState = playerState,
        loadTracks = { viewModel.getSongsForAlbum(albumId) },
        onPlayCollection = viewModel::playCollection,
        onSongClick = viewModel::playSong,
        onBack = onBack,
        onArtistClick = onArtistClick,
    )
}

@Composable
fun ArtistDetailScreen(
    artistName: String,
    albums: List<Album>,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onAlbumClick: (Album) -> Unit,
    onBack: () -> Unit,
) {
    CollectionDetail(
        title = artistName,
        kind = CollectionKind.Artist,
        pin = CollectionPin(CollectionKind.Artist, artistName),
        viewModel = viewModel,
        albums = albums,
        playerState = playerState,
        loadTracks = { viewModel.getSongsForArtist(artistName) },
        onPlayCollection = viewModel::playCollection,
        onSongClick = viewModel::playSong,
        onBack = onBack,
        onAlbumClick = onAlbumClick,
    )
}

private sealed interface TrackLoad {
    data object Loading : TrackLoad
    data object Failed : TrackLoad
    data class Ready(val songs: List<Song>) : TrackLoad
}

@Composable
private fun CollectionDetail(
    title: String,
    kind: CollectionKind,
    pin: CollectionPin,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    loadTracks: suspend () -> List<Song>,
    onPlayCollection: (List<Song>, Boolean) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onBack: () -> Unit,
    artwork: Uri? = null,
    artist: String? = null,
    year: Int? = null,
    albums: List<Album> = emptyList(),
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
) {
    val haptics = LocalAppHaptics.current
    val pins by viewModel.collectionPins.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedSongIds.collectAsStateWithLifecycle()
    var retryCount by remember(pin) { mutableIntStateOf(0) }
    var showOptions by rememberSaveable(pin) { mutableStateOf(false) }
    var showAddToPlaylist by rememberSaveable(pin) { mutableStateOf(false) }

    val sortOptions = remember(kind) {
        when (kind) {
            CollectionKind.Album -> listOf(
                CollectionTrackSort.TrackOrder,
                CollectionTrackSort.Title,
                CollectionTrackSort.Duration,
            )
            CollectionKind.Artist -> listOf(
                CollectionTrackSort.Default,
                CollectionTrackSort.Title,
                CollectionTrackSort.Newest,
                CollectionTrackSort.Duration,
            )
            CollectionKind.Playlist -> emptyList()
        }
    }
    var selectedSort by rememberSaveable(pin) {
        mutableStateOf(sortOptions.firstOrNull() ?: CollectionTrackSort.Default)
    }

    val load by produceState<TrackLoad>(TrackLoad.Loading, pin, retryCount) {
        value = TrackLoad.Loading
        value = try {
            TrackLoad.Ready(loadTracks())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            TrackLoad.Failed
        }
    }
    val rawTracks = (load as? TrackLoad.Ready)?.songs.orEmpty()
    val tracks = remember(rawTracks, selectedSort) {
        when (selectedSort) {
            CollectionTrackSort.Default, CollectionTrackSort.TrackOrder -> rawTracks
            CollectionTrackSort.Title -> rawTracks.sortedBy { it.title.lowercase() }
            CollectionTrackSort.Newest -> rawTracks.sortedWith(
                compareByDescending<Song> { it.dateAdded }.thenByDescending { it.id },
            )
            CollectionTrackSort.Duration -> rawTracks.sortedByDescending { it.duration }
        }
    }
    val relatedAlbums = remember(rawTracks, albums) {
        val albumIds = rawTracks.mapTo(mutableSetOf()) { it.albumId }
        albums.filter { it.id in albumIds }
    }
    val metadata = when (kind) {
        CollectionKind.Album -> year?.takeIf { it > 0 }?.toString()
        CollectionKind.Artist -> if (rawTracks.isEmpty()) {
            null
        } else {
            listOf(mediaCount(relatedAlbums.size, "album"), mediaCount(rawTracks.size, "track")).joinToString(" • ")
        }
        CollectionKind.Playlist -> null
    }
    val credits = if (kind == CollectionKind.Album) {
        creditedArtists(
            artist?.takeUnless {
                it.isBlank() || it.equals("<unknown>", ignoreCase = true) || it.equals("Unknown Artist", ignoreCase = true)
            } ?: rawTracks.firstOrNull()?.artist.orEmpty(),
        )
    } else {
        emptyList()
    }
    val cover = artwork ?: relatedAlbums.firstOrNull()?.artUri ?: rawTracks.firstOrNull()?.albumArtUri

    if (showOptions) {
        val sheetSubtitle = when (kind) {
            CollectionKind.Album -> buildList {
                if (credits.isNotEmpty()) add(credits.joinToString(", "))
                year?.takeIf { it > 0 }?.let { add(it.toString()) }
            }.joinToString(" · ").ifBlank { null }
            CollectionKind.Artist -> if (relatedAlbums.isNotEmpty()) {
                mediaCount(relatedAlbums.size, "album")
            } else {
                null
            }
            CollectionKind.Playlist -> null
        }

        CollectionOptionsSheet(
            title = title,
            kind = kind,
            cover = cover,
            subtitle = sheetSubtitle,
            tracks = tracks,
            pinned = pin in pins,
            likedSongIds = likedIds,
            onDismiss = { showOptions = false },
            onPlayNext = { viewModel.playNext(tracks) },
            onAddToQueue = { viewModel.addToQueue(tracks) },
            onShuffle = { onPlayCollection(tracks, true) },
            onTogglePin = { viewModel.toggleCollectionPin(pin) },
            onSetAllLiked = { liked -> viewModel.setSongsLiked(tracks.map { it.id }, liked) },
            onAddToPlaylist = { showAddToPlaylist = true },
            artists = credits,
            onArtistClick = onArtistClick,
            year = year,
            albumCount = relatedAlbums.size,
            sortOptions = sortOptions,
            selectedSort = selectedSort,
            onSelectSort = { selectedSort = it },
        )
    }

    if (showAddToPlaylist && tracks.isNotEmpty()) {
        AddSongsToPlaylistSheet(
            subtitle = title,
            songIds = tracks.map { it.id },
            viewModel = viewModel,
            onDismiss = { showAddToPlaylist = false },
        )
    }

    BrowsePage(fullBleed = true) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + LocalPlayerBottomPadding.current),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "collection", contentType = "header") {
                CollectionHeader(
                    title = title,
                    kind = kind,
                    cover = cover,
                    artists = credits,
                    metadata = metadata,
                    pinned = pin in pins,
                    canPlay = tracks.isNotEmpty(),
                    onBack = onBack,
                    onPin = { viewModel.toggleCollectionPin(pin) },
                    onArtistClick = onArtistClick,
                    onPlay = { onPlayCollection(tracks, false) },
                    onShuffle = { onPlayCollection(tracks, true) },
                    onMoreClick = { showOptions = true },
                )
            }
            when (load) {
                TrackLoad.Loading -> item(key = "loading", contentType = "status") {
                    BrowseLoading(Modifier.height(84.dp))
                }
                TrackLoad.Failed -> item(key = "error", contentType = "status") {
                    Column(Modifier.padding(horizontal = BrowseGutter, vertical = 16.dp)) {
                        BrowseMessage(title = "Couldn’t load tracks", icon = Icons.Default.Album)
                        TextButton(
                            onClick = {
                                haptics.click()
                                retryCount++
                            },
                        ) { Text("Retry") }
                    }
                }
                is TrackLoad.Ready -> if (tracks.isEmpty()) {
                    item(key = "empty", contentType = "status") {
                        BrowseMessage(
                            title = "No tracks found",
                            icon = Icons.Default.Album,
                            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 16.dp),
                        )
                    }
                }
            }
            if (relatedAlbums.isNotEmpty() && (kind == CollectionKind.Artist)) {
                item(key = "albums-heading", contentType = "section") {
                    BrowseSectionTitle("Albums", Modifier.padding(horizontal = BrowseGutter, vertical = 6.dp))
                }
                item(key = "albums", contentType = "shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BrowseGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(relatedAlbums, key = { it.id }, contentType = { "album" }) { album ->
                            AlbumCard(
                                album = album,
                                onClick = { onAlbumClick(album) },
                                modifier = Modifier.width(146.dp),
                                showSongCount = false,
                            )
                        }
                    }
                }
            }
            if (tracks.isNotEmpty()) {
                if (kind == CollectionKind.Artist) {
                    item(key = "tracks-heading", contentType = "section") {
                        BrowseSectionTitle("Tracks", Modifier.padding(horizontal = BrowseGutter, vertical = 6.dp))
                    }
                }
                itemsIndexed(tracks, key = { _, song -> song.id }, contentType = { _, _ -> "track" }) { index, song ->
                    SongItem(
                        song = song,
                        isPlaying = playerState.currentSong?.id == song.id,
                        onClick = { onSongClick(song, tracks) },
                        shape = mediaRowShape(index, tracks.lastIndex),
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                        subtitle = if (kind == CollectionKind.Artist) song.album else song.artist,
                        trackIndex = if (kind == CollectionKind.Album) (index + 1) else null,
                    )
                }
                item(key = "collection-footer", contentType = "footer") {
                    val durationSummary = remember(tracks) {
                        collectionSummaryDuration(tracks.sumOf { it.duration })
                    }
                    Text(
                        text = "${mediaCount(tracks.size, "song")}, $durationSummary",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 14.dp),
                    )
                }
            }
        }
    }
}
