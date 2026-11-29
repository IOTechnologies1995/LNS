package com.example.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import com.example.model.CameraHardwareCapabilities
import com.example.model.CaptureFormat
import com.example.model.FilmFilter
import com.example.model.HistogramData
import com.example.model.LiveTelemetry
import com.example.model.QrScanResult
import com.example.model.ShootMode
import com.example.model.VideoFpsOption
import com.example.model.VideoQualityOption
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class PhotoCaptureResult(
    val uri: Uri?,
    val fileName: String,
    val formatLabel: String,
    val resolutionLabel: String,
    val errorMessage: String? = null
)

data class VideoFinalizedResult(
    val uri: Uri?,
    val fileName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val resolutionLabel: String,
    val fps: Int,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCamera2Interop::class)
class CameraController(
    private val context: Context,
    private val onCapabilitiesUpdated: (CameraHardwareCapabilities) -> Unit,
    private val onTelemetryUpdated: (LiveTelemetry) -> Unit,
    private val onHistogramUpdated: (HistogramData) -> Unit,
    private val onPeakingBitmapUpdated: (Bitmap?) -> Unit,
    private val onZoomStateUpdated: (Float) -> Unit,
    private val onQrDetected: (QrScanResult?) -> Unit = {}
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val effectHandlerThread = HandlerThread("LnsVideoOverlayEffect").apply { start() }
    private val effectHandler = Handler(effectHandlerThread.looper)

    @Volatile
    var activeVideoFilmFilter: FilmFilter = FilmFilter.NONE

    val frameAnalyzer = FrameAnalyzer(
        onHistogramUpdated = onHistogramUpdated,
        onPeakingBitmapUpdated = onPeakingBitmapUpdated,
        onQrDetected = onQrDetected
    )

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var overlayEffect: OverlayEffect? = null
    private var activeRecording: Recording? = null

    private var lastTelemetryEmitMs = 0L
    private var currentCapabilities = CameraHardwareCapabilities()
    private var currentVideoFileName: String = ""

    @Volatile
    private var currentDisplayRotation: Int = Surface.ROTATION_0

    @Volatile
    private var currentCaptureRotation: Int = Surface.ROTATION_0

    @Volatile
    private var activeVideoOverlayRelRotation: Int = 90

    private var hasInitializedRotation: Boolean = false

    fun updateDisplayRotation(rotation: Int) {
        val changed = !hasInitializedRotation ||
            currentDisplayRotation != rotation ||
            currentCaptureRotation != rotation
        hasInitializedRotation = true
        currentDisplayRotation = rotation
        currentCaptureRotation = rotation
        if (!changed) return

        preview?.targetRotation = rotation
        imageAnalysis?.targetRotation = rotation
        imageCapture?.targetRotation = rotation
        if (activeRecording == null) {
            videoCapture?.targetRotation = rotation
            refreshVideoOverlayRotation(rotation)
        }
    }

    fun updateDeviceCaptureRotation(rotation: Int) {
        if (hasInitializedRotation && currentCaptureRotation == rotation) return
        hasInitializedRotation = true
        currentCaptureRotation = rotation
        imageCapture?.targetRotation = rotation
        if (activeRecording == null) {
            videoCapture?.targetRotation = rotation
            refreshVideoOverlayRotation(rotation)
        }
    }

    private fun refreshVideoOverlayRotation(targetRotation: Int) {
        val info = camera?.cameraInfo ?: return
        activeVideoOverlayRelRotation = runCatching {
            info.getSensorRotationDegrees(targetRotation)
        }.getOrDefault(activeVideoOverlayRelRotation)
    }

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        shootMode: ShootMode,
        isBackCamera: Boolean,
        captureFormat: CaptureFormat,
        videoQuality: VideoQualityOption,
        videoFps: VideoFpsOption,
        filmFilter: FilmFilter,
        onBindError: (String) -> Unit
    ) {
        activeVideoFilmFilter = filmFilter
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val cameraSelector = if (isBackCamera) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                val resolvedDisplayRotation = CameraRotationUtils.resolveDisplayRotation(context, previewView)
                if (!hasInitializedRotation || currentDisplayRotation != resolvedDisplayRotation) {
                    currentDisplayRotation = resolvedDisplayRotation
                    currentCaptureRotation = resolvedDisplayRotation
                    hasInitializedRotation = true
                }
                val displayRotation = currentDisplayRotation
                val captureRotation = currentCaptureRotation

                // Resolve CameraInfo first if possible to detect RAW & Video capabilities
                val previewBuilder = Preview.Builder()
                    .setTargetRotation(displayRotation)
                val previewInterop = Camera2Interop.Extender(previewBuilder)
                previewInterop.setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastTelemetryEmitMs < 75L) return
                        lastTelemetryEmitMs = now

                        val iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: 100
                        val exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: 16_666_667L
                        val focal = result.get(CaptureResult.LENS_FOCAL_LENGTH)
                            ?: currentCapabilities.physicalFocalLengthMm
                        val aperture = result.get(CaptureResult.LENS_APERTURE)
                            ?: currentCapabilities.aperture
                        val focusDist = result.get(CaptureResult.LENS_FOCUS_DISTANCE) ?: 0f
                        val aeState = mapAeState(result.get(CaptureResult.CONTROL_AE_STATE))
                        val afState = mapAfState(result.get(CaptureResult.CONTROL_AF_STATE))

                        onTelemetryUpdated(
                            LiveTelemetry(
                                iso = iso,
                                shutterNs = exposureNs,
                                focalLengthMm = focal,
                                aperture = aperture,
                                focusDistanceDiopters = focusDist,
                                aeState = aeState,
                                afState = afState,
                                frameTimestampNs = result.get(CaptureResult.SENSOR_TIMESTAMP) ?: 0L
                            )
                        )
                    }
                })

                val newPreview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                preview = newPreview

                val newAnalysis = ImageAnalysis.Builder()
                    .setTargetRotation(displayRotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build().also {
                        it.setAnalyzer(analysisExecutor, frameAnalyzer)
                    }
                imageAnalysis = newAnalysis

                provider.unbindAll()
                overlayEffect?.close()
                overlayEffect = null

                if (shootMode.isVideoMode) {
                    val requestedQuality = when (videoQuality) {
                        VideoQualityOption.UHD -> Quality.UHD
                        VideoQualityOption.FHD -> Quality.FHD
                        VideoQualityOption.HD -> Quality.HD
                    }
                    val qualitySelector = QualitySelector.fromOrderedList(
                        listOf(requestedQuality, Quality.FHD, Quality.HD, Quality.SD),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                    )
                    val recorder = Recorder.Builder()
                        .setQualitySelector(qualitySelector)
                        .build()

                    val videoBuilder = VideoCapture.Builder(recorder)
                        .setTargetRotation(captureRotation)
                    if (shootMode == ShootMode.PRO_VIDEO) {
                        val videoInterop = Camera2Interop.Extender(videoBuilder)
                        videoInterop.setCaptureRequestOption(
                            CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                            Range(videoFps.fps, videoFps.fps)
                        )
                    }
                    val newVideoCapture = videoBuilder.build()
                    videoCapture = newVideoCapture
                    imageCapture = null

                    if (filmFilter != FilmFilter.NONE) {
                        val useCaseGroupBuilder = UseCaseGroup.Builder()
                            .addUseCase(newPreview)
                            .addUseCase(newVideoCapture)
                            .addUseCase(newAnalysis)

                        val videoOverlay = OverlayEffect(
                            CameraEffect.VIDEO_CAPTURE,
                            5,
                            effectHandler
                        ) { err ->
                            Log.e(TAG, "Video OverlayEffect error", err)
                        }
                        var frameTick = 0L
                        activeVideoOverlayRelRotation = runCatching {
                            provider.getCameraInfo(cameraSelector).getSensorRotationDegrees(captureRotation)
                        }.getOrDefault(90)
                        videoOverlay.setOnDrawListener { frame ->
                            val filter = activeVideoFilmFilter
                            val canvas = frame.overlayCanvas
                            val bufW = canvas.width
                            val bufH = canvas.height
                            if (filter == FilmFilter.NONE) {
                                canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                                return@setOnDrawListener false
                            }
                            val relRotation = activeVideoOverlayRelRotation
                            canvas.save()
                            val (drawW, drawH) = when (relRotation) {
                                90 -> {
                                    canvas.translate(0f, bufH.toFloat())
                                    canvas.rotate(-90f)
                                    bufH to bufW
                                }
                                180 -> {
                                    canvas.translate(bufW.toFloat(), bufH.toFloat())
                                    canvas.rotate(180f)
                                    bufW to bufH
                                }
                                270 -> {
                                    canvas.translate(bufW.toFloat(), 0f)
                                    canvas.rotate(90f)
                                    bufH to bufW
                                }
                                else -> bufW to bufH
                            }
                            FilmFilterProcessor.drawVideoOverlay(
                                canvas = canvas,
                                width = drawW,
                                height = drawH,
                                filter = filter,
                                frameTick = frameTick++
                            )
                            canvas.restore()
                            true
                        }
                        overlayEffect = videoOverlay
                        useCaseGroupBuilder.addEffect(videoOverlay)

                        camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            useCaseGroupBuilder.build()
                        )
                    } else {
                        camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            newPreview,
                            newVideoCapture,
                            newAnalysis
                        )
                    }
                } else {
                    val tempCamera = provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        newPreview
                    )
                    val caps = inspectCapabilities(tempCamera.cameraInfo, isBackCamera)
                    currentCapabilities = caps
                    onCapabilitiesUpdated(caps)

                    val resolvedOutputFormat = when {
                        captureFormat == CaptureFormat.RAW_JPEG && caps.supportsRawJpeg ->
                            ImageCapture.OUTPUT_FORMAT_RAW_JPEG
                        captureFormat == CaptureFormat.RAW && caps.supportsRaw ->
                            ImageCapture.OUTPUT_FORMAT_RAW
                        captureFormat == CaptureFormat.RAW_JPEG && caps.supportsRaw ->
                            ImageCapture.OUTPUT_FORMAT_RAW
                        else -> ImageCapture.OUTPUT_FORMAT_JPEG
                    }

                    val imageCaptureBuilder = ImageCapture.Builder()
                        .setTargetRotation(captureRotation)
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setOutputFormat(resolvedOutputFormat)

                    val newImageCapture = imageCaptureBuilder.build()
                    imageCapture = newImageCapture
                    videoCapture = null

                    provider.unbindAll()
                    camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        newPreview,
                        newImageCapture,
                        newAnalysis
                    )
                }

                camera?.let { boundCam ->
                    refreshVideoOverlayRotation(currentCaptureRotation)
                    val caps = inspectCapabilities(boundCam.cameraInfo, isBackCamera)
                    currentCapabilities = caps
                    onCapabilitiesUpdated(caps)
                    boundCam.cameraInfo.zoomState.value?.let { z ->
                        onZoomStateUpdated(z.zoomRatio)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Camera bind failed", e)
                onBindError(e.message ?: "Unable to initialize camera hardware")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun inspectCapabilities(cameraInfo: CameraInfo, isBackCamera: Boolean): CameraHardwareCapabilities {
        val c2Info = Camera2CameraInfo.from(cameraInfo)
        val cameraId = c2Info.cameraId

        val isoRange = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?: Range(50, 3200)
        val shutterRange = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?: Range(125_000L, 500_000_000L)
        val focalLengths = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val apertures = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
        val availCaps = c2Info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        val supportsManualSensor = availCaps?.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        ) ?: true

        val exposureState = cameraInfo.exposureState
        val evRange = if (exposureState.isExposureCompensationSupported) {
            exposureState.exposureCompensationRange
        } else {
            Range(0, 0)
        }
        val evStep = if (exposureState.isExposureCompensationSupported) {
            exposureState.exposureCompensationStep.toFloat()
        } else {
            0.33f
        }

        val zoomState = cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1f
        val maxZoom = (zoomState?.maxZoomRatio ?: 8f).coerceAtLeast(minZoom + 0.5f)

        val outputCaps = ImageCapture.getImageCaptureCapabilities(cameraInfo)
        val formats = outputCaps.supportedOutputFormats
        val supportsRaw = formats.contains(ImageCapture.OUTPUT_FORMAT_RAW)
        val supportsRawJpeg = formats.contains(ImageCapture.OUTPUT_FORMAT_RAW_JPEG)

        val videoCaps = Recorder.getVideoCapabilities(cameraInfo)
        val supportedQualities = videoCaps.getSupportedQualities(androidx.camera.core.DynamicRange.SDR)
        val qualityOptions = buildList {
            if (supportedQualities.contains(Quality.UHD)) add(VideoQualityOption.UHD)
            if (supportedQualities.contains(Quality.FHD)) add(VideoQualityOption.FHD)
            if (supportedQualities.contains(Quality.HD)) add(VideoQualityOption.HD)
            if (isEmpty()) add(VideoQualityOption.FHD)
        }

        val physicalFocal = focalLengths?.firstOrNull() ?: 4.7f
        val equivFocal = (physicalFocal * 5.2f).coerceIn(14f, 120f)

        return CameraHardwareCapabilities(
            cameraId = cameraId,
            isBackCamera = isBackCamera,
            isoRange = isoRange,
            shutterRangeNs = shutterRange,
            evIndexRange = evRange,
            evStep = evStep,
            minZoom = minZoom,
            maxZoom = maxZoom,
            supportsRaw = supportsRaw,
            supportsRawJpeg = supportsRawJpeg,
            supportsManualSensor = supportsManualSensor,
            focalLengthMm = equivFocal,
            physicalFocalLengthMm = physicalFocal,
            aperture = apertures?.firstOrNull() ?: 1.8f,
            availableQualities = qualityOptions
        )
    }

    fun applyExposureSettings(
        isManual: Boolean,
        iso: Int,
        shutterNs: Long,
        evIndex: Int
    ) {
        val cam = camera ?: return
        val c2Control = Camera2CameraControl.from(cam.cameraControl)
        if (isManual && currentCapabilities.supportsManualSensor) {
            val clampedIso = iso.coerceIn(
                currentCapabilities.isoRange.lower,
                currentCapabilities.isoRange.upper
            )
            val clampedShutter = shutterNs.coerceIn(
                currentCapabilities.shutterRangeNs.lower,
                currentCapabilities.shutterRangeNs.upper
            )
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_OFF
                )
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clampedIso)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, clampedShutter)
                .build()
            c2Control.setCaptureRequestOptions(options)
        } else {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
                .clearCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY)
                .clearCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME)
                .build()
            c2Control.setCaptureRequestOptions(options)
            val clampedEv = evIndex.coerceIn(
                currentCapabilities.evIndexRange.lower,
                currentCapabilities.evIndexRange.upper
            )
            if (cam.cameraInfo.exposureState.isExposureCompensationSupported) {
                cam.cameraControl.setExposureCompensationIndex(clampedEv)
            }
        }
    }

    fun setZoomRatio(ratio: Float) {
        val cam = camera ?: return
        val clamped = ratio.coerceIn(currentCapabilities.minZoom, currentCapabilities.maxZoom)
        cam.cameraControl.setZoomRatio(clamped)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        captureFormat: CaptureFormat,
        filmFilter: FilmFilter = FilmFilter.NONE,
        onComplete: (PhotoCaptureResult) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onComplete(PhotoCaptureResult(null, "", "JPEG", "", "ImageCapture not ready"))
            return
        }
        capture.targetRotation = currentCaptureRotation

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val effectiveFormat = capture.outputFormat

        if (effectiveFormat == ImageCapture.OUTPUT_FORMAT_RAW_JPEG) {
            val rawName = "LNS_${timestamp}.dng"
            val jpgName = "LNS_${timestamp}.jpg"
            val rawOptions = buildImageOutputOptions(rawName, "image/x-adobe-dng", isRaw = true)
            val jpgOptions = buildImageOutputOptions(jpgName, "image/jpeg", isRaw = false)

            capture.takePicture(
                rawOptions,
                jpgOptions,
                captureExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val savedUri = outputFileResults.savedUri
                        onComplete(
                            PhotoCaptureResult(
                                uri = savedUri,
                                fileName = "$rawName + JPG",
                                formatLabel = "RAW+JPEG",
                                resolutionLabel = "Full Sensor"
                            )
                        )
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onComplete(
                            PhotoCaptureResult(
                                uri = null,
                                fileName = jpgName,
                                formatLabel = captureFormat.label,
                                resolutionLabel = "Full Sensor",
                                errorMessage = exception.message ?: "RAW+JPEG capture failed"
                            )
                        )
                    }
                }
            )
        } else if (effectiveFormat == ImageCapture.OUTPUT_FORMAT_JPEG && filmFilter != FilmFilter.NONE) {
            // Capture JPEG in memory so we can bake the selected analog film / Polaroid frame cleanly
            val fileName = "LNS_${timestamp}_${filmFilter.shortLabel.replace(" ", "")}.jpg"
            capture.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        try {
                            val buffer = image.planes[0].buffer
                            val bytes = ByteArray(buffer.remaining())
                            buffer.get(bytes)
                            val rotation = image.imageInfo.rotationDegrees
                            image.close()

                            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                ?: throw IllegalStateException("Failed to decode captured frame")
                            val rotated = if (rotation != 0) {
                                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                                Bitmap.createBitmap(
                                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                                ).also { if (it !== decoded) decoded.recycle() }
                            } else {
                                decoded
                            }

                            val styled = FilmFilterProcessor.applyToBitmap(rotated, filmFilter)
                            if (styled !== rotated) rotated.recycle()

                            val savedUri = saveFilteredJpeg(fileName, styled, bytes)
                            val resLabel = "${styled.width}x${styled.height}"
                            styled.recycle()

                            onComplete(
                                PhotoCaptureResult(
                                    uri = savedUri,
                                    fileName = fileName,
                                    formatLabel = "JPEG • ${filmFilter.label}",
                                    resolutionLabel = resLabel
                                )
                            )
                        } catch (e: Exception) {
                            image.close()
                            onComplete(
                                PhotoCaptureResult(
                                    uri = null,
                                    fileName = fileName,
                                    formatLabel = "JPEG • ${filmFilter.label}",
                                    resolutionLabel = "Full Sensor",
                                    errorMessage = e.message ?: "Filter processing failed"
                                )
                            )
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onComplete(
                            PhotoCaptureResult(
                                uri = null,
                                fileName = fileName,
                                formatLabel = "JPEG • ${filmFilter.label}",
                                resolutionLabel = "Full Sensor",
                                errorMessage = exception.message ?: "Capture failed"
                            )
                        )
                    }
                }
            )
        } else {
            val isRawOnly = effectiveFormat == ImageCapture.OUTPUT_FORMAT_RAW
            val ext = if (isRawOnly) "dng" else "jpg"
            val mime = if (isRawOnly) "image/x-adobe-dng" else "image/jpeg"
            val fileName = "LNS_${timestamp}.$ext"
            val options = buildImageOutputOptions(fileName, mime, isRaw = isRawOnly)

            capture.takePicture(
                options,
                captureExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        onComplete(
                            PhotoCaptureResult(
                                uri = outputFileResults.savedUri,
                                fileName = fileName,
                                formatLabel = if (isRawOnly) "RAW (DNG)" else "JPEG",
                                resolutionLabel = "Full Sensor"
                            )
                        )
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onComplete(
                            PhotoCaptureResult(
                                uri = null,
                                fileName = fileName,
                                formatLabel = if (isRawOnly) "RAW (DNG)" else "JPEG",
                                resolutionLabel = "Full Sensor",
                                errorMessage = exception.message ?: "Capture failed"
                            )
                        )
                    }
                }
            )
        }
    }

    private fun saveFilteredJpeg(fileName: String, bitmap: Bitmap, originalExifBytes: ByteArray): Uri? {
        val tempFile = File.createTempFile("lns_filtered_", ".jpg", context.cacheDir)
        return try {
            FileOutputStream(tempFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
            }
            // Copy key camera EXIF tags onto the styled JPEG
            runCatching {
                val srcExif = ExifInterface(ByteArrayInputStream(originalExifBytes))
                val dstExif = ExifInterface(tempFile.absolutePath)
                listOf(
                    ExifInterface.TAG_MODEL,
                    ExifInterface.TAG_MAKE,
                    ExifInterface.TAG_F_NUMBER,
                    ExifInterface.TAG_EXPOSURE_TIME,
                    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
                    ExifInterface.TAG_FOCAL_LENGTH,
                    ExifInterface.TAG_WHITE_BALANCE,
                    ExifInterface.TAG_DATETIME_ORIGINAL
                ).forEach { tag ->
                    srcExif.getAttribute(tag)?.let { dstExif.setAttribute(tag, it) }
                }
                dstExif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString()
                )
                dstExif.saveAttributes()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LNS")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                )
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                }
                uri
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val target = File(dir, fileName)
                tempFile.copyTo(target, overwrite = true)
                Uri.fromFile(target)
            }
        } finally {
            tempFile.delete()
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        withAudio: Boolean,
        videoQuality: VideoQualityOption,
        videoFps: VideoFpsOption,
        onStatusUpdate: (durationMs: Long, audioAmplitude: Float) -> Unit,
        onRecordingStarted: () -> Unit,
        onRecordingFinalized: (VideoFinalizedResult) -> Unit
    ) {
        val vc = videoCapture ?: return
        if (activeRecording != null) return
        val lockedCaptureRotation = currentCaptureRotation
        vc.targetRotation = lockedCaptureRotation
        refreshVideoOverlayRotation(lockedCaptureRotation)

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "LNS_VID_${timestamp}.mp4"
        currentVideoFileName = fileName

        val pendingRecording = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/LNS")
            }
            val outputOptions = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values).build()
            vc.output.prepareRecording(context, outputOptions)
        } else {
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: context.filesDir
            val outFile = File(moviesDir, fileName)
            val outputOptions = FileOutputOptions.Builder(outFile).build()
            vc.output.prepareRecording(context, outputOptions)
        }

        val configured = if (withAudio) {
            pendingRecording.withAudioEnabled()
        } else {
            pendingRecording
        }

        activeRecording = configured.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    frameAnalyzer.isRecording = true
                    onRecordingStarted()
                }
                is VideoRecordEvent.Status -> {
                    val stats = event.recordingStats
                    val durationMs = stats.recordedDurationNanos / 1_000_000L
                    val amp = if (stats.audioStats.hasAudio()) {
                        stats.audioStats.audioAmplitude.toFloat().coerceIn(0f, 1f)
                    } else 0f
                    onStatusUpdate(durationMs, amp)
                }
                is VideoRecordEvent.Finalize -> {
                    frameAnalyzer.isRecording = false
                    activeRecording = null
                    videoCapture?.targetRotation = currentCaptureRotation
                    refreshVideoOverlayRotation(currentCaptureRotation)
                    val stats = event.recordingStats
                    val durationMs = stats.recordedDurationNanos / 1_000_000L
                    val sizeBytes = stats.numBytesRecorded
                    if (event.hasError()) {
                        onRecordingFinalized(
                            VideoFinalizedResult(
                                uri = null,
                                fileName = currentVideoFileName,
                                durationMs = durationMs,
                                fileSizeBytes = sizeBytes,
                                resolutionLabel = videoQuality.label,
                                fps = videoFps.fps,
                                errorMessage = "Recording error (${event.error})"
                            )
                        )
                    } else {
                        onRecordingFinalized(
                            VideoFinalizedResult(
                                uri = event.outputResults.outputUri,
                                fileName = currentVideoFileName,
                                durationMs = durationMs,
                                fileSizeBytes = sizeBytes,
                                resolutionLabel = videoQuality.label,
                                fps = videoFps.fps
                            )
                        )
                    }
                }
            }
        }
    }

    fun stopRecording() {
        frameAnalyzer.isRecording = false
        activeRecording?.stop()
        activeRecording = null
        videoCapture?.targetRotation = currentCaptureRotation
        refreshVideoOverlayRotation(currentCaptureRotation)
    }

    private fun buildImageOutputOptions(
        fileName: String,
        mimeType: String,
        isRaw: Boolean
    ): ImageCapture.OutputFileOptions {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val subFolder = if (isRaw) "Pictures/LNS/RAW" else "Pictures/LNS"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, subFolder)
            }
            ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            ImageCapture.OutputFileOptions.Builder(File(dir, fileName)).build()
        }
    }

    private fun mapAeState(state: Int?): String = when (state) {
        CameraMetadata.CONTROL_AE_STATE_CONVERGED -> "CONVERGED"
        CameraMetadata.CONTROL_AE_STATE_LOCKED -> "LOCKED"
        CameraMetadata.CONTROL_AE_STATE_SEARCHING -> "METERING"
        CameraMetadata.CONTROL_AE_STATE_FLASH_REQUIRED -> "LOW_LIGHT"
        CameraMetadata.CONTROL_AE_STATE_PRECAPTURE -> "PRECAP"
        else -> "MANUAL"
    }

    private fun mapAfState(state: Int?): String = when (state) {
        CameraMetadata.CONTROL_AF_STATE_FOCUSED_LOCKED,
        CameraMetadata.CONTROL_AF_STATE_PASSIVE_FOCUSED -> "LOCKED"
        CameraMetadata.CONTROL_AF_STATE_ACTIVE_SCAN,
        CameraMetadata.CONTROL_AF_STATE_PASSIVE_SCAN -> "HUNTING"
        CameraMetadata.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED,
        CameraMetadata.CONTROL_AF_STATE_PASSIVE_UNFOCUSED -> "UNFOCUSED"
        else -> "IDLE"
    }

    fun release() {
        frameAnalyzer.isRecording = false
        frameAnalyzer.release()
        activeRecording?.stop()
        activeRecording = null
        cameraProvider?.unbindAll()
        overlayEffect?.close()
        overlayEffect = null
        effectHandlerThread.quitSafely()
        analysisExecutor.shutdown()
        captureExecutor.shutdown()
    }

    companion object {
        private const val TAG = "LnsCameraController"
    }
}
