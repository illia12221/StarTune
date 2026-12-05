package com.kokos.player

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import kotlinx.coroutines.launch
import com.fcs.startune.data.AppSettings
import com.fcs.startune.data.AppThemeMode
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.LocalWrapLongText
import com.fcs.startune.ui.common.rememberAppHaptics
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.components.MiniPlayer
import com.fcs.startune.ui.components.PlayerOverlay
import com.fcs.startune.ui.icons.Bookmark
import com.fcs.startune.ui.icons.BookmarkBorder
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.navigation.KokosNavHost
import com.fcs.startune.ui.navigation.LocalCollectionTopInset
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.ui.navigation.Screen
import com.fcs.startune.ui.screens.AddToPlaylistSheet
import com.fcs.startune.ui.screens.AudioEffectsSheet
import com.fcs.startune.ui.screens.EqualizerScreen
import com.fcs.startune.ui.screens.LocalSongOptions
import com.fcs.startune.ui.screens.SongOptionsRequest
import com.fcs.startune.ui.screens.SongOptionsSheet
import com.fcs.startune.ui.theme.KokosTheme
import com.fcs.startune.ui.theme.rememberAnimatedPlayerColorScheme
import com.fcs.startune.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {
    private var musicViewModelRef: MusicViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val musicViewModel: MusicViewModel = viewModel()
            musicViewModelRef = musicViewModel
            val settings by musicViewModel.appSettings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                AppThemeMode.System -> isSystemInDarkTheme()
                AppThemeMode.Light -> false
                AppThemeMode.Dark -> true
            }
            val appHaptics = rememberAppHaptics(settings.hapticsEnabled)
            val baseDensity = LocalDensity.current
            val uiScale = settings.playerUiScale.coerceIn(
                AppSettings.MIN_PLAYER_UI_SCALE,
                AppSettings.MAX_PLAYER_UI_SCALE,
            )
            val scaledDensity = remember(baseDensity, uiScale) {
                Density(
                    density = baseDensity.density * uiScale,
                    fontScale = baseDensity.fontScale,
                )
            }
            CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalHapticFeedback provides appHaptics.asComposeHapticFeedback(),
                LocalAppHaptics provides appHaptics,
                LocalWrapLongText provides settings.wrapLongText,
            ) {
                KokosTheme(
                    darkTheme = darkTheme,
                    dynamicColor = settings.dynamicColors,
                    colorPalette = settings.colorPalette,
                    customPrimaryColor = settings.customPrimaryColor,
                    customSecondaryColor = settings.customSecondaryColor,
                    customTertiaryColor = settings.customTertiaryColor,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        KokosPlayerApp(darkTheme = darkTheme, viewModel = musicViewModel)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        musicViewModelRef?.savePlaybackState()
    }
}

private data class BottomNavItem(
    val label: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KokosPlayerApp(
    darkTheme: Boolean,
    viewModel: MusicViewModel,
) {
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val permissionGranted by viewModel.permissionGranted.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { message ->
            val result = snackbarHostState.showSnackbar(message, actionLabel = "Retry", withDismissAction = true)
            if (result == SnackbarResult.ActionPerformed) viewModel.retry()
            else viewModel.dismissError()
        }
    }

    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val audioGranted = permissions[requiredPermission] == true
        if (audioGranted) {
            viewModel.onPermissionGranted()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, requiredPermission
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            viewModel.onPermissionGranted()
        } else if (!permissionRequested) {
            permissionRequested = true
            val permissions = mutableListOf(requiredPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    if (!permissionGranted && permissionRequested) {
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = MaterialYouShapes.Cookie9,
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Text(
                        text = "Allow audio access",
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "StarTune scans audio files stored on your device so you can browse and play your library offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            haptics.click()
                            val permissions = mutableListOf(requiredPermission)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                            permissionLauncher.launch(permissions.toTypedArray())
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Grant permission", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        return
    }

    val bottomNavItems = remember {
        listOf(
            BottomNavItem("Home", Screen.Home.route, Icons.Rounded.Home, Icons.Outlined.Home),
            BottomNavItem("Search", Screen.Search.route, Icons.Rounded.Search, Icons.Rounded.Search),
            BottomNavItem("Library", Screen.Library.route, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder),
        )
    }

    val showBottomBar = currentRoute != Screen.Settings.route
    var searchFocusRequested by remember { mutableStateOf(false) }
    val likedIds by viewModel.likedSongIds.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    var playlistSongId by rememberSaveable { mutableStateOf<Long?>(null) }
    var songOptionsRequest by remember { mutableStateOf<SongOptionsRequest?>(null) }
    val appScope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val keyboardVisible = WindowInsets.isImeVisible
    var lastBrowseRoute by rememberSaveable { mutableStateOf(Screen.Home.route) }
    LaunchedEffect(currentRoute) {
        bottomNavItems.firstOrNull { it.route == currentRoute }?.let { lastBrowseRoute = it.route }
    }
    val showCollectionCover = currentRoute == Screen.AlbumDetail.route ||
        currentRoute == Screen.ArtistDetail.route ||
        currentRoute == Screen.PlaylistDetail.route ||
        currentRoute == Screen.SubsonicAlbumDetail.route ||
        currentRoute == Screen.SubsonicArtistDetail.route ||
        currentRoute == Screen.SubsonicPlaylistDetail.route ||
        currentRoute == Screen.MiuiAlbumDetail.route ||
        currentRoute == Screen.MiuiArtistDetail.route
    val selectedRoute = when {
        currentRoute == Screen.RecentlyAdded.route ||
            currentRoute == Screen.Subsonic.route ||
            currentRoute == Screen.MiuiMusic.route -> Screen.Home.route
        showCollectionCover -> lastBrowseRoute
        else -> currentRoute
    }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }

    fun openAlbumFor(song: Song) {
        playerExpanded = false
        val route = when (song.source) {
            MediaSource.LOCAL -> Screen.AlbumDetail.createRoute(song.albumId, song.album)
            MediaSource.SUBSONIC -> song.remoteAlbumId?.takeIf { it.isNotBlank() }?.let {
                Screen.SubsonicAlbumDetail.createRoute(it, song.album)
            } ?: Screen.Subsonic.route
            MediaSource.MIUI -> song.remoteAlbumId?.takeIf { it.isNotBlank() }?.let {
                Screen.MiuiAlbumDetail.createRoute(it, song.album)
            } ?: Screen.MiuiMusic.route
        }
        navController.navigate(route) { launchSingleTop = true }
    }

    fun openArtistFor(song: Song) {
        playerExpanded = false
        val primaryArtist = creditedArtists(song.artist).firstOrNull() ?: song.artist
        val route = when (song.source) {
            MediaSource.LOCAL -> Screen.ArtistDetail.createRoute(primaryArtist)
            MediaSource.SUBSONIC -> Screen.Subsonic.route
            MediaSource.MIUI -> Screen.MiuiArtistDetail.createRoute(primaryArtist)
        }
        navController.navigate(route) { launchSingleTop = true }
    }
    var audioEffectsOpen by rememberSaveable { mutableStateOf(false) }
    var equalizerOpen by rememberSaveable { mutableStateOf(false) }
    var audioEffectsFromPlayer by rememberSaveable { mutableStateOf(false) }
    var playlistFromPlayer by rememberSaveable { mutableStateOf(false) }
    var requestedLibraryTab by rememberSaveable { mutableStateOf<Int?>(null) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(currentRoute, playerExpanded) {
        if (currentRoute != Screen.Search.route) {
            focusManager.clearFocus(force = true)
        }
    }
    val window = LocalActivity.current?.window
    DisposableEffect(window, showCollectionCover, darkTheme) {
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !darkTheme && !showCollectionCover
        controller?.isAppearanceLightNavigationBars = !darkTheme
        onDispose {
            if (controller != null && previousStatus != null && previousNavigation != null) {
                controller.isAppearanceLightStatusBars = previousStatus
                controller.isAppearanceLightNavigationBars = previousNavigation
            }
        }
    }

    var miniPlayerBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(playerState.currentSong) {
        if (playerState.currentSong == null) playerExpanded = false
    }

    val miniPlayerVisible = showBottomBar && !keyboardVisible &&
        (playerState.currentSong != null) && !playerState.miniPlayerHidden

    val browseBackOwner = rememberNavigationEventDispatcherOwner(
        enabled = !playerExpanded && !audioEffectsOpen && !equalizerOpen,
    )
    val playerBackOwner = rememberNavigationEventDispatcherOwner(
        enabled = !audioEffectsOpen && !equalizerOpen,
    )
    val audioEffectsBackOwner = rememberNavigationEventDispatcherOwner(
        enabled = !equalizerOpen,
    )

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides browseBackOwner) {
            Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (playerExpanded) Modifier.clearAndSetSemantics { } else Modifier),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (miniPlayerVisible) 80.dp else 0.dp),
                )
            },
            bottomBar = {
                if (!keyboardVisible) {
                    AnimatedVisibility(
                        visible = showBottomBar,
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        ) + fadeIn(animationSpec = tween(170)),
                        exit = slideOutVertically(
                            targetOffsetY = { it },
                            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                        ) + fadeOut(animationSpec = tween(150)),
                    ) {
                        KokosNavigationBar(
                            items = bottomNavItems,
                            selectedRoute = selectedRoute,
                            onSelect = { item ->
                                if (navController.currentDestination?.route == item.route) {
                                    if (item.route == Screen.Search.route) searchFocusRequested = true
                                } else {
                                    searchFocusRequested = false
                                    val popped = navController.popBackStack(item.route, inclusive = false)
                                    if (!popped) {
                                        navController.navigate(item.route) {
                                            popUpTo(navController.graph.startDestinationId) {
                                                saveState = false
                                            }
                                            launchSingleTop = true
                                            restoreState = false
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            },
        ) { paddingValues ->
            val bottomPadding = paddingValues.calculateBottomPadding()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = paddingValues.calculateStartPadding(layoutDirection),
                        end = paddingValues.calculateEndPadding(layoutDirection),
                        bottom = if (keyboardVisible) bottomPadding else 0.dp,
                    )
                    .consumeWindowInsets(paddingValues),
            ) {
                val showMiniPlayer = showBottomBar && !keyboardVisible
                val miniPlayerSpace = if (
                    showMiniPlayer && (playerState.currentSong != null) && !playerState.miniPlayerHidden
                ) 78.dp else 0.dp
                val browseBottomPadding = if (keyboardVisible) 0.dp else bottomPadding + miniPlayerSpace
                CompositionLocalProvider(
                    LocalPlayerBottomPadding provides browseBottomPadding,
                    LocalCollectionTopInset provides paddingValues.calculateTopPadding(),
                    LocalSongOptions provides { song, extra ->
                        songOptionsRequest = SongOptionsRequest(song, extra)
                    },
                ) {
                    KokosNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        searchFocusRequested = searchFocusRequested,
                        onSearchFocusHandled = { searchFocusRequested = false },
                        onAddToPlaylist = {
                            playlistFromPlayer = false
                            playlistSongId = it.id
                        },
                        onOpenAudioEffects = {
                            audioEffectsFromPlayer = false
                            audioEffectsOpen = true
                        },
                        requestedLibraryTab = requestedLibraryTab,
                        onRequestedLibraryTabConsumed = { requestedLibraryTab = null },
                        onOpenLibraryTab = { tabIndex ->
                            requestedLibraryTab = tabIndex
                            searchFocusRequested = false
                            val popped = navController.popBackStack(Screen.Library.route, inclusive = false)
                            if (!popped) {
                                navController.navigate(Screen.Library.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = false
                                    }
                                    launchSingleTop = true
                                    restoreState = false
                                }
                            }
                        },
                    )
                }
                if (showMiniPlayer) {
                    MiniPlayer(
                        playerState = playerState,
                        playbackProgress = viewModel.playbackProgress,
                        onPlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipToNext,
                        onSkipPrevious = viewModel::skipToPrevious,
                        playerExpanded = playerExpanded,
                        onClick = { playerExpanded = true },
                        onDismiss = viewModel::hideMiniPlayer,
                        onBoundsChanged = { miniPlayerBounds = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 680.dp)
                            .padding(bottom = (bottomPadding + 2.dp).coerceAtLeast(0.dp)),
                    )
                }
            }
        }
        }

        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides playerBackOwner) {
            PlayerOverlay(
                visible = playerExpanded,
                miniPlayerBounds = miniPlayerBounds,
                playerState = playerState,
                playbackProgress = viewModel.playbackProgress,
                blurPlayerBackground = appSettings.blurPlayerBackground,
                onClose = { playerExpanded = false },
                onPlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipToNext,
                onSkipPrevious = viewModel::skipToPrevious,
                onSeek = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onToggleRepeat = viewModel::toggleRepeat,
                onSetSleepTimer = viewModel::setSleepTimer,
                onSetSleepTimerFadeOut = viewModel::setSleepTimerFadeOut,
                onSelectQueueSong = viewModel::selectQueueSong,
                onMoveQueueSong = viewModel::moveQueueSong,
                onRemoveQueueSong = viewModel::removeQueueSong,
                isLiked = playerState.currentSong?.id in likedIds,
                onToggleLiked = { id ->
                    playerState.currentSong?.takeIf { it.id == id }?.let(viewModel::toggleLikedSong)
                        ?: viewModel.toggleLikedSong(id)
                },
                onOpenAudioEffects = {
                    audioEffectsFromPlayer = true
                    audioEffectsOpen = true
                },
                onAddToPlaylist = { song ->
                    if (song.source == MediaSource.LOCAL) {
                        playlistFromPlayer = true
                        playlistSongId = song.id
                    }
                },
                onPlayNext = { song ->
                    viewModel.playNext(song)
                    appScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Playing next: ${song.title}")
                    }
                },
                onOpenAlbum = {
                    playerState.currentSong?.let(::openAlbumFor)
                },
                onOpenArtist = {
                    playerState.currentSong?.let(::openArtistFor)
                },
            )
        }

        val audioEffectsColorScheme = if (audioEffectsFromPlayer) {
            rememberAnimatedPlayerColorScheme(playerState.currentSong?.albumArtUri)
        } else {
            MaterialTheme.colorScheme
        }
        MaterialTheme(colorScheme = audioEffectsColorScheme) {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides audioEffectsBackOwner) {
                AudioEffectsSheet(
                    visible = audioEffectsOpen,
                    speed = playerState.playbackSpeed,
                    pitch = playerState.playbackPitch,
                    midGain = playerState.midGain,
                    sideGain = playerState.sideGain,
                    reverbAmount = playerState.reverbAmount,
                    bassBoostEnabled = playerState.bassBoostEnabled,
                    bassBoostMaxGain = playerState.bassBoostMaxGain,
                    spatialEnabled = playerState.spatialEnabled,
                    spatialLevel = playerState.spatialLevel,
                    spatialStrength = playerState.spatialStrength,
                    equalizerEnabled = playerState.equalizerEnabled,
                    equalizerPreampDb = playerState.equalizerPreampDb,
                    equalizerBandGains = playerState.equalizerBandGains,
                    onDynamicBassChange = viewModel::setDynamicBass,
                    onSpatialSurroundChange = viewModel::setSpatialSurround,
                    onEqualizerToggle = { enabled ->
                        viewModel.setEqualizer(
                            enabled = enabled,
                            preampDb = playerState.equalizerPreampDb,
                            bandGains = playerState.equalizerBandGains,
                        )
                    },
                    onOpenEqualizer = { equalizerOpen = true },
                    onReverbChange = viewModel::setReverb,
                    onMidSideChange = viewModel::setMidSide,
                    onEffectsChange = viewModel::setAudioEffects,
                    onDismiss = { audioEffectsOpen = false },
                )
            }

            EqualizerScreen(
                visible = equalizerOpen,
                enabled = playerState.equalizerEnabled,
                preampDb = playerState.equalizerPreampDb,
                bandGains = playerState.equalizerBandGains,
                onEqualizerChange = viewModel::setEqualizer,
                onDismiss = { equalizerOpen = false },
            )
        }

        val activeSongOptions = songOptionsRequest
        if (activeSongOptions != null) {
            SongOptionsSheet(
                request = activeSongOptions,
                isLiked = activeSongOptions.song.id in likedIds,
                onDismiss = { songOptionsRequest = null },
                onPlayNext = { song ->
                    viewModel.playNext(song)
                    appScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Playing next: ${song.title}")
                    }
                },
                onAddToQueue = { song ->
                    viewModel.addToQueue(song)
                    appScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Added to queue: ${song.title}")
                    }
                },
                onAddToPlaylist = { song ->
                    if (song.source == MediaSource.LOCAL) {
                        playlistFromPlayer = false
                        playlistSongId = song.id
                    }
                },
                onToggleLiked = { viewModel.toggleLikedSong(activeSongOptions.song) },
                onOpenAlbum = ::openAlbumFor,
                onOpenArtist = ::openArtistFor,
            )
        }

        val playlistSong = songs.firstOrNull { it.id == playlistSongId }
            ?: playerState.currentSong?.takeIf { it.id == playlistSongId }
        if (playlistSong != null) {
            val playlistSheetColorScheme = if (playlistFromPlayer) {
                rememberAnimatedPlayerColorScheme(playerState.currentSong?.albumArtUri)
            } else {
                MaterialTheme.colorScheme
            }
            MaterialTheme(colorScheme = playlistSheetColorScheme) {
                AddToPlaylistSheet(playlistSong, viewModel, onDismiss = { playlistSongId = null })
            }
        }
    }
}

@Composable
private fun KokosNavigationBar(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val isDark = colors.background.luminance() < 0.5f
    val bottomShadow = if (isDark) {
        lerp(colors.background, Color.Black, 0.68f).copy(alpha = 0.96f)
    } else {
        lerp(colors.surfaceContainerHigh, colors.background, 0.25f).copy(alpha = 0.95f)
    }
    val midFade = if (isDark) {
        lerp(colors.background, Color.Black, 0.35f).copy(alpha = 0.72f)
    } else {
        colors.background.copy(alpha = 0.72f)
    }
    val navbarGradient = Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.34f to midFade,
        0.74f to bottomShadow,
        1.00f to bottomShadow,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(navbarGradient)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 12.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = selectedRoute == item.route
                val indicatorColor by animateColorAsState(
                    targetValue = if (selected) colors.secondaryContainer else Color.Transparent,
                    animationSpec = tween(durationMillis = 180),
                    label = "navIndicator_${item.route}",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    animationSpec = tween(durationMillis = 180),
                    label = "navIcon_${item.route}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    animationSpec = tween(durationMillis = 180),
                    label = "navLabel_${item.route}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(
                            selected = selected,
                            onClick = {
                                haptics.click()
                                onSelect(item)
                            },
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Box(
                        modifier = Modifier
                            .width(60.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(indicatorColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = labelColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
