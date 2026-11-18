package com.example.model

import android.net.Uri
import android.util.Range
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

enum class ShootMode(val shortLabel: String, val fullLabel: String) {
    CAMCORDER("CAM", "CAMCORDER"),
    PRO_PHOTO("PHOTO", "PRO PHOTO"),
    PRO_VIDEO("VID", "PRO VIDEO");

    val isVideoMode: Boolean
        get() = this == CAMCORDER || this == PRO_VIDEO
}

enum class CaptureFormat(val label: String) {
    JPEG("JPEG"),
    RAW("RAW"),
    RAW_JPEG("RAW+JPG")
}

enum class GridOverlayType(val label: String) {
    OFF("Off"),
    THIRDS("3x3 Thirds"),
    GOLDEN("Golden Ratio"),
    CROSSHAIR("Crosshair"),
    CINEMA_239("2.39:1 Scope")
}

enum class FocusPeakingColor(val label: String, val argb: Int) {
    AMBER("Amber", 0xFFFF9F0A.toInt()),
    CYAN("Cyan", 0xFF00E5FF.toInt()),
    CRIMSON("Crimson", 0xFFFF3B30.toInt()),
    GREEN("Green", 0xFF30D158.toInt())
}

enum class PeakingSensitivity(val label: String, val threshold: Int) {
    LOW("Low", 145),
    MEDIUM("Med", 100),
    HIGH("High", 64)
}

enum class ManualControlType(val label: String) {
    NONE("NONE"),
    EV("EV"),
    ISO("ISO"),
    SHUTTER("SS")
}

enum class VideoQualityOption(val label: String) {
    UHD("4K UHD"),
    FHD("1080p FHD"),
    HD("720p HD")
}

enum class VideoFpsOption(val fps: Int, val label: String) {
    FPS_24(24, "24p"),
    FPS_30(30, "30p"),
    FPS_60(60, "60p")
}

enum class ControlHandedness(val label: String) {
    LEFT("Left Side"),
    RIGHT("Right Side")
}

enum class FilmFilter(val label: String, val shortLabel: String, val badgeCode: String) {
    NONE("None", "CLEAN", "CLEAN"),
    FILM_35MM("35mm", "35MM", "35MM • 400"),
    FILM_16MM("16mm", "16MM", "16MM • 500T"),
    SUPER_8MM("Super 8mm", "SUP 8", "S8 • 40D"),
    POLAROID_FRAME("Polaroid Frame", "POLA", "LNS • INSTANT")
}

enum class QrPayloadType(val badgeLabel: String) {
    URL("URL"),
    WIFI("WI-FI"),
    EMAIL("EMAIL"),
    PHONE("PHONE"),
    SMS("SMS"),
    GEO("LOC"),
    TEXT("QR")
}

@Immutable
data class QrScanResult(
    val rawValue: String,
    val displayText: String,
    val type: QrPayloadType,
    val actionUri: String? = null,
    val wifiSsid: String? = null,
    val wifiPassword: String? = null,
    val detectedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class CameraHardwareCapabilities(
    val cameraId: String = "0",
    val isBackCamera: Boolean = true,
    val isoRange: Range<Int> = Range(50, 3200),
    val shutterRangeNs: Range<Long> = Range(125_000L, 500_000_000L),
    val evIndexRange: Range<Int> = Range(-12, 12),
    val evStep: Float = 1f / 3f,
    val minZoom: Float = 1f,
    val maxZoom: Float = 8f,
    val supportsRaw: Boolean = false,
    val supportsRawJpeg: Boolean = false,
    val supportsManualSensor: Boolean = true,
    val focalLengthMm: Float = 24f,
    val physicalFocalLengthMm: Float = 4.7f,
    val aperture: Float = 1.8f,
    val availableQualities: List<VideoQualityOption> = listOf(VideoQualityOption.FHD, VideoQualityOption.HD)
)

@Immutable
data class LiveTelemetry(
    val iso: Int = 100,
    val shutterNs: Long = 16_666_666L,
    val focalLengthMm: Float = 4.7f,
    val aperture: Float = 1.8f,
    val focusDistanceDiopters: Float = 0f,
    val aeState: String = "CONVERGED",
    val afState: String = "LOCKED",
    val frameTimestampNs: Long = 0L
)

@Immutable
data class HistogramData(
    val lumaBins: FloatArray = FloatArray(64),
    val redBins: FloatArray = FloatArray(64),
    val greenBins: FloatArray = FloatArray(64),
    val blueBins: FloatArray = FloatArray(64),
    val shadowClipPct: Float = 0f,
    val highlightClipPct: Float = 0f,
    val meanLumaPct: Float = 50f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramData) return false
        return shadowClipPct == other.shadowClipPct &&
            highlightClipPct == other.highlightClipPct &&
            meanLumaPct == other.meanLumaPct &&
            lumaBins.contentEquals(other.lumaBins)
    }

    override fun hashCode(): Int {
        var result = lumaBins.contentHashCode()
        result = 31 * result + shadowClipPct.hashCode()
        result = 31 * result + highlightClipPct.hashCode()
        return result
    }
}

data class CaptureLogEntry(
    val id: String,
    val timestampIso: String,
    val epochMs: Long,
    val mode: ShootMode,
    val formatLabel: String,
    val fileName: String,
    val mediaUriString: String?,
    val cameraId: String,
    val lensFacing: String,
    val iso: Int,
    val isManualExposure: Boolean,
    val shutterNs: Long,
    val shutterLabel: String,
    val evCompensationStops: Float,
    val aperture: Float,
    val focalLengthMm: Float,
    val zoomRatio: Float,
    val focusDistanceDiopters: Float,
    val resolutionLabel: String,
    val fps: Int?,
    val durationMs: Long?,
    val fileSizeBytes: Long?,
    val meanLumaPct: Float,
    val shadowClipPct: Float,
    val highlightClipPct: Float,
    val aeState: String,
    val afState: String,
    val filmFilter: FilmFilter = FilmFilter.NONE,
    val exifSummary: Map<String, String> = emptyMap()
) {
    fun toJsonObject(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("timestampIso", timestampIso)
        obj.put("epochMs", epochMs)
        obj.put("mode", mode.name)
        obj.put("formatLabel", formatLabel)
        obj.put("fileName", fileName)
        obj.put("mediaUriString", mediaUriString ?: JSONObject.NULL)
        obj.put("cameraId", cameraId)
        obj.put("lensFacing", lensFacing)
        obj.put("iso", iso)
        obj.put("isManualExposure", isManualExposure)
        obj.put("shutterNs", shutterNs)
        obj.put("shutterLabel", shutterLabel)
        obj.put("evCompensationStops", evCompensationStops.toDouble())
        obj.put("aperture", aperture.toDouble())
        obj.put("focalLengthMm", focalLengthMm.toDouble())
        obj.put("zoomRatio", zoomRatio.toDouble())
        obj.put("focusDistanceDiopters", focusDistanceDiopters.toDouble())
        obj.put("resolutionLabel", resolutionLabel)
        obj.put("fps", fps ?: JSONObject.NULL)
        obj.put("durationMs", durationMs ?: JSONObject.NULL)
        obj.put("fileSizeBytes", fileSizeBytes ?: JSONObject.NULL)
        obj.put("meanLumaPct", meanLumaPct.toDouble())
        obj.put("shadowClipPct", shadowClipPct.toDouble())
        obj.put("highlightClipPct", highlightClipPct.toDouble())
        obj.put("aeState", aeState)
        obj.put("afState", afState)
        obj.put("filmFilter", filmFilter.name)
        val exifJson = JSONObject()
        exifSummary.forEach { (k, v) -> exifJson.put(k, v) }
        obj.put("exifSummary", exifJson)
        return obj
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): CaptureLogEntry {
            val exifMap = mutableMapOf<String, String>()
            val exifObj = obj.optJSONObject("exifSummary")
            if (exifObj != null) {
                val keys = exifObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    exifMap[key] = exifObj.optString(key, "")
                }
            }
            return CaptureLogEntry(
                id = obj.optString("id"),
                timestampIso = obj.optString("timestampIso"),
                epochMs = obj.optLong("epochMs"),
                mode = runCatching { ShootMode.valueOf(obj.optString("mode")) }.getOrDefault(ShootMode.PRO_PHOTO),
                formatLabel = obj.optString("formatLabel", "JPEG"),
                fileName = obj.optString("fileName", ""),
                mediaUriString = if (obj.isNull("mediaUriString")) null else obj.optString("mediaUriString"),
                cameraId = obj.optString("cameraId", "0"),
                lensFacing = obj.optString("lensFacing", "BACK"),
                iso = obj.optInt("iso", 100),
                isManualExposure = obj.optBoolean("isManualExposure", false),
                shutterNs = obj.optLong("shutterNs", 16_666_666L),
                shutterLabel = obj.optString("shutterLabel", "1/60"),
                evCompensationStops = obj.optDouble("evCompensationStops", 0.0).toFloat(),
                aperture = obj.optDouble("aperture", 1.8).toFloat(),
                focalLengthMm = obj.optDouble("focalLengthMm", 4.7).toFloat(),
                zoomRatio = obj.optDouble("zoomRatio", 1.0).toFloat(),
                focusDistanceDiopters = obj.optDouble("focusDistanceDiopters", 0.0).toFloat(),
                resolutionLabel = obj.optString("resolutionLabel", "Auto"),
                fps = if (obj.isNull("fps")) null else obj.optInt("fps"),
                durationMs = if (obj.isNull("durationMs")) null else obj.optLong("durationMs"),
                fileSizeBytes = if (obj.isNull("fileSizeBytes")) null else obj.optLong("fileSizeBytes"),
                meanLumaPct = obj.optDouble("meanLumaPct", 50.0).toFloat(),
                shadowClipPct = obj.optDouble("shadowClipPct", 0.0).toFloat(),
                highlightClipPct = obj.optDouble("highlightClipPct", 0.0).toFloat(),
                aeState = obj.optString("aeState", "CONVERGED"),
                afState = obj.optString("afState", "LOCKED"),
                filmFilter = runCatching {
                    FilmFilter.valueOf(obj.optString("filmFilter", FilmFilter.NONE.name))
                }.getOrDefault(FilmFilter.NONE),
                exifSummary = exifMap
            )
        }

        fun listToJsonString(entries: List<CaptureLogEntry>): String {
            val array = JSONArray()
            entries.forEach { array.put(it.toJsonObject()) }
            return array.toString(2)
        }
    }
}

object CameraFormatters {
    val standardIsoStops = listOf(
        50, 64, 80, 100, 125, 160, 200, 250, 320, 400,
        500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400
    )

    val standardShutterStopsNs = listOf(
        125_000L,       // 1/8000
        250_000L,       // 1/4000
        500_000L,       // 1/2000
        1_000_000L,     // 1/1000
        2_000_000L,     // 1/500
        4_000_000L,     // 1/250
        8_000_000L,     // 1/125
        10_000_000L,    // 1/100
        16_666_667L,    // 1/60
        20_000_000L,    // 1/50
        20_833_333L,    // 1/48
        33_333_333L,    // 1/30
        41_666_667L,    // 1/24
        66_666_667L,    // 1/15
        125_000_000L,   // 1/8
        250_000_000L,   // 1/4
        500_000_000L,   // 1/2
        1_000_000_000L  // 1"
    )

    fun formatShutterSpeed(ns: Long): String {
        if (ns <= 0L) return "1/60"
        val seconds = ns / 1_000_000_000.0
        return if (seconds >= 0.45) {
            if (seconds >= 0.95) {
                String.format(Locale.US, "%.1f\"", seconds).replace(".0\"", "\"")
            } else {
                "1/${(1.0 / seconds).roundToInt()}"
            }
        } else {
            val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/$denom"
        }
    }

    fun formatEv(stops: Float): String {
        val rounded = (stops * 10f).roundToInt() / 10f
        return when {
            rounded > 0.05f -> String.format(Locale.US, "+%.1f", rounded)
            rounded < -0.05f -> String.format(Locale.US, "%.1f", rounded)
            else -> "0.0"
        }
    }

    fun formatTimecode(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatFocusDistance(diopters: Float): String {
        if (diopters <= 0.05f) return "INF"
        val meters = 1f / diopters
        return if (meters >= 1f) {
            String.format(Locale.US, "%.1fm", meters)
        } else {
            String.format(Locale.US, "%dcm", (meters * 100f).roundToInt())
        }
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "--"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }
}

data class CameraUiState(
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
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
    val isBackCamera: Boolean = true,
    val capabilities: CameraHardwareCapabilities = CameraHardwareCapabilities(),
    val activeControl: ManualControlType = ManualControlType.NONE,
    val isManualExposure: Boolean = false,
    val manualIso: Int = 200,
    val manualShutterNs: Long = 16_666_667L,
    val evIndex: Int = 0,
    val zoomRatio: Float = 1.0f,
    val telemetry: LiveTelemetry = LiveTelemetry(),
    val histogram: HistogramData = HistogramData(),
    val isRecording: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val audioAmplitude: Float = 0f,
    val isCapturingPhoto: Boolean = false,
    val statusBanner: String? = null,
    val lastCapturedUri: Uri? = null,
    val captureLogs: List<CaptureLogEntry> = emptyList(),
    val isMetadataSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val controlHandedness: ControlHandedness = ControlHandedness.LEFT,
    val filmFilter: FilmFilter = FilmFilter.NONE,
    val isFilmPickerOpen: Boolean = false,
    val qrScannerEnabled: Boolean = true,
    val detectedQr: QrScanResult? = null,
    val isQrDetailExpanded: Boolean = false
)
