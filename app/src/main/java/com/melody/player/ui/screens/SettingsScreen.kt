package com.fcs.startune.ui.screens

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.fcs.startune.R
import com.fcs.startune.data.AppColorPalette
import com.fcs.startune.data.AppSettings
import com.fcs.startune.data.AppThemeMode
import com.fcs.startune.data.MiuiConfig
import com.fcs.startune.data.ReplayGainMode
import com.fcs.startune.data.SubsonicConfig
import com.fcs.startune.player.EqualizerAudioProcessor
import com.fcs.startune.player.SpatialSurroundAudioProcessor
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseBackHeader
import com.fcs.startune.ui.components.BrowseCategories
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Equalizer
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.icons.Smartphone
import com.fcs.startune.ui.icons.Subsonic
import com.fcs.startune.ui.icons.Tune
import com.fcs.startune.ui.icons.Wallpaper
import com.fcs.startune.ui.icons.WrapText
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.ui.theme.autoSecondaryArgb
import com.fcs.startune.ui.theme.autoTertiaryArgb
import com.fcs.startune.viewmodel.PlayerState
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SettingsSection {
    Root,
    Appearance,
    Playback,
    LibraryAndServers,
}

private class SettingsBackGestureMemory {
    var startTouchY: Float = Float.NaN
    var lastPreview: Float = 0f
    var lastDeltaY: Float = 0f
}

private val SettingsEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val SettingsPredictiveFadeOutEasing = CubicBezierEasing(0.35f, 0.0f, 1.0f, 1.0f)

private val playerUiSizePresets = listOf(
    "Compact" to 0.85f,
    "Default" to 1.00f,
    "Large" to 1.15f,
)

private val playerUiSizeLabels = playerUiSizePresets.map { it.first }

@Composable
fun SettingsScreen(
    songCount: Int,
    albumCount: Int,
    artistCount: Int,
    playerState: PlayerState,
    settings: AppSettings,
    isScanning: Boolean,
    onThemeChange: (AppThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit = {},
    onCustomColorsChange: (Int, Int?, Int?) -> Unit = { _, _, _ -> },
    onHapticsChange: (Boolean) -> Unit,
    onBlurPlayerBackgroundChange: (Boolean) -> Unit = {},
    onPlayerUiScaleChange: (Float) -> Unit = {},
    onWrapLongTextChange: (Boolean) -> Unit = {},
    onRememberShuffleChange: (Boolean) -> Unit = {},
    onReplayGainModeChange: (ReplayGainMode) -> Unit = {},
    serverTrackCacheBytes: Long = 0L,
    onRefreshServerTrackCache: () -> Unit = {},
    onServerTrackCacheMaxMbChange: (Int) -> Unit = {},
    onClearServerTrackCache: ((Long) -> Unit) -> Unit = {},
    onServerCoverArtMaxSizeChange: (Int) -> Unit = {},
    onOpenAudioEffects: () -> Unit,
    onRescanLibrary: () -> Unit,
    subsonicConfig: SubsonicConfig = SubsonicConfig(),
    miuiConfig: MiuiConfig = MiuiConfig(),
    onConnectSubsonic: suspend (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onDisconnectSubsonic: () -> Unit = {},
    onOpenSubsonic: () -> Unit = {},
    onLoginMiui: suspend (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onLogoutMiui: () -> Unit = {},
    onOpenMiuiMusic: () -> Unit = {},
    onBack: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    var activeSection by rememberSaveable { mutableStateOf(SettingsSection.Root) }
    var exitingSection by remember { mutableStateOf<SettingsSection?>(null) }
    var subsonicDialogOpen by rememberSaveable { mutableStateOf(value = false) }
    var miuiDialogOpen by rememberSaveable { mutableStateOf(value = false) }
    var customColorDialogOpen by rememberSaveable { mutableStateOf(value = false) }

    val enterAnim = remember { Animatable(1f) }
    val exitAnim = remember { Animatable(0f) }
    val cancelPreviewAnim = remember { Animatable(0f) }
    val cancelDeltaYAnim = remember { Animatable(0f) }
    val backMemory = remember { SettingsBackGestureMemory() }
    var cancelGeneration by remember { mutableIntStateOf(0) }
    var pendingCancelPreview by remember { mutableFloatStateOf(0f) }
    var pendingCancelDeltaY by remember { mutableFloatStateOf(0f) }
    var releaseStartPreview by remember { mutableFloatStateOf(0f) }
    var releaseDeltaY by remember { mutableFloatStateOf(0f) }

    fun openSection(section: SettingsSection) {
        if (section == SettingsSection.Root) return
        exitingSection = null
        activeSection = section
        backMemory.startTouchY = Float.NaN
        backMemory.lastPreview = 0f
        backMemory.lastDeltaY = 0f
        pendingCancelPreview = 0f
        pendingCancelDeltaY = 0f
        releaseStartPreview = 0f
        releaseDeltaY = 0f
        scope.launch {
            cancelPreviewAnim.snapTo(0f)
            cancelDeltaYAnim.snapTo(0f)
            exitAnim.snapTo(0f)
            enterAnim.snapTo(0f)
            enterAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = SettingsEnterEasing),
            )
        }
    }

    fun closeSection(fromBackGesture: Boolean) {
        val closing = activeSection
        if (closing == SettingsSection.Root) return
        val startP = if (fromBackGesture) backMemory.lastPreview.coerceIn(0f, 1f) else 0f
        val startY = if (fromBackGesture) backMemory.lastDeltaY else 0f
        backMemory.startTouchY = Float.NaN
        backMemory.lastPreview = 0f
        backMemory.lastDeltaY = 0f
        pendingCancelPreview = 0f
        pendingCancelDeltaY = 0f
        releaseStartPreview = startP
        releaseDeltaY = startY
        exitingSection = closing
        activeSection = SettingsSection.Root
        scope.launch {
            exitAnim.snapTo(startP)
            exitAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250, easing = LinearOutSlowInEasing),
            )
            if (exitingSection == closing && activeSection == SettingsSection.Root) {
                exitingSection = null
                releaseStartPreview = 0f
                releaseDeltaY = 0f
            }
        }
    }

    val sectionBackState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = sectionBackState,
        isBackEnabled = activeSection != SettingsSection.Root,
        onBackCancelled = {
            pendingCancelPreview = backMemory.lastPreview
            pendingCancelDeltaY = backMemory.lastDeltaY
            backMemory.startTouchY = Float.NaN
            backMemory.lastPreview = 0f
            backMemory.lastDeltaY = 0f
            cancelGeneration++
        },
        onBackCompleted = {
            closeSection(fromBackGesture = true)
        },
    )

    val activeBackEvent = if (activeSection != SettingsSection.Root && exitingSection == null) {
        (sectionBackState.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent
    } else {
        null
    }
    if (activeBackEvent != null) {
        pendingCancelPreview = 0f
        if (backMemory.startTouchY.isNaN()) {
            backMemory.startTouchY = activeBackEvent.touchY
        }
        backMemory.lastPreview = LinearOutSlowInEasing.transform(activeBackEvent.progress.coerceIn(0f, 1f))
        backMemory.lastDeltaY = activeBackEvent.touchY - backMemory.startTouchY
    }

    LaunchedEffect(cancelGeneration) {
        if (cancelGeneration > 0) {
            val startP = pendingCancelPreview
            val startY = pendingCancelDeltaY
            cancelPreviewAnim.snapTo(startP)
            cancelDeltaYAnim.snapTo(startY)
            pendingCancelPreview = 0f
            pendingCancelDeltaY = 0f
            if (startP > 0f) {
                val spec = spring<Float>(dampingRatio = 0.80f, stiffness = 780f)
                coroutineScope {
                    launch { cancelPreviewAnim.animateTo(0f, spec) }
                    launch { cancelDeltaYAnim.animateTo(0f, spec) }
                }
            }
        }
    }

    if (customColorDialogOpen) {
        val initialPrimary = if (settings.colorPalette == AppColorPalette.Custom) {
            settings.customPrimaryColor
        } else {
            settings.colorPalette.primaryArgb
        }
        val initialSecondary = if (settings.colorPalette == AppColorPalette.Custom) {
            settings.customSecondaryColor
        } else {
            null
        }
        val initialTertiary = if (settings.colorPalette == AppColorPalette.Custom) {
            settings.customTertiaryColor
        } else {
            null
        }
        CustomColorThemeDialog(
            initialPrimary = initialPrimary,
            initialSecondary = initialSecondary,
            initialTertiary = initialTertiary,
            onApply = { primary, secondary, tertiary ->
                onCustomColorsChange(primary, secondary, tertiary)
                customColorDialogOpen = false
            },
            onDismiss = { customColorDialogOpen = false },
        )
    }

    if (subsonicDialogOpen) {
        SubsonicConnectDialog(
            initialConfig = subsonicConfig,
            onConnect = { url, user, pass, legacy ->
                onConnectSubsonic(url, user, pass, legacy)
                subsonicDialogOpen = false
                scope.launch { snackbar.showSnackbar("Connected to OpenSubsonic server") }
            },
            onDisconnect = {
                onDisconnectSubsonic()
                subsonicDialogOpen = false
                scope.launch { snackbar.showSnackbar("Disconnected from OpenSubsonic") }
            },
            onDismiss = { subsonicDialogOpen = false },
        )
    }

    if (miuiDialogOpen) {
        MiuiConnectDialog(
            initialConfig = miuiConfig,
            onLogin = { identifier, pass, musicUrl, authUrl ->
                onLoginMiui(identifier, pass, musicUrl, authUrl)
                miuiDialogOpen = false
                scope.launch { snackbar.showSnackbar("Signed in to YaNEGR Music") }
            },
            onSignOut = {
                onLogoutMiui()
                miuiDialogOpen = false
                scope.launch { snackbar.showSnackbar("Signed out of YaNEGR Music") }
            },
            onDismiss = { miuiDialogOpen = false },
        )
    }

    val shownSection = when {
        activeSection != SettingsSection.Root -> activeSection
        else -> exitingSection
    }
    val hasOverlay by remember { derivedStateOf { shownSection != null } }
    val maxCornerPx = with(density) { 28.dp.toPx() }
    val maxDeltaYPx = with(density) { 24.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val isClosing = exitingSection != null && activeSection == SettingsSection.Root
        val dismissProgress = when {
            isClosing -> exitAnim.value.coerceIn(0f, 1f)
            activeBackEvent != null -> backMemory.lastPreview
            else -> maxOf(pendingCancelPreview, cancelPreviewAnim.value).coerceIn(0f, 1f)
        }
        val overlayVisibility = if (shownSection == null) {
            0f
        } else if (isClosing) {
            1f - dismissProgress
        } else {
            enterAnim.value * (1f - dismissProgress)
        }
        val underProgress = (1f - overlayVisibility).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (hasOverlay) {
                        translationX = -widthPx * 0.14f * (1f - underProgress)
                        val scale = 0.95f + 0.05f * underProgress
                        scaleX = scale
                        scaleY = scale
                    }
                },
        ) {
            SettingsRootPage(
                songCount = songCount,
                albumCount = albumCount,
                playerState = playerState,
                settings = settings,
                subsonicConfig = subsonicConfig,
                miuiConfig = miuiConfig,
                version = version,
                onOpenSection = ::openSection,
                onOpenWebsite = {
                    runCatching {
                        uriHandler.openUri("https://yanegr.ks.ua")
                    }.onFailure {
                        scope.launch { snackbar.showSnackbar("No browser available to open the project link") }
                    }
                },
                onOpenDiscord = {
                    runCatching {
                        uriHandler.openUri("https://discord.com/invite/AyUaxcgVaV")
                    }.onFailure {
                        scope.launch { snackbar.showSnackbar("No app available to open the Discord invite") }
                    }
                },
                onBack = onBack,
            )

            if (hasOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 0.22f * (1f - underProgress)
                        }
                        .background(Color.Black),
                )
            }
        }

        if (shownSection != null) {
            val isOpening = !isClosing && enterAnim.value < 0.999f && dismissProgress <= 0.001f
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isOpening) {
                            val t = enterAnim.value.coerceIn(0f, 1f)
                            translationX = widthPx * 0.18f * (1f - t)
                            alpha = (t / 0.65f).coerceIn(0f, 1f)
                        } else {
                            val p = dismissProgress.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0.88f, 0.5f)
                            val scale = 1f - 0.16f * p
                            scaleX = scale
                            scaleY = scale
                            translationX = widthPx * 0.28f * p
                            val rawDeltaY = when {
                                isClosing -> {
                                    val denom = (1f - releaseStartPreview).coerceAtLeast(0.01f)
                                    val remaining = (1f - ((p - releaseStartPreview) / denom)).coerceIn(0f, 1f)
                                    releaseDeltaY * remaining
                                }
                                activeBackEvent != null -> backMemory.lastDeltaY
                                else -> cancelDeltaYAnim.value
                            }
                            translationY = (rawDeltaY * 0.08f).coerceIn(-maxDeltaYPx, maxDeltaYPx)
                            val corner = maxCornerPx * p
                            if (corner > 0.5f) {
                                shape = RoundedCornerShape(corner)
                                clip = true
                            }
                            alpha = (1f - SettingsPredictiveFadeOutEasing.transform(p)).coerceIn(0f, 1f)
                        }
                    },
                color = MaterialTheme.colorScheme.background,
            ) {
                when (shownSection) {
                    SettingsSection.Appearance -> SettingsAppearancePage(
                        settings = settings,
                        onThemeChange = onThemeChange,
                        onDynamicColorsChange = onDynamicColorsChange,
                        onColorPaletteChange = onColorPaletteChange,
                        onOpenCustomColorPicker = { customColorDialogOpen = true },
                        onBlurPlayerBackgroundChange = onBlurPlayerBackgroundChange,
                        onWrapLongTextChange = onWrapLongTextChange,
                        onPlayerUiScaleChange = onPlayerUiScaleChange,
                        onBack = { closeSection(fromBackGesture = false) },
                    )

                    SettingsSection.Playback -> SettingsPlaybackPage(
                        playerState = playerState,
                        settings = settings,
                        onOpenAudioEffects = onOpenAudioEffects,
                        onReplayGainModeChange = onReplayGainModeChange,
                        onRememberShuffleChange = onRememberShuffleChange,
                        onHapticsChange = onHapticsChange,
                        onBack = { closeSection(fromBackGesture = false) },
                    )

                    SettingsSection.LibraryAndServers -> SettingsLibraryServersPage(
                        songCount = songCount,
                        albumCount = albumCount,
                        artistCount = artistCount,
                        isScanning = isScanning,
                        settings = settings,
                        serverTrackCacheBytes = serverTrackCacheBytes,
                        onRefreshServerTrackCache = onRefreshServerTrackCache,
                        onServerTrackCacheMaxMbChange = onServerTrackCacheMaxMbChange,
                        onClearServerTrackCache = {
                            onClearServerTrackCache { freed ->
                                scope.launch {
                                    val msg = if (freed > 0L) {
                                        "Cleared ${formatStorageBytes(freed)} of cached server tracks"
                                    } else {
                                        "Server track cache is already empty"
                                    }
                                    snackbar.showSnackbar(msg)
                                }
                            }
                        },
                        onServerCoverArtMaxSizeChange = { maxSizePx ->
                            onServerCoverArtMaxSizeChange(maxSizePx)
                            val label = formatCoverSizeLabel(maxSizePx)
                            scope.launch {
                                snackbar.showSnackbar("Server cover art max size set to $label")
                            }
                        },
                        subsonicConfig = subsonicConfig,
                        miuiConfig = miuiConfig,
                        onRescanLibrary = onRescanLibrary,
                        onOpenSubsonic = onOpenSubsonic,
                        onOpenSubsonicDialog = { subsonicDialogOpen = true },
                        onOpenMiuiMusic = onOpenMiuiMusic,
                        onOpenMiuiDialog = { miuiDialogOpen = true },
                        onBack = { closeSection(fromBackGesture = false) },
                    )

                    SettingsSection.Root -> Unit
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun SettingsRootPage(
    songCount: Int,
    albumCount: Int,
    playerState: PlayerState,
    settings: AppSettings,
    subsonicConfig: SubsonicConfig,
    miuiConfig: MiuiConfig,
    version: String,
    onOpenSection: (SettingsSection) -> Unit,
    onOpenWebsite: () -> Unit,
    onOpenDiscord: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val usingDynamic = dynamicSupported && settings.dynamicColors
    val paletteSummary = when {
        usingDynamic -> "Wallpaper colors"
        settings.colorPalette == AppColorPalette.Custom -> "Custom palette"
        else -> settings.colorPalette.label
    }
    val appearanceSummary = "${settings.themeMode.label} · $paletteSummary"

    val playbackHighlights = buildList {
        if (playerState.equalizerEnabled) add("EQ on")
        if (playerState.spatialEnabled) add("Spatial on")
        if (playerState.bassBoostEnabled) add("Bass +${playerState.bassBoostMaxGain.toInt()} dB")
        if (settings.replayGainMode != ReplayGainMode.Off) add("ReplayGain ${settings.replayGainMode.label}")
    }
    val playbackSummary = if (playbackHighlights.isNotEmpty()) {
        playbackHighlights.joinToString(" · ")
    } else {
        "Audio effects, ReplayGain, shuffle & haptics"
    }

    val connectedServers = buildList {
        if (subsonicConfig.isConfigured) add("OpenSubsonic")
        if (miuiConfig.isSignedIn) add("YaNEGR Music")
    }
    val librarySummary = buildList {
        add(mediaCount(songCount, "song"))
        add(mediaCount(albumCount, "album"))
        if (connectedServers.isNotEmpty()) {
            add(connectedServers.joinToString(" & "))
        }
    }.joinToString(" · ")

    BrowsePage {
        BrowseBackHeader(
            title = "Settings",
            subtitle = "for what?",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BrowseGutter,
                end = BrowseGutter,
                top = 8.dp,
                bottom = 28.dp + LocalPlayerBottomPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "cat-appearance") {
                SettingsCategoryRow(
                    title = "Appearance",
                    subtitle = appearanceSummary,
                    icon = Icons.Default.Wallpaper,
                    iconContainerColor = colors.primaryContainer,
                    iconContentColor = colors.onPrimaryContainer,
                    shape = mediaRowShape(0, 2),
                    onClick = { onOpenSection(SettingsSection.Appearance) },
                )
            }
            item(key = "cat-playback") {
                SettingsCategoryRow(
                    title = "Playback & sound",
                    subtitle = playbackSummary,
                    icon = Icons.Default.Equalizer,
                    iconContainerColor = colors.secondaryContainer,
                    iconContentColor = colors.onSecondaryContainer,
                    shape = mediaRowShape(1, 2),
                    onClick = { onOpenSection(SettingsSection.Playback) },
                )
            }
            item(key = "cat-library") {
                SettingsCategoryRow(
                    title = "Library & servers",
                    subtitle = librarySummary,
                    icon = Icons.Default.Subsonic,
                    iconContainerColor = colors.tertiaryContainer,
                    iconContentColor = colors.onTertiaryContainer,
                    shape = mediaRowShape(2, 2),
                    onClick = { onOpenSection(SettingsSection.LibraryAndServers) },
                )
            }
            item(key = "about-section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsHeading("About")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fcs_logo),
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(34.dp),
                            )
                            Column {
                                Text(
                                    "StarTune",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = HomeSubtitleFontFamily,
                                )
                                Text(
                                    "Version $version · Nightly",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            "StarTune from FCS and YaNEGR Group · yanegr.ks.ua",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TextButton(
                                onClick = {
                                    haptic.click()
                                    onOpenWebsite()
                                },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text("Project website", modifier = Modifier.padding(end = 6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                            }
                            TextButton(
                                onClick = {
                                    haptic.click()
                                    onOpenDiscord()
                                },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text("Discord server", modifier = Modifier.padding(end = 6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    shape: Shape,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    Surface(
        onClick = {
            haptic.click()
            onClick()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconContainerColor,
                contentColor = iconContentColor,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }
            BrowseChevron()
        }
    }
}

@Composable
private fun SettingsAppearancePage(
    settings: AppSettings,
    onThemeChange: (AppThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onOpenCustomColorPicker: () -> Unit,
    onBlurPlayerBackgroundChange: (Boolean) -> Unit,
    onWrapLongTextChange: (Boolean) -> Unit,
    onPlayerUiScaleChange: (Float) -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current

    BrowsePage {
        BrowseBackHeader(
            title = "Appearance",
            subtitle = "Theme, colors & player display",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BrowseGutter,
                end = BrowseGutter,
                top = 6.dp,
                bottom = 28.dp + LocalPlayerBottomPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "appearance-card") {
                AppearanceCard(
                    settings = settings,
                    onThemeChange = onThemeChange,
                    onDynamicColorsChange = onDynamicColorsChange,
                    onColorPaletteChange = onColorPaletteChange,
                    onOpenCustomColorPicker = onOpenCustomColorPicker,
                )
            }

            item(key = "player-display") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("Player display")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            shape = mediaRowShape(0, 2),
                            color = colors.surfaceContainerLow,
                        ) {
                            SettingsToggle(
                                title = "Blur player background",
                                subtitle = "Use blurred track artwork as the player backdrop",
                                icon = Icons.Default.Wallpaper,
                                checked = settings.blurPlayerBackground,
                                onChange = onBlurPlayerBackgroundChange,
                            )
                        }
                        Surface(
                            shape = mediaRowShape(1, 2),
                            color = colors.surfaceContainerLow,
                        ) {
                            SettingsToggle(
                                title = "Wrap long text",
                                subtitle = "Wrap overflowing titles onto a second line instead of truncating with '...'",
                                icon = Icons.Default.WrapText,
                                checked = settings.wrapLongText,
                                onChange = onWrapLongTextChange,
                            )
                        }
                        Surface(
                            shape = mediaRowShape(2, 2),
                            color = colors.surfaceContainerLow,
                        ) {
                            val appliedScale = settings.playerUiScale.coerceIn(
                                AppSettings.MIN_PLAYER_UI_SCALE,
                                AppSettings.MAX_PLAYER_UI_SCALE,
                            )
                            var sliderScale by remember(appliedScale) { mutableFloatStateOf(appliedScale) }
                            val percent = (sliderScale * 100f).roundToInt()
                            val selectedPresetIdx = playerUiSizePresets.indexOfFirst { (_, v) ->
                                abs(v - sliderScale) < 0.015f
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SettingsIcon(Icons.Default.Smartphone)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Interface size",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = "Scale text, controls and layout across the player",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer,
                                    ) {
                                        Text(
                                            text = "$percent%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                BrowseCategories(
                                    labels = playerUiSizeLabels,
                                    selectedIndex = selectedPresetIdx,
                                    showCheckIcon = true,
                                    contentPadding = PaddingValues(0.dp),
                                ) { idx ->
                                    val preset = playerUiSizePresets[idx].second
                                    sliderScale = preset
                                    onPlayerUiScaleChange(preset)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "80%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Slider(
                                        value = sliderScale,
                                        onValueChange = { raw ->
                                            val snapped = ((raw * 20f).roundToInt() / 20f)
                                                .coerceIn(
                                                    AppSettings.MIN_PLAYER_UI_SCALE,
                                                    AppSettings.MAX_PLAYER_UI_SCALE,
                                                )
                                            if (abs(snapped - sliderScale) >= 0.01f) {
                                                haptic.tick()
                                                sliderScale = snapped
                                            }
                                        },
                                        onValueChangeFinished = {
                                            if (abs(sliderScale - appliedScale) >= 0.01f) {
                                                onPlayerUiScaleChange(sliderScale)
                                            }
                                        },
                                        valueRange = AppSettings.MIN_PLAYER_UI_SCALE..AppSettings.MAX_PLAYER_UI_SCALE,
                                        steps = 7,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "120%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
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
private fun SettingsPlaybackPage(
    playerState: PlayerState,
    settings: AppSettings,
    onOpenAudioEffects: () -> Unit,
    onReplayGainModeChange: (ReplayGainMode) -> Unit,
    onRememberShuffleChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val context = LocalContext.current
    val spatialRoom = SpatialSurroundAudioProcessor.resolveRoomLevel(context.assets, playerState.spatialLevel).label
    val eqPresetName = remember(playerState.equalizerBandGains, playerState.equalizerPreampDb) {
        EqualizerAudioProcessor.findMatchingPreset(
            playerState.equalizerBandGains,
            playerState.equalizerPreampDb,
        )?.label ?: "Custom"
    }
    val effectsParts = buildList {
        if (playerState.equalizerEnabled) add("EQ · $eqPresetName")
        if (playerState.spatialEnabled) add("Spatial · $spatialRoom")
        if (playerState.bassBoostEnabled) add("Bass +${playerState.bassBoostMaxGain.toInt()} dB")
    }
    val effectsSubtitle = if (effectsParts.isNotEmpty()) {
        effectsParts.joinToString(" · ")
    } else {
        "10-band EQ, bass, spatial surround & stereo"
    }
    val replayGainLabels = remember { ReplayGainMode.entries.map { it.label } }
    val selectedReplayGainIdx = ReplayGainMode.entries.indexOf(settings.replayGainMode)

    BrowsePage {
        BrowseBackHeader(
            title = "Playback & sound",
            subtitle = "Audio effects, ReplayGain, shuffle & haptics",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BrowseGutter,
                end = BrowseGutter,
                top = 6.dp,
                bottom = 28.dp + LocalPlayerBottomPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "sound-effects") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("Sound")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            onClick = {
                                haptic.click()
                                onOpenAudioEffects()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = mediaRowShape(0, 1),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SettingsIcon(Icons.Default.Equalizer)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Audio effects", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        effectsSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = adaptiveMaxLines(),
                                        overflow = adaptiveTextOverflow(),
                                    )
                                }
                                BrowseChevron()
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = mediaRowShape(1, 1),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SettingsIcon(Icons.Default.Tune)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("ReplayGain", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Apply ReplayGain tags on OpenSubsonic & YaNEGR Music (local files untouched)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (settings.replayGainMode != ReplayGainMode.Off) {
                                            colors.primaryContainer
                                        } else {
                                            colors.surfaceContainerHigh
                                        },
                                        contentColor = if (settings.replayGainMode != ReplayGainMode.Off) {
                                            colors.onPrimaryContainer
                                        } else {
                                            colors.onSurfaceVariant
                                        },
                                    ) {
                                        Text(
                                            text = settings.replayGainMode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                BrowseCategories(
                                    labels = replayGainLabels,
                                    selectedIndex = selectedReplayGainIdx,
                                    showCheckIcon = true,
                                    contentPadding = PaddingValues(0.dp),
                                ) { idx ->
                                    val mode = ReplayGainMode.entries[idx]
                                    if (mode != settings.replayGainMode) {
                                        haptic.click()
                                        onReplayGainModeChange(mode)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "queue-controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("Queue & controls")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            shape = mediaRowShape(0, 1),
                            color = colors.surfaceContainerLow,
                        ) {
                            SettingsToggle(
                                title = "Remember shuffle",
                                subtitle = "Automatically restore shuffle when launching or playing",
                                icon = Icons.Default.Shuffle,
                                checked = settings.rememberShuffle,
                                onChange = onRememberShuffleChange,
                            )
                        }
                        Surface(
                            shape = mediaRowShape(1, 1),
                            color = colors.surfaceContainerLow,
                        ) {
                            SettingsToggle(
                                title = "Touch feedback",
                                subtitle = "Subtle haptic response on buttons and sliders",
                                icon = Icons.Default.Tune,
                                checked = settings.hapticsEnabled,
                                onChange = onHapticsChange,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsLibraryServersPage(
    songCount: Int,
    albumCount: Int,
    artistCount: Int,
    isScanning: Boolean,
    settings: AppSettings,
    serverTrackCacheBytes: Long,
    onRefreshServerTrackCache: () -> Unit,
    onServerTrackCacheMaxMbChange: (Int) -> Unit,
    onClearServerTrackCache: () -> Unit,
    onServerCoverArtMaxSizeChange: (Int) -> Unit,
    subsonicConfig: SubsonicConfig,
    miuiConfig: MiuiConfig,
    onRescanLibrary: () -> Unit,
    onOpenSubsonic: () -> Unit,
    onOpenSubsonicDialog: () -> Unit,
    onOpenMiuiMusic: () -> Unit,
    onOpenMiuiDialog: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    var customCacheDialogOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshServerTrackCache()
    }

    val presetCacheIdx = AppSettings.SERVER_TRACK_CACHE_OPTIONS_MB
        .indexOf(settings.serverTrackCacheMaxMb)
    val isCustomCacheSize = presetCacheIdx < 0
    val customChipIndex = AppSettings.SERVER_TRACK_CACHE_OPTIONS_MB.size
    val cacheLimitLabels = remember(settings.serverTrackCacheMaxMb, isCustomCacheSize) {
        AppSettings.SERVER_TRACK_CACHE_OPTIONS_MB.map(::formatCacheLimitLabel) +
            if (isCustomCacheSize) {
                "Custom (${formatCacheLimitLabel(settings.serverTrackCacheMaxMb)})"
            } else {
                "Custom"
            }
    }
    val selectedCacheLimitIdx = if (isCustomCacheSize) customChipIndex else presetCacheIdx
    val coverSizeLabels = remember {
        AppSettings.SERVER_COVER_ART_SIZE_OPTIONS_PX.map(::formatCoverSizeLabel)
    }
    val selectedCoverSizeIdx = AppSettings.SERVER_COVER_ART_SIZE_OPTIONS_PX
        .indexOf(settings.serverCoverArtMaxSizePx)

    if (customCacheDialogOpen) {
        CustomServerCacheSizeDialog(
            currentMb = settings.serverTrackCacheMaxMb,
            onConfirm = { newMb ->
                customCacheDialogOpen = false
                if (newMb != settings.serverTrackCacheMaxMb) {
                    onServerTrackCacheMaxMbChange(newMb)
                }
            },
            onDismiss = { customCacheDialogOpen = false },
        )
    }

    BrowsePage {
        BrowseBackHeader(
            title = "Library & servers",
            subtitle = "Local audio & streaming servers",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BrowseGutter,
                end = BrowseGutter,
                top = 6.dp,
                bottom = 28.dp + LocalPlayerBottomPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "local-library") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("On this device")
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = colors.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.secondaryContainer,
                                    contentColor = colors.onSecondaryContainer,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.MusicNote, null, Modifier.size(22.dp))
                                    }
                                }
                                Column {
                                    Text("Local music library", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Indexed from MediaStore audio",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LibraryStatPill(
                                    count = songCount,
                                    label = "Songs",
                                    containerColor = Color.Transparent,
                                    contentColor = colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                LibraryStatPill(
                                    count = albumCount,
                                    label = "Albums",
                                    containerColor = Color.Transparent,
                                    contentColor = colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                LibraryStatPill(
                                    count = artistCount,
                                    label = "Artists",
                                    containerColor = Color.Transparent,
                                    contentColor = colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                            Surface(
                                onClick = {
                                    haptic.mediumClick()
                                    onRescanLibrary()
                                },
                                enabled = !isScanning,
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                contentColor = colors.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (isScanning) {
                                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Refresh, null, Modifier.size(20.dp))
                                    }
                                    Text(
                                        text = if (isScanning) "Scanning audio files…" else "Rescan device audio files",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!isScanning) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "servers") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("Music servers")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            shape = mediaRowShape(0, 1),
                            color = colors.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (subsonicConfig.isConfigured) {
                                            colors.primaryContainer
                                        } else {
                                            colors.surfaceContainerHigh
                                        },
                                        contentColor = if (subsonicConfig.isConfigured) {
                                            colors.onPrimaryContainer
                                        } else {
                                            colors.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Subsonic, null, Modifier.size(22.dp))
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "OpenSubsonic",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (subsonicConfig.isConfigured) {
                                                val label = subsonicConfig.serverType.takeIf { it.isNotBlank() } ?: subsonicConfig.displayHost
                                                "Connected · ${subsonicConfig.username} @ $label"
                                            } else {
                                                "Stream from Navidrome, Gonic or Subsonic servers"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = adaptiveTextOverflow(),
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (subsonicConfig.isConfigured) {
                                        Button(
                                            onClick = {
                                                haptic.click()
                                                onOpenSubsonic()
                                            },
                                            shape = CircleShape,
                                        ) {
                                            Text("Open library", maxLines = 1, softWrap = false)
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                haptic.click()
                                                onOpenSubsonicDialog()
                                            },
                                            shape = CircleShape,
                                        ) {
                                            Text("Configure", maxLines = 1, softWrap = false)
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                haptic.click()
                                                onOpenSubsonicDialog()
                                            },
                                            shape = CircleShape,
                                        ) {
                                            Text("Connect server", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = mediaRowShape(1, 1),
                            color = colors.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MiuiLogoBadge(
                                        size = 44.dp,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "YaNEGR Music",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (miuiConfig.isSignedIn) {
                                                "Signed in as ${miuiConfig.username.ifBlank { "user" }} · ${miuiConfig.musicBaseUrl}"
                                            } else {
                                                "Local network service · ${miuiConfig.musicBaseUrl}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = adaptiveTextOverflow(),
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            haptic.click()
                                            onOpenMiuiMusic()
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Open", maxLines = 1, softWrap = false)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.click()
                                            onOpenMiuiDialog()
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text(
                                            if (miuiConfig.isSignedIn) "Account" else "Sign in",
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "server-cache-and-covers") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsHeading("Server cache & covers")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        // Track cache card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = mediaRowShape(0, 1),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SettingsIcon(Icons.Default.MusicNote)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "Server track cache",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            if (settings.serverTrackCacheMaxMb > 0) {
                                                "Used ${formatStorageBytes(serverTrackCacheBytes)} of ${formatCacheLimitLabel(settings.serverTrackCacheMaxMb)}"
                                            } else {
                                                "Caching disabled · ${formatStorageBytes(serverTrackCacheBytes)} on disk"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            haptic.click()
                                            customCacheDialogOpen = true
                                        },
                                        shape = CircleShape,
                                        color = if (settings.serverTrackCacheMaxMb > 0) {
                                            colors.secondaryContainer
                                        } else {
                                            colors.surfaceContainerHigh
                                        },
                                        contentColor = if (settings.serverTrackCacheMaxMb > 0) {
                                            colors.onSecondaryContainer
                                        } else {
                                            colors.onSurfaceVariant
                                        },
                                    ) {
                                        Text(
                                            text = formatCacheLimitLabel(settings.serverTrackCacheMaxMb),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = "Caches streamed OpenSubsonic & YaNEGR Music tracks locally for faster replay and less traffic",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )

                                BrowseCategories(
                                    labels = cacheLimitLabels,
                                    selectedIndex = selectedCacheLimitIdx,
                                    showCheckIcon = true,
                                    reselectableIndex = customChipIndex,
                                    contentPadding = PaddingValues(0.dp),
                                ) { idx ->
                                    if (idx == customChipIndex) {
                                        haptic.click()
                                        customCacheDialogOpen = true
                                    } else {
                                        val maxMb = AppSettings.SERVER_TRACK_CACHE_OPTIONS_MB[idx]
                                        if (maxMb != settings.serverTrackCacheMaxMb) {
                                            haptic.click()
                                            onServerTrackCacheMaxMbChange(maxMb)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.mediumClick()
                                            onClearServerTrackCache()
                                        },
                                        enabled = serverTrackCacheBytes > 0L,
                                        shape = CircleShape,
                                    ) {
                                        Text("Reset cache", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }

                        // Max server cover art size card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = mediaRowShape(1, 1),
                            color = colors.surfaceContainerLow,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SettingsIcon(Icons.Default.Wallpaper)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "Max server cover art size",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Applies only to OpenSubsonic & YaNEGR Music covers; local covers stay at full quality",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer,
                                    ) {
                                        Text(
                                            text = formatCoverSizeLabel(settings.serverCoverArtMaxSizePx),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                BrowseCategories(
                                    labels = coverSizeLabels,
                                    selectedIndex = selectedCoverSizeIdx,
                                    showCheckIcon = true,
                                    contentPadding = PaddingValues(0.dp),
                                ) { idx ->
                                    val px = AppSettings.SERVER_COVER_ART_SIZE_OPTIONS_PX[idx]
                                    if (px != settings.serverCoverArtMaxSizePx) {
                                        haptic.click()
                                        onServerCoverArtMaxSizeChange(px)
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

private fun formatCacheLimitLabel(maxMb: Int): String = when {
    maxMb <= 0 -> "Off"
    maxMb >= 1024 && maxMb % 1024 == 0 -> "${maxMb / 1024} GB"
    else -> "$maxMb MB"
}

@Composable
private fun CustomServerCacheSizeDialog(
    currentMb: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalAppHaptics.current
    var input by rememberSaveable {
        mutableStateOf(if (currentMb > 0) currentMb.toString() else "")
    }
    val parsedMb = input.toIntOrNull()
    val isOutOfRange = parsedMb != null && parsedMb > AppSettings.MAX_SERVER_TRACK_CACHE_MB
    val isValid = parsedMb != null && parsedMb in 0..AppSettings.MAX_SERVER_TRACK_CACHE_MB

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom cache size") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set the maximum disk cache size for streamed server tracks (0 MB to disable, up to ${AppSettings.MAX_SERVER_TRACK_CACHE_MB} MB).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        input = raw.filter(Char::isDigit).take(6)
                    },
                    label = { Text("Cache limit") },
                    placeholder = { Text("512") },
                    suffix = { Text("MB") },
                    singleLine = true,
                    isError = isOutOfRange,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        val hint = when {
                            isOutOfRange -> "Maximum allowed is ${AppSettings.MAX_SERVER_TRACK_CACHE_MB} MB"
                            parsedMb == 0 -> "0 MB disables server track caching"
                            parsedMb != null && parsedMb >= 1024 -> {
                                val gb = parsedMb / 1024.0
                                if (parsedMb % 1024 == 0) {
                                    "${parsedMb / 1024} GB"
                                } else {
                                    String.format(java.util.Locale.US, "≈ %.2f GB", gb)
                                }
                            }
                            else -> "Enter size in megabytes"
                        }
                        Text(hint)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = parsedMb ?: return@Button
                    haptic.click()
                    onConfirm(value.coerceIn(0, AppSettings.MAX_SERVER_TRACK_CACHE_MB))
                },
                enabled = isValid,
                shape = CircleShape,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.click()
                    onDismiss()
                },
            ) {
                Text("Cancel")
            }
        },
    )
}

private fun formatCoverSizeLabel(maxSizePx: Int): String =
    if (maxSizePx <= 0) "Original" else "$maxSizePx px"

private fun formatStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
        mb >= 0.1 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        else -> "${kb.roundToInt().coerceAtLeast(1)} KB"
    }
}

@Composable
private fun AppearanceCard(
    settings: AppSettings,
    onThemeChange: (AppThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onOpenCustomColorPicker: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val usingDynamic = dynamicSupported && settings.dynamicColors
    val modeLabel = when (settings.themeMode) {
        AppThemeMode.System -> "Following device theme"
        AppThemeMode.Light -> "Light theme"
        AppThemeMode.Dark -> "Dark theme"
    }
    val paletteSummary = when {
        usingDynamic -> "Wallpaper colors"
        settings.colorPalette == AppColorPalette.Custom -> "Custom #${formatHexRgb(settings.customPrimaryColor)}"
        else -> settings.colorPalette.label
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Appearance",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "$modeLabel · $paletteSummary",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }

                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        ThemeChoice(
                            mode = mode,
                            selected = settings.themeMode == mode,
                            modifier = Modifier.weight(1f).widthIn(min = 80.dp),
                            onClick = {
                                haptic.click()
                                onThemeChange(mode)
                            },
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = settings.dynamicColors,
                            enabled = dynamicSupported,
                            role = Role.Switch,
                            onValueChange = {
                                haptic.click()
                                onDynamicColorsChange(it)
                            },
                        )
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Wallpaper colors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (dynamicSupported) {
                                "Use system Material You palette"
                            } else {
                                "Material You color theme is available on Android 12 and later"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = usingDynamic,
                        enabled = dynamicSupported,
                        onCheckedChange = null,
                    )
                }

                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                // App-only color palette & custom color picker (no background shape)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "App color theme",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (usingDynamic) {
                                    "Pick a palette to override wallpaper colors"
                                } else if (settings.colorPalette == AppColorPalette.Custom) {
                                    "Custom palette · #${formatHexRgb(settings.customPrimaryColor)}"
                                } else {
                                    "${settings.colorPalette.label} palette · app only"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = adaptiveMaxLines(),
                                overflow = adaptiveTextOverflow(),
                            )
                        }
                        Surface(
                            onClick = {
                                haptic.click()
                                onOpenCustomColorPicker()
                            },
                            shape = CircleShape,
                            color = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Default.Edit, null, Modifier.size(14.dp))
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppColorPalette.entries.forEach { palette ->
                            val isCustom = palette == AppColorPalette.Custom
                            val selected = !usingDynamic && settings.colorPalette == palette
                            val primaryColor = if (isCustom) {
                                Color(settings.customPrimaryColor)
                            } else {
                                Color(palette.primaryArgb)
                            }
                            val secondaryColor = if (isCustom) {
                                Color(settings.customSecondaryColor ?: autoSecondaryArgb(settings.customPrimaryColor))
                            } else {
                                Color(palette.secondaryArgb)
                            }
                            val tertiaryColor = if (isCustom) {
                                Color(settings.customTertiaryColor ?: autoTertiaryArgb(settings.customPrimaryColor))
                            } else {
                                Color(palette.tertiaryArgb)
                            }

                            ColorPaletteSwatch(
                                label = palette.label,
                                primary = primaryColor,
                                secondary = secondaryColor,
                                tertiary = tertiaryColor,
                                selected = selected,
                                isCustom = isCustom,
                                onClick = {
                                    haptic.click()
                                    if (isCustom) {
                                        onOpenCustomColorPicker()
                                    } else {
                                        onColorPaletteChange(palette)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

private val CustomRingBrush = Brush.sweepGradient(
    colors = listOf(
        Color(0xFFEF4444),
        Color(0xFFF59E0B),
        Color(0xFF10B981),
        Color(0xFF06B6D4),
        Color(0xFF3B82F6),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFFEF4444),
    ),
)

@Composable
private fun ColorPaletteSwatch(
    label: String,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    selected: Boolean,
    isCustom: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val outerRadius = size.minDimension / 2f
                val ringWidth = 2.5.dp.toPx()
                val innerInset = if (selected || isCustom) 4.dp.toPx() else 1.5.dp.toPx()
                val innerSize = Size(
                    width = size.width - (innerInset * 2f),
                    height = size.height - (innerInset * 2f),
                )
                val innerTopLeft = Offset(innerInset, innerInset)

                // Top semicircle: Primary
                drawArc(
                    color = primary,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = innerTopLeft,
                    size = innerSize,
                )
                // Bottom-left quarter: Secondary
                drawArc(
                    color = secondary,
                    startAngle = 90f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = innerTopLeft,
                    size = innerSize,
                )
                // Bottom-right quarter: Tertiary
                drawArc(
                    color = tertiary,
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = innerTopLeft,
                    size = innerSize,
                )

                if (selected) {
                    drawCircle(
                        color = colors.primary,
                        radius = outerRadius - (ringWidth / 2f),
                        style = Stroke(width = ringWidth),
                    )
                } else if (isCustom) {
                    drawCircle(
                        brush = CustomRingBrush,
                        radius = outerRadius - (ringWidth / 2f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface,
                    contentColor = colors.primary,
                    modifier = Modifier.size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            } else if (isCustom) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface.copy(alpha = 0.88f),
                    contentColor = colors.onSurface,
                    modifier = Modifier.size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = adaptiveTextOverflow(),
        )
    }
}

@Composable
private fun ThemeChoice(mode: AppThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) colors.surface else colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Column(
            Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemePreview(mode, Modifier.fillMaxWidth().height(76.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (selected) Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = colors.primary)
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun ThemePreview(mode: AppThemeMode, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.clip(RoundedCornerShape(12.dp))) {
        val width = size.width
        val height = size.height
        val dark = Color(0xFF222228)
        val light = Color(0xFFF6F4F9)
        val darkMode = mode == AppThemeMode.Dark
        drawRect(if (darkMode) dark else light)
        if (mode == AppThemeMode.System) drawRect(dark, topLeft = Offset(width / 2, 0f))
        drawRoundRect(
            color = accent.copy(alpha = 0.70f),
            topLeft = Offset(width * 0.14f, height * 0.14f),
            size = Size(width * 0.72f, height * 0.34f),
            cornerRadius = CornerRadius(7.dp.toPx()),
        )
        for (line in 0..1) {
            drawRoundRect(
                color = Color(0xFF92919C).copy(alpha = 0.55f),
                topLeft = Offset(width * 0.16f, height * (0.60f + (line * 0.12f))),
                size = Size(width * if (line == 0) 0.65f else 0.42f, height * 0.04f),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
        drawRoundRect(
            color = accent,
            topLeft = Offset(width * 0.12f, height * 0.83f),
            size = Size(width * 0.76f, height * 0.07f),
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val haptic = LocalAppHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = {
                    haptic.click()
                    onChange(it)
                },
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsIcon(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.padding(10.dp).size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun LibraryStatPill(
    count: Int,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f),
            )
        }
    }
}
