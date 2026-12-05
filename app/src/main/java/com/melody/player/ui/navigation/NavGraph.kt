package com.fcs.startune.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.screens.AlbumDetailScreen
import com.fcs.startune.ui.screens.ArtistDetailScreen
import com.fcs.startune.ui.screens.HomePin
import com.fcs.startune.ui.screens.HomeScreen
import com.fcs.startune.ui.screens.LibraryScreen
import com.fcs.startune.ui.screens.MiuiAlbumDetailScreen
import com.fcs.startune.ui.screens.MiuiArtistDetailScreen
import com.fcs.startune.ui.screens.MiuiMusicScreen
import com.fcs.startune.ui.screens.PlaylistDetailScreen
import com.fcs.startune.ui.screens.RecentlyAddedScreen
import com.fcs.startune.ui.screens.SearchScreen
import com.fcs.startune.ui.screens.SettingsScreen
import com.fcs.startune.ui.screens.SubsonicAlbumDetailScreen
import com.fcs.startune.ui.screens.SubsonicArtistDetailScreen
import com.fcs.startune.ui.screens.SubsonicPlaylistDetailScreen
import com.fcs.startune.ui.screens.SubsonicScreen
import com.fcs.startune.viewmodel.MusicViewModel

internal val LocalPlayerBottomPadding = staticCompositionLocalOf { 0.dp }
internal val LocalCollectionTopInset = staticCompositionLocalOf { 0.dp }

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object RecentlyAdded : Screen("recently-added")
    data object Search : Screen("search")
    data object Library : Screen("library")
    data object Settings : Screen("settings")
    data object PlaylistDetail : Screen("playlist/{playlistId}") {
        fun createRoute(id: String) = "playlist/${Uri.encode(id)}"
    }
    data object AlbumDetail : Screen("album/{albumId}/{albumTitle}") {
        fun createRoute(albumId: Long, albumTitle: String): String {
            val encoded = Uri.encode(albumTitle)
            return "album/$albumId/$encoded"
        }
    }
    data object ArtistDetail : Screen("artist/{artistName}") {
        fun createRoute(artistName: String): String {
            val encoded = Uri.encode(artistName.ifBlank { "Artist" })
            return "artist/$encoded"
        }
    }
    data object Subsonic : Screen("subsonic")
    data object SubsonicAlbumDetail : Screen("subsonic-album/{albumId}/{albumTitle}") {
        fun createRoute(albumId: String, albumTitle: String): String =
            "subsonic-album/${Uri.encode(albumId)}/${Uri.encode(albumTitle.ifBlank { "Album" })}"
    }
    data object SubsonicArtistDetail : Screen("subsonic-artist/{artistId}/{artistName}") {
        fun createRoute(artistId: String, artistName: String): String =
            "subsonic-artist/${Uri.encode(artistId)}/${Uri.encode(artistName.ifBlank { "Artist" })}"
    }
    data object SubsonicPlaylistDetail : Screen("subsonic-playlist/{playlistId}/{playlistName}") {
        fun createRoute(playlistId: String, playlistName: String): String =
            "subsonic-playlist/${Uri.encode(playlistId)}/${Uri.encode(playlistName.ifBlank { "Playlist" })}"
    }
    data object MiuiMusic : Screen("miui-music")
    data object MiuiAlbumDetail : Screen("miui-album/{albumId}/{albumTitle}") {
        fun createRoute(albumId: String, albumTitle: String): String =
            "miui-album/${Uri.encode(albumId)}/${Uri.encode(albumTitle.ifBlank { "Album" })}"
    }
    data object MiuiArtistDetail : Screen("miui-artist/{artistName}") {
        fun createRoute(artistName: String): String =
            "miui-artist/${Uri.encode(artistName.ifBlank { "Artist" })}"
    }
}

private const val PREDICTIVE_BACK_DURATION = 260
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val PredictiveFadeOutEasing = CubicBezierEasing(0.35f, 0.0f, 1.0f, 1.0f)

private fun tabOrder(route: String?): Int? = when (route) {
    Screen.Home.route -> 0
    Screen.Search.route -> 1
    Screen.Library.route -> 2
    else -> null
}

private val tabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    val fromOrder = tabOrder(initialState.destination.route)
    val toOrder = tabOrder(targetState.destination.route)
    if (fromOrder != null && toOrder != null && fromOrder != toOrder) {
        val forward = toOrder > fromOrder
        slideInHorizontally(tween(220, easing = EmphasizedDecelerate)) {
            if (forward) it / 5 else -it / 5
        } + fadeIn(tween(180))
    } else {
        fadeIn(tween(140))
    }
}

private val tabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    val fromOrder = tabOrder(initialState.destination.route)
    val toOrder = tabOrder(targetState.destination.route)
    if (fromOrder != null && toOrder != null && fromOrder != toOrder) {
        val forward = toOrder > fromOrder
        slideOutHorizontally(tween(220, easing = EmphasizedDecelerate)) {
            if (forward) -it / 6 else it / 6
        } + fadeOut(tween(140))
    } else {
        fadeOut(tween(140))
    }
}

private val tabPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    val fromOrder = tabOrder(initialState.destination.route)
    val toOrder = tabOrder(targetState.destination.route)
    if (fromOrder != null && toOrder != null && fromOrder != toOrder) {
        val forward = toOrder > fromOrder
        slideInHorizontally(tween(220, easing = EmphasizedDecelerate)) {
            if (forward) it / 5 else -it / 5
        } + fadeIn(tween(180))
    } else {
        detailPopEnter()
    }
}

private val tabPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    val fromOrder = tabOrder(initialState.destination.route)
    val toOrder = tabOrder(targetState.destination.route)
    if (fromOrder != null && toOrder != null && fromOrder != toOrder) {
        val forward = toOrder > fromOrder
        slideOutHorizontally(tween(220, easing = EmphasizedDecelerate)) {
            if (forward) -it / 6 else it / 6
        } + fadeOut(tween(140))
    } else {
        fadeOut(tween(140))
    }
}

private val detailEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(210, easing = EmphasizedDecelerate)) { it / 5 } +
        fadeIn(tween(150))
}

private val detailPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(190, easing = FastOutSlowInEasing)) { -it / 6 } +
        fadeIn(tween(140))
}

private val detailPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(185, easing = FastOutSlowInEasing)) { it } +
        fadeOut(tween(170, easing = PredictiveFadeOutEasing))
}

private fun backPreviewEnter(): EnterTransition {
    return slideInHorizontally(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = LinearOutSlowInEasing),
    ) { fullWidth -> -fullWidth / 4 } + scaleIn(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = LinearOutSlowInEasing),
        initialScale = 0.95f,
    ) + fadeIn(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = LinearOutSlowInEasing),
        initialAlpha = 0.85f,
    )
}

private fun backPreviewExit(): ExitTransition {
    return scaleOut(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = LinearOutSlowInEasing),
        targetScale = 0.82f,
        transformOrigin = TransformOrigin(0.88f, 0.5f),
    ) + slideOutHorizontally(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = LinearOutSlowInEasing),
    ) { fullWidth -> fullWidth / 3 } + fadeOut(
        animationSpec = tween(PREDICTIVE_BACK_DURATION, easing = PredictiveFadeOutEasing),
        targetAlpha = 0f,
    )
}

@Composable
fun KokosNavHost(
    navController: NavHostController,
    viewModel: MusicViewModel,
    searchFocusRequested: Boolean,
    onSearchFocusHandled: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenAudioEffects: () -> Unit,
    requestedLibraryTab: Int? = null,
    onRequestedLibraryTabConsumed: () -> Unit = {},
    onOpenLibraryTab: (Int) -> Unit = {},
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedSongIds.collectAsStateWithLifecycle()
    val subsonicConfig by viewModel.subsonicConfig.collectAsStateWithLifecycle()
    val miuiConfig by viewModel.miuiConfig.collectAsStateWithLifecycle()
    val recentlyAdded = remember(songs) {
        songs.sortedWith(compareByDescending<Song> { it.dateAdded }.thenByDescending { it.id })
    }
    val likedSongs = remember(songs, likedIds) { songs.filter { it.id in likedIds } }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val activeRoute = backStackEntry?.destination?.route
    var previousRoute by remember { mutableStateOf<String?>(null) }
    var settingsReturnTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(activeRoute) {
        if (previousRoute == Screen.Settings.route && activeRoute == Screen.Home.route) {
            settingsReturnTick++
        }
        previousRoute = activeRoute
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        predictivePopEnterTransition = { _ -> backPreviewEnter() },
        predictivePopExitTransition = { _ -> backPreviewExit() },
    ) {
        composable(
            route = Screen.Home.route,
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabPopEnter,
            popExitTransition = tabPopExit,
        ) {
            val pins by viewModel.collectionPins.collectAsStateWithLifecycle()
            val playlists by viewModel.playlists.collectAsStateWithLifecycle()
            val pinned = remember(pins, albums, playlists, songs) {
                val songsById = songs.associateBy { it.id }
                pins.mapNotNull { pin ->
                    when (pin.kind) {
                        CollectionKind.Album -> albums.firstOrNull { it.id.toString() == pin.id }?.let {
                            HomePin(pin, it.title, it.artUri, Screen.AlbumDetail.createRoute(it.id, it.title))
                        }
                        CollectionKind.Artist -> {
                            val song = songs.firstOrNull { track ->
                                track.artist.equals(pin.id, true) ||
                                    creditedArtists(track.artist).any { it.equals(pin.id, true) }
                            }
                            song?.let { HomePin(pin, pin.id, it.albumArtUri, Screen.ArtistDetail.createRoute(pin.id)) }
                        }
                        CollectionKind.Playlist -> playlists.firstOrNull { it.id == pin.id }?.let { playlist ->
                            val cover = playlist.songIds.firstNotNullOfOrNull(songsById::get)?.albumArtUri
                            HomePin(pin, playlist.name, cover, Screen.PlaylistDetail.createRoute(pin.id))
                        }
                    }
                }
            }
            HomeScreen(
                pinned = pinned,
                onOpenPin = { route -> navController.navigate(route) { launchSingleTop = true } },
                songs = songs,
                albums = albums,
                artists = artists,
                recentlyAdded = recentlyAdded,
                currentSongId = playerState.currentSong?.id,
                isLoading = isLoading,
                onSongClick = viewModel::playSong,
                onShuffleRecent = { viewModel.playCollection(it, shuffle = true) },
                onOpenRecent = { navController.navigate(Screen.RecentlyAdded.route) { launchSingleTop = true } },
                onOpenSongs = { onOpenLibraryTab(1) },
                onOpenAlbums = { onOpenLibraryTab(2) },
                onOpenArtists = { onOpenLibraryTab(3) },
                onAddToPlaylist = onAddToPlaylist,
                onArtistClick = { navController.navigate(Screen.ArtistDetail.createRoute(it.name)) },
                onAlbumClick = { album ->
                    navController.navigate(Screen.AlbumDetail.createRoute(album.id, album.title))
                },
                subsonicConnected = subsonicConfig.isConfigured,
                onOpenSubsonic = {
                    navController.navigate(Screen.Subsonic.route) {
                        launchSingleTop = true
                    }
                },
                onOpenMiuiMusic = {
                    navController.navigate(Screen.MiuiMusic.route) {
                        launchSingleTop = true
                    }
                },
                settingsReturnTick = settingsReturnTick,
                onOpenSettings = {
                    navController.navigate(Screen.Settings.route) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Screen.RecentlyAdded.route,
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
        ) {
            RecentlyAddedScreen(
                songs = recentlyAdded,
                playerState = playerState,
                isLoading = isLoading,
                onBack = { navController.popBackStack() },
                onSongClick = { viewModel.playSong(it, recentlyAdded) },
                onShuffle = { viewModel.playCollection(recentlyAdded, shuffle = true) },
            )
        }

        composable(
            route = Screen.Search.route,
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabPopEnter,
            popExitTransition = tabPopExit,
        ) {
            SearchScreen(
                focusRequested = searchFocusRequested,
                onFocusHandled = onSearchFocusHandled,
                songs = songs,
                albums = albums,
                artists = artists,
                playerState = playerState,
                onSongClick = { song -> viewModel.playSong(song) },
                onAlbumClick = { album ->
                    navController.navigate(Screen.AlbumDetail.createRoute(album.id, album.title))
                },
                onArtistClick = { artist ->
                    navController.navigate(Screen.ArtistDetail.createRoute(artist.name))
                },
            )
        }

        composable(
            route = Screen.Library.route,
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabPopEnter,
            popExitTransition = tabPopExit,
        ) {
            LibraryScreen(
                viewModel = viewModel,
                onOpenPlaylist = { navController.navigate(Screen.PlaylistDetail.createRoute(it)) },
                songs = songs,
                likedSongs = likedSongs,
                onLikedSongClick = { song -> viewModel.playSong(song, likedSongs) },
                albums = albums,
                artists = artists,
                playerState = playerState,
                isLoading = isLoading,
                onSongClick = { song -> viewModel.playSong(song) },
                onAlbumClick = { album ->
                    navController.navigate(Screen.AlbumDetail.createRoute(album.id, album.title))
                },
                onArtistClick = { artist ->
                    navController.navigate(Screen.ArtistDetail.createRoute(artist.name))
                },
                requestedTab = requestedLibraryTab,
                onRequestedTabConsumed = onRequestedLibraryTabConsumed,
            )
        }

        composable(
            route = Screen.Settings.route,
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
        ) {
            val settings by viewModel.appSettings.collectAsStateWithLifecycle()
            val serverTrackCacheBytes by viewModel.serverTrackCacheBytes.collectAsStateWithLifecycle()
            SettingsScreen(
                settings = settings,
                onThemeChange = viewModel::setAppTheme,
                onDynamicColorsChange = viewModel::setDynamicColors,
                onColorPaletteChange = viewModel::setColorPalette,
                onCustomColorsChange = viewModel::setCustomColors,
                onHapticsChange = viewModel::setHapticsEnabled,
                onBlurPlayerBackgroundChange = viewModel::setBlurPlayerBackground,
                onPlayerUiScaleChange = viewModel::setPlayerUiScale,
                onWrapLongTextChange = viewModel::setWrapLongText,
                onRememberShuffleChange = viewModel::setRememberShuffle,
                onReplayGainModeChange = viewModel::setReplayGainMode,
                serverTrackCacheBytes = serverTrackCacheBytes,
                onRefreshServerTrackCache = viewModel::refreshServerTrackCacheSize,
                onServerTrackCacheMaxMbChange = viewModel::setServerTrackCacheMaxMb,
                onClearServerTrackCache = viewModel::clearServerTrackCache,
                onServerCoverArtMaxSizeChange = viewModel::setServerCoverArtMaxSizePx,
                isScanning = isLoading,
                onOpenAudioEffects = onOpenAudioEffects,
                songCount = songs.size,
                albumCount = albums.size,
                artistCount = artists.size,
                playerState = playerState,
                onRescanLibrary = viewModel::refreshLibrary,
                subsonicConfig = subsonicConfig,
                miuiConfig = miuiConfig,
                onConnectSubsonic = { url, user, pass, legacy ->
                    viewModel.connectSubsonic(url, user, pass, legacy)
                },
                onDisconnectSubsonic = viewModel::disconnectSubsonic,
                onOpenSubsonic = {
                    navController.navigate(Screen.Subsonic.route) {
                        launchSingleTop = true
                    }
                },
                onLoginMiui = { identifier, pass, musicUrl, authUrl ->
                    viewModel.loginMiui(identifier, pass, musicUrl, authUrl)
                },
                onLogoutMiui = viewModel::logoutMiui,
                onOpenMiuiMusic = {
                    navController.navigate(Screen.MiuiMusic.route) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.PlaylistDetail.route,
            arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { entry ->
            PlaylistDetailScreen(
                playlistId = entry.arguments?.getString("playlistId").orEmpty(),
                viewModel = viewModel,
                songs = songs,
                playerState = playerState,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.AlbumDetail.route,
            arguments = listOf(
                navArgument("albumId") { type = NavType.LongType },
                navArgument("albumTitle") { type = NavType.StringType },
            ),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getLong("albumId") ?: 0L
            val albumTitle = backStackEntry.arguments?.getString("albumTitle").orEmpty()
            val album = albums.firstOrNull { it.id == albumId }
            AlbumDetailScreen(
                albumId = albumId,
                albumTitle = albumTitle,
                album = album,
                viewModel = viewModel,
                playerState = playerState,
                onArtistClick = { name -> navController.navigate(Screen.ArtistDetail.createRoute(name)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.ArtistDetail.route,
            arguments = listOf(
                navArgument("artistName") { type = NavType.StringType },
            ),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { backStackEntry ->
            val artistName = backStackEntry.arguments?.getString("artistName").orEmpty()
            ArtistDetailScreen(
                artistName = artistName,
                albums = albums,
                viewModel = viewModel,
                playerState = playerState,
                onAlbumClick = { album ->
                    navController.navigate(Screen.AlbumDetail.createRoute(album.id, album.title))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.Subsonic.route,
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) {
            SubsonicScreen(
                viewModel = viewModel,
                playerState = playerState,
                onOpenAlbum = { albumId, albumTitle ->
                    navController.navigate(Screen.SubsonicAlbumDetail.createRoute(albumId, albumTitle))
                },
                onOpenArtist = { artistId, artistName ->
                    navController.navigate(Screen.SubsonicArtistDetail.createRoute(artistId, artistName))
                },
                onOpenPlaylist = { playlistId, playlistName ->
                    navController.navigate(Screen.SubsonicPlaylistDetail.createRoute(playlistId, playlistName))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.SubsonicAlbumDetail.route,
            arguments = listOf(
                navArgument("albumId") { type = NavType.StringType },
                navArgument("albumTitle") { type = NavType.StringType },
            ),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { backStackEntry ->
            SubsonicAlbumDetailScreen(
                albumId = backStackEntry.arguments?.getString("albumId").orEmpty(),
                albumTitle = backStackEntry.arguments?.getString("albumTitle").orEmpty(),
                viewModel = viewModel,
                playerState = playerState,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.SubsonicArtistDetail.route,
            arguments = listOf(
                navArgument("artistId") { type = NavType.StringType },
                navArgument("artistName") { type = NavType.StringType },
            ),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { backStackEntry ->
            SubsonicArtistDetailScreen(
                artistId = backStackEntry.arguments?.getString("artistId").orEmpty(),
                artistName = backStackEntry.arguments?.getString("artistName").orEmpty(),
                viewModel = viewModel,
                playerState = playerState,
                onOpenAlbum = { albumId, albumTitle ->
                    navController.navigate(Screen.SubsonicAlbumDetail.createRoute(albumId, albumTitle))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.SubsonicPlaylistDetail.route,
            arguments = listOf(
                navArgument("playlistId") { type = NavType.StringType },
                navArgument("playlistName") { type = NavType.StringType },
            ),
            enterTransition = detailEnter,
            popExitTransition = detailPopExit,
            exitTransition = tabExit,
            popEnterTransition = detailPopEnter,
        ) { backStackEntry ->
            SubsonicPlaylistDetailScreen(
                playlistId = backStackEntry.arguments?.getString("playlistId").orEmpty(),
                playlistName = backStackEntry.arguments?.getString("playlistName").orEmpty(),
                viewModel = viewModel,
                playerState = playerState,
                onBack = { navController.popBackStack() },
            )
        }

        if (com.fcs.startune.BuildConfig.IS_NIGHTLY) {
            composable(
                route = Screen.MiuiMusic.route,
                enterTransition = detailEnter,
                popExitTransition = detailPopExit,
                exitTransition = tabExit,
                popEnterTransition = detailPopEnter,
            ) {
                MiuiMusicScreen(
                    viewModel = viewModel,
                    playerState = playerState,
                    onOpenAlbum = { albumId, albumTitle ->
                        navController.navigate(Screen.MiuiAlbumDetail.createRoute(albumId, albumTitle))
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.MiuiAlbumDetail.route,
                arguments = listOf(
                    navArgument("albumId") { type = NavType.StringType },
                    navArgument("albumTitle") { type = NavType.StringType },
                ),
                enterTransition = detailEnter,
                popExitTransition = detailPopExit,
                exitTransition = tabExit,
                popEnterTransition = detailPopEnter,
            ) { backStackEntry ->
                MiuiAlbumDetailScreen(
                    remoteAlbumId = backStackEntry.arguments?.getString("albumId").orEmpty(),
                    albumTitle = backStackEntry.arguments?.getString("albumTitle").orEmpty(),
                    viewModel = viewModel,
                    playerState = playerState,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Screen.MiuiArtistDetail.route,
                arguments = listOf(
                    navArgument("artistName") { type = NavType.StringType },
                ),
                enterTransition = detailEnter,
                popExitTransition = detailPopExit,
                exitTransition = tabExit,
                popEnterTransition = detailPopEnter,
            ) { backStackEntry ->
                MiuiArtistDetailScreen(
                    artistName = backStackEntry.arguments?.getString("artistName").orEmpty(),
                    viewModel = viewModel,
                    playerState = playerState,
                    onOpenAlbum = { albumId, albumTitle ->
                        navController.navigate(Screen.MiuiAlbumDetail.createRoute(albumId, albumTitle))
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
