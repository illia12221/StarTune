package com.fcs.startune.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import com.fcs.startune.R
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.MdtaMetadataEntry
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.kokos.player.MainActivity
import com.fcs.startune.data.AppSettingsStore
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.NetworkSessionRegistry
import com.fcs.startune.data.ReplayGainMode
import java.util.Locale

@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {

    companion object {
        const val SET_SLEEP_TIMER = "com.fcs.startune.SET_SLEEP_TIMER"
        const val SET_SLEEP_TIMER_FADE_OUT = "com.fcs.startune.SET_SLEEP_TIMER_FADE_OUT"
        const val GET_SLEEP_TIMER = "com.fcs.startune.GET_SLEEP_TIMER"
        const val TIMER_SECONDS = "seconds"
        const val TIMER_DEADLINE = "deadline"
        const val TIMER_FADE_OUT = "fade_out"
        const val SLEEP_FADE_DURATION_MS = 10_000L
        private const val SLEEP_FADE_STEP_MS = 50L
        private const val SLEEP_VOLUME_RESTORE_DELAY_MS = 350L
        const val SHUFFLE = "com.fcs.startune.SHUFFLE"
        const val RESHUFFLE = "com.fcs.startune.RESHUFFLE"
        const val RESHUFFLE_KEEP_CURRENT = "keep_current"
        const val REPEAT = "com.fcs.startune.REPEAT"
        const val SET_REVERB = "com.fcs.startune.SET_REVERB"
        const val GET_REVERB = "com.fcs.startune.GET_REVERB"
        const val REVERB_AMOUNT = "reverb_amount"
        const val SET_MID_SIDE = "com.fcs.startune.SET_MID_SIDE"
        const val GET_MID_SIDE = "com.fcs.startune.GET_MID_SIDE"
        const val MID_GAIN = "mid_gain"
        const val SIDE_GAIN = "side_gain"
        const val SET_DYNAMIC_BASS = "com.fcs.startune.SET_DYNAMIC_BASS"
        const val GET_DYNAMIC_BASS = "com.fcs.startune.GET_DYNAMIC_BASS"
        const val BASS_BOOST_ENABLED = "bass_boost_enabled"
        const val BASS_BOOST_MAX_GAIN = "bass_boost_max_gain"
        const val SET_SPATIAL_SURROUND = "com.fcs.startune.SET_SPATIAL_SURROUND"
        const val GET_SPATIAL_SURROUND = "com.fcs.startune.GET_SPATIAL_SURROUND"
        const val SPATIAL_ENABLED = "spatial_enabled"
        const val SPATIAL_LEVEL = "spatial_level"
        const val SPATIAL_STRENGTH = "spatial_strength"
        const val SET_EQUALIZER = "com.fcs.startune.SET_EQUALIZER"
        const val GET_EQUALIZER = "com.fcs.startune.GET_EQUALIZER"
        const val EQ_ENABLED = "eq_enabled"
        const val EQ_PREAMP_DB = "eq_preamp_db"
        const val EQ_BAND_GAINS = "eq_band_gains"
        const val SET_REPLAY_GAIN = "com.fcs.startune.SET_REPLAY_GAIN"
        const val GET_REPLAY_GAIN = "com.fcs.startune.GET_REPLAY_GAIN"
        const val REPLAY_GAIN_MODE = "replay_gain_mode"
        const val MOVE_QUEUE_ITEM = "com.fcs.startune.MOVE_QUEUE_ITEM"
        const val PLACE_IN_QUEUE = "com.fcs.startune.PLACE_IN_QUEUE"
        const val QUEUE_MEDIA_ID = "media_id"
        const val QUEUE_PLAY_NEXT = "play_next"
        const val QUEUE_URI = "uri"
        const val QUEUE_TITLE = "title"
        const val QUEUE_ARTIST = "artist"
        const val QUEUE_ALBUM = "album"
        const val QUEUE_ARTWORK_URI = "artwork_uri"
        const val QUEUE_ALBUM_ID = "album_id"
        const val QUEUE_DURATION = "duration"
        const val QUEUE_SOURCE = "source"
        const val QUEUE_REMOTE_ID = "remote_id"
        const val QUEUE_REMOTE_ALBUM_ID = "remote_album_id"
        const val QUEUE_AUDIO_FORMAT = "audio_format"
        const val QUEUE_BITRATE_KBPS = "bitrate_kbps"
        const val QUEUE_SAMPLE_RATE_HZ = "sample_rate_hz"
        const val QUEUE_RG_TRACK_DB = "rg_track_db"
        const val QUEUE_RG_ALBUM_DB = "rg_album_db"
        const val QUEUE_RG_TRACK_PEAK = "rg_track_peak"
        const val QUEUE_RG_ALBUM_PEAK = "rg_album_peak"
    }

    private val replayGainProcessor = ReplayGainAudioProcessor()
    private var replayGainMode = ReplayGainMode.Off
    private var currentTrackRg: ReplayGainTags? = null
    private var currentTrackRgEligible = false

    private val equalizerProcessor = EqualizerAudioProcessor()
    private var eqEnabled = false
    private var eqPreampDb = 0f
    private var eqBandGains = FloatArray(EqualizerAudioProcessor.BAND_COUNT)

    private val dynamicBassProcessor = DynamicBassBoostAudioProcessor()
    private var bassBoostEnabled = false
    private var bassBoostMaxGain = DynamicBassBoostAudioProcessor.DEFAULT_MAX_GAIN_DB
    private val spatialSurroundProcessor by lazy { SpatialSurroundAudioProcessor(applicationContext.assets) }
    private var spatialEnabled = false
    private var spatialLevel = SpatialSurroundAudioProcessor.DEFAULT_LEVEL
    private var spatialStrength = SpatialSurroundAudioProcessor.DEFAULT_MIX
    private val reverbProcessor = ReverbAudioProcessor()
    private var reverbAmount = 0f
    private val midSideProcessor = MidSideAudioProcessor()
    private var midGain = 1f
    private var sideGain = 1f
    private lateinit var localPlayer: ExoPlayer
    private var castPlayback: CastPlayback? = null
    private var mediaSession: MediaSession? = null
    private val timerHandler = Handler(Looper.getMainLooper())
    private var sleepDeadline = 0L
    private var sleepFadeOutEnabled = true
    private var sleepFadeBaseVolume = 1f
    private var isSleepFading = false

    private val restoreSleepVolumeTask = Runnable {
        if (isSleepFading && sleepDeadline == 0L) {
            localPlayer.volume = sleepFadeBaseVolume
            isSleepFading = false
        }
    }

    private fun restoreSleepFadeVolume() {
        timerHandler.removeCallbacks(restoreSleepVolumeTask)
        if (isSleepFading) {
            localPlayer.volume = sleepFadeBaseVolume
            isSleepFading = false
        }
    }

    private val sleepTimer = object : Runnable {
        override fun run() {
            val remaining = sleepDeadline - SystemClock.elapsedRealtime()
            if (remaining <= 0L) {
                sleepDeadline = 0L
                if (sleepFadeOutEnabled && isSleepFading) {
                    localPlayer.volume = 0f
                }
                mediaSession?.player?.pause()
                if (isSleepFading) {
                    timerHandler.removeCallbacks(restoreSleepVolumeTask)
                    timerHandler.postDelayed(restoreSleepVolumeTask, SLEEP_VOLUME_RESTORE_DELAY_MS)
                }
                return
            }

            if (sleepFadeOutEnabled && remaining <= SLEEP_FADE_DURATION_MS) {
                if (!isSleepFading) {
                    sleepFadeBaseVolume = localPlayer.volume.coerceIn(0f, 1f)
                    isSleepFading = true
                }
                val linear = (remaining.toFloat() / SLEEP_FADE_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                localPlayer.volume = sleepFadeBaseVolume * (linear * linear)
                timerHandler.postDelayed(this, minOf(remaining, SLEEP_FADE_STEP_MS))
            } else {
                restoreSleepFadeVolume()
                val nextDelay = if (sleepFadeOutEnabled) {
                    minOf(remaining - SLEEP_FADE_DURATION_MS, 1000L).coerceAtLeast(16L)
                } else {
                    minOf(remaining, 1000L)
                }
                timerHandler.postDelayed(this, nextDelay)
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            val defaults = result.build()
            val ownController = controller.uid == applicationInfo.uid && controller.packageName == packageName
            val commands = defaults.availableSessionCommands.buildUpon()
            if (ownController || controller.isTrusted) {
                commands.add(SessionCommand(SHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(REPEAT, Bundle.EMPTY))
            }
            val playerCommands = defaults.availablePlayerCommands.buildUpon()
            if (ownController) {
                commands.add(SessionCommand(SET_SLEEP_TIMER, Bundle.EMPTY))
                    .add(SessionCommand(SET_SLEEP_TIMER_FADE_OUT, Bundle.EMPTY))
                    .add(SessionCommand(GET_SLEEP_TIMER, Bundle.EMPTY))
                    .add(SessionCommand(MOVE_QUEUE_ITEM, Bundle.EMPTY))
                    .add(SessionCommand(PLACE_IN_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(RESHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(SET_MID_SIDE, Bundle.EMPTY))
                    .add(SessionCommand(GET_MID_SIDE, Bundle.EMPTY))
                    .add(SessionCommand(SET_REVERB, Bundle.EMPTY))
                    .add(SessionCommand(GET_REVERB, Bundle.EMPTY))
                    .add(SessionCommand(SET_DYNAMIC_BASS, Bundle.EMPTY))
                    .add(SessionCommand(GET_DYNAMIC_BASS, Bundle.EMPTY))
                    .add(SessionCommand(SET_SPATIAL_SURROUND, Bundle.EMPTY))
                    .add(SessionCommand(GET_SPATIAL_SURROUND, Bundle.EMPTY))
                    .add(SessionCommand(SET_EQUALIZER, Bundle.EMPTY))
                    .add(SessionCommand(GET_EQUALIZER, Bundle.EMPTY))
                    .add(SessionCommand(SET_REPLAY_GAIN, Bundle.EMPTY))
                    .add(SessionCommand(GET_REPLAY_GAIN, Bundle.EMPTY))
                playerCommands.addAll(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
            } else {
                playerCommands.remove(Player.COMMAND_SET_MEDIA_ITEM)
                    .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
            }
            return Futures.immediateFuture(
                result.setAvailableSessionCommands(commands.build())
                    .setAvailablePlayerCommands(playerCommands.build())
                    .build(),
            )
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.mapTo(ArrayList(mediaItems.size)) { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    val uri = item.requestMetadata.mediaUri
                        ?: item.mediaMetadata.extras?.getString("uri")?.let(Uri::parse)
                    if (uri != null) item.buildUpon().setUri(uri).build() else item
                }
            }
            return Futures.immediateFuture(resolved)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                SHUFFLE -> {
                    val enable = !session.player.shuffleModeEnabled
                    session.player.shuffleModeEnabled = enable
                    if (enable) reshuffleLocalPlayer(session.player, keepCurrentFirst = true)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                REPEAT -> {
                    session.player.repeatMode = if (session.player.repeatMode == Player.REPEAT_MODE_ONE)
                        Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            if (controller.uid != applicationInfo.uid || controller.packageName != packageName) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
            }
            when (customCommand.customAction) {
                SET_REVERB, GET_REVERB -> {
                    if (customCommand.customAction == SET_REVERB) {
                        val amount = args.getFloat(REVERB_AMOUNT, Float.NaN)
                        if (!amount.isFinite() || amount !in 0f..1f) {
                            return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        }
                        reverbAmount = amount
                        reverbProcessor.setAmount(amount)
                    }
                    return Futures.immediateFuture(SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply { putFloat(REVERB_AMOUNT, reverbAmount) },
                    ))
                }
                SET_DYNAMIC_BASS, GET_DYNAMIC_BASS -> {
                    if (customCommand.customAction == SET_DYNAMIC_BASS) {
                        val enabled = args.getBoolean(BASS_BOOST_ENABLED, bassBoostEnabled)
                        val maxGain = args.getFloat(BASS_BOOST_MAX_GAIN, Float.NaN)
                        if (!maxGain.isFinite() ||
                            maxGain !in DynamicBassBoostAudioProcessor.MIN_GAIN_DB..DynamicBassBoostAudioProcessor.MAX_GAIN_DB
                        ) {
                            return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        }
                        bassBoostEnabled = enabled
                        bassBoostMaxGain = maxGain
                        dynamicBassProcessor.setParams(enabled, maxGain)
                    }
                    return Futures.immediateFuture(
                        SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            Bundle().apply {
                                putBoolean(BASS_BOOST_ENABLED, bassBoostEnabled)
                                putFloat(BASS_BOOST_MAX_GAIN, bassBoostMaxGain)
                            },
                        ),
                    )
                }
                SET_SPATIAL_SURROUND, GET_SPATIAL_SURROUND -> {
                    if (customCommand.customAction == SET_SPATIAL_SURROUND) {
                        val enabled = args.getBoolean(SPATIAL_ENABLED, spatialEnabled)
                        val level = args.getInt(SPATIAL_LEVEL, spatialLevel)
                        val strength = args.getFloat(SPATIAL_STRENGTH, Float.NaN)
                        if (level !in SpatialSurroundAudioProcessor.MIN_LEVEL..SpatialSurroundAudioProcessor.MAX_LEVEL ||
                            !strength.isFinite() ||
                            strength !in SpatialSurroundAudioProcessor.MIN_MIX..SpatialSurroundAudioProcessor.MAX_MIX
                        ) {
                            return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        }
                        spatialEnabled = enabled
                        spatialLevel = level
                        spatialStrength = strength
                        spatialSurroundProcessor.setParams(enabled, level, strength)
                    }
                    return Futures.immediateFuture(
                        SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            Bundle().apply {
                                putBoolean(SPATIAL_ENABLED, spatialEnabled)
                                putInt(SPATIAL_LEVEL, spatialLevel)
                                putFloat(SPATIAL_STRENGTH, spatialStrength)
                            },
                        ),
                    )
                }
                SET_EQUALIZER, GET_EQUALIZER -> {
                    if (customCommand.customAction == SET_EQUALIZER) {
                        val enabled = args.getBoolean(EQ_ENABLED, eqEnabled)
                        val preamp = args.getFloat(EQ_PREAMP_DB, eqPreampDb)
                        val gains = args.getFloatArray(EQ_BAND_GAINS)
                        if (!preamp.isFinite() ||
                            preamp !in EqualizerAudioProcessor.MIN_GAIN_DB..EqualizerAudioProcessor.MAX_GAIN_DB ||
                            (gains != null && gains.size != EqualizerAudioProcessor.BAND_COUNT)
                        ) {
                            return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        }
                        eqEnabled = enabled
                        eqPreampDb = preamp
                        if (gains != null) {
                            eqBandGains = FloatArray(EqualizerAudioProcessor.BAND_COUNT) { idx ->
                                val g = gains[idx]
                                if (g.isFinite()) {
                                    g.coerceIn(
                                        EqualizerAudioProcessor.MIN_GAIN_DB,
                                        EqualizerAudioProcessor.MAX_GAIN_DB,
                                    )
                                } else {
                                    0f
                                }
                            }
                        }
                        equalizerProcessor.setParams(eqEnabled, eqPreampDb, eqBandGains)
                    }
                    return Futures.immediateFuture(
                        SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            Bundle().apply {
                                putBoolean(EQ_ENABLED, eqEnabled)
                                putFloat(EQ_PREAMP_DB, eqPreampDb)
                                putFloatArray(EQ_BAND_GAINS, eqBandGains.copyOf())
                            },
                        ),
                    )
                }
                SET_REPLAY_GAIN, GET_REPLAY_GAIN -> {
                    if (customCommand.customAction == SET_REPLAY_GAIN) {
                        val modeName = args.getString(REPLAY_GAIN_MODE)
                        val parsed = ReplayGainMode.entries.firstOrNull { it.name == modeName }
                            ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        replayGainMode = parsed
                        applyCurrentReplayGain()
                    }
                    return Futures.immediateFuture(
                        SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            Bundle().apply {
                                putString(REPLAY_GAIN_MODE, replayGainMode.name)
                            },
                        ),
                    )
                }
                SET_MID_SIDE, GET_MID_SIDE -> {
                    if (customCommand.customAction == SET_MID_SIDE) {
                        val mid = args.getFloat(MID_GAIN, Float.NaN)
                        val side = args.getFloat(SIDE_GAIN, Float.NaN)
                        if (!mid.isFinite() || !side.isFinite() || mid !in 0f..1f || side !in 0f..1f) {
                            return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                        }
                        midGain = mid
                        sideGain = side
                        midSideProcessor.setGains(mid, side)
                    }
                    return Futures.immediateFuture(SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putFloat(MID_GAIN, midGain)
                            putFloat(SIDE_GAIN, sideGain)
                        },
                    ))
                }
                SET_SLEEP_TIMER -> {
                    val seconds = args.getLong(TIMER_SECONDS)
                    if (seconds !in 0L..7200L) {
                        return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                    }
                    if (args.containsKey(TIMER_FADE_OUT)) {
                        sleepFadeOutEnabled = args.getBoolean(TIMER_FADE_OUT)
                    }
                    timerHandler.removeCallbacks(sleepTimer)
                    restoreSleepFadeVolume()
                    sleepDeadline = if (seconds == 0L) 0L else SystemClock.elapsedRealtime() + seconds * 1000L
                    if (sleepDeadline > 0L) timerHandler.post(sleepTimer)
                }
                SET_SLEEP_TIMER_FADE_OUT -> {
                    sleepFadeOutEnabled = args.getBoolean(TIMER_FADE_OUT, sleepFadeOutEnabled)
                    if (!sleepFadeOutEnabled) {
                        restoreSleepFadeVolume()
                    }
                    if (sleepDeadline > 0L) {
                        timerHandler.removeCallbacks(sleepTimer)
                        timerHandler.post(sleepTimer)
                    }
                }
                MOVE_QUEUE_ITEM -> {
                    moveQueueItem(session.player, args.getString("from"), args.getString("to"))
                }
                PLACE_IN_QUEUE -> {
                    placeQueueItem(player = session.player, args = args)
                }
                RESHUFFLE -> {
                    val keepCurrent = args.getBoolean(RESHUFFLE_KEEP_CURRENT, true)
                    reshuffleLocalPlayer(session.player, keepCurrentFirst = keepCurrent)
                }
                GET_SLEEP_TIMER -> Unit
                else -> return super.onCustomCommand(session, controller, customCommand, args)
            }
            return Futures.immediateFuture(SessionResult(
                SessionResult.RESULT_SUCCESS,
                Bundle().apply {
                    putLong(TIMER_DEADLINE, sleepDeadline)
                    putBoolean(TIMER_FADE_OUT, sleepFadeOutEnabled)
                },
            ))
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        // Restore persisted DSP & cache settings before building the audio pipeline
        val initialSettings = AppSettingsStore(this).settings.value
        replayGainMode = initialSettings.replayGainMode
        eqEnabled = initialSettings.equalizerEnabled
        eqPreampDb = initialSettings.equalizerPreampDb
        eqBandGains = FloatArray(EqualizerAudioProcessor.BAND_COUNT) { idx ->
            initialSettings.equalizerBandGains.getOrElse(idx) { 0f }
        }
        equalizerProcessor.setParams(eqEnabled, eqPreampDb, eqBandGains)
        ServerTrackCache.initLimitFromSettings(initialSettings.serverTrackCacheMaxMb)

        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink {
                val sink = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioOutputPlaybackParameters(false)
                    .setAudioProcessors(
                        arrayOf(
                            replayGainProcessor,
                            equalizerProcessor,
                            dynamicBassProcessor,
                            spatialSurroundProcessor,
                            midSideProcessor,
                            reverbProcessor,
                        ),
                    )
                    .build()
                // Decode compressed sources to PCM so the matrix is also applied over HDMI/Bluetooth.
                return object : ForwardingAudioSink(sink) {
                    override fun supportsFormat(format: Format): Boolean =
                        getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

                    override fun getFormatSupport(format: Format): Int =
                        if (format.sampleMimeType == MimeTypes.AUDIO_RAW) {
                            super.getFormatSupport(format)
                        } else {
                            AudioSink.SINK_FORMAT_UNSUPPORTED
                        }

                    override fun getFormatOffloadSupport(format: Format): AudioOffloadSupport =
                        AudioOffloadSupport.DEFAULT_UNSUPPORTED
                }
            }
        }
        val httpDataSourceFactory = OkHttpDataSource.Factory(NetworkSessionRegistry.sharedHttpClient)
            .setUserAgent("StarTune/1.1")
        val miuiRangeResolver = ResolvingDataSource.Resolver { dataSpec ->
            val needsInitialRange = NetworkSessionRegistry.isMiuiOrigin(dataSpec.uri) &&
                dataSpec.position == 0L &&
                dataSpec.length == C.LENGTH_UNSET.toLong() &&
                dataSpec.uri.path?.endsWith("/stream") == true
            if (needsInitialRange) {
                dataSpec.withAdditionalHeaders(mapOf("Range" to "bytes=0-"))
            } else {
                dataSpec
            }
        }
        val resolvingHttpFactory = ResolvingDataSource.Factory(httpDataSourceFactory, miuiRangeResolver)
        val directDataSourceFactory = ResolvingDataSource.Factory(
            DefaultDataSource.Factory(this, httpDataSourceFactory),
            miuiRangeResolver,
        )
        val mediaDataSourceFactory = ServerTrackCache.buildRoutingDataSourceFactory(
            context = this,
            directDataSourceFactory = directDataSourceFactory,
            upstreamHttpFactory = resolvingHttpFactory,
        )
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                50_000,
                200,
                750,
            )
            .build()
        localPlayer = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(mediaDataSourceFactory))
            .setLoadControl(loadControl)
            .setMaxSeekToPreviousPositionMs(3_000L)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        localPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                onLocalMediaItemChanged(mediaItem)
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (!currentTrackRgEligible) return
                var extracted: ReplayGainTags? = null
                for (group in tracks.groups) {
                    if (group.type != C.TRACK_TYPE_AUDIO) continue
                    for (i in 0 until group.length) {
                        val meta = group.getTrackFormat(i).metadata ?: continue
                        val parsed = parseReplayGainFromMetadata(meta)
                        if (parsed != null) {
                            extracted = extracted?.mergeWith(parsed) ?: parsed
                        }
                    }
                }
                if (extracted != null) {
                    currentTrackRg = currentTrackRg?.mergeWith(extracted) ?: extracted
                    applyCurrentReplayGain()
                }
            }

            override fun onMetadata(metadata: Metadata) {
                if (!currentTrackRgEligible) return
                val parsed = parseReplayGainFromMetadata(metadata) ?: return
                currentTrackRg = currentTrackRg?.mergeWith(parsed) ?: parsed
                applyCurrentReplayGain()
            }
        })

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        setListener(
            object : Listener {
                override fun onForegroundServiceStartNotAllowedException() {
                    // Android 12–16 / OEM background restrictions denied foreground promotion;
                    // avoid crashing the process and pause any pending playback safely.
                    runCatching { mediaSession?.player?.pause() }
                }
            },
        )

        val player: Player = try {
            val cast = CastPlayback(this)
            castPlayback = cast
            cast.wrap(localPlayer)
        } catch (_: Throwable) {
            castPlayback?.close()
            castPlayback = null
            localPlayer
        }
        player.addListener(object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { updateNotificationButtons() }
            override fun onRepeatModeChanged(repeatMode: Int) { updateNotificationButtons() }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady && isSleepFading && sleepDeadline == 0L) {
                    restoreSleepFadeVolume()
                }
            }
        })
        val bitmapLoader = CacheBitmapLoader(
            DataSourceBitmapLoader.Builder(this)
                .setDataSourceFactory(directDataSourceFactory)
                .build()
        )
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .build()
                .apply { setSmallIcon(R.drawable.ic_kokos_notify) },
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .setBitmapLoader(bitmapLoader)
            .build()
        updateNotificationButtons()
    }

    @OptIn(UnstableApi::class)
    private fun moveQueueItem(player: Player, fromId: String?, toId: String?) {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return
        val upcoming = mutableListOf<Int>()
        var index = player.currentMediaItemIndex
        while (true) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) break
            upcoming.add(index)
        }
        val from = upcoming.firstOrNull { player.getMediaItemAt(it).mediaId == fromId } ?: return
        val to = upcoming.firstOrNull { player.getMediaItemAt(it).mediaId == toId } ?: return
        if (player.shuffleModeEnabled && player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
            val order = mutableListOf<Int>()
            index = timeline.getFirstWindowIndex(true)
            while (index != C.INDEX_UNSET) {
                order.add(index)
                index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
            }
            val target = order.indexOf(to)
            order.remove(from)
            order.add(target, from)
            localPlayer.setShuffleOrder(DefaultShuffleOrder(order.toIntArray(), System.nanoTime()))
        } else {
            player.moveMediaItem(from, to)
        }
    }

    @OptIn(UnstableApi::class)
    private fun reshuffleLocalPlayer(player: Player, keepCurrentFirst: Boolean) {
        if (player.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_LOCAL) return
        val count = localPlayer.mediaItemCount
        if (count <= 1) return
        val currentIndex = localPlayer.currentMediaItemIndex.takeIf { it in 0 until count } ?: 0
        val indices = (0 until count).toMutableList()
        if (keepCurrentFirst) {
            indices.remove(currentIndex)
            indices.shuffle()
            indices.add(0, currentIndex)
        } else {
            indices.shuffle()
        }
        localPlayer.setShuffleOrder(DefaultShuffleOrder(indices.toIntArray(), System.nanoTime()))
    }

    @OptIn(UnstableApi::class)
    private fun placeQueueItem(player: Player, args: Bundle) {
        val mediaId = args.getString(QUEUE_MEDIA_ID)
        val playNext = args.getBoolean(QUEUE_PLAY_NEXT, false)
        if (mediaId.isNullOrEmpty()) return
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex in 0 until player.mediaItemCount &&
            player.getMediaItemAt(currentIndex).mediaId == mediaId
        ) {
            return
        }

        var itemIndex = (0 until player.mediaItemCount).firstOrNull { index ->
            index != currentIndex && player.getMediaItemAt(index).mediaId == mediaId
        }

        if (itemIndex == null) {
            val uriStr = args.getString(QUEUE_URI) ?: return
            val uri = Uri.parse(uriStr)
            val extras = Bundle().apply {
                putString("uri", uriStr)
                putLong("album_id", args.getLong(QUEUE_ALBUM_ID, 0L))
                putLong("duration", args.getLong(QUEUE_DURATION, 0L))
                args.getString(QUEUE_SOURCE)?.let { putString("source", it) }
                args.getString(QUEUE_REMOTE_ID)?.let { putString("remote_id", it) }
                args.getString(QUEUE_REMOTE_ALBUM_ID)?.let { putString("remote_album_id", it) }
                args.getString(QUEUE_AUDIO_FORMAT)?.let { putString("audio_format", it) }
                if (args.containsKey(QUEUE_BITRATE_KBPS)) {
                    putInt("bitrate_kbps", args.getInt(QUEUE_BITRATE_KBPS))
                }
                if (args.containsKey(QUEUE_SAMPLE_RATE_HZ)) {
                    putInt("sample_rate_hz", args.getInt(QUEUE_SAMPLE_RATE_HZ))
                }
                if (args.containsKey(QUEUE_RG_TRACK_DB)) {
                    putFloat("rg_track_db", args.getFloat(QUEUE_RG_TRACK_DB))
                }
                if (args.containsKey(QUEUE_RG_ALBUM_DB)) {
                    putFloat("rg_album_db", args.getFloat(QUEUE_RG_ALBUM_DB))
                }
                if (args.containsKey(QUEUE_RG_TRACK_PEAK)) {
                    putFloat("rg_track_peak", args.getFloat(QUEUE_RG_TRACK_PEAK))
                }
                if (args.containsKey(QUEUE_RG_ALBUM_PEAK)) {
                    putFloat("rg_album_peak", args.getFloat(QUEUE_RG_ALBUM_PEAK))
                }
            }
            val artworkUri = args.getString(QUEUE_ARTWORK_URI)?.let(Uri::parse)
            val sourceName = args.getString(QUEUE_SOURCE)
            val remoteId = args.getString(QUEUE_REMOTE_ID)
            val cacheKey = if (!remoteId.isNullOrBlank() &&
                (sourceName == MediaSource.SUBSONIC.name || sourceName == MediaSource.MIUI.name)
            ) {
                "${sourceName.lowercase(Locale.ROOT)}:$remoteId"
            } else {
                null
            }
            val newItemBuilder = MediaItem.Builder()
                .setUri(uri)
                .setMediaId(mediaId)
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(args.getString(QUEUE_TITLE).orEmpty())
                        .setArtist(args.getString(QUEUE_ARTIST).orEmpty())
                        .setAlbumTitle(args.getString(QUEUE_ALBUM).orEmpty())
                        .setArtworkUri(artworkUri)
                        .setExtras(extras)
                        .build(),
                )
            if (cacheKey != null) {
                newItemBuilder.setCustomCacheKey(cacheKey)
            }
            val newItem = newItemBuilder.build()
            player.addMediaItem(newItem)
            itemIndex = (player.mediaItemCount - 1).takeIf {
                it >= 0 && player.getMediaItemAt(it).mediaId == mediaId
            } ?: (0 until player.mediaItemCount).firstOrNull { index ->
                index != currentIndex && player.getMediaItemAt(index).mediaId == mediaId
            } ?: return
        }

        if (player.mediaItemCount <= 1) return

        val timeline = player.currentTimeline
        if (!timeline.isEmpty && player.shuffleModeEnabled && player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
            val order = mutableListOf<Int>()
            var index = timeline.getFirstWindowIndex(true)
            val visited = mutableSetOf<Int>()
            while (index != C.INDEX_UNSET && visited.add(index)) {
                order.add(index)
                index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
            }
            for (i in 0 until player.mediaItemCount) {
                if (i !in visited) order.add(i)
            }
            order.remove(itemIndex)
            val currentOrderPos = order.indexOf(currentIndex)
            if (playNext && currentOrderPos >= 0) {
                order.add(currentOrderPos + 1, itemIndex)
            } else {
                order.add(itemIndex)
            }
            localPlayer.setShuffleOrder(DefaultShuffleOrder(order.toIntArray(), System.nanoTime()))
        } else {
            val target = if (playNext) {
                val cur = currentIndex.coerceAtLeast(0)
                if (itemIndex <= cur) cur else cur + 1
            } else {
                (player.mediaItemCount - 1).coerceAtLeast(0)
            }
            if (itemIndex != target) {
                player.moveMediaItem(itemIndex, target)
            }
        }
    }

    private fun updateNotificationButtons() {
        val session = mediaSession ?: return
        val player = session.player
        val shuffleEnabled = player.shuffleModeEnabled
        val repeatOne = player.repeatMode == Player.REPEAT_MODE_ONE
        session.setCustomLayout(
            listOf(
                CommandButton.Builder(
                    if (shuffleEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
                )
                    .setDisplayName(if (shuffleEnabled) "Shuffle on" else "Shuffle off")
                    .setCustomIconResId(
                        if (shuffleEnabled) R.drawable.ic_shuffle_on_notify else R.drawable.ic_shuffle_notify,
                    )
                    .setSessionCommand(SessionCommand(SHUFFLE, Bundle.EMPTY))
                    .build(),
                CommandButton.Builder(
                    if (repeatOne) CommandButton.ICON_REPEAT_ONE else CommandButton.ICON_REPEAT_OFF,
                )
                    .setDisplayName(if (repeatOne) "Repeat one on" else "Repeat one off")
                    .setCustomIconResId(
                        if (repeatOne) R.drawable.ic_repeat_one_notify else R.drawable.ic_repeat_notify,
                    )
                    .setSessionCommand(SessionCommand(REPEAT, Bundle.EMPTY))
                    .build(),
            ),
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (!isPlaybackOngoing || player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            pauseAllPlayersAndStopSelf()
        }
    }

    private fun isRemoteReplayGainEligible(item: MediaItem?): Boolean {
        val sourceName = item?.mediaMetadata?.extras?.getString("source") ?: return false
        return sourceName == MediaSource.SUBSONIC.name || sourceName == MediaSource.MIUI.name
    }

    private fun onLocalMediaItemChanged(item: MediaItem?) {
        currentTrackRgEligible = isRemoteReplayGainEligible(item)
        if (!currentTrackRgEligible) {
            currentTrackRg = null
            replayGainProcessor.setTargetGainLinear(1f)
            return
        }
        val extras = item?.mediaMetadata?.extras
        currentTrackRg = if (extras != null) {
            ReplayGainTags(
                trackGainDb = extras.takeIf { it.containsKey("rg_track_db") }?.getFloat("rg_track_db"),
                albumGainDb = extras.takeIf { it.containsKey("rg_album_db") }?.getFloat("rg_album_db"),
                trackPeak = extras.takeIf { it.containsKey("rg_track_peak") }?.getFloat("rg_track_peak"),
                albumPeak = extras.takeIf { it.containsKey("rg_album_peak") }?.getFloat("rg_album_peak"),
            )
        } else {
            null
        }
        applyCurrentReplayGain()
    }

    private fun applyCurrentReplayGain() {
        if (!currentTrackRgEligible || replayGainMode == ReplayGainMode.Off) {
            replayGainProcessor.setTargetGainLinear(1f)
            return
        }
        val tags = currentTrackRg
        if (tags == null) {
            replayGainProcessor.setTargetGainLinear(1f)
            return
        }
        val (gainDb, peak) = when (replayGainMode) {
            ReplayGainMode.Off -> null to null
            ReplayGainMode.Track -> (tags.trackGainDb ?: tags.albumGainDb) to (tags.trackPeak ?: tags.albumPeak)
            ReplayGainMode.Album -> (tags.albumGainDb ?: tags.trackGainDb) to (tags.albumPeak ?: tags.trackPeak)
        }
        replayGainProcessor.setTargetGainDb(gainDb = gainDb, peak = peak, preventClipping = true)
    }

    private fun parseReplayGainFromMetadata(metadata: Metadata): ReplayGainTags? {
        var trackGain: Float? = null
        var albumGain: Float? = null
        var trackPeak: Float? = null
        var albumPeak: Float? = null

        fun handleTag(rawKey: String?, rawValue: String?) {
            val key = rawKey?.trim()?.uppercase(Locale.ROOT) ?: return
            val value = rawValue?.trim() ?: return
            when {
                key == "REPLAYGAIN_TRACK_GAIN" || key.endsWith(":REPLAYGAIN_TRACK_GAIN") ->
                    if (trackGain == null) trackGain = ReplayGainAudioProcessor.parseGainDb(value)
                key == "REPLAYGAIN_ALBUM_GAIN" || key.endsWith(":REPLAYGAIN_ALBUM_GAIN") ->
                    if (albumGain == null) albumGain = ReplayGainAudioProcessor.parseGainDb(value)
                key == "REPLAYGAIN_TRACK_PEAK" || key.endsWith(":REPLAYGAIN_TRACK_PEAK") ->
                    if (trackPeak == null) trackPeak = ReplayGainAudioProcessor.parsePeak(value)
                key == "REPLAYGAIN_ALBUM_PEAK" || key.endsWith(":REPLAYGAIN_ALBUM_PEAK") ->
                    if (albumPeak == null) albumPeak = ReplayGainAudioProcessor.parsePeak(value)
                key == "R128_TRACK_GAIN" ->
                    if (trackGain == null) trackGain = ReplayGainAudioProcessor.parseR128GainDb(value)
                key == "R128_ALBUM_GAIN" ->
                    if (albumGain == null) albumGain = ReplayGainAudioProcessor.parseR128GainDb(value)
            }
        }

        for (i in 0 until metadata.length()) {
            when (val entry = metadata[i]) {
                is VorbisComment -> handleTag(entry.key, entry.value)
                is TextInformationFrame -> {
                    if (entry.id.equals("TXXX", ignoreCase = true)) {
                        handleTag(entry.description, entry.values.firstOrNull())
                    }
                }
                is InternalFrame -> handleTag(entry.description, entry.text)
                is MdtaMetadataEntry -> {
                    val valueStr = runCatching {
                        if (entry.typeIndicator == MdtaMetadataEntry.TYPE_INDICATOR_STRING) {
                            String(entry.value, Charsets.UTF_8)
                        } else {
                            null
                        }
                    }.getOrNull()
                    handleTag(entry.key, valueStr)
                }
            }
        }

        if (trackGain == null && albumGain == null && trackPeak == null && albumPeak == null) {
            return null
        }
        return ReplayGainTags(
            trackGainDb = trackGain,
            albumGainDb = albumGain,
            trackPeak = trackPeak,
            albumPeak = albumPeak,
        )
    }

    override fun onDestroy() {
        timerHandler.removeCallbacks(sleepTimer)
        timerHandler.removeCallbacks(restoreSleepVolumeTask)
        sleepDeadline = 0L
        isSleepFading = false
        val session = mediaSession
        mediaSession = null
        if (session != null) {
            runCatching { session.player.release() }
            runCatching { session.release() }
        } else if (::localPlayer.isInitialized) {
            runCatching { localPlayer.release() }
        }
        runCatching { castPlayback?.close() }
        castPlayback = null
        super.onDestroy()
    }
}
