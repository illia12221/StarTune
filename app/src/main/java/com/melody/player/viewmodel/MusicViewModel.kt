package com.fcs.startune.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.fcs.startune.data.AudioFileInfo
import com.fcs.startune.data.LastPlaybackStateStore
import com.fcs.startune.data.readAudioFileInfo
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import coil.imageLoader
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.fcs.startune.data.AppSettingsStore
import com.fcs.startune.data.AppThemeMode
import com.fcs.startune.data.Album
import com.fcs.startune.data.Artist
import com.fcs.startune.data.DEFAULT_MIUI_AUTH_URL
import com.fcs.startune.data.DEFAULT_MIUI_MUSIC_URL
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.MiuiAuthRequiredException
import com.fcs.startune.data.MiuiConfig
import com.fcs.startune.data.MiuiMusicClient
import com.fcs.startune.data.MiuiMusicStore
import com.fcs.startune.data.MusicRepository
import com.fcs.startune.data.ReplayGainMode
import com.fcs.startune.data.Song
import com.fcs.startune.data.SubsonicClient
import com.fcs.startune.data.SubsonicConfig
import com.fcs.startune.data.SubsonicServerInfo
import com.fcs.startune.data.SubsonicStore
import com.fcs.startune.data.PlaylistRepository
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.CollectionPin
import com.fcs.startune.data.CollectionPinStore
import com.fcs.startune.player.CAST_QUEUE_LIMIT
import com.fcs.startune.player.EqualizerAudioProcessor
import com.fcs.startune.player.MusicService
import com.fcs.startune.player.ServerTrackCache
import com.fcs.startune.player.SpatialSurroundAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val AUDIO_EFFECTS_UPDATE_INTERVAL_MS = 48L

data class PlaybackProgress(
    val positionMs: Long = 0L,
    val sampleTimeMs: Long = SystemClock.elapsedRealtime(),
    val durationMs: Long = 0L,
)

data class PlayerState(
    val isPlaying: Boolean = false,
    val currentSong: Song? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val audioInfo: AudioFileInfo? = null,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerFadeOut: Boolean = true,
    val upNext: List<Song> = emptyList(),
    val playbackSpeed: Float = 1f,
    val playbackPitch: Float = 1f,
    val midGain: Float = 1f,
    val sideGain: Float = 1f,
    val reverbAmount: Float = 0f,
    val bassBoostEnabled: Boolean = false,
    val bassBoostMaxGain: Float = 5f,
    val spatialEnabled: Boolean = false,
    val spatialLevel: Int = SpatialSurroundAudioProcessor.DEFAULT_LEVEL,
    val spatialStrength: Float = 1.00f,
    val equalizerEnabled: Boolean = false,
    val equalizerPreampDb: Float = 0f,
    val equalizerBandGains: List<Float> = EqualizerAudioProcessor.FLAT_GAINS,
    val miniPlayerHidden: Boolean = false,
    val trackTransitionDirection: Int = 1,
    val trackTransitionId: Int = 0,
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = AppSettingsStore(application)
    val appSettings = settingsStore.settings
    private val lastPlaybackStore = LastPlaybackStateStore(application)
    private var restoredSavedState = false

    fun setAppTheme(mode: AppThemeMode) = settingsStore.setTheme(mode)
    fun setDynamicColors(enabled: Boolean) = settingsStore.setDynamicColors(enabled)
    fun setColorPalette(palette: com.fcs.startune.data.AppColorPalette) = settingsStore.setColorPalette(palette)
    fun setCustomColors(primary: Int, secondary: Int?, tertiary: Int?) =
        settingsStore.setCustomColors(primary, secondary, tertiary)
    fun setHapticsEnabled(enabled: Boolean) = settingsStore.setHaptics(enabled)
    fun setBlurPlayerBackground(enabled: Boolean) = settingsStore.setBlurPlayerBackground(enabled)
    fun setPlayerUiScale(scale: Float) = settingsStore.setPlayerUiScale(scale)
    fun setWrapLongText(enabled: Boolean) = settingsStore.setWrapLongText(enabled)
    fun setAlbumGridColumns(columns: Int) = settingsStore.setAlbumGridColumns(columns)
    fun setRememberShuffle(enabled: Boolean) {
        settingsStore.setRememberShuffle(enabled)
        if (enabled) {
            settingsStore.setSavedShuffleEnabled(mediaController?.shuffleModeEnabled ?: true)
        }
    }

    fun setReplayGainMode(mode: ReplayGainMode) {
        settingsStore.setReplayGainMode(mode)
        requestReplayGain(MusicService.SET_REPLAY_GAIN, mode)
    }

    fun setServerTrackCacheMaxMb(maxMb: Int) {
        settingsStore.setServerTrackCacheMaxMb(maxMb)
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            ServerTrackCache.setMaxSizeMb(app, maxMb)
            _serverTrackCacheBytes.value = ServerTrackCache.getUsedBytes(app)
        }
    }

    private val _serverTrackCacheBytes = MutableStateFlow(0L)
    val serverTrackCacheBytes: StateFlow<Long> = _serverTrackCacheBytes.asStateFlow()

    fun refreshServerTrackCacheSize() {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            _serverTrackCacheBytes.value = ServerTrackCache.getUsedBytes(app)
        }
    }

    fun clearServerTrackCache(onClearedBytes: (Long) -> Unit = {}) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val freed = ServerTrackCache.clearCache(app)
            _serverTrackCacheBytes.value = ServerTrackCache.getUsedBytes(app)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onClearedBytes(freed)
            }
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun setServerCoverArtMaxSizePx(maxSizePx: Int) {
        if (settingsStore.settings.value.serverCoverArtMaxSizePx == maxSizePx) return
        settingsStore.setServerCoverArtMaxSizePx(maxSizePx)
        val app = getApplication<Application>()
        app.imageLoader.memoryCache?.clear()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { app.imageLoader.diskCache?.clear() }
        }
    }

    private val subsonicStore = SubsonicStore(application)
    val subsonicConfig: StateFlow<SubsonicConfig> = subsonicStore.config
    val subsonicClient = SubsonicClient { subsonicStore.config.value }

    suspend fun connectSubsonic(
        serverUrl: String,
        username: String,
        password: String,
        useLegacyAuth: Boolean,
    ): SubsonicServerInfo {
        val candidate = SubsonicConfig(
            serverUrl = serverUrl,
            username = username.trim(),
            password = password,
            useLegacyAuth = useLegacyAuth,
        )
        val info = subsonicClient.ping(candidate)
        subsonicStore.save(
            candidate.copy(
                serverType = info.serverType,
                serverVersion = info.serverVersion,
                isOpenSubsonic = info.isOpenSubsonic,
            ),
        )
        return info
    }

    fun disconnectSubsonic() {
        subsonicStore.clear()
    }

    private val miuiStore = MiuiMusicStore(application)
    val miuiConfig: StateFlow<MiuiConfig> = miuiStore.config
    val miuiClient = MiuiMusicClient(
        configProvider = { miuiStore.config.value },
        onSessionUpdated = { updated -> miuiStore.save(updated) },
    )

    private val _miuiLibrarySongs = MutableStateFlow<List<Song>>(emptyList())
    val miuiLibrarySongs: StateFlow<List<Song>> = _miuiLibrarySongs.asStateFlow()
    private val _miuiLikedSongIds = MutableStateFlow<Set<Long>>(emptySet())

    suspend fun refreshMiuiLibrary(): List<Song> {
        val items = miuiClient.getLibrary()
        _miuiLibrarySongs.value = items
        _miuiLikedSongIds.value = items.mapTo(HashSet(items.size)) { it.id }
        return items
    }

    suspend fun loginMiui(
        identifier: String,
        password: String,
        musicBaseUrl: String = DEFAULT_MIUI_MUSIC_URL,
        authBaseUrl: String = DEFAULT_MIUI_AUTH_URL,
    ): MiuiConfig {
        val updated = miuiClient.login(
            identifier = identifier,
            password = password,
            musicBaseUrl = musicBaseUrl,
            authBaseUrl = authBaseUrl,
        )
        viewModelScope.launch { runCatching { refreshMiuiLibrary() } }
        return updated
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun logoutMiui() {
        val previous = miuiStore.signOut()
        _miuiLibrarySongs.value = emptyList()
        _miuiLikedSongIds.value = emptySet()
        val currentSong = _playerState.value.currentSong
        if (currentSong?.source == MediaSource.MIUI) {
            mediaController?.stop()
            mediaController?.clearMediaItems()
        }
        val app = getApplication<Application>()
        app.imageLoader.memoryCache?.clear()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { app.imageLoader.diskCache?.clear() }
            miuiClient.revokeRemoteSession(previous)
        }
    }

    private val preferences = application.getSharedPreferences("liked_songs", 0)
    private val _localLikedSongIds = MutableStateFlow(
        preferences.getStringSet("ids", emptySet()).orEmpty()
            .asSequence()
            .mapNotNull { it.toLongOrNull() }
            .toSet(),
    )
    val likedSongIds: StateFlow<Set<Long>> = combine(_localLikedSongIds, _miuiLikedSongIds) { local, miui ->
        if (miui.isEmpty()) local else local + miui
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = _localLikedSongIds.value,
    )

    init {
        viewModelScope.launch {
            miuiConfig
                .map { Triple(it.isSignedIn, it.musicBaseUrl, it.username) }
                .distinctUntilChanged()
                .collect { (signedIn, _, _) ->
                    if (signedIn) {
                        runCatching { refreshMiuiLibrary() }
                    } else {
                        _miuiLibrarySongs.value = emptyList()
                        _miuiLikedSongIds.value = emptySet()
                    }
                }
        }
    }

    fun toggleLikedSong(song: Song) {
        if (song.source == MediaSource.MIUI) {
            toggleMiuiLikedSong(song)
        } else {
            toggleLocalLikedSong(song.id)
        }
    }

    fun toggleLikedSong(id: Long) {
        val resolvedMiui = _playerState.value.currentSong?.takeIf { it.id == id && it.source == MediaSource.MIUI }
            ?: queueSongsById[id.toString()]?.takeIf { it.source == MediaSource.MIUI }
            ?: _miuiLibrarySongs.value.firstOrNull { it.id == id }
        if (resolvedMiui != null) {
            toggleMiuiLikedSong(resolvedMiui)
        } else {
            toggleLocalLikedSong(id)
        }
    }

    private fun toggleLocalLikedSong(id: Long) {
        val ids = _localLikedSongIds.value
        val updated = if (id in ids) ids - id else ids + id
        _localLikedSongIds.value = updated
        preferences.edit().putStringSet("ids", updated.mapTo(HashSet(updated.size), Long::toString)).apply()
    }

    private fun toggleMiuiLikedSong(song: Song) {
        val remoteId = song.remoteId?.takeIf { it.isNotBlank() } ?: return
        val targetLiked = song.id !in _miuiLikedSongIds.value
        if (targetLiked) {
            _miuiLikedSongIds.update { it + song.id }
            _miuiLibrarySongs.update { list -> listOf(song) + list.filterNot { it.id == song.id } }
        } else {
            _miuiLikedSongIds.update { it - song.id }
            _miuiLibrarySongs.update { list -> list.filterNot { it.id == song.id } }
        }

        viewModelScope.launch {
            try {
                miuiClient.setTrackLiked(remoteId, targetLiked)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (auth: MiuiAuthRequiredException) {
                logoutMiui()
                _errorMessage.value = auth.message ?: "Session expired. Please sign in again."
            } catch (e: Exception) {
                // Revert optimistic state if the server call failed.
                if (targetLiked) {
                    _miuiLikedSongIds.update { it - song.id }
                    _miuiLibrarySongs.update { list -> list.filterNot { it.id == song.id } }
                } else {
                    _miuiLikedSongIds.update { it + song.id }
                    _miuiLibrarySongs.update { list ->
                        if (list.any { it.id == song.id }) list else listOf(song) + list
                    }
                }
                _errorMessage.value = e.message ?: "Couldn't update YaNEGR Music likes"
            }
        }
    }

    fun setSongsLiked(ids: Collection<Long>, liked: Boolean) {
        if (ids.isEmpty()) return
        val current = _localLikedSongIds.value
        val updated = if (liked) current + ids else current - ids.toSet()
        if (updated == current) return
        _localLikedSongIds.value = updated
        preferences.edit().putStringSet("ids", updated.mapTo(HashSet(updated.size), Long::toString)).apply()
    }

    private val pinStore = CollectionPinStore(application)
    private val _collectionPins = MutableStateFlow(pinStore.load())
    val collectionPins = _collectionPins.asStateFlow()

    fun toggleCollectionPin(pin: CollectionPin) {
        val current = _collectionPins.value
        val updated = if (pin in current) current - pin else listOf(pin) + current
        pinStore.save(updated)
        _collectionPins.value = updated
    }

    private val playlistRepository = PlaylistRepository(application)
    val playlists = playlistRepository.playlists
    private val _playlistsLoading = MutableStateFlow(true)
    val playlistsLoading = _playlistsLoading.asStateFlow()
    private val _playlistError = MutableStateFlow<String?>(null)
    val playlistError = _playlistError.asStateFlow()

    init { reloadPlaylists() }

    fun reloadPlaylists() {
        viewModelScope.launch {
            _playlistsLoading.value = true
            try {
                playlistRepository.load()
                _playlistError.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _playlistError.value = "Couldn't load playlists. Try again."
            } finally {
                _playlistsLoading.value = false
            }
        }
    }

    suspend fun createPlaylist(name: String, songIds: List<Long> = emptyList()) =
        playlistRepository.create(name, songIds)

    suspend fun renamePlaylist(id: String, name: String) = playlistRepository.rename(id, name)
    suspend fun addPlaylistSongs(id: String, songIds: List<Long>) = playlistRepository.addSongs(id, songIds)
    suspend fun removePlaylistSong(id: String, songId: Long) = playlistRepository.removeSong(id, songId)
    suspend fun removePlaylistSongs(id: String, songIds: Set<Long>) = playlistRepository.removeSongs(id, songIds)
    suspend fun reorderPlaylistSongs(id: String, orderedSongIds: List<Long>) =
        playlistRepository.reorderSongs(id, orderedSongIds)
    suspend fun deletePlaylist(id: String) {
        playlistRepository.delete(id)
        val pin = CollectionPin(CollectionKind.Playlist, id)
        if (pin in _collectionPins.value) toggleCollectionPin(pin)
    }

    private val repository = MusicRepository(application.contentResolver)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _artists = MutableStateFlow<List<Artist>>(emptyList())
    val artists: StateFlow<List<Artist>> = _artists.asStateFlow()

    private val _playerState = MutableStateFlow(
        settingsStore.settings.value.let { initial ->
            PlayerState(
                sleepTimerFadeOut = initial.sleepTimerFadeOut,
                equalizerEnabled = initial.equalizerEnabled,
                equalizerPreampDb = initial.equalizerPreampDb,
                equalizerBandGains = initial.equalizerBandGains,
            )
        },
    )
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _permissionGranted = MutableStateFlow(false)
    val permissionGranted: StateFlow<Boolean> = _permissionGranted.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var retryAction: (() -> Unit)? = null
    private var libraryJob: Job? = null
    private var libraryLoaded = false
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private data class PlaybackRequest(val song: Song, val queue: List<Song>, val shuffle: Boolean?)
    private var pendingSong: PlaybackRequest? = null
    private var currentQueue: List<Song> = emptyList()
    private var queueWasEdited = false
    private var queueSongsById: Map<String, Song> = emptyMap()
    private var librarySongsById: Map<String, Song> = emptyMap()
    private var audioInfoJob: Job? = null
    private val audioInfoCache = LruCache<Long, AudioFileInfo>(128)
    private var midSideRequestId = 0L
    private var reverbRequestId = 0L
    private var bassBoostRequestId = 0L
    private var spatialRequestId = 0L
    private var equalizerRequestId = 0L
    private var audioInfoSongId: Long? = null
    private var pendingAudioEffects: PlaybackParameters? = null
    private var lastAudioEffectsUpdateMs = -AUDIO_EFFECTS_UPDATE_INTERVAL_MS
    private var pendingTransitionDirection: Int? = null
    private var lastMediaItemIndex: Int = androidx.media3.common.C.INDEX_UNSET

    private val applyPendingAudioEffects = Runnable {
        val parameters = pendingAudioEffects ?: return@Runnable
        pendingAudioEffects = null
        val controller = mediaController ?: return@Runnable
        if (controller.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH) &&
            controller.playbackParameters != parameters
        ) {
            lastAudioEffectsUpdateMs = SystemClock.elapsedRealtime()
            controller.playbackParameters = parameters
        }
    }

    private var sleepTimerDeadlineMs = 0L

    private val sleepTimerTicker = object : Runnable {
        override fun run() {
            val remaining = (sleepTimerDeadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            _playerState.update { it.copy(sleepTimerRemainingMs = remaining) }
            if (remaining > 0L) {
                handler.postDelayed(this, minOf(remaining, 1000L))
            } else {
                sleepTimerDeadlineMs = 0L
            }
        }
    }

    fun setSleepTimer(minutes: Int) {
        requestSleepTimer(
            action = MusicService.SET_SLEEP_TIMER,
            seconds = minutes.coerceIn(0, 120) * 60L,
            fadeOut = settingsStore.settings.value.sleepTimerFadeOut,
        )
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        settingsStore.setSleepTimerFadeOut(enabled)
        _playerState.update { it.copy(sleepTimerFadeOut = enabled) }
        requestSleepTimer(
            action = MusicService.SET_SLEEP_TIMER_FADE_OUT,
            fadeOut = enabled,
        )
    }

    private fun requestSleepTimer(
        action: String,
        seconds: Long = 0L,
        fadeOut: Boolean? = null,
    ) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val result = controller.sendCustomCommand(command, Bundle().apply {
            putLong(MusicService.TIMER_SECONDS, seconds)
            if (fadeOut != null) putBoolean(MusicService.TIMER_FADE_OUT, fadeOut)
        })
        result.addListener({
            if (mediaController !== controller) return@addListener
            try {
                val response = result.get()
                if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                    val deadline = response.extras.getLong(MusicService.TIMER_DEADLINE)
                    handler.removeCallbacks(sleepTimerTicker)
                    val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    sleepTimerDeadlineMs = if (remaining > 0L) deadline else 0L
                    val serviceFadeOut = if (remaining > 0L && response.extras.containsKey(MusicService.TIMER_FADE_OUT)) {
                        response.extras.getBoolean(MusicService.TIMER_FADE_OUT)
                    } else {
                        settingsStore.settings.value.sleepTimerFadeOut
                    }
                    _playerState.update {
                        it.copy(
                            sleepTimerRemainingMs = remaining,
                            sleepTimerFadeOut = serviceFadeOut,
                        )
                    }
                    if (remaining > 0L) {
                        handler.postDelayed(sleepTimerTicker, minOf(remaining, 1000L))
                    }
                }
            } catch (_: Exception) {
                // A disconnected service is handled by onDisconnected.
            }
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    private fun resolvedDurationMs(
        controller: MediaController,
        song: Song? = _playerState.value.currentSong,
    ): Long {
        val playerDuration = controller.duration
        return if (playerDuration > 0L) playerDuration else (song?.duration ?: 0L).coerceAtLeast(0L)
    }

    private val positionUpdater = object : Runnable {
        override fun run() {
            mediaController?.let { controller ->
                _playbackProgress.value = PlaybackProgress(
                    positionMs = controller.currentPosition.coerceAtLeast(0L),
                    sampleTimeMs = SystemClock.elapsedRealtime(),
                    durationMs = resolvedDurationMs(controller),
                )
            }
            handler.postDelayed(this, 250L)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val queueChanged = events.containsAny(
                Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            )
            updateCurrentSong(refreshQueue = queueChanged)
            if (queueChanged) savePlaybackState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                handler.removeCallbacks(positionUpdater)
                handler.post(positionUpdater)
            } else {
                handler.removeCallbacks(positionUpdater)
                savePlaybackState()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                val controller = mediaController ?: return
                _playbackProgress.value = PlaybackProgress(
                    positionMs = controller.currentPosition.coerceAtLeast(0L),
                    sampleTimeMs = SystemClock.elapsedRealtime(),
                    durationMs = resolvedDurationMs(controller),
                )
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playerState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            if (settingsStore.settings.value.rememberShuffle) {
                settingsStore.setSavedShuffleEnabled(shuffleModeEnabled)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _playerState.update { it.copy(repeatMode = repeatMode) }
        }

    }

    fun onPermissionGranted() {
        _permissionGranted.value = true
        if (!libraryLoaded) loadMusic()
        connectToService()
    }

    fun onPermissionDenied() {
        _permissionGranted.value = false
        _isLoading.value = false
    }

    private fun loadMusic() {
        if (libraryJob?.isActive == true) return
        libraryJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                coroutineScope {
                    val songsDeferred = async { repository.querySongs() }
                    val albumsDeferred = async { repository.queryAlbums() }
                    val artistsDeferred = async { repository.queryArtists() }

                    val songs = songsDeferred.await()
                    librarySongsById = songs.associateBy { it.id.toString() }
                    _songs.value = songs
                    libraryLoaded = true
                    _isLoading.value = false
                    updateCurrentSong()

                    _albums.value = albumsDeferred.await()
                    _artists.value = artistsDeferred.await()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                reportError("Unable to read the audio library. Check audio access and try again.", ::loadMusic)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun connectToService() {
        if (mediaController != null || controllerFuture != null) return
        val sessionToken = SessionToken(
            getApplication(),
            ComponentName(getApplication(), MusicService::class.java)
        )

        val future = MediaController.Builder(getApplication(), sessionToken)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (mediaController !== controller) return
                    controller.removeListener(playerListener)
                    mediaController = null
                    controllerFuture = null
                    handler.removeCallbacks(positionUpdater)
                    handler.removeCallbacks(sleepTimerTicker)
                    handler.removeCallbacks(applyPendingAudioEffects)
                    sleepTimerDeadlineMs = 0L
                    pendingAudioEffects = null
                    _playerState.update { it.copy(isPlaying = false, sleepTimerRemainingMs = 0L) }
                    reportError("Playback connection lost. Try again.", ::connectToService)
                }
            })
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    if (controllerFuture !== future) return@addListener
                    mediaController = future.get()
                    mediaController?.addListener(playerListener)
                    requestSleepTimer(MusicService.GET_SLEEP_TIMER)
                    requestMidSide(MusicService.GET_MID_SIDE)
                    requestReverb(MusicService.GET_REVERB)
                    requestDynamicBass(MusicService.GET_DYNAMIC_BASS)
                    requestSpatialSurround(MusicService.GET_SPATIAL_SURROUND)
                    requestEqualizer(MusicService.GET_EQUALIZER)
                    requestReplayGain(
                        MusicService.SET_REPLAY_GAIN,
                        settingsStore.settings.value.replayGainMode,
                    )
                    // Restore state if service was already playing, or restore last saved state on cold launch
                    mediaController?.let { controller ->
                        if (controller.mediaItemCount == 0 && pendingSong == null && !restoredSavedState) {
                            restoredSavedState = true
                            val saved = lastPlaybackStore.load()
                            if (saved != null && saved.songs.isNotEmpty()) {
                                currentQueue = saved.songs
                                queueWasEdited = false
                                queueSongsById = saved.songs.associateBy { it.id.toString() }
                                controller.setMediaItems(
                                    saved.songs.map { it.toMediaItem() },
                                    saved.currentIndex,
                                    saved.positionMs,
                                )
                                controller.prepare()
                            }
                            if (settingsStore.settings.value.rememberShuffle && settingsStore.getSavedShuffleEnabled()) {
                                controller.shuffleModeEnabled = true
                            }
                        } else {
                            restoredSavedState = true
                        }
                        updateCurrentSong()
                        _playerState.update {
                            it.copy(
                                isPlaying = controller.isPlaying,
                                shuffleEnabled = controller.shuffleModeEnabled,
                                repeatMode = controller.repeatMode,
                            )
                        }
                        if (controller.isPlaying) {
                            handler.removeCallbacks(positionUpdater)
                            handler.post(positionUpdater)
                        }
                    }
                    pendingSong?.let { request ->
                        pendingSong = null
                        playSong(request.song, request.queue, request.shuffle)
                    }
                } catch (error: Exception) {
                    controllerFuture = null
                    MediaController.releaseFuture(future)
                    mediaController?.removeListener(playerListener)
                    mediaController = null
                    reportError("Unable to connect. Try again.", ::connectToService)
                }
            },
            ContextCompat.getMainExecutor(getApplication())
        )
    }

    fun savePlaybackState() {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (count <= 0) return
        val currentIndex = controller.currentMediaItemIndex
        if (currentIndex !in 0 until count) return
        val songs = ArrayList<Song>(count)
        var resolvedIndex = 0
        for (i in 0 until count) {
            val resolved = resolveSong(controller.getMediaItemAt(i)) ?: continue
            if (i == currentIndex) resolvedIndex = songs.size
            songs.add(resolved)
        }
        if (songs.isEmpty()) return
        lastPlaybackStore.save(
            songs = songs,
            currentIndex = resolvedIndex,
            positionMs = controller.currentPosition.coerceAtLeast(0L),
        )
    }

    fun playSong(song: Song, queue: List<Song> = _songs.value) {
        playSong(song, queue, shuffle = null)
    }

    fun playCollection(queue: List<Song>, shuffle: Boolean) {
        if (queue.isEmpty()) return
        val startSong = if (shuffle && queue.size > 1) {
            val currentId = _playerState.value.currentSong?.id
            val candidates = if (currentId != null) {
                queue.filter { it.id != currentId }.ifEmpty { queue }
            } else {
                queue
            }
            candidates.random()
        } else {
            queue.first()
        }
        playSong(startSong, queue, shuffle)
    }

    fun hideMiniPlayer() {
        _playerState.update { it.copy(miniPlayerHidden = true) }
    }

    private fun playSong(song: Song, queue: List<Song>, shuffle: Boolean?) {
        val startIndex = queue.indexOfFirst { it.id == song.id }
        if (startIndex < 0) return
        val controller = mediaController
        if (controller == null) {
            pendingSong = PlaybackRequest(song, queue, shuffle)
            connectToService()
            return
        }
        val effectiveShuffle = shuffle ?: if (
            settingsStore.settings.value.rememberShuffle && settingsStore.getSavedShuffleEnabled()
        ) {
            true
        } else {
            null
        }
        if (effectiveShuffle != null) {
            controller.shuffleModeEnabled = effectiveShuffle
            if (settingsStore.settings.value.rememberShuffle) {
                settingsStore.setSavedShuffleEnabled(effectiveShuffle)
            }
        }
        val shuffleActive = effectiveShuffle ?: controller.shuffleModeEnabled
        _playerState.update { it.copy(miniPlayerHidden = false) }
        if (!queueWasEdited && queue == currentQueue && controller.mediaItemCount == queue.size &&
            controller.getMediaItemAt(startIndex).mediaId == song.id.toString()
        ) {
            controller.seekTo(startIndex, 0L)
            if (shuffleActive) requestReshuffle(controller)
            if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
            controller.play()
            return
        }
        val castStart = if (controller.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
            (startIndex - 5).coerceAtLeast(0)
        } else {
            0
        }
        val playbackQueue = if (controller.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
            queue.drop(castStart).take(CAST_QUEUE_LIMIT)
        } else {
            queue
        }
        currentQueue = playbackQueue
        queueWasEdited = false
        queueSongsById = queue.associateBy { it.id.toString() }

        val mediaItems = playbackQueue.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, startIndex - castStart, 0L)
        if (shuffleActive) {
            requestReshuffle(controller)
        }
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.playWhenReady && controller.playbackState != Player.STATE_ENDED) controller.pause() else controller.play()
    }

    fun setAudioEffects(speed: Float, pitch: Float) {
        val controller = mediaController ?: return
        if (!controller.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) return
        if (!speed.isFinite() || !pitch.isFinite()) return
        pendingAudioEffects = PlaybackParameters(speed.coerceIn(0.5f, 2f), pitch.coerceIn(0.5f, 2f))

        // During a drag, send the latest value without reconfiguring audio for every pointer event.
        handler.removeCallbacks(applyPendingAudioEffects)
        val elapsedMs = SystemClock.elapsedRealtime() - lastAudioEffectsUpdateMs
        if (elapsedMs >= AUDIO_EFFECTS_UPDATE_INTERVAL_MS) {
            applyPendingAudioEffects.run()
        } else {
            handler.postDelayed(applyPendingAudioEffects, AUDIO_EFFECTS_UPDATE_INTERVAL_MS - elapsedMs)
        }
    }

    fun setReverb(amount: Float) {
        if (amount.isFinite()) requestReverb(MusicService.SET_REVERB, amount.coerceIn(0f, 1f))
    }

    fun setDynamicBass(enabled: Boolean, maxGainDb: Float) {
        if (maxGainDb.isFinite()) {
            requestDynamicBass(
                MusicService.SET_DYNAMIC_BASS,
                enabled = enabled,
                maxGainDb = maxGainDb.coerceIn(3f, 15f),
            )
        }
    }

    private fun requestDynamicBass(
        action: String,
        enabled: Boolean = _playerState.value.bassBoostEnabled,
        maxGainDb: Float = _playerState.value.bassBoostMaxGain,
    ) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val requestId = ++bassBoostRequestId
        val result = controller.sendCustomCommand(
            command,
            Bundle().apply {
                putBoolean(MusicService.BASS_BOOST_ENABLED, enabled)
                putFloat(MusicService.BASS_BOOST_MAX_GAIN, maxGainDb)
            },
        )
        result.addListener(
            {
                if (mediaController !== controller || requestId != bassBoostRequestId) return@addListener
                try {
                    val response = result.get()
                    if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                        _playerState.update {
                            it.copy(
                                bassBoostEnabled = response.extras.getBoolean(MusicService.BASS_BOOST_ENABLED, false),
                                bassBoostMaxGain = response.extras.getFloat(MusicService.BASS_BOOST_MAX_GAIN, 5f),
                            )
                        }
                    }
                } catch (_: Exception) {
                    // The connection listener handles service disconnection.
                }
            },
            ContextCompat.getMainExecutor(getApplication()),
        )
    }

    fun setSpatialSurround(enabled: Boolean, level: Int, strength: Float) {
        if (strength.isFinite()) {
            requestSpatialSurround(
                MusicService.SET_SPATIAL_SURROUND,
                enabled = enabled,
                level = level.coerceIn(0, 3),
                strength = strength.coerceIn(0.20f, 1.00f),
            )
        }
    }

    private fun requestSpatialSurround(
        action: String,
        enabled: Boolean = _playerState.value.spatialEnabled,
        level: Int = _playerState.value.spatialLevel,
        strength: Float = _playerState.value.spatialStrength,
    ) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val requestId = ++spatialRequestId
        val result = controller.sendCustomCommand(
            command,
            Bundle().apply {
                putBoolean(MusicService.SPATIAL_ENABLED, enabled)
                putInt(MusicService.SPATIAL_LEVEL, level)
                putFloat(MusicService.SPATIAL_STRENGTH, strength)
            },
        )
        result.addListener(
            {
                if (mediaController !== controller || requestId != spatialRequestId) return@addListener
                try {
                    val response = result.get()
                    if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                        _playerState.update {
                            it.copy(
                                spatialEnabled = response.extras.getBoolean(MusicService.SPATIAL_ENABLED, false),
                                spatialLevel = response.extras.getInt(MusicService.SPATIAL_LEVEL, SpatialSurroundAudioProcessor.DEFAULT_LEVEL),
                                spatialStrength = response.extras.getFloat(MusicService.SPATIAL_STRENGTH, 1.00f),
                            )
                        }
                    }
                } catch (_: Exception) {
                    // The connection listener handles service disconnection.
                }
            },
            ContextCompat.getMainExecutor(getApplication()),
        )
    }

    fun setEqualizer(enabled: Boolean, preampDb: Float, bandGains: List<Float>) {
        val safePreamp = preampDb.takeIf { it.isFinite() }
            ?.coerceIn(EqualizerAudioProcessor.MIN_GAIN_DB, EqualizerAudioProcessor.MAX_GAIN_DB)
            ?: 0f
        val safeBands = List(EqualizerAudioProcessor.BAND_COUNT) { idx ->
            bandGains.getOrElse(idx) { 0f }
                .takeIf { it.isFinite() }
                ?.coerceIn(EqualizerAudioProcessor.MIN_GAIN_DB, EqualizerAudioProcessor.MAX_GAIN_DB)
                ?: 0f
        }
        settingsStore.setEqualizer(enabled, safePreamp, safeBands)
        _playerState.update {
            it.copy(
                equalizerEnabled = enabled,
                equalizerPreampDb = safePreamp,
                equalizerBandGains = safeBands,
            )
        }
        requestEqualizer(
            action = MusicService.SET_EQUALIZER,
            enabled = enabled,
            preampDb = safePreamp,
            bandGains = safeBands,
        )
    }

    private fun requestEqualizer(
        action: String,
        enabled: Boolean = _playerState.value.equalizerEnabled,
        preampDb: Float = _playerState.value.equalizerPreampDb,
        bandGains: List<Float> = _playerState.value.equalizerBandGains,
    ) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val requestId = ++equalizerRequestId
        val result = controller.sendCustomCommand(
            command,
            Bundle().apply {
                putBoolean(MusicService.EQ_ENABLED, enabled)
                putFloat(MusicService.EQ_PREAMP_DB, preampDb)
                putFloatArray(
                    MusicService.EQ_BAND_GAINS,
                    FloatArray(EqualizerAudioProcessor.BAND_COUNT) { idx -> bandGains.getOrElse(idx) { 0f } },
                )
            },
        )
        result.addListener(
            {
                if (mediaController !== controller || requestId != equalizerRequestId) return@addListener
                try {
                    val response = result.get()
                    if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                        val respEnabled = response.extras.getBoolean(MusicService.EQ_ENABLED, false)
                        val respPreamp = response.extras.getFloat(MusicService.EQ_PREAMP_DB, 0f)
                        val respBands = response.extras.getFloatArray(MusicService.EQ_BAND_GAINS)
                            ?.takeIf { it.size == EqualizerAudioProcessor.BAND_COUNT }
                            ?.toList()
                            ?: EqualizerAudioProcessor.FLAT_GAINS
                        _playerState.update {
                            it.copy(
                                equalizerEnabled = respEnabled,
                                equalizerPreampDb = respPreamp,
                                equalizerBandGains = respBands,
                            )
                        }
                    }
                } catch (_: Exception) {
                    // The connection listener handles service disconnection.
                }
            },
            ContextCompat.getMainExecutor(getApplication()),
        )
    }

    private fun requestReplayGain(action: String, mode: ReplayGainMode) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        controller.sendCustomCommand(
            command,
            Bundle().apply { putString(MusicService.REPLAY_GAIN_MODE, mode.name) },
        )
    }

    private fun requestReverb(action: String, amount: Float = 0f) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val requestId = ++reverbRequestId
        val result = controller.sendCustomCommand(command, Bundle().apply {
            putFloat(MusicService.REVERB_AMOUNT, amount)
        })
        result.addListener({
            if (mediaController !== controller || requestId != reverbRequestId) return@addListener
            try {
                val response = result.get()
                if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                    _playerState.update {
                        it.copy(reverbAmount = response.extras.getFloat(MusicService.REVERB_AMOUNT, 0f))
                    }
                }
            } catch (_: Exception) {
                // The connection listener handles service disconnection.
            }
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    fun setMidSide(mid: Float, side: Float) {
        requestMidSide(MusicService.SET_MID_SIDE, mid, side)
    }

    private fun requestMidSide(action: String, mid: Float = 1f, side: Float = 1f) {
        val controller = mediaController ?: return
        val command = SessionCommand(action, Bundle.EMPTY)
        if (!controller.isSessionCommandAvailable(command)) return
        val requestId = ++midSideRequestId
        val result = controller.sendCustomCommand(command, Bundle().apply {
            putFloat(MusicService.MID_GAIN, mid)
            putFloat(MusicService.SIDE_GAIN, side)
        })
        result.addListener({
            if (mediaController !== controller || requestId != midSideRequestId) return@addListener
            try {
                val response = result.get()
                if (response.resultCode == SessionResult.RESULT_SUCCESS) {
                    _playerState.update {
                        it.copy(
                            midGain = response.extras.getFloat(MusicService.MID_GAIN, 1f),
                            sideGain = response.extras.getFloat(MusicService.SIDE_GAIN, 1f),
                        )
                    }
                }
            } catch (_: Exception) {
                // The connection listener handles service disconnection.
            }
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    fun seekTo(position: Long) {
        val controller = mediaController ?: return
        val duration = resolvedDurationMs(controller)
        val target = position.coerceIn(0L, duration)
        controller.seekTo(target)
        _playbackProgress.value = PlaybackProgress(
            positionMs = target,
            sampleTimeMs = SystemClock.elapsedRealtime(),
            durationMs = duration,
        )
        savePlaybackState()
    }

    fun removeQueueSong(songId: Long) {
        val controller = mediaController ?: return
        val targetId = songId.toString()
        val index = (0 until controller.mediaItemCount)
            .firstOrNull { controller.getMediaItemAt(it).mediaId == targetId } ?: return
        if (index == controller.currentMediaItemIndex) return
        queueWasEdited = true
        controller.removeMediaItem(index)
        updateCurrentSong()
        savePlaybackState()
    }

    fun playNext(song: Song) {
        enqueueSong(song, playNext = true)
    }

    fun playNext(songs: List<Song>) {
        if (songs.isEmpty()) return
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playCollection(songs, shuffle = false)
            return
        }
        songs.asReversed().forEach { enqueueSong(it, playNext = true) }
    }

    fun addToQueue(song: Song) {
        enqueueSong(song, playNext = false)
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playCollection(songs, shuffle = false)
            return
        }
        songs.forEach { enqueueSong(it, playNext = false) }
    }

    private fun enqueueSong(song: Song, playNext: Boolean) {
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playSong(song, listOf(song), shuffle = false)
            return
        }
        val mediaId = song.id.toString()
        _playerState.update { it.copy(miniPlayerHidden = false) }
        if (controller.currentMediaItem?.mediaId == mediaId) {
            if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
            return
        }
        queueWasEdited = true
        queueSongsById = queueSongsById + (mediaId to song)

        val command = SessionCommand(MusicService.PLACE_IN_QUEUE, Bundle.EMPTY)
        if (controller.isSessionCommandAvailable(command)) {
            val future = controller.sendCustomCommand(
                command,
                Bundle().apply {
                    putString(MusicService.QUEUE_MEDIA_ID, mediaId)
                    putBoolean(MusicService.QUEUE_PLAY_NEXT, playNext)
                    putString(MusicService.QUEUE_URI, song.uri.toString())
                    putString(MusicService.QUEUE_TITLE, song.title)
                    putString(MusicService.QUEUE_ARTIST, song.artist)
                    putString(MusicService.QUEUE_ALBUM, song.album)
                    putString(MusicService.QUEUE_ARTWORK_URI, song.albumArtUri.toString())
                    putLong(MusicService.QUEUE_ALBUM_ID, song.albumId)
                    putLong(MusicService.QUEUE_DURATION, song.duration)
                    putString(MusicService.QUEUE_SOURCE, song.source.name)
                    song.remoteId?.let { putString(MusicService.QUEUE_REMOTE_ID, it) }
                    song.remoteAlbumId?.let { putString(MusicService.QUEUE_REMOTE_ALBUM_ID, it) }
                    song.audioFormat?.let { putString(MusicService.QUEUE_AUDIO_FORMAT, it) }
                    song.bitrateKbps?.let { putInt(MusicService.QUEUE_BITRATE_KBPS, it) }
                    song.sampleRateHz?.let { putInt(MusicService.QUEUE_SAMPLE_RATE_HZ, it) }
                    song.replayGainTrackDb?.let { putFloat(MusicService.QUEUE_RG_TRACK_DB, it) }
                    song.replayGainAlbumDb?.let { putFloat(MusicService.QUEUE_RG_ALBUM_DB, it) }
                    song.replayGainTrackPeak?.let { putFloat(MusicService.QUEUE_RG_TRACK_PEAK, it) }
                    song.replayGainAlbumPeak?.let { putFloat(MusicService.QUEUE_RG_ALBUM_PEAK, it) }
                },
            )
            future.addListener(
                {
                    if (mediaController === controller) {
                        updateCurrentSong(refreshQueue = true)
                        savePlaybackState()
                    }
                },
                ContextCompat.getMainExecutor(getApplication()),
            )
        } else {
            val existsInPlayer = (0 until controller.mediaItemCount).any {
                controller.getMediaItemAt(it).mediaId == mediaId
            }
            if (!existsInPlayer) {
                controller.addMediaItem(song.toMediaItem())
            }
            updateCurrentSong(refreshQueue = true)
            savePlaybackState()
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val cacheKey = if (source != MediaSource.LOCAL && !remoteId.isNullOrBlank()) {
            "${source.name.lowercase(java.util.Locale.ROOT)}:$remoteId"
        } else {
            null
        }
        val builder = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id.toString())
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(uri)
                    .build(),
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .setExtras(
                        Bundle().apply {
                            putString("uri", uri.toString())
                            putLong("album_id", albumId)
                            putLong("duration", duration)
                            putString("source", source.name)
                            remoteId?.let { putString("remote_id", it) }
                            remoteAlbumId?.let { putString("remote_album_id", it) }
                            audioFormat?.let { putString("audio_format", it) }
                            bitrateKbps?.let { putInt("bitrate_kbps", it) }
                            sampleRateHz?.let { putInt("sample_rate_hz", it) }
                            replayGainTrackDb?.let { putFloat("rg_track_db", it) }
                            replayGainAlbumDb?.let { putFloat("rg_album_db", it) }
                            replayGainTrackPeak?.let { putFloat("rg_track_peak", it) }
                            replayGainAlbumPeak?.let { putFloat("rg_album_peak", it) }
                        }
                    )
                    .build()
            )
        if (cacheKey != null) {
            builder.setCustomCacheKey(cacheKey)
        }
        return builder.build()
    }

    private fun MediaItem.toFallbackSong(): Song? {
        val songId = mediaId.toLongOrNull() ?: return null
        val meta = mediaMetadata
        val extras = meta.extras
        val uri = localConfiguration?.uri
            ?: requestMetadata.mediaUri
            ?: extras?.getString("uri")?.let(Uri::parse)
            ?: return null
        val sourceName = extras?.getString("source")
        val source = MediaSource.entries.firstOrNull { it.name == sourceName } ?: MediaSource.LOCAL
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
        return Song(
            id = songId,
            title = title,
            artist = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = meta.albumTitle?.toString().orEmpty().ifBlank { "Unknown Album" },
            albumId = extras?.getLong("album_id", 0L) ?: 0L,
            duration = extras?.getLong("duration", 0L) ?: 0L,
            uri = uri,
            artworkUri = meta.artworkUri,
            source = source,
            remoteId = extras?.getString("remote_id"),
            remoteAlbumId = extras?.getString("remote_album_id"),
            audioFormat = extras?.getString("audio_format"),
            bitrateKbps = extras?.takeIf { it.containsKey("bitrate_kbps") }?.getInt("bitrate_kbps"),
            sampleRateHz = extras?.takeIf { it.containsKey("sample_rate_hz") }?.getInt("sample_rate_hz"),
            replayGainTrackDb = extras?.takeIf { it.containsKey("rg_track_db") }?.getFloat("rg_track_db"),
            replayGainAlbumDb = extras?.takeIf { it.containsKey("rg_album_db") }?.getFloat("rg_album_db"),
            replayGainTrackPeak = extras?.takeIf { it.containsKey("rg_track_peak") }?.getFloat("rg_track_peak"),
            replayGainAlbumPeak = extras?.takeIf { it.containsKey("rg_album_peak") }?.getFloat("rg_album_peak"),
        )
    }

    private fun resolveSong(item: MediaItem?): Song? {
        if (item == null) return null
        val id = item.mediaId
        return queueSongsById[id] ?: librarySongsById[id] ?: item.toFallbackSong()
    }

    fun moveQueueSong(fromId: Long, toId: Long) {
        val controller = mediaController ?: return
        queueWasEdited = true
        val future = controller.sendCustomCommand(SessionCommand(MusicService.MOVE_QUEUE_ITEM, Bundle.EMPTY),
            Bundle().apply { putString("from", fromId.toString()); putString("to", toId.toString()) })
        future.addListener({
            if (mediaController === controller) updateCurrentSong()
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    fun selectQueueSong(songId: Long) {
        val controller = mediaController ?: return
        val targetId = songId.toString()
        val index = (0 until controller.mediaItemCount)
            .firstOrNull { controller.getMediaItemAt(it).mediaId == targetId } ?: return
        pendingTransitionDirection = if (index < controller.currentMediaItemIndex) -1 else 1
        controller.seekTo(index, 0L)
        controller.play()
        updateCurrentSong()
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            pendingTransitionDirection = 1
        }
        controller.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition >= 3_000L) {
            seekTo(0L)
        } else {
            if (controller.hasPreviousMediaItem()) {
                pendingTransitionDirection = -1
            }
            controller.seekToPrevious()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val nextEnabled = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = nextEnabled
        if (nextEnabled) {
            requestReshuffle(controller)
        }
    }

    private fun requestReshuffle(controller: MediaController) {
        val future = controller.sendCustomCommand(
            SessionCommand(MusicService.RESHUFFLE, Bundle.EMPTY),
            Bundle().apply { putBoolean(MusicService.RESHUFFLE_KEEP_CURRENT, true) },
        )
        future.addListener(
            {
                if (mediaController === controller) {
                    updateCurrentSong(refreshQueue = true)
                }
            },
            ContextCompat.getMainExecutor(getApplication()),
        )
    }

    fun setRepeatMode(mode: Int) {
        if (mode in Player.REPEAT_MODE_OFF..Player.REPEAT_MODE_ALL) {
            mediaController?.repeatMode = mode
        }
    }

    fun toggleRepeat() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    suspend fun getSongsForAlbum(albumId: Long): List<Song> = repository.getSongsForAlbum(albumId)

    suspend fun getSongsForArtist(artistName: String): List<Song> {
        val cached = _songs.value
        if (cached.isNotEmpty()) {
            return cached.filter { song ->
                song.artist.equals(artistName, ignoreCase = true) ||
                    com.fcs.startune.data.creditedArtists(song.artist).any { it.equals(artistName, ignoreCase = true) }
            }
        }
        return repository.getSongsForArtist(artistName)
    }

    private fun updateCurrentSong(refreshQueue: Boolean = true) {
        val controller = mediaController ?: return
        val song = resolveSong(controller.currentMediaItem)
        val previousSongId = _playerState.value.currentSong?.id
        val newIndex = controller.currentMediaItemIndex
        val itemCount = controller.mediaItemCount

        val transitionDirection: Int? = if (song != null && previousSongId != null && song.id != previousSongId) {
            val inferred = when {
                lastMediaItemIndex == androidx.media3.common.C.INDEX_UNSET -> 1
                lastMediaItemIndex == 0 && newIndex == itemCount - 1 && itemCount > 1 -> -1
                lastMediaItemIndex == itemCount - 1 && newIndex == 0 && itemCount > 1 -> 1
                newIndex < lastMediaItemIndex -> -1
                else -> 1
            }
            (pendingTransitionDirection ?: inferred).also { pendingTransitionDirection = null }
        } else {
            if (song == null || previousSongId == null) pendingTransitionDirection = null
            null
        }
        lastMediaItemIndex = newIndex

        if (audioInfoSongId != song?.id) {
            audioInfoSongId = song?.id
            audioInfoJob?.cancel()
            if (song == null) {
                _playerState.update { it.copy(audioInfo = null) }
            } else {
                val cachedInfo = if (song.source == MediaSource.LOCAL) audioInfoCache[song.id] else null
                if (cachedInfo != null) {
                    _playerState.update { it.copy(audioInfo = cachedInfo) }
                } else {
                    audioInfoJob = viewModelScope.launch {
                        val info = readAudioFileInfo(getApplication(), song)
                        if (song.source == MediaSource.LOCAL) {
                            audioInfoCache.put(song.id, info)
                        }
                        if (audioInfoSongId == song.id) _playerState.update { it.copy(audioInfo = info) }
                    }
                }
            }
        }
        val upcoming = if (refreshQueue) upcomingSongs(controller) else _playerState.value.upNext
        val parameters = controller.playbackParameters
        _playbackProgress.value = PlaybackProgress(
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            sampleTimeMs = SystemClock.elapsedRealtime(),
            durationMs = resolvedDurationMs(controller, song),
        )
        _playerState.update {
            it.copy(
                upNext = upcoming,
                playbackSpeed = parameters.speed,
                playbackPitch = parameters.pitch,
                currentSong = song,
                trackTransitionDirection = transitionDirection ?: it.trackTransitionDirection,
                trackTransitionId = if (transitionDirection != null) it.trackTransitionId + 1 else it.trackTransitionId,
            )
        }
    }

    private fun upcomingSongs(controller: MediaController): List<Song> {
        val timeline = controller.currentTimeline
        val upcoming = mutableListOf<Song>()
        var index = controller.currentMediaItemIndex
        val visited = mutableSetOf(index)
        while (!timeline.isEmpty && index in 0 until timeline.windowCount) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, controller.shuffleModeEnabled)
            if (index == androidx.media3.common.C.INDEX_UNSET || !visited.add(index)) break
            resolveSong(controller.getMediaItemAt(index))?.let(upcoming::add)
        }
        return upcoming
    }

    override fun onCleared() {
        savePlaybackState()
        handler.removeCallbacks(sleepTimerTicker)
        handler.removeCallbacks(positionUpdater)
        handler.removeCallbacks(applyPendingAudioEffects)
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    fun refreshLibrary() {
        if (_permissionGranted.value) {
            loadMusic()
        }
    }

    private fun reportError(message: String, retry: () -> Unit) {
        retryAction = retry
        _errorMessage.value = message
    }

    fun dismissError() {
        retryAction = null
        _errorMessage.value = null
    }

    fun retry() {
        val action = retryAction
        dismissError()
        if (_permissionGranted.value) action?.invoke()
    }
}
