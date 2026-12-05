package com.fcs.startune.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.fcs.startune.player.EqualizerAudioProcessor

enum class AppThemeMode(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark"),
}

enum class ReplayGainMode(val label: String) {
    Off("Off"),
    Track("Track"),
    Album("Album"),
}

enum class AppColorPalette(
    val label: String,
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val tertiaryArgb: Int,
    val isMonochrome: Boolean = false,
) {
    KokosExpress("StarTune", 0xFF1BD78A.toInt(), 0xFF3A7D64.toInt(), 0xFF0EA5B7.toInt()),
    Violet("Violet", 0xFF6750A4.toInt(), 0xFF625B71.toInt(), 0xFF7D5260.toInt()),
    Ocean("Ocean", 0xFF2563EB.toInt(), 0xFF4F6F9F.toInt(), 0xFF0EA5E9.toInt()),
    Teal("Teal", 0xFF0D9488.toInt(), 0xFF4A7873.toInt(), 0xFF06B6D4.toInt()),
    Emerald("Emerald", 0xFF16A34A.toInt(), 0xFF4F7A5B.toInt(), 0xFF84CC16.toInt()),
    Amber("Amber", 0xFFD97706.toInt(), 0xFF8A6A4B.toInt(), 0xFFEA580C.toInt()),
    Rose("Rose", 0xFFDB2777.toInt(), 0xFF86586D.toInt(), 0xFFA855F7.toInt()),
    Monochrome("Mono", 0xFF52525B.toInt(), 0xFF71717A.toInt(), 0xFF3F3F46.toInt(), isMonochrome = true),
    Custom("Custom", 0xFF1BD78A.toInt(), 0xFF3A7D64.toInt(), 0xFF0EA5B7.toInt()),
}

/**
 * Lightweight in-process mirror for server cover art max size so Coil interceptors and
 * server clients can read the latest setting without per-request SharedPreferences I/O.
 */
object ServerCoverArtPolicy {
    @Volatile
    var maxSizePx: Int = AppSettings.DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.System,
    val dynamicColors: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.KokosExpress,
    val customPrimaryColor: Int = AppColorPalette.KokosExpress.primaryArgb,
    val customSecondaryColor: Int? = null,
    val customTertiaryColor: Int? = null,
    val hapticsEnabled: Boolean = true,
    val sleepTimerFadeOut: Boolean = true,
    val blurPlayerBackground: Boolean = true,
    val rememberShuffle: Boolean = false,
    val playerUiScale: Float = DEFAULT_PLAYER_UI_SCALE,
    val wrapLongText: Boolean = true,
    val albumGridColumns: Int = DEFAULT_ALBUM_GRID_COLUMNS,
    val replayGainMode: ReplayGainMode = ReplayGainMode.Off,
    val serverTrackCacheMaxMb: Int = DEFAULT_SERVER_TRACK_CACHE_MAX_MB,
    val serverCoverArtMaxSizePx: Int = DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX,
    val equalizerEnabled: Boolean = false,
    val equalizerPreampDb: Float = 0f,
    val equalizerBandGains: List<Float> = EqualizerAudioProcessor.FLAT_GAINS,
) {
    companion object {
        const val MIN_PLAYER_UI_SCALE = 0.80f
        const val MAX_PLAYER_UI_SCALE = 1.20f
        const val DEFAULT_PLAYER_UI_SCALE = 1.00f
        const val MIN_ALBUM_GRID_COLUMNS = 1
        const val MAX_ALBUM_GRID_COLUMNS = 4
        const val DEFAULT_ALBUM_GRID_COLUMNS = 3
        val ALBUM_GRID_COLUMN_OPTIONS = listOf(1, 2, 3, 4)

        const val DEFAULT_SERVER_TRACK_CACHE_MAX_MB = 512
        const val MAX_SERVER_TRACK_CACHE_MB = 16384
        val SERVER_TRACK_CACHE_OPTIONS_MB = listOf(0, 128, 256, 512, 1024, 2048)

        const val DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX = 512
        val SERVER_COVER_ART_SIZE_OPTIONS_PX = listOf(256, 512, 768, 1024, 0)
    }
}

internal class AppSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    private val initialCoverSize = preferences.getInt(
        "server_cover_art_max_size_px",
        AppSettings.DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX,
    ).let { saved ->
        if (saved in AppSettings.SERVER_COVER_ART_SIZE_OPTIONS_PX) saved
        else AppSettings.DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX
    }

    init {
        ServerCoverArtPolicy.maxSizePx = initialCoverSize
    }

    private val state = MutableStateFlow(
        AppSettings(
            themeMode = AppThemeMode.entries.firstOrNull {
                it.name == preferences.getString("theme_mode", null)
            } ?: AppThemeMode.System,
            dynamicColors = preferences.getBoolean("dynamic_colors", true),
            colorPalette = AppColorPalette.entries.firstOrNull {
                it.name == preferences.getString("color_palette", null)
            } ?: AppColorPalette.KokosExpress,
            customPrimaryColor = preferences.getInt(
                "custom_primary_color",
                AppColorPalette.KokosExpress.primaryArgb,
            ),
            customSecondaryColor = preferences.getInt("custom_secondary_color", 0)
                .takeIf { it != 0 },
            customTertiaryColor = preferences.getInt("custom_tertiary_color", 0)
                .takeIf { it != 0 },
            hapticsEnabled = preferences.getBoolean("haptics_enabled", true),
            sleepTimerFadeOut = preferences.getBoolean("sleep_timer_fade_out", true),
            blurPlayerBackground = preferences.getBoolean("blur_player_background", true),
            rememberShuffle = preferences.getBoolean("remember_shuffle", false),
            playerUiScale = preferences.getFloat("player_ui_scale", AppSettings.DEFAULT_PLAYER_UI_SCALE)
                .coerceIn(AppSettings.MIN_PLAYER_UI_SCALE, AppSettings.MAX_PLAYER_UI_SCALE),
            wrapLongText = preferences.getBoolean("wrap_long_text", true),
            albumGridColumns = preferences.getInt("album_grid_columns", AppSettings.DEFAULT_ALBUM_GRID_COLUMNS)
                .coerceIn(AppSettings.MIN_ALBUM_GRID_COLUMNS, AppSettings.MAX_ALBUM_GRID_COLUMNS),
            replayGainMode = ReplayGainMode.entries.firstOrNull {
                it.name == preferences.getString("replay_gain_mode", null)
            } ?: ReplayGainMode.Off,
            serverTrackCacheMaxMb = preferences.getInt(
                "server_track_cache_max_mb",
                AppSettings.DEFAULT_SERVER_TRACK_CACHE_MAX_MB,
            ).coerceIn(0, AppSettings.MAX_SERVER_TRACK_CACHE_MB),
            serverCoverArtMaxSizePx = initialCoverSize,
            equalizerEnabled = preferences.getBoolean("equalizer_enabled", false),
            equalizerPreampDb = preferences.getFloat("equalizer_preamp_db", 0f)
                .coerceIn(EqualizerAudioProcessor.MIN_GAIN_DB, EqualizerAudioProcessor.MAX_GAIN_DB),
            equalizerBandGains = decodeBandGains(preferences.getString("equalizer_band_gains", null)),
        ),
    )
    val settings = state.asStateFlow()

    fun setTheme(mode: AppThemeMode) {
        preferences.edit().putString("theme_mode", mode.name).apply()
        state.value = state.value.copy(themeMode = mode)
    }

    fun setDynamicColors(enabled: Boolean) {
        preferences.edit().putBoolean("dynamic_colors", enabled).apply()
        state.value = state.value.copy(dynamicColors = enabled)
    }

    fun setColorPalette(palette: AppColorPalette) {
        preferences.edit()
            .putString("color_palette", palette.name)
            .putBoolean("dynamic_colors", false)
            .apply()
        state.value = state.value.copy(
            colorPalette = palette,
            dynamicColors = false,
        )
    }

    fun setCustomColors(primary: Int, secondary: Int?, tertiary: Int?) {
        val opaquePrimary = primary or 0xFF000000.toInt()
        val opaqueSecondary = secondary?.let { it or 0xFF000000.toInt() }
        val opaqueTertiary = tertiary?.let { it or 0xFF000000.toInt() }
        preferences.edit()
            .putString("color_palette", AppColorPalette.Custom.name)
            .putBoolean("dynamic_colors", false)
            .putInt("custom_primary_color", opaquePrimary)
            .putInt("custom_secondary_color", opaqueSecondary ?: 0)
            .putInt("custom_tertiary_color", opaqueTertiary ?: 0)
            .apply()
        state.value = state.value.copy(
            colorPalette = AppColorPalette.Custom,
            dynamicColors = false,
            customPrimaryColor = opaquePrimary,
            customSecondaryColor = opaqueSecondary,
            customTertiaryColor = opaqueTertiary,
        )
    }

    fun setHaptics(enabled: Boolean) {
        preferences.edit().putBoolean("haptics_enabled", enabled).apply()
        state.value = state.value.copy(hapticsEnabled = enabled)
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        preferences.edit().putBoolean("sleep_timer_fade_out", enabled).apply()
        state.value = state.value.copy(sleepTimerFadeOut = enabled)
    }

    fun setBlurPlayerBackground(enabled: Boolean) {
        preferences.edit().putBoolean("blur_player_background", enabled).apply()
        state.value = state.value.copy(blurPlayerBackground = enabled)
    }

    fun setRememberShuffle(enabled: Boolean) {
        preferences.edit().putBoolean("remember_shuffle", enabled).apply()
        state.value = state.value.copy(rememberShuffle = enabled)
    }

    fun setPlayerUiScale(scale: Float) {
        val clamped = scale.coerceIn(AppSettings.MIN_PLAYER_UI_SCALE, AppSettings.MAX_PLAYER_UI_SCALE)
        preferences.edit().putFloat("player_ui_scale", clamped).apply()
        state.value = state.value.copy(playerUiScale = clamped)
    }

    fun setWrapLongText(enabled: Boolean) {
        preferences.edit().putBoolean("wrap_long_text", enabled).apply()
        state.value = state.value.copy(wrapLongText = enabled)
    }

    fun setAlbumGridColumns(columns: Int) {
        val clamped = columns.coerceIn(AppSettings.MIN_ALBUM_GRID_COLUMNS, AppSettings.MAX_ALBUM_GRID_COLUMNS)
        preferences.edit().putInt("album_grid_columns", clamped).apply()
        state.value = state.value.copy(albumGridColumns = clamped)
    }

    fun setReplayGainMode(mode: ReplayGainMode) {
        preferences.edit().putString("replay_gain_mode", mode.name).apply()
        state.value = state.value.copy(replayGainMode = mode)
    }

    fun setServerTrackCacheMaxMb(maxMb: Int) {
        val clamped = maxMb.coerceIn(0, AppSettings.MAX_SERVER_TRACK_CACHE_MB)
        preferences.edit().putInt("server_track_cache_max_mb", clamped).apply()
        state.value = state.value.copy(serverTrackCacheMaxMb = clamped)
    }

    fun setServerCoverArtMaxSizePx(maxSizePx: Int) {
        val normalized = if (maxSizePx in AppSettings.SERVER_COVER_ART_SIZE_OPTIONS_PX) {
            maxSizePx
        } else {
            AppSettings.DEFAULT_SERVER_COVER_ART_MAX_SIZE_PX
        }
        ServerCoverArtPolicy.maxSizePx = normalized
        preferences.edit().putInt("server_cover_art_max_size_px", normalized).apply()
        state.value = state.value.copy(serverCoverArtMaxSizePx = normalized)
    }

    fun setEqualizer(enabled: Boolean, preampDb: Float, bandGains: List<Float>) {
        val clampedPreamp = preampDb.coerceIn(
            EqualizerAudioProcessor.MIN_GAIN_DB,
            EqualizerAudioProcessor.MAX_GAIN_DB,
        )
        val normalizedBands = List(EqualizerAudioProcessor.BAND_COUNT) { index ->
            bandGains.getOrElse(index) { 0f }
                .takeIf { it.isFinite() }
                ?.coerceIn(EqualizerAudioProcessor.MIN_GAIN_DB, EqualizerAudioProcessor.MAX_GAIN_DB)
                ?: 0f
        }
        preferences.edit()
            .putBoolean("equalizer_enabled", enabled)
            .putFloat("equalizer_preamp_db", clampedPreamp)
            .putString("equalizer_band_gains", normalizedBands.joinToString(",") { "%.2f".format(java.util.Locale.US, it) })
            .apply()
        state.value = state.value.copy(
            equalizerEnabled = enabled,
            equalizerPreampDb = clampedPreamp,
            equalizerBandGains = normalizedBands,
        )
    }

    fun getSavedShuffleEnabled(): Boolean =
        preferences.getBoolean("saved_shuffle_enabled", false)

    fun setSavedShuffleEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("saved_shuffle_enabled", enabled).apply()
    }

    companion object {
        private fun decodeBandGains(raw: String?): List<Float> {
            if (raw.isNullOrBlank()) return EqualizerAudioProcessor.FLAT_GAINS
            val parts = raw.split(',')
            if (parts.size != EqualizerAudioProcessor.BAND_COUNT) return EqualizerAudioProcessor.FLAT_GAINS
            return List(EqualizerAudioProcessor.BAND_COUNT) { index ->
                parts[index].trim().toFloatOrNull()
                    ?.takeIf { it.isFinite() }
                    ?.coerceIn(EqualizerAudioProcessor.MIN_GAIN_DB, EqualizerAudioProcessor.MAX_GAIN_DB)
                    ?: 0f
            }
        }
    }
}
