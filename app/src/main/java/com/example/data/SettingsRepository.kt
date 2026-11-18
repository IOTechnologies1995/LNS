package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CaptureFormat
import com.example.model.ControlHandedness
import com.example.model.FilmFilter
import com.example.model.FocusPeakingColor
import com.example.model.GridOverlayType
import com.example.model.PeakingSensitivity
import com.example.model.ShootMode
import com.example.model.VideoFpsOption
import com.example.model.VideoQualityOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lnsDataStore: DataStore<Preferences> by preferencesDataStore(name = "lns_preferences")

data class PersistedSettings(
    val shootMode: ShootMode = ShootMode.PRO_PHOTO,
    val captureFormat: CaptureFormat = CaptureFormat.JPEG,
    val gridOverlay: GridOverlayType = GridOverlayType.THIRDS,
    val histogramEnabled: Boolean = true,
    val focusPeakingEnabled: Boolean = false,
    val focusPeakingColor: FocusPeakingColor = FocusPeakingColor.AMBER,
    val peakingSensitivity: PeakingSensitivity = PeakingSensitivity.MEDIUM,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD,
    val videoFps: VideoFpsOption = VideoFpsOption.FPS_30,
    val hapticsEnabled: Boolean = true,
    val metadataLoggingEnabled: Boolean = true,
    val controlHandedness: ControlHandedness = ControlHandedness.LEFT,
    val filmFilter: FilmFilter = FilmFilter.NONE,
    val qrScannerEnabled: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SHOOT_MODE = stringPreferencesKey("shoot_mode")
        val CAPTURE_FORMAT = stringPreferencesKey("capture_format")
        val GRID_OVERLAY = stringPreferencesKey("grid_overlay")
        val HISTOGRAM_ENABLED = booleanPreferencesKey("histogram_enabled")
        val FOCUS_PEAKING_ENABLED = booleanPreferencesKey("focus_peaking_enabled")
        val PEAKING_COLOR = stringPreferencesKey("peaking_color")
        val PEAKING_SENSITIVITY = stringPreferencesKey("peaking_sensitivity")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val VIDEO_FPS = stringPreferencesKey("video_fps")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val METADATA_LOGGING_ENABLED = booleanPreferencesKey("metadata_logging_enabled")
        val CONTROL_HANDEDNESS = stringPreferencesKey("control_handedness")
        val FILM_FILTER = stringPreferencesKey("film_filter")
        val QR_SCANNER_ENABLED = booleanPreferencesKey("qr_scanner_enabled")
    }

    val settingsFlow: Flow<PersistedSettings> = context.lnsDataStore.data.map { prefs ->
        PersistedSettings(
            shootMode = prefs[Keys.SHOOT_MODE]?.let { enumOrDefault(it, ShootMode.PRO_PHOTO) }
                ?: ShootMode.PRO_PHOTO,
            captureFormat = prefs[Keys.CAPTURE_FORMAT]?.let { enumOrDefault(it, CaptureFormat.JPEG) }
                ?: CaptureFormat.JPEG,
            gridOverlay = prefs[Keys.GRID_OVERLAY]?.let { enumOrDefault(it, GridOverlayType.THIRDS) }
                ?: GridOverlayType.THIRDS,
            histogramEnabled = prefs[Keys.HISTOGRAM_ENABLED] ?: true,
            focusPeakingEnabled = prefs[Keys.FOCUS_PEAKING_ENABLED] ?: false,
            focusPeakingColor = prefs[Keys.PEAKING_COLOR]?.let { enumOrDefault(it, FocusPeakingColor.AMBER) }
                ?: FocusPeakingColor.AMBER,
            peakingSensitivity = prefs[Keys.PEAKING_SENSITIVITY]?.let { enumOrDefault(it, PeakingSensitivity.MEDIUM) }
                ?: PeakingSensitivity.MEDIUM,
            videoQuality = prefs[Keys.VIDEO_QUALITY]?.let { enumOrDefault(it, VideoQualityOption.FHD) }
                ?: VideoQualityOption.FHD,
            videoFps = prefs[Keys.VIDEO_FPS]?.let { enumOrDefault(it, VideoFpsOption.FPS_30) }
                ?: VideoFpsOption.FPS_30,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            metadataLoggingEnabled = prefs[Keys.METADATA_LOGGING_ENABLED] ?: true,
            controlHandedness = prefs[Keys.CONTROL_HANDEDNESS]?.let { enumOrDefault(it, ControlHandedness.LEFT) }
                ?: ControlHandedness.LEFT,
            filmFilter = prefs[Keys.FILM_FILTER]?.let { enumOrDefault(it, FilmFilter.NONE) }
                ?: FilmFilter.NONE,
            qrScannerEnabled = prefs[Keys.QR_SCANNER_ENABLED] ?: true
        )
    }

    suspend fun setShootMode(mode: ShootMode) {
        context.lnsDataStore.edit { it[Keys.SHOOT_MODE] = mode.name }
    }

    suspend fun setCaptureFormat(format: CaptureFormat) {
        context.lnsDataStore.edit { it[Keys.CAPTURE_FORMAT] = format.name }
    }

    suspend fun setGridOverlay(grid: GridOverlayType) {
        context.lnsDataStore.edit { it[Keys.GRID_OVERLAY] = grid.name }
    }

    suspend fun setHistogramEnabled(enabled: Boolean) {
        context.lnsDataStore.edit { it[Keys.HISTOGRAM_ENABLED] = enabled }
    }

    suspend fun setFocusPeakingEnabled(enabled: Boolean) {
        context.lnsDataStore.edit { it[Keys.FOCUS_PEAKING_ENABLED] = enabled }
    }

    suspend fun setFocusPeakingColor(color: FocusPeakingColor) {
        context.lnsDataStore.edit { it[Keys.PEAKING_COLOR] = color.name }
    }

    suspend fun setPeakingSensitivity(sensitivity: PeakingSensitivity) {
        context.lnsDataStore.edit { it[Keys.PEAKING_SENSITIVITY] = sensitivity.name }
    }

    suspend fun setVideoQuality(quality: VideoQualityOption) {
        context.lnsDataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun setVideoFps(fps: VideoFpsOption) {
        context.lnsDataStore.edit { it[Keys.VIDEO_FPS] = fps.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.lnsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setMetadataLoggingEnabled(enabled: Boolean) {
        context.lnsDataStore.edit { it[Keys.METADATA_LOGGING_ENABLED] = enabled }
    }

    suspend fun setControlHandedness(handedness: ControlHandedness) {
        context.lnsDataStore.edit { it[Keys.CONTROL_HANDEDNESS] = handedness.name }
    }

    suspend fun setFilmFilter(filter: FilmFilter) {
        context.lnsDataStore.edit { it[Keys.FILM_FILTER] = filter.name }
    }

    suspend fun setQrScannerEnabled(enabled: Boolean) {
        context.lnsDataStore.edit { it[Keys.QR_SCANNER_ENABLED] = enabled }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
