package com.fcs.startune.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.cast.Cast
import androidx.media3.cast.MediaRouteButton
import androidx.media3.common.util.UnstableApi
import java.io.IOException
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.MaterialYouShapes
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.Headphones
import com.fcs.startune.ui.icons.PlaylistAdd
import com.fcs.startune.ui.icons.QueueMusic
import com.fcs.startune.ui.icons.Smartphone
import com.fcs.startune.ui.icons.VolumeUp

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerOptionsSheet(
    song: Song,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onOpenArtist: () -> Unit = {},
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun dismissThen(action: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                busy = false
                onDismiss()
                action()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = sheetState,
        sheetGesturesEnabled = !busy,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NowPlayingCard(song)
            MediaVolumeCard()

            val castAvailable = remember(context) {
                runCatching {
                    val instance = Cast.getSingletonInstance(context)
                    instance.castContextLoadFailure == null
                }.getOrDefault(false)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (castAvailable) {
                    PlayerTile(
                        label = "Cast",
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        MediaRouteButton(Modifier.size(26.dp))
                    }
                }
                if (song.source == MediaSource.LOCAL) {
                    PlayerTile(
                        label = "Add to playlist",
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        onClick = {
                            haptics.click()
                            dismissThen(onAddToPlaylist)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                PlayerTile(
                    label = "Share",
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            haptics.click()
                            busy = true
                            scope.launch {
                                try {
                                    shareTrack(context, song)
                                    sheetState.hide()
                                    onDismiss()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                PlayerNavRow(
                    title = "Play again next",
                    subtitle = "Queue right after current track",
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    shape = mediaRowShape(0, 2),
                    showChevron = false,
                    onClick = {
                        haptics.click()
                        dismissThen(onPlayNext)
                    },
                )
                PlayerNavRow(
                    title = "Go to album",
                    subtitle = song.album,
                    icon = Icons.Default.Album,
                    shape = mediaRowShape(1, 2),
                    showChevron = true,
                    onClick = {
                        haptics.click()
                        dismissThen(onOpenAlbum)
                    },
                )
                PlayerNavRow(
                    title = "Go to artist",
                    subtitle = song.artist,
                    icon = Icons.Default.Person,
                    shape = mediaRowShape(2, 2),
                    showChevron = true,
                    onClick = {
                        haptics.click()
                        dismissThen(onOpenArtist)
                    },
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCard(song: Song) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BrowseArtwork(
                uri = song.albumArtUri,
                icon = Icons.Default.Album,
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(10.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Now playing",
                    style = typography.labelSmall,
                    color = colors.primary,
                )
                Text(
                    text = song.title,
                    style = typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = adaptiveTextOverflow(),
                )
                Text(
                    text = "${song.artist} · ${song.album}",
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MediaVolumeCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalAppHaptics.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val mediaRouter = remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(MediaRouter::class.java)
        } else {
            null
        }
    }
    val cast = remember(context) { runCatching { Cast.getSingletonInstance(context) }.getOrNull() }

    var btPermissionTick by remember { mutableIntStateOf(0) }
    var btPermissionAsked by rememberSaveable { mutableStateOf(false) }
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) btPermissionTick++
    }

    var a2dpProxy by remember { mutableStateOf<BluetoothA2dp?>(null) }
    var broadcastCodecName by remember { mutableStateOf<String?>(null) }

    DisposableEffect(context, btPermissionTick) {
        val appContext = context.applicationContext
        val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
        val serviceListener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.A2DP && proxy is BluetoothA2dp) {
                    a2dpProxy = proxy
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                if (profile == BluetoothProfile.A2DP) {
                    a2dpProxy = null
                }
            }
        }
        val proxyRequested = try {
            adapter?.getProfileProxy(appContext, serviceListener, BluetoothProfile.A2DP) == true
        } catch (_: SecurityException) {
            false
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == ACTION_CODEC_CONFIG_CHANGED) {
                    val statusObj = extractCodecStatusExtra(intent)
                    val parsed = statusObj?.let(::extractCodecNameFromStatus)
                    if (parsed != null) {
                        broadcastCodecName = parsed
                    }
                }
            }
        }
        val receiverRegistered = try {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(ACTION_CODEC_CONFIG_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            true
        } catch (_: Exception) {
            false
        }

        onDispose {
            if (receiverRegistered) {
                try {
                    appContext.unregisterReceiver(receiver)
                } catch (_: Exception) {
                }
            }
            val currentProxy = a2dpProxy
            a2dpProxy = null
            if (proxyRequested && currentProxy != null) {
                try {
                    adapter?.closeProfileProxy(BluetoothProfile.A2DP, currentProxy)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun readVolume(): MediaVolume? {
        val session = runCatching { cast?.currentCastSession?.takeIf { it.isConnected } }.getOrNull()
        if (session != null) {
            return MediaVolume(
                index = (session.volume.coerceIn(0.0, 1.0) * 100).roundToInt(),
                min = 0,
                max = 100,
                adjustable = true,
                outputName = session.castDevice?.friendlyName ?: "Google Cast",
                kind = AudioOutputKind.Cast,
                remote = true,
            )
        }
        return runCatching {
            audioManager?.readMediaVolume(
                context = context,
                mediaRouter = mediaRouter,
                a2dpProxy = a2dpProxy,
                broadcastCodec = broadcastCodecName,
            )
        }.getOrNull()
    }

    var volume by remember(audioManager, mediaRouter, cast) { mutableStateOf(readVolume()) }

    LaunchedEffect(volume?.kind) {
        if (
            volume?.kind == AudioOutputKind.Bluetooth &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !btPermissionAsked &&
            !hasBluetoothConnectPermission(context)
        ) {
            btPermissionAsked = true
            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    LaunchedEffect(audioManager, mediaRouter, cast, lifecycleOwner, a2dpProxy, broadcastCodecName, btPermissionTick) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                volume = readVolume()
                delay(400.milliseconds)
            }
        }
    }

    val current = volume
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val kind = current?.kind ?: AudioOutputKind.Speaker
    val badgeShape = when (kind) {
        AudioOutputKind.Bluetooth, AudioOutputKind.Cast -> MaterialYouShapes.Cookie9
        AudioOutputKind.Speaker, AudioOutputKind.Wired -> CircleShape
    }
    val badgeContainerColor = when (kind) {
        AudioOutputKind.Bluetooth, AudioOutputKind.Cast -> colors.primaryContainer
        AudioOutputKind.Speaker, AudioOutputKind.Wired -> colors.surfaceContainerHighest
    }
    val badgeContentColor = when (kind) {
        AudioOutputKind.Bluetooth, AudioOutputKind.Cast -> colors.onPrimaryContainer
        AudioOutputKind.Speaker, AudioOutputKind.Wired -> colors.onSurfaceVariant
    }
    val badgeIcon = when (kind) {
        AudioOutputKind.Speaker -> Icons.Default.Smartphone
        AudioOutputKind.Bluetooth, AudioOutputKind.Wired -> Icons.Default.Headphones
        AudioOutputKind.Cast -> Icons.AutoMirrored.Filled.VolumeUp
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = badgeShape,
                    color = badgeContainerColor,
                    contentColor = badgeContentColor,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            badgeIcon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Volume", style = typography.titleSmall, fontWeight = FontWeight.Bold)
                    current?.outputName?.let { name ->
                        Text(
                            text = name,
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = adaptiveMaxLines(),
                            overflow = adaptiveTextOverflow(),
                        )
                    }
                }
                Text(
                    text = current?.let { "${it.percent}%" } ?: "—",
                    style = typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                )
            }
            Slider(
                value = current?.index?.toFloat() ?: 0f,
                onValueChange = { value ->
                    val latest = volume ?: return@Slider
                    val session = runCatching { cast?.currentCastSession?.takeIf { it.isConnected } }.getOrNull()
                    if (latest.remote != (session != null)) {
                        volume = readVolume()
                        return@Slider
                    }
                    val next = value.roundToInt().coerceIn(latest.min, latest.max)
                    if (next == latest.index) return@Slider
                    try {
                        if (session != null) {
                            session.volume = next / 100.0
                            volume = latest.copy(index = next)
                        } else {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                            volume = readVolume()
                        }
                        if (volume?.index != latest.index) haptics.tick()
                    } catch (_: IOException) {
                        volume = readVolume()
                    } catch (_: Exception) {
                        // Volume changes can be restricted by system sound policy.
                    }
                },
                valueRange = (current?.min ?: 0).toFloat()..(current?.max ?: 1).toFloat(),
                enabled = current?.adjustable == true,
                colors = SliderDefaults.colors(inactiveTrackColor = colors.surfaceContainerHighest),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .semantics { contentDescription = "Media volume" },
            )
        }
    }
}

@Composable
private fun PlayerTile(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                icon()
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.semantics { contentDescription = label },
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    }
}

@Composable
private fun PlayerNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    shape: androidx.compose.ui.graphics.Shape,
    showChevron: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceContainerHigh,
                contentColor = colors.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                }
            }
            if (showChevron) {
                BrowseChevron()
            }
        }
    }
}

private enum class AudioOutputKind {
    Speaker,
    Bluetooth,
    Wired,
    Cast,
}

private data class AudioOutputInfo(
    val name: String,
    val kind: AudioOutputKind,
)

private data class MediaVolume(
    val index: Int,
    val min: Int,
    val max: Int,
    val adjustable: Boolean,
    val outputName: String,
    val kind: AudioOutputKind,
    val remote: Boolean = false,
) {
    val percent: Int get() = ((index * 100f) / max).roundToInt()
}

private const val ACTION_CODEC_CONFIG_CHANGED = "android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED"
private const val EXTRA_CODEC_STATUS = "android.bluetooth.extra.CODEC_STATUS"

private val musicAudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

private fun AudioManager.readMediaVolume(
    context: Context,
    mediaRouter: MediaRouter?,
    a2dpProxy: BluetoothA2dp?,
    broadcastCodec: String?,
): MediaVolume {
    val max = getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        getStreamMinVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
    } else {
        0
    }
    val output = resolveAudioOutput(context, mediaRouter, a2dpProxy, broadcastCodec)
    return MediaVolume(
        index = getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(min, max),
        min = min,
        max = max,
        adjustable = !isVolumeFixed && (min < max),
        outputName = output.name,
        kind = output.kind,
    )
}

private fun AudioManager.resolveAudioOutput(
    context: Context,
    mediaRouter: MediaRouter?,
    a2dpProxy: BluetoothA2dp?,
    broadcastCodec: String?,
): AudioOutputInfo {
    val routedDevice: AudioDeviceInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getAudioDevicesForAttributes(musicAudioAttributes).firstOrNull()
        } else {
            getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.isBluetoothOutput() }
                ?: getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.isWiredOutput() }
        }
    }.getOrNull()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && routedDevice != null) {
        val productName = routedDevice.productName?.toString()?.trim()?.takeIf(String::isNotEmpty)
        return when {
            routedDevice.isSpeakerOutput() -> AudioOutputInfo("Phone speaker", AudioOutputKind.Speaker)
            routedDevice.isBluetoothOutput() -> {
                val baseName = productName ?: queryConnectedBluetoothName(context, a2dpProxy) ?: "Bluetooth audio"
                val codec = resolveBluetoothCodec(context, routedDevice, a2dpProxy, broadcastCodec)
                val fullLabel = if (!codec.isNullOrBlank()) "$baseName · $codec" else baseName
                AudioOutputInfo(fullLabel, AudioOutputKind.Bluetooth)
            }
            else -> AudioOutputInfo(productName ?: "External audio", AudioOutputKind.Wired)
        }
    }

    val route = mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
    if (route?.deviceType == MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH || routedDevice?.isBluetoothOutput() == true) {
        val baseName = route?.name?.toString()?.trim()?.takeIf(String::isNotEmpty)
            ?: routedDevice?.productName?.toString()?.trim()?.takeIf(String::isNotEmpty)
            ?: queryConnectedBluetoothName(context, a2dpProxy)
            ?: "Bluetooth audio"
        val codec = resolveBluetoothCodec(context, routedDevice, a2dpProxy, broadcastCodec)
        val fullLabel = if (!codec.isNullOrBlank()) "$baseName · $codec" else baseName
        return AudioOutputInfo(fullLabel, AudioOutputKind.Bluetooth)
    }
    if (route != null && route != mediaRouter.defaultRoute) {
        return AudioOutputInfo(
            name = route.name?.toString()?.trim()?.takeIf(String::isNotEmpty) ?: "External audio",
            kind = AudioOutputKind.Wired,
        )
    }
    if (routedDevice?.isWiredOutput() == true) {
        return AudioOutputInfo(
            name = routedDevice.productName?.toString()?.trim()?.takeIf(String::isNotEmpty) ?: "Wired audio",
            kind = AudioOutputKind.Wired,
        )
    }
    return AudioOutputInfo("Phone speaker", AudioOutputKind.Speaker)
}

private fun AudioDeviceInfo.isSpeakerOutput(): Boolean = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
    -> true
    else -> false
}

private fun AudioDeviceInfo.isBluetoothOutput(): Boolean {
    if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        type == AudioDeviceInfo.TYPE_HEARING_AID
    ) {
        return true
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
            type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            )
    ) {
        return true
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
        return true
    }
    return false
}

private fun AudioDeviceInfo.isWiredOutput(): Boolean = when (type) {
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_HDMI_ARC,
    AudioDeviceInfo.TYPE_HDMI_EARC,
    -> true
    else -> false
}

private fun hasBluetoothConnectPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH,
        ) == PackageManager.PERMISSION_GRANTED
    }
}

@SuppressLint("MissingPermission")
private fun queryConnectedBluetoothName(context: Context, a2dpProxy: BluetoothA2dp?): String? {
    if (!hasBluetoothConnectPermission(context) || a2dpProxy == null) return null
    return try {
        val active = invokeActiveDevice(a2dpProxy) ?: a2dpProxy.connectedDevices.firstOrNull()
        active?.name?.trim()?.takeIf(String::isNotEmpty)
    } catch (_: Exception) {
        null
    }
}

@SuppressLint("MissingPermission")
private fun resolveBluetoothCodec(
    context: Context,
    audioDevice: AudioDeviceInfo?,
    a2dpProxy: BluetoothA2dp?,
    broadcastCodec: String?,
): String? {
    val deviceType = audioDevice?.type
    if (deviceType == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
        return "SBC"
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
            deviceType == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                deviceType == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && deviceType == AudioDeviceInfo.TYPE_BLE_BROADCAST)
            )
    ) {
        val encodings = audioDevice.encodings
        return if (encodings.contains(AudioFormat.ENCODING_OPUS)) {
            "Opus"
        } else {
            "LC3"
        }
    }

    if (a2dpProxy != null && hasBluetoothConnectPermission(context)) {
        try {
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                audioDevice?.address?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            val connected = a2dpProxy.connectedDevices
            val targetDevice = connected.firstOrNull { address != null && it.address.equals(address, ignoreCase = true) }
                ?: invokeActiveDevice(a2dpProxy)
                ?: connected.firstOrNull()

            if (targetDevice != null) {
                val getCodecStatus = a2dpProxy.javaClass.getMethod("getCodecStatus", BluetoothDevice::class.java)
                val status = getCodecStatus.invoke(a2dpProxy, targetDevice)
                val codec = status?.let(::extractCodecNameFromStatus)
                if (!codec.isNullOrBlank()) return codec
            }
        } catch (_: Throwable) {
            // Fall through to broadcast or AudioDeviceInfo fallback.
        }
    }

    if (!broadcastCodec.isNullOrBlank()) {
        return broadcastCodec
    }

    if (audioDevice != null) {
        for (enc in audioDevice.encodings) {
            when {
                enc == AudioFormat.ENCODING_AAC_LC ||
                    enc == AudioFormat.ENCODING_AAC_HE_V1 ||
                    enc == AudioFormat.ENCODING_AAC_HE_V2 ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && enc == AudioFormat.ENCODING_AAC_ELD) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && enc == AudioFormat.ENCODING_AAC_XHE) -> return "AAC"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && enc == AudioFormat.ENCODING_OPUS -> return "Opus"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && enc == 29 -> return "APTX"
            }
        }
    }
    return null
}

private fun invokeActiveDevice(a2dpProxy: BluetoothA2dp): BluetoothDevice? {
    return try {
        a2dpProxy.javaClass.getMethod("getActiveDevice").invoke(a2dpProxy) as? BluetoothDevice
    } catch (_: Throwable) {
        null
    }
}

private fun extractCodecStatusExtra(intent: Intent): Any? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_CODEC_STATUS, Any::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_CODEC_STATUS)
        }
    } catch (_: Throwable) {
        runCatching {
            @Suppress("DEPRECATION")
            intent.extras?.get(EXTRA_CODEC_STATUS)
        }.getOrNull()
    }
}

private fun extractCodecNameFromStatus(status: Any): String? {
    return try {
        val config = status.javaClass.getMethod("getCodecConfig").invoke(status) ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val extType = config.javaClass.getMethod("getExtendedCodecType").invoke(config)
                if (extType != null) {
                    val rawName = extType.javaClass.getMethod("getCodecName").invoke(extType) as? String
                    val formatted = rawName?.let(::normalizeCodecLabel)
                    if (!formatted.isNullOrBlank()) return formatted
                }
            } catch (_: Throwable) {
            }
        }

        val codecType = (config.javaClass.getMethod("getCodecType").invoke(config) as? Int) ?: -1
        mapCodecTypeId(codecType) ?: parseCodecFromConfigString(config.toString())
    } catch (_: Throwable) {
        parseCodecFromConfigString(status.toString())
    }
}

private fun mapCodecTypeId(codecType: Int): String? = when (codecType) {
    0 -> "SBC"
    1 -> "AAC"
    2 -> "aptX"
    3 -> "aptX HD"
    4 -> "LDAC"
    5 -> "LC3"
    6 -> "Opus"
    else -> null
}

private val CodecNameRegex = Regex("codecName[:=]\\s*([A-Za-z0-9_+\\- ]+)", RegexOption.IGNORE_CASE)

private fun parseCodecFromConfigString(dump: String): String? {
    val match = CodecNameRegex.find(dump)
        ?.groupValues?.getOrNull(1)?.trim()
    return match?.let(::normalizeCodecLabel)
}

private fun normalizeCodecLabel(raw: String): String? {
    val clean = raw.trim()
        .removePrefix("SOURCE_CODEC_TYPE_")
        .replace('_', ' ')
        .trim()
    if (clean.isEmpty() || clean.equals("INVALID", ignoreCase = true) || clean.equals("NONE", ignoreCase = true)) {
        return null
    }
    return when {
        clean.equals("SBC", ignoreCase = true) -> "SBC"
        clean.equals("AAC", ignoreCase = true) -> "AAC"
        clean.equals("APTX", ignoreCase = true) -> "aptX"
        clean.equals("APTX HD", ignoreCase = true) -> "aptX HD"
        clean.equals("APTX ADAPTIVE", ignoreCase = true) -> "aptX Adaptive"
        clean.equals("APTX TWSP", ignoreCase = true) || clean.equals("APTX TWS+", ignoreCase = true) -> "aptX TWS+"
        clean.equals("LDAC", ignoreCase = true) -> "LDAC"
        clean.equals("LC3", ignoreCase = true) -> "LC3"
        clean.equals("OPUS", ignoreCase = true) -> "Opus"
        clean.contains("LHDC", ignoreCase = true) -> "LHDC"
        clean.equals("SSC", ignoreCase = true) || clean.contains("SCALABLE", ignoreCase = true) -> "SSC"
        else -> clean
    }
}
