package com.fcs.startune.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.data.Album
import com.fcs.startune.data.AppSettings
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.Song
import com.fcs.startune.data.SubsonicAlbumDetail
import com.fcs.startune.data.SubsonicArtist
import com.fcs.startune.data.SubsonicArtistDetail
import com.fcs.startune.data.SubsonicConfig
import com.fcs.startune.data.SubsonicPlaylist
import com.fcs.startune.data.SubsonicSearchResult
import com.fcs.startune.data.SubsonicStarred
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.AlbumCard
import com.fcs.startune.ui.components.AlbumGridColumnPicker
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseBackHeader
import com.fcs.startune.ui.components.BrowseCategories
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowseMediaRow
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.albumGridGutter
import com.fcs.startune.ui.components.albumGridSpacing
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album as AlbumIcon
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Sensors
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.icons.Subsonic
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.MusicViewModel
import com.fcs.startune.viewmodel.PlayerState

private enum class SubsonicTab(val label: String) {
    DISCOVER("Discover"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    SEARCH("Search"),
}

private enum class SubsonicAlbumSort(val label: String, val apiType: String) {
    NEWEST("Newest", "newest"),
    RECENT("Recent", "recent"),
    FREQUENT("Frequent", "frequent"),
    ALPHA("A–Z", "alphabeticalByName"),
    RANDOM("Random", "random"),
}

private val subsonicTabLabels = SubsonicTab.entries.map { it.label }
private val subsonicAlbumSortLabels = SubsonicAlbumSort.entries.map { it.label }

@Composable
internal fun SubsonicConnectDialog(
    initialConfig: SubsonicConfig,
    onConnect: suspend (serverUrl: String, username: String, password: String, legacyAuth: Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    var serverUrl by rememberSaveable { mutableStateOf(initialConfig.serverUrl) }
    var username by rememberSaveable { mutableStateOf(initialConfig.username) }
    var password by rememberSaveable { mutableStateOf(initialConfig.password) }
    var useLegacyAuth by rememberSaveable { mutableStateOf(initialConfig.useLegacyAuth) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current

    AlertDialog(
        onDismissRequest = { if (!connecting) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (initialConfig.isConfigured) "OpenSubsonic server" else "Connect OpenSubsonic",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Works with Navidrome, Gonic, Ampache, Jellyfin (Subsonic), and any OpenSubsonic-compatible server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it; error = null },
                    label = { Text("Server URL") },
                    placeholder = { Text("https://music.example.com or http://192.168.1.10:4533") },
                    singleLine = true,
                    enabled = !connecting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    label = { Text("Username") },
                    singleLine = true,
                    enabled = !connecting,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !connecting,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Legacy auth", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Enable only for older servers that don't support salted MD5 tokens",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = useLegacyAuth,
                        enabled = !connecting,
                        onCheckedChange = { useLegacyAuth = it },
                    )
                }
                error?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (initialConfig.isConfigured) {
                    TextButton(
                        enabled = !connecting,
                        onClick = {
                            haptics.click()
                            onDisconnect()
                            onDismiss()
                        },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Disconnect server", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !connecting && serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                shape = CircleShape,
                onClick = {
                    haptics.mediumClick()
                    connecting = true
                    error = null
                    scope.launch {
                        try {
                            onConnect(serverUrl, username, password, useLegacyAuth)
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't reach OpenSubsonic server"
                        } finally {
                            connecting = false
                        }
                    }
                },
            ) {
                if (connecting) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (connecting) "Connecting…" else "Connect")
            }
        },
        dismissButton = {
            TextButton(enabled = !connecting, onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun SubsonicScreen(
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    onOpenArtist: (artistId: String, artistName: String) -> Unit,
    onOpenPlaylist: (playlistId: String, playlistName: String) -> Unit,
    onBack: () -> Unit,
) {
    val config by viewModel.subsonicConfig.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val haptics = LocalAppHaptics.current
    val bottomPadding = LocalPlayerBottomPadding.current

    var selectedTab by rememberSaveable { mutableStateOf(SubsonicTab.DISCOVER) }
    var albumSort by rememberSaveable { mutableStateOf(SubsonicAlbumSort.NEWEST) }
    var showConnectDialog by rememberSaveable { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // Discover state
    var discoverLoading by remember { mutableStateOf(false) }
    var discoverError by remember { mutableStateOf<String?>(null) }
    var newestAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var randomSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var starred by remember { mutableStateOf<SubsonicStarred?>(null) }

    // Albums state
    var albumsLoading by remember { mutableStateOf(false) }
    var albumsError by remember { mutableStateOf<String?>(null) }
    var albumsList by remember { mutableStateOf<List<Album>>(emptyList()) }
    var albumsHasMore by remember { mutableStateOf(false) }
    var albumsLoadingMore by remember { mutableStateOf(false) }

    // Artists state
    var artistsLoading by remember { mutableStateOf(false) }
    var artistsError by remember { mutableStateOf<String?>(null) }
    var artistsList by remember { mutableStateOf<List<SubsonicArtist>>(emptyList()) }

    // Playlists state
    var playlistsLoading by remember { mutableStateOf(false) }
    var playlistsError by remember { mutableStateOf<String?>(null) }
    var playlistsList by remember { mutableStateOf<List<SubsonicPlaylist>>(emptyList()) }

    // Search state
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchRetryTick by remember { mutableIntStateOf(0) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchResult by remember { mutableStateOf<SubsonicSearchResult?>(null) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(config.serverUrl, config.username, refreshTick) {
        if (!config.isConfigured) return@LaunchedEffect
        discoverLoading = true
        discoverError = null
        try {
            coroutineScope {
                val albumsJob = async { viewModel.subsonicClient.getAlbumList("newest", size = 16, offset = 0) }
                val songsJob = async { viewModel.subsonicClient.getRandomSongs(size = 30) }
                val starredJob = async { runCatching { viewModel.subsonicClient.getStarred() }.getOrNull() }
                newestAlbums = albumsJob.await()
                randomSongs = songsJob.await()
                starred = starredJob.await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            discoverError = e.message ?: "Failed to load OpenSubsonic library"
        } finally {
            discoverLoading = false
        }
    }

    LaunchedEffect(config.serverUrl, config.username, selectedTab, albumSort, refreshTick) {
        if (!config.isConfigured) return@LaunchedEffect
        when (selectedTab) {
            SubsonicTab.ALBUMS -> {
                albumsLoading = true
                albumsError = null
                try {
                    val page = viewModel.subsonicClient.getAlbumList(albumSort.apiType, size = 40, offset = 0)
                    albumsList = page
                    albumsHasMore = page.size >= 40 && albumSort != SubsonicAlbumSort.RANDOM
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    albumsError = e.message ?: "Failed to load albums"
                } finally {
                    albumsLoading = false
                }
            }
            SubsonicTab.ARTISTS -> {
                if (artistsList.isEmpty() || refreshTick > 0) {
                    artistsLoading = true
                    artistsError = null
                    try {
                        artistsList = viewModel.subsonicClient.getArtists()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        artistsError = e.message ?: "Failed to load artists"
                    } finally {
                        artistsLoading = false
                    }
                }
            }
            SubsonicTab.PLAYLISTS -> {
                playlistsLoading = true
                playlistsError = null
                try {
                    playlistsList = viewModel.subsonicClient.getPlaylists()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    playlistsError = e.message ?: "Failed to load playlists"
                } finally {
                    playlistsLoading = false
                }
            }
            SubsonicTab.DISCOVER, SubsonicTab.SEARCH -> Unit
        }
    }

    LaunchedEffect(config.serverUrl, selectedTab, searchQuery, searchRetryTick) {
        if (!config.isConfigured || selectedTab != SubsonicTab.SEARCH) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            searchResult = null
            searchError = null
            searchLoading = false
            return@LaunchedEffect
        }
        delay(280L)
        searchLoading = true
        searchError = null
        try {
            searchResult = viewModel.subsonicClient.search(q)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            searchError = e.message ?: "Search failed"
        } finally {
            searchLoading = false
        }
    }

    if (showConnectDialog) {
        SubsonicConnectDialog(
            initialConfig = config,
            onConnect = { url, user, pass, legacy ->
                viewModel.connectSubsonic(url, user, pass, legacy)
                refreshTick++
            },
            onDisconnect = viewModel::disconnectSubsonic,
            onDismiss = { showConnectDialog = false },
        )
    }

    BrowsePage {
        BrowseBackHeader(
            title = config.serverType.ifBlank { "OpenSubsonic" },
            subtitle = if (config.isConfigured) {
                "${config.username} @ ${config.displayHost}"
            } else {
                "Remote music server"
            },
            onBack = onBack,
        ) {
            if (config.isConfigured) {
                FilledTonalIconButton(
                    onClick = {
                        haptics.click()
                        refreshTick++
                    },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
            FilledTonalIconButton(
                onClick = {
                    haptics.click()
                    showConnectDialog = true
                },
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = "Server settings")
            }
        }

        if (!config.isConfigured) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = BrowseGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrowseMessage(
                    title = "Connect an OpenSubsonic server",
                    icon = Icons.Default.Subsonic,
                    description = "Stream your remote music library separately from local device files.",
                )
                Button(
                    onClick = {
                        haptics.mediumClick()
                        showConnectDialog = true
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text("Configure server", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            return@BrowsePage
        }

        BrowseCategories(
            labels = subsonicTabLabels,
            selectedIndex = selectedTab.ordinal,
            onSelect = { idx -> selectedTab = SubsonicTab.entries[idx] },
        )

        when (selectedTab) {
            SubsonicTab.DISCOVER -> {
                if (discoverLoading && newestAlbums.isEmpty() && randomSongs.isEmpty()) {
                    BrowseLoading(Modifier.padding(bottom = bottomPadding))
                } else if (discoverError != null && newestAlbums.isEmpty() && randomSongs.isEmpty()) {
                    RemoteErrorState(
                        message = discoverError!!,
                        onRetry = { refreshTick++ },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding + 20.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (randomSongs.isNotEmpty()) {
                            item(key = "subsonic-actions") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = BrowseGutter, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.mediumClick()
                                            viewModel.playCollection(randomSongs, shuffle = false)
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play mix", maxLines = adaptiveMaxLines(), overflow = adaptiveTextOverflow())
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            viewModel.playCollection(randomSongs, shuffle = true)
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Shuffle", maxLines = adaptiveMaxLines(), overflow = adaptiveTextOverflow())
                                    }
                                }
                            }
                        }

                        if (newestAlbums.isNotEmpty()) {
                            item(key = "subsonic-newest-heading") {
                                BrowseSectionTitle(
                                    title = "Recently added",
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                ) {
                                    IconButton(
                                        onClick = { selectedTab = SubsonicTab.ALBUMS },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "All albums", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            item(key = "subsonic-newest-shelf") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(newestAlbums, key = { it.remoteId ?: it.id.toString() }) { album ->
                                        AlbumCard(
                                            album = album,
                                            onClick = {
                                                album.remoteId?.let { id -> onOpenAlbum(id, album.title) }
                                            },
                                            modifier = Modifier.width(152.dp),
                                            tonalContainer = false,
                                            showSongCount = false,
                                        )
                                    }
                                }
                            }
                        }

                        val starredSongs = starred?.songs.orEmpty()
                        if (starredSongs.isNotEmpty()) {
                            item(key = "subsonic-starred-heading") {
                                BrowseSectionTitle(
                                    title = "Starred tracks",
                                    count = starredSongs.size,
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                            itemsIndexed(
                                items = starredSongs.take(12),
                                key = { _, song -> "starred_${song.id}" },
                            ) { index, song ->
                                val lastIdx = (starredSongs.size.coerceAtMost(12) - 1).coerceAtLeast(0)
                                SongItem(
                                    song = song,
                                    isPlaying = playerState.currentSong?.id == song.id,
                                    onClick = { viewModel.playSong(song, starredSongs) },
                                    shape = mediaRowShape(index, lastIdx),
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                        }

                        if (randomSongs.isNotEmpty()) {
                            item(key = "subsonic-random-heading") {
                                BrowseSectionTitle(
                                    title = "Random picks",
                                    count = randomSongs.size,
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                            itemsIndexed(
                                items = randomSongs,
                                key = { _, song -> "rnd_${song.id}" },
                            ) { index, song ->
                                SongItem(
                                    song = song,
                                    isPlaying = playerState.currentSong?.id == song.id,
                                    onClick = { viewModel.playSong(song, randomSongs) },
                                    shape = mediaRowShape(index, randomSongs.lastIndex),
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                        }
                    }
                }
            }

            SubsonicTab.ALBUMS -> {
                Column(Modifier.fillMaxSize()) {
                    BrowseCategories(
                        labels = subsonicAlbumSortLabels,
                        selectedIndex = albumSort.ordinal,
                        showCheckIcon = true,
                        onSelect = { idx -> albumSort = SubsonicAlbumSort.entries[idx] },
                    )
                    when {
                        albumsLoading && albumsList.isEmpty() -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                        albumsError != null && albumsList.isEmpty() -> RemoteErrorState(albumsError!!) { refreshTick++ }
                        albumsList.isEmpty() -> BrowseMessage(
                            title = "No albums found",
                            icon = Icons.Default.AlbumIcon,
                            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 12.dp),
                        )
                        else -> {
                            val safeColumns = appSettings.albumGridColumns.coerceIn(
                                AppSettings.MIN_ALBUM_GRID_COLUMNS,
                                AppSettings.MAX_ALBUM_GRID_COLUMNS,
                            )
                            val gutter = albumGridGutter(safeColumns)
                            val spacing = albumGridSpacing(safeColumns)
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(safeColumns),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = gutter,
                                    end = gutter,
                                    top = 8.dp,
                                    bottom = bottomPadding + 20.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(spacing),
                                verticalArrangement = Arrangement.spacedBy(spacing),
                            ) {
                                item(key = "subsonic-albums-controls", span = { GridItemSpan(maxLineSpan) }) {
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = (BrowseGutter - gutter).coerceAtLeast(0.dp)),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                        itemVerticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = mediaCount(albumsList.size, "album"),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = adaptiveMaxLines(),
                                            overflow = adaptiveTextOverflow(),
                                        )
                                        AlbumGridColumnPicker(
                                            columns = safeColumns,
                                            onColumnsChange = viewModel::setAlbumGridColumns,
                                        )
                                    }
                                }
                                items(albumsList, key = { it.remoteId ?: it.id.toString() }) { album ->
                                    AlbumCard(
                                        album = album,
                                        onClick = { album.remoteId?.let { id -> onOpenAlbum(id, album.title) } },
                                        tonalContainer = false,
                                        gridColumns = safeColumns,
                                    )
                                }
                            if (albumsHasMore) {
                                item(key = "load-more-albums", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        FilledTonalButton(
                                            enabled = !albumsLoadingMore,
                                            shape = CircleShape,
                                            onClick = {
                                                albumsLoadingMore = true
                                                scope.launch {
                                                    try {
                                                        val more = viewModel.subsonicClient.getAlbumList(
                                                            type = albumSort.apiType,
                                                            size = 40,
                                                            offset = albumsList.size,
                                                        )
                                                        albumsList = (albumsList + more).distinctBy { it.id }
                                                        albumsHasMore = more.size >= 40
                                                    } catch (_: Exception) {
                                                        albumsHasMore = false
                                                    } finally {
                                                        albumsLoadingMore = false
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(if (albumsLoadingMore) "Loading…" else "Load more albums")
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }

            SubsonicTab.ARTISTS -> {
                when {
                    artistsLoading && artistsList.isEmpty() -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                    artistsError != null && artistsList.isEmpty() -> RemoteErrorState(artistsError!!) { refreshTick++ }
                    artistsList.isEmpty() -> BrowseMessage(
                        title = "No artists found",
                        icon = Icons.Default.Person,
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 12.dp),
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = BrowseGutter,
                            end = BrowseGutter,
                            top = 8.dp,
                            bottom = bottomPadding + 20.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        itemsIndexed(artistsList, key = { _, a -> a.id }) { index, artist ->
                            BrowseMediaRow(
                                title = artist.name,
                                subtitle = mediaCount(artist.albumCount, "album"),
                                shape = mediaRowShape(index, artistsList.lastIndex),
                                onClick = { onOpenArtist(artist.id, artist.name) },
                                artwork = {
                                    BrowseArtwork(
                                        uri = artist.artworkUri,
                                        icon = Icons.Default.Person,
                                        modifier = Modifier.size(48.dp),
                                        shape = CircleShape,
                                    )
                                },
                                trailing = { BrowseChevron() },
                            )
                        }
                    }
                }
            }

            SubsonicTab.PLAYLISTS -> {
                when {
                    playlistsLoading && playlistsList.isEmpty() -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                    playlistsError != null && playlistsList.isEmpty() -> RemoteErrorState(playlistsError!!) { refreshTick++ }
                    playlistsList.isEmpty() -> BrowseMessage(
                        title = "No server playlists",
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        description = "Playlists created on your OpenSubsonic server will show up here.",
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 12.dp),
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = BrowseGutter,
                            end = BrowseGutter,
                            top = 8.dp,
                            bottom = bottomPadding + 20.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        itemsIndexed(playlistsList, key = { _, p -> p.id }) { index, playlist ->
                            BrowseMediaRow(
                                title = playlist.name,
                                subtitle = mediaCount(playlist.songCount, "track"),
                                shape = mediaRowShape(index, playlistsList.lastIndex),
                                onClick = { onOpenPlaylist(playlist.id, playlist.name) },
                                artwork = {
                                    BrowseArtwork(
                                        uri = playlist.artworkUri,
                                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                                        modifier = Modifier.size(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                },
                                trailing = { BrowseChevron() },
                            )
                        }
                    }
                }
            }

            SubsonicTab.SEARCH -> {
                Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search server songs, albums, artists…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BrowseGutter, vertical = 8.dp),
                    )
                    when {
                        searchQuery.isBlank() -> BrowseMessage(
                            title = "Search OpenSubsonic",
                            icon = Icons.Default.Search,
                            description = "Type a track, album, or artist name to search on ${config.displayHost}.",
                            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 8.dp),
                        )
                        searchLoading -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                        searchError != null -> RemoteErrorState(searchError!!) { searchRetryTick++ }
                        searchResult != null -> {
                            val res = searchResult!!
                            if (res.songs.isEmpty() && res.albums.isEmpty() && res.artists.isEmpty()) {
                                BrowseMessage(
                                    title = "No matches on server",
                                    icon = Icons.Default.Search,
                                    modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 8.dp),
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = BrowseGutter,
                                        end = BrowseGutter,
                                        top = 4.dp,
                                        bottom = bottomPadding + 20.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (res.songs.isNotEmpty()) {
                                        item(key = "sr-songs-h") { BrowseSectionTitle("Songs", count = res.songs.size) }
                                        itemsIndexed(res.songs, key = { _, s -> "sr_s_${s.id}" }) { idx, song ->
                                            SongItem(
                                                song = song,
                                                isPlaying = playerState.currentSong?.id == song.id,
                                                onClick = { viewModel.playSong(song, res.songs) },
                                                shape = mediaRowShape(idx, res.songs.lastIndex),
                                                subtitle = "${song.artist} · ${song.album}",
                                            )
                                        }
                                    }
                                    if (res.albums.isNotEmpty()) {
                                        item(key = "sr-albums-h") { BrowseSectionTitle("Albums", count = res.albums.size) }
                                        itemsIndexed(res.albums, key = { _, a -> "sr_a_${a.id}" }) { idx, album ->
                                            BrowseMediaRow(
                                                title = album.title,
                                                subtitle = album.artist,
                                                shape = mediaRowShape(idx, res.albums.lastIndex),
                                                onClick = { album.remoteId?.let { id -> onOpenAlbum(id, album.title) } },
                                                artwork = {
                                                    BrowseArtwork(
                                                        uri = album.artUri,
                                                        icon = Icons.Default.AlbumIcon,
                                                        modifier = Modifier.size(48.dp),
                                                        shape = RoundedCornerShape(9.dp),
                                                    )
                                                },
                                                trailing = { BrowseChevron() },
                                            )
                                        }
                                    }
                                    if (res.artists.isNotEmpty()) {
                                        item(key = "sr-artists-h") { BrowseSectionTitle("Artists", count = res.artists.size) }
                                        itemsIndexed(res.artists, key = { _, a -> "sr_ar_${a.id}" }) { idx, artist ->
                                            BrowseMediaRow(
                                                title = artist.name,
                                                subtitle = mediaCount(artist.albumCount, "album"),
                                                shape = mediaRowShape(idx, res.artists.lastIndex),
                                                onClick = { onOpenArtist(artist.id, artist.name) },
                                                artwork = {
                                                    BrowseArtwork(
                                                        uri = artist.artworkUri,
                                                        icon = Icons.Default.Person,
                                                        modifier = Modifier.size(48.dp),
                                                        shape = CircleShape,
                                                    )
                                                },
                                                trailing = { BrowseChevron() },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SubsonicAlbumDetailScreen(
    albumId: String,
    albumTitle: String,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onBack: () -> Unit,
) {
    val bottomPadding = LocalPlayerBottomPadding.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<SubsonicAlbumDetail?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(albumId, retryTick) {
        loading = true
        error = null
        try {
            detail = viewModel.subsonicClient.getAlbum(albumId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load album"
        } finally {
            loading = false
        }
    }

    val songs = detail?.songs.orEmpty()
    val album = detail?.album
    val yearText = album?.year?.takeIf { it > 0 }?.toString()

    BrowsePage(fullBleed = true) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "header") {
                CollectionHeader(
                    title = album?.title ?: albumTitle,
                    kind = CollectionKind.Album,
                    cover = album?.artUri ?: songs.firstOrNull()?.albumArtUri,
                    artists = listOfNotNull(album?.artist?.takeIf { it.isNotBlank() }),
                    metadata = listOfNotNull(yearText, if (songs.isNotEmpty()) mediaCount(songs.size, "track") else null)
                        .joinToString(" • ").takeIf { it.isNotBlank() },
                    pinned = false,
                    canPlay = songs.isNotEmpty(),
                    onBack = onBack,
                    onPin = {},
                    onPlay = { viewModel.playCollection(songs, shuffle = false) },
                    onShuffle = { viewModel.playCollection(songs, shuffle = true) },
                )
            }
            when {
                loading -> item(key = "loading") { BrowseLoading(Modifier.height(160.dp)) }
                error != null -> item(key = "error") { RemoteErrorState(error!!) { retryTick++ } }
                songs.isEmpty() -> item(key = "empty") {
                    BrowseMessage(
                        title = "No tracks",
                        icon = Icons.Default.MusicNote,
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                    )
                }
                else -> itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    SongItem(
                        song = song,
                        isPlaying = playerState.currentSong?.id == song.id,
                        onClick = { viewModel.playSong(song, songs) },
                        shape = mediaRowShape(index, songs.lastIndex),
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SubsonicArtistDetailScreen(
    artistId: String,
    artistName: String,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    onBack: () -> Unit,
) {
    val bottomPadding = LocalPlayerBottomPadding.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<SubsonicArtistDetail?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(artistId, retryTick) {
        loading = true
        error = null
        try {
            val loaded = viewModel.subsonicClient.getArtist(artistId)
            detail = loaded
            val albumTracks = loaded.albums.take(6).flatMap { album ->
                album.remoteId?.let { id -> runCatching { viewModel.subsonicClient.getAlbum(id).songs }.getOrDefault(emptyList()) }
                    .orEmpty()
            }
            songs = albumTracks
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load artist"
        } finally {
            loading = false
        }
    }

    val albums = detail?.albums.orEmpty()

    BrowsePage(fullBleed = true) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "header") {
                CollectionHeader(
                    title = detail?.artist?.name ?: artistName,
                    kind = CollectionKind.Artist,
                    cover = detail?.artist?.artworkUri ?: albums.firstOrNull()?.artUri,
                    metadata = if (albums.isNotEmpty()) mediaCount(albums.size, "album") else null,
                    pinned = false,
                    canPlay = songs.isNotEmpty(),
                    onBack = onBack,
                    onPin = {},
                    onPlay = { viewModel.playCollection(songs, shuffle = false) },
                    onShuffle = { viewModel.playCollection(songs, shuffle = true) },
                )
            }
            when {
                loading -> item(key = "loading") { BrowseLoading(Modifier.height(160.dp)) }
                error != null -> item(key = "error") { RemoteErrorState(error!!) { retryTick++ } }
                else -> {
                    if (albums.isNotEmpty()) {
                        item(key = "albums-h") {
                            BrowseSectionTitle(
                                title = "Albums",
                                count = albums.size,
                                modifier = Modifier.padding(horizontal = BrowseGutter),
                            )
                        }
                        item(key = "albums-row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(albums, key = { it.remoteId ?: it.id.toString() }) { album ->
                                    AlbumCard(
                                        album = album,
                                        onClick = { album.remoteId?.let { id -> onOpenAlbum(id, album.title) } },
                                        modifier = Modifier.width(150.dp),
                                        tonalContainer = false,
                                    )
                                }
                            }
                        }
                    }
                    if (songs.isNotEmpty()) {
                        item(key = "tracks-h") {
                            BrowseSectionTitle(
                                title = "Tracks",
                                count = songs.size,
                                modifier = Modifier.padding(horizontal = BrowseGutter),
                            )
                        }
                        itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                            SongItem(
                                song = song,
                                isPlaying = playerState.currentSong?.id == song.id,
                                onClick = { viewModel.playSong(song, songs) },
                                shape = mediaRowShape(idx, songs.lastIndex),
                                subtitle = song.album,
                                modifier = Modifier.padding(horizontal = BrowseGutter),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SubsonicPlaylistDetailScreen(
    playlistId: String,
    playlistName: String,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onBack: () -> Unit,
) {
    val bottomPadding = LocalPlayerBottomPadding.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var playlist by remember { mutableStateOf<SubsonicPlaylist?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(playlistId, retryTick) {
        loading = true
        error = null
        try {
            val (pl, tracks) = viewModel.subsonicClient.getPlaylistSongs(playlistId)
            playlist = pl
            songs = tracks
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load playlist"
        } finally {
            loading = false
        }
    }

    BrowsePage(fullBleed = true) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "header") {
                CollectionHeader(
                    title = playlist?.name ?: playlistName,
                    kind = CollectionKind.Playlist,
                    cover = playlist?.artworkUri ?: songs.firstOrNull()?.albumArtUri,
                    metadata = if (songs.isNotEmpty()) mediaCount(songs.size, "track") else null,
                    pinned = false,
                    canPlay = songs.isNotEmpty(),
                    onBack = onBack,
                    onPin = {},
                    onPlay = { viewModel.playCollection(songs, shuffle = false) },
                    onShuffle = { viewModel.playCollection(songs, shuffle = true) },
                )
            }
            when {
                loading -> item(key = "loading") { BrowseLoading(Modifier.height(160.dp)) }
                error != null -> item(key = "error") { RemoteErrorState(error!!) { retryTick++ } }
                songs.isEmpty() -> item(key = "empty") {
                    BrowseMessage(
                        title = "Playlist is empty",
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                    )
                }
                else -> itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                    SongItem(
                        song = song,
                        isPlaying = playerState.currentSong?.id == song.id,
                        onClick = { viewModel.playSong(song, songs) },
                        shape = mediaRowShape(idx, songs.lastIndex),
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                    )
                }
            }
        }
    }
}

@Composable
internal fun RemoteErrorState(
    message: String,
    actionLabel: String = "Retry",
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BrowseGutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrowseMessage(
            title = "Couldn't load",
            icon = Icons.Default.Sensors,
            description = message,
        )
        FilledTonalButton(
            onClick = onRetry,
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(actionLabel)
        }
    }
}
