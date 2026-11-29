package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraController
import com.example.camera.PhotoCaptureResult
import com.example.camera.VideoFinalizedResult
import com.example.data.MetadataLogger
import com.example.data.SettingsRepository
import com.example.model.CameraFormatters
import com.example.model.CameraHardwareCapabilities
import com.example.model.CameraUiState
import com.example.model.CaptureFormat
import com.example.model.CaptureLogEntry
import com.example.model.ControlHandedness
import com.example.model.FilmFilter
import com.example.model.FocusPeakingColor
import com.example.model.GridOverlayType
import com.example.model.HistogramData
import com.example.model.ManualControlType
import com.example.model.PeakingSensitivity
import com.example.model.QrScanResult
import com.example.model.ShootMode
import com.example.model.VideoFpsOption
import com.example.model.VideoQualityOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val metadataLogger = MetadataLogger(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _peakingBitmap = MutableStateFlow<Bitmap?>(null)
    val peakingBitmap: StateFlow<Bitmap?> = _peakingBitmap.asStateFlow()

    @Volatile
    private var dismissedQrRawValue: String? = null

    private val cameraController = CameraController(
        context = application,
        onCapabilitiesUpdated = { caps ->
            _uiState.update { state ->
                val clampedIso = state.manualIso.coerceIn(caps.isoRange.lower, caps.isoRange.upper)
                val clampedShutter = state.manualShutterNs.coerceIn(
                    caps.shutterRangeNs.lower,
                    caps.shutterRangeNs.upper
                )
                val clampedEv = state.evIndex.coerceIn(caps.evIndexRange.lower, caps.evIndexRange.upper)
                val clampedZoom = state.zoomRatio.coerceIn(caps.minZoom, caps.maxZoom)
                val adjustedQuality = if (caps.availableQualities.contains(state.videoQuality)) {
                    state.videoQuality
                } else {
                    caps.availableQualities.firstOrNull() ?: VideoQualityOption.FHD
                }
                state.copy(
                    capabilities = caps,
                    manualIso = clampedIso,
                    manualShutterNs = clampedShutter,
                    evIndex = clampedEv,
                    zoomRatio = clampedZoom,
                    videoQuality = adjustedQuality
                )
            }
        },
        onTelemetryUpdated = { telemetry ->
            _uiState.update { it.copy(telemetry = telemetry) }
        },
        onHistogramUpdated = { hist ->
            _uiState.update { it.copy(histogram = hist) }
        },
        onPeakingBitmapUpdated = { bmp ->
            _peakingBitmap.value = bmp
        },
        onZoomStateUpdated = { zoom ->
            _uiState.update { it.copy(zoomRatio = zoom) }
        },
        onQrDetected = { qr ->
            handleQrDetected(qr)
        }
    )

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { saved ->
                cameraController.frameAnalyzer.histogramEnabled = saved.histogramEnabled
                cameraController.frameAnalyzer.focusPeakingEnabled = saved.focusPeakingEnabled
                cameraController.frameAnalyzer.peakingColor = saved.focusPeakingColor
                cameraController.frameAnalyzer.peakingSensitivity = saved.peakingSensitivity
                cameraController.frameAnalyzer.qrScannerEnabled = saved.qrScannerEnabled
                cameraController.activeVideoFilmFilter = saved.filmFilter
                if (!saved.focusPeakingEnabled) {
                    _peakingBitmap.value = null
                }
                _uiState.update { state ->
                    state.copy(
                        shootMode = if (state.isRecording) state.shootMode else saved.shootMode,
                        captureFormat = saved.captureFormat,
                        gridOverlay = saved.gridOverlay,
                        histogramEnabled = saved.histogramEnabled,
                        focusPeakingEnabled = saved.focusPeakingEnabled,
                        focusPeakingColor = saved.focusPeakingColor,
                        peakingSensitivity = saved.peakingSensitivity,
                        videoQuality = saved.videoQuality,
                        videoFps = saved.videoFps,
                        hapticsEnabled = saved.hapticsEnabled,
                        metadataLoggingEnabled = saved.metadataLoggingEnabled,
                        controlHandedness = saved.controlHandedness,
                        filmFilter = saved.filmFilter,
                        qrScannerEnabled = saved.qrScannerEnabled,
                        detectedQr = if (saved.qrScannerEnabled) state.detectedQr else null
                    )
                }
            }
        }

        viewModelScope.launch {
            val loadedLogs = metadataLogger.loadLogs()
            _uiState.update { it.copy(captureLogs = loadedLogs) }
        }
    }

    fun updatePermissions(hasCamera: Boolean, hasAudio: Boolean) {
        _uiState.update {
            it.copy(hasCameraPermission = hasCamera, hasAudioPermission = hasAudio)
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val state = _uiState.value
        if (!state.hasCameraPermission) return
        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            shootMode = state.shootMode,
            isBackCamera = state.isBackCamera,
            captureFormat = state.captureFormat,
            videoQuality = state.videoQuality,
            videoFps = state.videoFps,
            filmFilter = state.filmFilter,
            onBindError = { err -> showStatusBanner(err) }
        )
        // Re-apply manual or EV settings right after binding settles
        viewModelScope.launch {
            delay(250L)
            val current = _uiState.value
            cameraController.applyExposureSettings(
                isManual = current.isManualExposure && current.shootMode != ShootMode.CAMCORDER,
                iso = current.manualIso,
                shutterNs = current.manualShutterNs,
                evIndex = current.evIndex
            )
            cameraController.setZoomRatio(current.zoomRatio)
        }
    }

    fun onDisplayRotationChanged(surfaceRotation: Int) {
        cameraController.updateDisplayRotation(surfaceRotation)
    }

    fun onDeviceOrientationChanged(surfaceRotation: Int) {
        cameraController.updateDeviceCaptureRotation(surfaceRotation)
    }

    fun selectShootMode(mode: ShootMode) {
        if (_uiState.value.isRecording) return
        val resetManual = mode == ShootMode.CAMCORDER
        _uiState.update {
            it.copy(
                shootMode = mode,
                isManualExposure = if (resetManual) false else it.isManualExposure,
                activeControl = if (resetManual && it.activeControl != ManualControlType.EV) {
                    ManualControlType.NONE
                } else {
                    it.activeControl
                }
            )
        }
        viewModelScope.launch {
            settingsRepo.setShootMode(mode)
        }
    }

    fun toggleCameraFacing() {
        if (_uiState.value.isRecording) return
        _uiState.update {
            it.copy(
                isBackCamera = !it.isBackCamera,
                zoomRatio = 1.0f
            )
        }
    }

    fun selectManualControl(control: ManualControlType) {
        _uiState.update {
            val next = if (it.activeControl == control) ManualControlType.NONE else control
            it.copy(
                activeControl = next,
                isFilmPickerOpen = if (next != ManualControlType.NONE) false else it.isFilmPickerOpen
            )
        }
    }

    fun toggleFilmPicker() {
        _uiState.update {
            val nextOpen = !it.isFilmPickerOpen
            it.copy(
                isFilmPickerOpen = nextOpen,
                activeControl = if (nextOpen) ManualControlType.NONE else it.activeControl
            )
        }
    }

    fun setEvIndex(index: Int) {
        val caps = _uiState.value.capabilities
        val clamped = index.coerceIn(caps.evIndexRange.lower, caps.evIndexRange.upper)
        _uiState.update {
            it.copy(
                isManualExposure = false,
                evIndex = clamped
            )
        }
        cameraController.applyExposureSettings(
            isManual = false,
            iso = _uiState.value.manualIso,
            shutterNs = _uiState.value.manualShutterNs,
            evIndex = clamped
        )
    }

    fun setManualIso(iso: Int) {
        val state = _uiState.value
        val caps = state.capabilities
        val clamped = iso.coerceIn(caps.isoRange.lower, caps.isoRange.upper)
        // Seed shutter from current live telemetry if switching from Auto AE
        val baseShutter = if (state.isManualExposure) {
            state.manualShutterNs
        } else {
            state.telemetry.shutterNs.coerceIn(caps.shutterRangeNs.lower, caps.shutterRangeNs.upper)
        }
        _uiState.update {
            it.copy(
                isManualExposure = true,
                manualIso = clamped,
                manualShutterNs = baseShutter
            )
        }
        cameraController.applyExposureSettings(
            isManual = true,
            iso = clamped,
            shutterNs = baseShutter,
            evIndex = 0
        )
    }

    fun setManualShutterNs(shutterNs: Long) {
        val state = _uiState.value
        val caps = state.capabilities
        val clamped = shutterNs.coerceIn(caps.shutterRangeNs.lower, caps.shutterRangeNs.upper)
        val baseIso = if (state.isManualExposure) {
            state.manualIso
        } else {
            state.telemetry.iso.coerceIn(caps.isoRange.lower, caps.isoRange.upper)
        }
        _uiState.update {
            it.copy(
                isManualExposure = true,
                manualIso = baseIso,
                manualShutterNs = clamped
            )
        }
        cameraController.applyExposureSettings(
            isManual = true,
            iso = baseIso,
            shutterNs = clamped,
            evIndex = 0
        )
    }

    fun resetToAutoExposure() {
        _uiState.update {
            it.copy(
                isManualExposure = false,
                evIndex = 0
            )
        }
        cameraController.applyExposureSettings(
            isManual = false,
            iso = _uiState.value.manualIso,
            shutterNs = _uiState.value.manualShutterNs,
            evIndex = 0
        )
    }

    fun setZoomRatio(ratio: Float) {
        val caps = _uiState.value.capabilities
        val clamped = ratio.coerceIn(caps.minZoom, caps.maxZoom)
        _uiState.update { it.copy(zoomRatio = clamped) }
        cameraController.setZoomRatio(clamped)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        cameraController.tapToFocus(previewView, x, y)
    }

    fun toggleHistogram() {
        val next = !_uiState.value.histogramEnabled
        cameraController.frameAnalyzer.histogramEnabled = next
        _uiState.update { it.copy(histogramEnabled = next) }
        viewModelScope.launch { settingsRepo.setHistogramEnabled(next) }
    }

    fun toggleFocusPeaking() {
        val next = !_uiState.value.focusPeakingEnabled
        cameraController.frameAnalyzer.focusPeakingEnabled = next
        if (!next) {
            _peakingBitmap.value = null
        }
        _uiState.update { it.copy(focusPeakingEnabled = next) }
        viewModelScope.launch { settingsRepo.setFocusPeakingEnabled(next) }
    }

    fun cycleGridOverlay() {
        val values = GridOverlayType.entries
        val next = values[(_uiState.value.gridOverlay.ordinal + 1) % values.size]
        setGridOverlay(next)
    }

    fun setGridOverlay(grid: GridOverlayType) {
        _uiState.update { it.copy(gridOverlay = grid) }
        viewModelScope.launch { settingsRepo.setGridOverlay(grid) }
    }

    fun cycleCaptureFormat() {
        val caps = _uiState.value.capabilities
        val current = _uiState.value.captureFormat
        val next = when (current) {
            CaptureFormat.JPEG -> if (caps.supportsRaw) CaptureFormat.RAW else CaptureFormat.RAW_JPEG
            CaptureFormat.RAW -> if (caps.supportsRawJpeg) CaptureFormat.RAW_JPEG else CaptureFormat.JPEG
            CaptureFormat.RAW_JPEG -> CaptureFormat.JPEG
        }
        setCaptureFormat(next)
    }

    fun setCaptureFormat(format: CaptureFormat) {
        val caps = _uiState.value.capabilities
        if ((format == CaptureFormat.RAW || format == CaptureFormat.RAW_JPEG) &&
            !caps.supportsRaw && !caps.supportsRawJpeg
        ) {
            showStatusBanner("Sensor reports JPEG-only; RAW queued with JPEG fallback")
        }
        _uiState.update { it.copy(captureFormat = format) }
        viewModelScope.launch { settingsRepo.setCaptureFormat(format) }
    }

    fun setFocusPeakingColor(color: FocusPeakingColor) {
        cameraController.frameAnalyzer.peakingColor = color
        _uiState.update { it.copy(focusPeakingColor = color) }
        viewModelScope.launch { settingsRepo.setFocusPeakingColor(color) }
    }

    fun setPeakingSensitivity(sensitivity: PeakingSensitivity) {
        cameraController.frameAnalyzer.peakingSensitivity = sensitivity
        _uiState.update { it.copy(peakingSensitivity = sensitivity) }
        viewModelScope.launch { settingsRepo.setPeakingSensitivity(sensitivity) }
    }

    fun setVideoQuality(quality: VideoQualityOption) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(videoQuality = quality) }
        viewModelScope.launch { settingsRepo.setVideoQuality(quality) }
    }

    fun setVideoFps(fps: VideoFpsOption) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(videoFps = fps) }
        viewModelScope.launch { settingsRepo.setVideoFps(fps) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    }

    fun setMetadataLoggingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(metadataLoggingEnabled = enabled) }
        viewModelScope.launch { settingsRepo.setMetadataLoggingEnabled(enabled) }
    }

    fun setControlHandedness(handedness: ControlHandedness) {
        _uiState.update { it.copy(controlHandedness = handedness) }
        viewModelScope.launch { settingsRepo.setControlHandedness(handedness) }
    }

    fun setFilmFilter(filter: FilmFilter) {
        cameraController.activeVideoFilmFilter = filter
        _uiState.update { it.copy(filmFilter = filter) }
        viewModelScope.launch { settingsRepo.setFilmFilter(filter) }
    }

    fun setQrScannerEnabled(enabled: Boolean) {
        cameraController.frameAnalyzer.qrScannerEnabled = enabled
        if (!enabled) {
            dismissedQrRawValue = null
        }
        _uiState.update {
            it.copy(
                qrScannerEnabled = enabled,
                detectedQr = if (enabled) it.detectedQr else null,
                isQrDetailExpanded = if (enabled) it.isQrDetailExpanded else false
            )
        }
        viewModelScope.launch { settingsRepo.setQrScannerEnabled(enabled) }
    }

    private fun handleQrDetected(result: QrScanResult?) {
        if (result == null) {
            dismissedQrRawValue = null
            _uiState.update { state ->
                if (state.isQrDetailExpanded) state else state.copy(detectedQr = null)
            }
            return
        }
        if (result.rawValue == dismissedQrRawValue) return
        val current = _uiState.value
        if (!current.qrScannerEnabled || current.isRecording) return
        if (current.isQrDetailExpanded && current.detectedQr?.rawValue == result.rawValue) return
        _uiState.update { it.copy(detectedQr = result) }
    }

    fun dismissDetectedQr() {
        dismissedQrRawValue = _uiState.value.detectedQr?.rawValue
        _uiState.update { it.copy(detectedQr = null, isQrDetailExpanded = false) }
    }

    fun setQrDetailExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isQrDetailExpanded = expanded) }
    }

    fun notifyStatus(message: String) {
        showStatusBanner(message)
    }

    fun triggerPrimaryShutter() {
        val state = _uiState.value
        if (state.shootMode.isVideoMode) {
            if (state.isRecording) {
                cameraController.stopRecording()
            } else {
                _uiState.update { it.copy(detectedQr = null, isQrDetailExpanded = false) }
                cameraController.startRecording(
                    withAudio = state.hasAudioPermission,
                    videoQuality = state.videoQuality,
                    videoFps = state.videoFps,
                    onStatusUpdate = { durationMs, amp ->
                        _uiState.update {
                            it.copy(recordingDurationMs = durationMs, audioAmplitude = amp)
                        }
                    },
                    onRecordingStarted = {
                        _uiState.update {
                            it.copy(isRecording = true, recordingDurationMs = 0L)
                        }
                    },
                    onRecordingFinalized = { result ->
                        handleVideoFinalized(result)
                    }
                )
            }
        } else {
            if (state.isCapturingPhoto) return
            _uiState.update { it.copy(isCapturingPhoto = true) }
            cameraController.capturePhoto(state.captureFormat, state.filmFilter) { result ->
                handlePhotoCaptured(result)
            }
        }
    }

    private fun handlePhotoCaptured(result: PhotoCaptureResult) {
        _uiState.update {
            it.copy(
                isCapturingPhoto = false,
                lastCapturedUri = result.uri ?: it.lastCapturedUri
            )
        }
        if (result.errorMessage != null) {
            showStatusBanner(result.errorMessage)
            return
        }
        showStatusBanner("Saved ${result.formatLabel} • ${result.fileName}")
        if (!_uiState.value.metadataLoggingEnabled) return

        val snapshot = _uiState.value
        viewModelScope.launch {
            val sizeBytes = metadataLogger.readFileSizeBytes(result.uri)
            val exif = metadataLogger.extractExifSummary(result.uri)
            val entry = buildLogEntry(
                snapshot = snapshot,
                formatLabel = result.formatLabel,
                fileName = result.fileName,
                uri = result.uri,
                resolutionLabel = exif["Dimensions"] ?: result.resolutionLabel,
                fps = null,
                durationMs = null,
                fileSizeBytes = sizeBytes,
                exifSummary = exif
            )
            appendLogEntry(entry)
        }
    }

    private fun handleVideoFinalized(result: VideoFinalizedResult) {
        _uiState.update {
            it.copy(
                isRecording = false,
                recordingDurationMs = 0L,
                audioAmplitude = 0f,
                lastCapturedUri = result.uri ?: it.lastCapturedUri
            )
        }
        if (result.errorMessage != null) {
            showStatusBanner(result.errorMessage)
            return
        }
        val tc = CameraFormatters.formatTimecode(result.durationMs)
        showStatusBanner("Clip saved ($tc) • ${result.fileName}")
        if (!_uiState.value.metadataLoggingEnabled) return

        val snapshot = _uiState.value
        viewModelScope.launch {
            val resolvedSize = if (result.fileSizeBytes > 0L) {
                result.fileSizeBytes
            } else {
                metadataLogger.readFileSizeBytes(result.uri)
            }
            val videoFormatLabel = if (snapshot.filmFilter == FilmFilter.NONE) {
                "MP4"
            } else {
                "MP4 • ${snapshot.filmFilter.label}"
            }
            val entry = buildLogEntry(
                snapshot = snapshot,
                formatLabel = videoFormatLabel,
                fileName = result.fileName,
                uri = result.uri,
                resolutionLabel = result.resolutionLabel,
                fps = result.fps,
                durationMs = result.durationMs,
                fileSizeBytes = resolvedSize,
                exifSummary = mapOf(
                    "AudioTrack" to if (snapshot.hasAudioPermission) "AAC Stereo" else "Muted (No Mic Perm)",
                    "Codec" to "H.264 / MP4",
                    "FilmStock" to snapshot.filmFilter.label
                )
            )
            appendLogEntry(entry)
        }
    }

    private fun buildLogEntry(
        snapshot: CameraUiState,
        formatLabel: String,
        fileName: String,
        uri: Uri?,
        resolutionLabel: String,
        fps: Int?,
        durationMs: Long?,
        fileSizeBytes: Long?,
        exifSummary: Map<String, String>
    ): CaptureLogEntry {
        val nowMs = System.currentTimeMillis()
        val isoTimestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(Date(nowMs))
        val effectiveIso = if (snapshot.isManualExposure) snapshot.manualIso else snapshot.telemetry.iso
        val effectiveShutter = if (snapshot.isManualExposure) snapshot.manualShutterNs else snapshot.telemetry.shutterNs
        val evStops = if (snapshot.isManualExposure) 0f else snapshot.evIndex * snapshot.capabilities.evStep

        return CaptureLogEntry(
            id = UUID.randomUUID().toString(),
            timestampIso = isoTimestamp,
            epochMs = nowMs,
            mode = snapshot.shootMode,
            formatLabel = formatLabel,
            fileName = fileName,
            mediaUriString = uri?.toString(),
            cameraId = snapshot.capabilities.cameraId,
            lensFacing = if (snapshot.isBackCamera) "REAR" else "FRONT",
            iso = effectiveIso,
            isManualExposure = snapshot.isManualExposure,
            shutterNs = effectiveShutter,
            shutterLabel = CameraFormatters.formatShutterSpeed(effectiveShutter),
            evCompensationStops = evStops,
            aperture = snapshot.telemetry.aperture,
            focalLengthMm = snapshot.telemetry.focalLengthMm,
            zoomRatio = snapshot.zoomRatio,
            focusDistanceDiopters = snapshot.telemetry.focusDistanceDiopters,
            resolutionLabel = resolutionLabel,
            fps = fps,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            meanLumaPct = snapshot.histogram.meanLumaPct,
            shadowClipPct = snapshot.histogram.shadowClipPct,
            highlightClipPct = snapshot.histogram.highlightClipPct,
            aeState = snapshot.telemetry.aeState,
            afState = snapshot.telemetry.afState,
            filmFilter = snapshot.filmFilter,
            exifSummary = exifSummary
        )
    }

    private suspend fun appendLogEntry(entry: CaptureLogEntry) {
        val updated = listOf(entry) + _uiState.value.captureLogs
        _uiState.update { it.copy(captureLogs = updated) }
        metadataLogger.saveLogs(updated)
    }

    fun clearCaptureLogs() {
        _uiState.update { it.copy(captureLogs = emptyList()) }
        viewModelScope.launch { metadataLogger.clearLogs() }
    }

    fun exportLogsJson(): String {
        return CaptureLogEntry.listToJsonString(_uiState.value.captureLogs)
    }

    fun setMetadataSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isMetadataSheetOpen = open) }
    }

    fun setSettingsSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsSheetOpen = open) }
    }

    private fun showStatusBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
        viewModelScope.launch {
            delay(2800L)
            _uiState.update { state ->
                if (state.statusBanner == message) state.copy(statusBanner = null) else state
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cameraController.release()
    }
}
