package com.fcs.startune.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.R
import com.fcs.startune.data.Album
import com.fcs.startune.data.AppSettings
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.MiuiAlbumDetail
import com.fcs.startune.data.MiuiAuthRequiredException
import com.fcs.startune.data.MiuiConfig
import com.fcs.startune.data.MiuiPlaylist
import com.fcs.startune.data.Song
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
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.MusicViewModel
import com.fcs.startune.viewmodel.PlayerState

private enum class MiuiTab(val label: String) {
    FOR_YOU("For you"),
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    LIBRARY("Library"),
    SEARCH("Search"),
}

private val miuiTabLabels = MiuiTab.entries.map { it.label }

@Composable
internal fun MiuiLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = CircleShape,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier.fillMaxSize().padding(size * 0.08f),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_yanegr_music_logo),
                contentDescription = "YaNEGR Music",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.size(size),
            shape = shape,
            color = Color.Black,
            contentColor = Color.White,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = shape,
            color = Color.Black,
            contentColor = Color.White,
            content = content,
        )
    }
}

@Composable
internal fun MiuiConnectDialog(
    initialConfig: MiuiConfig,
    onLogin: suspend (identifier: String, password: String, musicUrl: String, authUrl: String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf(initialConfig.username) }
    var password by rememberSaveable { mutableStateOf("") }
    var musicUrl by rememberSaveable { mutableStateOf(initialConfig.musicBaseUrl) }
    var authUrl by rememberSaveable { mutableStateOf(initialConfig.authBaseUrl) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current

    AlertDialog(
        onDismissRequest = { if (!signingIn) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiuiLogoBadge(size = 40.dp, shape = RoundedCornerShape(12.dp))
                Text(
                    text = if (initialConfig.isSignedIn) "YaNEGR Music account" else "Sign in to YaNEGR Music",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Local network music service (${initialConfig.musicBaseUrl}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    label = { Text("Login") },
                    singleLine = true,
                    enabled = !signingIn,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !signingIn,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = { showAdvanced = !showAdvanced },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(if (showAdvanced) "Hide server addresses" else "Server addresses")
                }
                if (showAdvanced) {
                    OutlinedTextField(
                        value = musicUrl,
                        onValueChange = { musicUrl = it; error = null },
                        label = { Text("Music service URL") },
                        singleLine = true,
                        enabled = !signingIn,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = authUrl,
                        onValueChange = { authUrl = it; error = null },
                        label = { Text("Auth server URL") },
                        singleLine = true,
                        enabled = !signingIn,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                error?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (initialConfig.isSignedIn) {
                    TextButton(
                        enabled = !signingIn,
                        onClick = {
                            haptics.click()
                            onSignOut()
                            onDismiss()
                        },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Sign out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !signingIn && username.isNotBlank() && password.isNotBlank(),
                shape = CircleShape,
                onClick = {
                    haptics.mediumClick()
                    signingIn = true
                    error = null
                    scope.launch {
                        try {
                            onLogin(username, password, musicUrl, authUrl)
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't sign in"
                        } finally {
                            signingIn = false
                        }
                    }
                },
            ) {
                if (signingIn) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (signingIn) "Signing in…" else "Sign in")
            }
        },
        dismissButton = {
            TextButton(enabled = !signingIn, onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun MiuiMusicScreen(
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    onBack: () -> Unit,
) {
    val config by viewModel.miuiConfig.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val haptics = LocalAppHaptics.current
    val bottomPadding = LocalPlayerBottomPadding.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf(MiuiTab.FOR_YOU) }
    var showAccountDialog by rememberSaveable { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // Inline login form state (when not signed in)
    var loginUser by rememberSaveable { mutableStateOf(config.username) }
    var loginPass by rememberSaveable { mutableStateOf("") }
    var showPass by rememberSaveable { mutableStateOf(false) }
    var loggingIn by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    // For you state
    var forYouLoading by remember { mutableStateOf(false) }
    var forYouError by remember { mutableStateOf<String?>(null) }
    var recommended by remember { mutableStateOf<List<Song>>(emptyList()) }
    var recentAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }

    // Tracks state (paginated)
    var tracksLoading by remember { mutableStateOf(false) }
    var tracksError by remember { mutableStateOf<String?>(null) }
    var tracksList by remember { mutableStateOf<List<Song>>(emptyList()) }
    var tracksNextCursor by remember { mutableStateOf<String?>(null) }
    var tracksLoadingMore by remember { mutableStateOf(false) }

    // Albums state
    var albumsLoading by remember { mutableStateOf(false) }
    var albumsError by remember { mutableStateOf<String?>(null) }
    var albumsList by remember { mutableStateOf<List<Album>>(emptyList()) }

    // Library state
    var libraryLoading by remember { mutableStateOf(false) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    val librarySongs by viewModel.miuiLibrarySongs.collectAsStateWithLifecycle()
    var libraryPlaylists by remember { mutableStateOf<List<MiuiPlaylist>>(emptyList()) }

    // Search state
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchRetryTick by remember { mutableIntStateOf(0) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchTracks by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }

    LaunchedEffect(config.isSignedIn, config.musicBaseUrl, refreshTick) {
        if (!config.isSignedIn) return@LaunchedEffect
        forYouLoading = true
        forYouError = null
        try {
            coroutineScope {
                val recJob = async { viewModel.miuiClient.getRecommended() }
                val albJob = async { viewModel.miuiClient.getAlbums(limit = 30) }
                recommended = recJob.await()
                recentAlbums = albJob.await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (auth: MiuiAuthRequiredException) {
            viewModel.logoutMiui()
            loginError = auth.message
        } catch (e: Exception) {
            forYouError = e.message ?: "Couldn't reach YaNEGR Music service"
        } finally {
            forYouLoading = false
        }
    }

    LaunchedEffect(config.isSignedIn, selectedTab, refreshTick) {
        if (!config.isSignedIn) return@LaunchedEffect
        when (selectedTab) {
            MiuiTab.TRACKS -> {
                if (tracksList.isEmpty() || refreshTick > 0) {
                    tracksLoading = true
                    tracksError = null
                    try {
                        val page = viewModel.miuiClient.getTracks(limit = 100)
                        tracksList = page.songs
                        tracksNextCursor = page.nextCursor
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (auth: MiuiAuthRequiredException) {
                        viewModel.logoutMiui()
                        loginError = auth.message
                    } catch (e: Exception) {
                        tracksError = e.message ?: "Couldn't load tracks"
                    } finally {
                        tracksLoading = false
                    }
                }
            }
            MiuiTab.ALBUMS -> {
                if (albumsList.isEmpty() || refreshTick > 0) {
                    albumsLoading = true
                    albumsError = null
                    try {
                        albumsList = viewModel.miuiClient.getAlbums(limit = 100)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (auth: MiuiAuthRequiredException) {
                        viewModel.logoutMiui()
                        loginError = auth.message
                    } catch (e: Exception) {
                        albumsError = e.message ?: "Couldn't load albums"
                    } finally {
                        albumsLoading = false
                    }
                }
            }
            MiuiTab.LIBRARY -> {
                libraryLoading = true
                libraryError = null
                try {
                    coroutineScope {
                        val libJob = async { viewModel.refreshMiuiLibrary() }
                        val plJob = async { runCatching { viewModel.miuiClient.getPlaylists() }.getOrDefault(emptyList()) }
                        libJob.await()
                        libraryPlaylists = plJob.await()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (auth: MiuiAuthRequiredException) {
                    viewModel.logoutMiui()
                    loginError = auth.message
                } catch (e: Exception) {
                    libraryError = e.message ?: "Couldn't load library"
                } finally {
                    libraryLoading = false
                }
            }
            MiuiTab.FOR_YOU, MiuiTab.SEARCH -> Unit
        }
    }

    LaunchedEffect(config.isSignedIn, selectedTab, searchQuery, searchRetryTick) {
        if (!config.isSignedIn || selectedTab != MiuiTab.SEARCH) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            searchTracks = emptyList()
            searchAlbums = emptyList()
            searchError = null
            searchLoading = false
            return@LaunchedEffect
        }
        delay(260L)
        searchLoading = true
        searchError = null
        try {
            coroutineScope {
                val tJob = async { viewModel.miuiClient.getTracks(limit = 50, query = q).songs }
                val aJob = async { viewModel.miuiClient.getAlbums(limit = 30, query = q) }
                searchTracks = tJob.await()
                searchAlbums = aJob.await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            searchError = e.message ?: "Search failed"
        } finally {
            searchLoading = false
        }
    }

    if (showAccountDialog) {
        MiuiConnectDialog(
            initialConfig = config,
            onLogin = { user, pass, mUrl, aUrl ->
                viewModel.loginMiui(user, pass, mUrl, aUrl)
                refreshTick++
            },
            onSignOut = viewModel::logoutMiui,
            onDismiss = { showAccountDialog = false },
        )
    }

    val tabBackState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = tabBackState,
        isBackEnabled = config.isSignedIn && selectedTab != MiuiTab.FOR_YOU,
        onBackCompleted = { selectedTab = MiuiTab.FOR_YOU },
    )

    BrowsePage {
        BrowseBackHeader(
            title = "YaNEGR Music",
            subtitle = if (config.isSignedIn) {
                "${config.username} · ${config.musicBaseUrl.removePrefix("http://").removePrefix("https://")}"
            } else {
                config.musicBaseUrl.removePrefix("http://").removePrefix("https://")
            },
            titleStyle = MaterialTheme.typography.titleLarge,
            onBack = {
                if (config.isSignedIn && selectedTab != MiuiTab.FOR_YOU) {
                    selectedTab = MiuiTab.FOR_YOU
                } else {
                    onBack()
                }
            },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuiLogoBadge(size = 36.dp, shape = RoundedCornerShape(10.dp))
                if (config.isSignedIn) {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.click()
                            refreshTick++
                        },
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                    }
                }
                FilledTonalIconButton(
                    onClick = {
                        haptics.click()
                        showAccountDialog = true
                    },
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Account settings", modifier = Modifier.size(18.dp))
                }
            }
        }

        if (!config.isSignedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = BrowseGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            MiuiLogoBadge(size = 54.dp, shape = RoundedCornerShape(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sign in to YaNEGR Music",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Stream tracks directly in StarTune",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = loginUser,
                            onValueChange = { loginUser = it; loginError = null },
                            label = { Text("Login") },
                            singleLine = true,
                            enabled = !loggingIn,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = loginPass,
                            onValueChange = { loginPass = it; loginError = null },
                            label = { Text("Password") },
                            singleLine = true,
                            enabled = !loggingIn,
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                TextButton(onClick = { showPass = !showPass }) {
                                    Text(if (showPass) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        loginError?.let { msg ->
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        Button(
                            enabled = !loggingIn && loginUser.isNotBlank() && loginPass.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            onClick = {
                                haptics.mediumClick()
                                loggingIn = true
                                loginError = null
                                scope.launch {
                                    try {
                                        viewModel.loginMiui(
                                            identifier = loginUser,
                                            password = loginPass,
                                            musicBaseUrl = config.musicBaseUrl,
                                            authBaseUrl = config.authBaseUrl,
                                        )
                                        refreshTick++
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        loginError = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't sign in"
                                    } finally {
                                        loggingIn = false
                                    }
                                }
                            },
                        ) {
                            if (loggingIn) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (loggingIn) "Signing in…" else "Sign in", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@BrowsePage
        }

        BrowseCategories(
            labels = miuiTabLabels,
            selectedIndex = selectedTab.ordinal,
            onSelect = { idx -> selectedTab = MiuiTab.entries[idx] },
        )

        when (selectedTab) {
            MiuiTab.FOR_YOU -> {
                if (forYouLoading && recommended.isEmpty() && recentAlbums.isEmpty()) {
                    BrowseLoading(Modifier.padding(bottom = bottomPadding))
                } else if (forYouError != null && recommended.isEmpty() && recentAlbums.isEmpty()) {
                    RemoteErrorState(forYouError!!) { refreshTick++ }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding + 20.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (recommended.isNotEmpty()) {
                            item(key = "miui-actions") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = BrowseGutter, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.mediumClick()
                                            viewModel.playCollection(recommended, shuffle = false)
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
                                            viewModel.playCollection(recommended, shuffle = true)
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

                        if (recentAlbums.isNotEmpty()) {
                            item(key = "miui-albums-h") {
                                BrowseSectionTitle(
                                    title = "Albums",
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                ) {
                                    IconButton(
                                        onClick = { selectedTab = MiuiTab.ALBUMS },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "All albums", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            item(key = "miui-albums-shelf") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(recentAlbums.take(16), key = { it.remoteId ?: it.id.toString() }) { album ->
                                        AlbumCard(
                                            album = album,
                                            onClick = { album.remoteId?.let { id -> onOpenAlbum(id, album.title) } },
                                            modifier = Modifier.width(152.dp),
                                            tonalContainer = false,
                                            showSongCount = false,
                                        )
                                    }
                                }
                            }
                        }

                        if (recommended.isNotEmpty()) {
                            item(key = "miui-rec-h") {
                                BrowseSectionTitle(
                                    title = "Recommended",
                                    count = recommended.size,
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                            itemsIndexed(recommended, key = { _, s -> "rec_${s.id}" }) { index, song ->
                                SongItem(
                                    song = song,
                                    isPlaying = playerState.currentSong?.id == song.id,
                                    onClick = { viewModel.playSong(song, recommended) },
                                    shape = mediaRowShape(index, recommended.lastIndex),
                                    modifier = Modifier.padding(horizontal = BrowseGutter),
                                )
                            }
                        }
                    }
                }
            }

            MiuiTab.TRACKS -> {
                when {
                    tracksLoading && tracksList.isEmpty() -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                    tracksError != null && tracksList.isEmpty() -> RemoteErrorState(tracksError!!) { refreshTick++ }
                    tracksList.isEmpty() -> BrowseMessage(
                        title = "No tracks found",
                        icon = Icons.Default.MusicNote,
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 12.dp),
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = BrowseGutter,
                            end = BrowseGutter,
                            top = 6.dp,
                            bottom = bottomPadding + 20.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        item(key = "tracks-actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        haptics.mediumClick()
                                        viewModel.playCollection(tracksList, shuffle = false)
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.PlayArrow, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play all", maxLines = adaptiveMaxLines(), overflow = adaptiveTextOverflow())
                                }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.click()
                                        viewModel.playCollection(tracksList, shuffle = true)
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

                        itemsIndexed(tracksList, key = { _, s -> "tr_${s.id}" }) { index, song ->
                            SongItem(
                                song = song,
                                isPlaying = playerState.currentSong?.id == song.id,
                                onClick = { viewModel.playSong(song, tracksList) },
                                shape = mediaRowShape(index, tracksList.lastIndex),
                            )
                        }

                        if (tracksNextCursor != null) {
                            item(key = "load-more-tracks") {
                                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    FilledTonalButton(
                                        enabled = !tracksLoadingMore,
                                        shape = CircleShape,
                                        onClick = {
                                            val cursor = tracksNextCursor ?: return@FilledTonalButton
                                            tracksLoadingMore = true
                                            scope.launch {
                                                try {
                                                    val page = viewModel.miuiClient.getTracks(limit = 100, cursor = cursor)
                                                    tracksList = (tracksList + page.songs).distinctBy { it.id }
                                                    tracksNextCursor = page.nextCursor
                                                } catch (_: Exception) {
                                                    tracksNextCursor = null
                                                } finally {
                                                    tracksLoadingMore = false
                                                }
                                            }
                                        },
                                    ) {
                                        Text(if (tracksLoadingMore) "Loading…" else "Load more tracks")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            MiuiTab.ALBUMS -> {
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
                            item(key = "miui-albums-controls", span = { GridItemSpan(maxLineSpan) }) {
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
                        }
                    }
                }
            }

            MiuiTab.LIBRARY -> {
                when {
                    libraryLoading && librarySongs.isEmpty() && libraryPlaylists.isEmpty() ->
                        BrowseLoading(Modifier.padding(bottom = bottomPadding))
                    libraryError != null && librarySongs.isEmpty() ->
                        RemoteErrorState(libraryError!!) { refreshTick++ }
                    librarySongs.isEmpty() && libraryPlaylists.isEmpty() -> BrowseMessage(
                        title = "Your YaNEGR Music library is empty",
                        icon = Icons.Default.MusicNote,
                        description = "Tracks saved to your account on YaNEGR Music will appear here.",
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 12.dp),
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = BrowseGutter,
                            end = BrowseGutter,
                            top = 6.dp,
                            bottom = bottomPadding + 20.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (librarySongs.isNotEmpty()) {
                            item(key = "lib-actions") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.mediumClick()
                                            viewModel.playCollection(librarySongs, shuffle = false)
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play all", maxLines = adaptiveMaxLines(), overflow = adaptiveTextOverflow())
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.click()
                                            viewModel.playCollection(librarySongs, shuffle = true)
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
                            item(key = "lib-tracks-h") {
                                BrowseSectionTitle("Saved tracks", count = librarySongs.size)
                            }
                            itemsIndexed(librarySongs, key = { _, s -> "lib_${s.id}" }) { index, song ->
                                SongItem(
                                    song = song,
                                    isPlaying = playerState.currentSong?.id == song.id,
                                    onClick = { viewModel.playSong(song, librarySongs) },
                                    shape = mediaRowShape(index, librarySongs.lastIndex),
                                )
                            }
                        }
                        if (libraryPlaylists.isNotEmpty()) {
                            item(key = "lib-pl-h") {
                                BrowseSectionTitle("Playlists", count = libraryPlaylists.size)
                            }
                            itemsIndexed(libraryPlaylists, key = { _, p -> "pl_${p.id}" }) { index, pl ->
                                BrowseMediaRow(
                                    title = pl.name,
                                    subtitle = mediaCount(pl.songCount, "track"),
                                    shape = mediaRowShape(index, libraryPlaylists.lastIndex),
                                    onClick = {},
                                    artwork = {
                                        BrowseArtwork(
                                            uri = null,
                                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                    },
                                    trailing = {},
                                )
                            }
                        }
                    }
                }
            }

            MiuiTab.SEARCH -> {
                Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search YaNEGR Music tracks & albums…") },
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
                            title = "Search YaNEGR Music",
                            icon = Icons.Default.Search,
                            description = "Find tracks and albums hosted on your local YaNEGR Music server.",
                            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 8.dp),
                        )
                        searchLoading -> BrowseLoading(Modifier.padding(bottom = bottomPadding))
                        searchError != null -> RemoteErrorState(searchError!!) { searchRetryTick++ }
                        searchTracks.isEmpty() && searchAlbums.isEmpty() -> BrowseMessage(
                            title = "No matches",
                            icon = Icons.Default.Search,
                            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 8.dp),
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = BrowseGutter,
                                end = BrowseGutter,
                                top = 4.dp,
                                bottom = bottomPadding + 20.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (searchTracks.isNotEmpty()) {
                                item(key = "ms-songs-h") { BrowseSectionTitle("Tracks", count = searchTracks.size) }
                                itemsIndexed(searchTracks, key = { _, s -> "ms_s_${s.id}" }) { idx, song ->
                                    SongItem(
                                        song = song,
                                        isPlaying = playerState.currentSong?.id == song.id,
                                        onClick = { viewModel.playSong(song, searchTracks) },
                                        shape = mediaRowShape(idx, searchTracks.lastIndex),
                                        subtitle = "${song.artist} · ${song.album}",
                                    )
                                }
                            }
                            if (searchAlbums.isNotEmpty()) {
                                item(key = "ms-albums-h") { BrowseSectionTitle("Albums", count = searchAlbums.size) }
                                itemsIndexed(searchAlbums, key = { _, a -> "ms_a_${a.id}" }) { idx, album ->
                                    BrowseMediaRow(
                                        title = album.title,
                                        subtitle = album.artist,
                                        shape = mediaRowShape(idx, searchAlbums.lastIndex),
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MiuiAlbumDetailScreen(
    remoteAlbumId: String,
    albumTitle: String,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onBack: () -> Unit,
) {
    val bottomPadding = LocalPlayerBottomPadding.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<MiuiAlbumDetail?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(remoteAlbumId, retryTick) {
        loading = true
        error = null
        try {
            detail = viewModel.miuiClient.getAlbumDetail(remoteAlbumId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load album"
        } finally {
            loading = false
        }
    }

    val album = detail?.album
    val songs = detail?.songs.orEmpty()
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
                        title = "No tracks in album",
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
internal fun MiuiArtistDetailScreen(
    artistName: String,
    viewModel: MusicViewModel,
    playerState: PlayerState,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    onBack: () -> Unit,
) {
    val bottomPadding = LocalPlayerBottomPadding.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(artistName, retryTick) {
        loading = true
        error = null
        try {
            coroutineScope {
                val tJob = async { viewModel.miuiClient.getTracks(limit = 100, query = artistName).songs }
                val aJob = async { viewModel.miuiClient.getAlbums(limit = 50, query = artistName) }
                songs = tJob.await().filter { it.artist.contains(artistName, ignoreCase = true) }
                    .ifEmpty { tJob.await() }
                albums = aJob.await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load artist"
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
                    title = artistName,
                    kind = CollectionKind.Artist,
                    cover = albums.firstOrNull()?.artUri ?: songs.firstOrNull()?.albumArtUri,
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
                else -> {
                    if (albums.isNotEmpty()) {
                        item(key = "miui-ar-albums-h") {
                            BrowseSectionTitle(
                                title = "Albums",
                                count = albums.size,
                                modifier = Modifier.padding(horizontal = BrowseGutter),
                            )
                        }
                        item(key = "miui-ar-albums-row") {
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
                        item(key = "miui-ar-tracks-h") {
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
