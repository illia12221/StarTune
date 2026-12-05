package com.fcs.startune.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.fcs.startune.data.Album
import com.fcs.startune.data.Artist
import com.fcs.startune.data.Song
import com.fcs.startune.data.exportM3uToUri
import com.fcs.startune.data.importM3uFromUri
import com.fcs.startune.data.sanitizeM3uFileName
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseTitle
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.FileDownload
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.MusicViewModel
import com.fcs.startune.viewmodel.PlayerState

private enum class LibraryCategory(val label: String, val icon: ImageVector) {
    PLAYLISTS("Playlists", Icons.AutoMirrored.Filled.QueueMusic),
    SONGS("Songs", Icons.Default.MusicNote),
    ALBUMS("Albums", Icons.Default.Album),
    ARTISTS("Artists", Icons.Default.Person),
    LIKED("Liked", Icons.Default.Favorite),
}

@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    onOpenPlaylist: (String) -> Unit,
    songs: List<Song>,
    likedSongs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
    playerState: PlayerState,
    isLoading: Boolean,
    onSongClick: (Song) -> Unit,
    onLikedSongClick: (Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    requestedTab: Int? = null,
    onRequestedTabConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { LibraryCategory.entries.size },
    )
    val categoryRowState = rememberLazyListState()

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            val target = requestedTab.coerceIn(0, LibraryCategory.entries.lastIndex)
            pagerState.scrollToPage(target)
            onRequestedTabConsumed()
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        categoryRowState.animateScrollToItem(pagerState.currentPage)
    }

    var creatingPlaylist by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalAppHaptics.current
    val colors = MaterialTheme.colorScheme
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistsLoading by viewModel.playlistsLoading.collectAsStateWithLifecycle()
    val playlistError by viewModel.playlistError.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    val latestSongs by rememberUpdatedState(songs)
    val latestPlaylists by rememberUpdatedState(playlists)
    val latestLikedSongs by rememberUpdatedState(likedSongs)

    val importM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val imported = importM3uFromUri(
                    context = context,
                    sourceUri = uri,
                    librarySongs = latestSongs,
                    existingNames = latestPlaylists.map { it.name },
                )
                val created = viewModel.createPlaylist(imported.name, imported.songIds)
                val summary = if (imported.songIds.isNotEmpty()) {
                    "Imported “${created.name}” (${mediaCount(imported.songIds.size, "track")})"
                } else {
                    "Created “${created.name}” (no matching tracks on device)"
                }
                Toast.makeText(context, summary, Toast.LENGTH_SHORT).show()
                onOpenPlaylist(created.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn't import .m3u playlist", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportLikedM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val tracksToExport = latestLikedSongs
        scope.launch {
            try {
                exportM3uToUri(
                    context = context,
                    targetUri = uri,
                    playlistName = "Liked songs",
                    songs = tracksToExport,
                )
                Toast.makeText(context, "Exported Liked songs (.m3u)", Toast.LENGTH_SHORT).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn't export .m3u file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val selected = pagerState.currentPage
    val badgeSettledIndex = if (!pagerState.isScrollInProgress && pagerState.currentPage == pagerState.settledPage) {
        pagerState.settledPage
    } else {
        -1
    }
    val currentCategory = LibraryCategory.entries[selected]
    val shuffleSource = if (currentCategory == LibraryCategory.LIKED) likedSongs else songs

    fun navigateToCategory(index: Int) {
        val target = index.coerceIn(0, LibraryCategory.entries.lastIndex)
        if (pagerState.currentPage != target) {
            scope.launch { pagerState.animateScrollToPage(target) }
        }
    }

    BrowsePage {
        BrowseTitle(
            title = "Library",
            subtitle = if (isLoading) {
                null
            } else if (songs.isEmpty()) {
                "Your personal music space"
            } else {
                "${mediaCount(songs.size, "song")} · ${mediaCount(albums.size, "album")}"
            },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptics.mediumClick()
                        viewModel.playCollection(shuffleSource, shuffle = true)
                    },
                    enabled = !isLoading && shuffleSource.isNotEmpty(),
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                    ),
                ) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "Shuffle library",
                        modifier = Modifier.size(20.dp),
                    )
                }

                FilledIconButton(
                    onClick = {
                        haptics.click()
                        creatingPlaylist = true
                    },
                    enabled = !playlistsLoading && (playlistError == null),
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                    ),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "New playlist",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        LibraryCategoryBar(
            selectedIndex = selected,
            settledBadgeIndex = badgeSettledIndex,
            counts = listOf(playlists.size, songs.size, albums.size, artists.size, likedSongs.size),
            listState = categoryRowState,
            onSelect = { index ->
                if (selected != index) {
                    haptics.click()
                    navigateToCategory(index)
                }
            },
        )

        if (isLoading) {
            BrowseLoading(Modifier.padding(bottom = LocalPlayerBottomPadding.current))
            return@BrowsePage
        }

        HorizontalPager(
            state = pagerState,
            key = { page -> LibraryCategory.entries[page].name },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            when (LibraryCategory.entries[pageIndex]) {
                LibraryCategory.PLAYLISTS -> PlaylistsScreen(
                    viewModel = viewModel,
                    songs = songs,
                    onOpenPlaylist = onOpenPlaylist,
                    onRequestCreatePlaylist = { creatingPlaylist = true },
                    onRequestImportM3u = {
                        importM3uLauncher.launch(
                            arrayOf(
                                "audio/x-mpegurl",
                                "audio/mpegurl",
                                "application/x-mpegurl",
                                "application/vnd.apple.mpegurl",
                                "text/plain",
                                "*/*",
                            ),
                        )
                    },
                )
                LibraryCategory.SONGS -> SongsScreen(
                    songs = songs,
                    playerState = playerState,
                    onSongClick = onSongClick,
                    onPlayAll = { list -> viewModel.playCollection(list, shuffle = false) },
                    onShuffle = { list -> viewModel.playCollection(list, shuffle = true) },
                    onSongClickWithQueue = { song, queue -> viewModel.playSong(song, queue) },
                    allowSorting = true,
                )
                LibraryCategory.ALBUMS -> AlbumsScreen(
                    albums = albums,
                    onAlbumClick = onAlbumClick,
                    allowSorting = true,
                    gridColumns = appSettings.albumGridColumns,
                    onGridColumnsChange = viewModel::setAlbumGridColumns,
                )
                LibraryCategory.ARTISTS -> ArtistsScreen(
                    artists = artists,
                    onArtistClick = onArtistClick,
                    songs = songs,
                )
                LibraryCategory.LIKED -> LikedSongsTab(
                    likedSongs = likedSongs,
                    playerState = playerState,
                    onSongClick = onLikedSongClick,
                    onShuffle = { viewModel.playCollection(likedSongs, shuffle = true) },
                    onExportM3u = {
                        exportLikedM3uLauncher.launch(sanitizeM3uFileName("Liked songs"))
                    },
                    onBrowseSongs = { navigateToCategory(LibraryCategory.SONGS.ordinal) },
                )
            }
        }
    }

    if (creatingPlaylist) {
        PlaylistNameDialog(
            title = "New playlist",
            onDismiss = { creatingPlaylist = false },
        ) { name ->
            val playlist = viewModel.createPlaylist(name)
            onOpenPlaylist(playlist.id)
        }
    }
}

@Composable
private fun LibraryCategoryBar(
    selectedIndex: Int,
    settledBadgeIndex: Int,
    counts: List<Int>,
    listState: LazyListState,
    onSelect: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = BrowseGutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(LibraryCategory.entries, key = { _, item -> item.name }) { index, category ->
            val selected = selectedIndex == index
            val isLiked = category == LibraryCategory.LIKED
            val cornerRadius by animateDpAsState(
                targetValue = if (selected) 20.dp else 12.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "category-corner",
            )
            val containerColor by animateColorAsState(
                targetValue = when {
                    selected && isLiked -> colors.tertiaryContainer
                    selected -> colors.primaryContainer
                    else -> colors.surfaceContainerHigh
                },
                animationSpec = tween(220),
                label = "category-container",
            )
            val contentColor by animateColorAsState(
                targetValue = when {
                    selected && isLiked -> colors.onTertiaryContainer
                    selected -> colors.onPrimaryContainer
                    else -> colors.onSurfaceVariant
                },
                animationSpec = tween(220),
                label = "category-content",
            )
            val badgeContainer = if (isLiked) colors.tertiary else colors.primary
            val badgeContent = if (isLiked) colors.onTertiary else colors.onPrimary
            val count = counts.getOrElse(index) { 0 }
            val showCount = selected && settledBadgeIndex == index && count > 0

            Surface(
                selected = selected,
                onClick = { onSelect(index) },
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                    AnimatedVisibility(
                        visible = showCount,
                        enter = expandHorizontally(
                            animationSpec = tween(durationMillis = 160, delayMillis = 50),
                            expandFrom = Alignment.Start,
                        ) + fadeIn(tween(durationMillis = 150, delayMillis = 70)),
                        exit = shrinkHorizontally(
                            animationSpec = tween(durationMillis = 90),
                            shrinkTowards = Alignment.Start,
                        ) + fadeOut(tween(durationMillis = 70)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(7.dp))
                            Surface(
                                shape = CircleShape,
                                color = badgeContainer,
                                contentColor = badgeContent,
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LikedSongsTab(
    likedSongs: List<Song>,
    playerState: PlayerState,
    onSongClick: (Song) -> Unit,
    onShuffle: () -> Unit,
    onExportM3u: () -> Unit,
    onBrowseSongs: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current

    if (likedSongs.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = BrowseGutter, vertical = 10.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                        shape = MaterialYouShapes.Cookie9,
                        modifier = Modifier.size(58.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Text(
                        text = "Your favorites live here",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Tap the heart in the player while listening to save tracks into your Liked collection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            onBrowseSongs()
                        },
                        shape = CircleShape,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Browse songs")
                    }
                }
            }
        }
        return
    }

    val totalDuration = remember(likedSongs) {
        collectionDuration(likedSongs.sumOf { it.duration })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = BrowseGutter,
            end = BrowseGutter,
            top = 4.dp,
            bottom = 20.dp + LocalPlayerBottomPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        item(key = "liked-summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 2.dp, top = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${mediaCount(likedSongs.size, "song")} · $totalDuration",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                    modifier = Modifier.weight(1f),
                )

                FilledTonalIconButton(
                    onClick = {
                        haptics.click()
                        onExportM3u()
                    },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainerHigh,
                        contentColor = colors.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = "Export Liked songs as .m3u",
                        modifier = Modifier.size(18.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = {
                        haptics.mediumClick()
                        onShuffle()
                    },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle liked songs",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        itemsIndexed(likedSongs, key = { _, song -> song.id }) { index, song ->
            SongItem(
                song = song,
                isPlaying = playerState.currentSong?.id == song.id,
                onClick = { onSongClick(song) },
                shape = mediaRowShape(index, likedSongs.lastIndex),
                subtitle = "${song.artist} · ${song.album}",
            )
        }
    }
}
