package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.CameraRotationUtils
import com.example.model.ControlHandedness
import com.example.ui.components.FilmFilterOverlay
import com.example.ui.components.FocusPeakingOverlay
import com.example.ui.components.GridOverlayCanvas
import com.example.ui.components.LeftHandControlDeck
import com.example.ui.components.LiveHistogramCard
import com.example.ui.components.MetadataLogSheet
import com.example.ui.components.QrDetailDialog
import com.example.ui.components.QrDetectionPill
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TapFocusReticle
import com.example.ui.components.TelemetryHud
import com.example.ui.components.rememberLnsHaptics
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LnsTextMuted
import com.example.ui.theme.LnsTextPrimary
import com.example.ui.theme.LnsTextSecondary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberDim
import com.example.ui.theme.TelemetryMonoStyle
import com.example.viewmodel.CameraViewModel

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val peakingBitmap by viewModel.peakingBitmap.collectAsStateWithLifecycle()
    val haptics = rememberLnsHaptics(enabled = uiState.hapticsEnabled)

    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionRequestedOnce = true
        val camGranted = results[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        val micGranted = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        viewModel.updatePermissions(hasCamera = camGranted, hasAudio = micGranted)
    }

    // Re-check permissions on resume (e.g., returning from Android Settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val camGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                val micGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                viewModel.updatePermissions(hasCamera = camGranted, hasAudio = micGranted)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val camGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updatePermissions(hasCamera = camGranted, hasAudio = micGranted)
        if (!camGranted) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (!uiState.hasCameraPermission) {
            PermissionOnboardingView(
                permissionRequestedOnce = permissionRequestedOnce,
                onRequestPermissions = {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    )
                },
                onOpenSystemSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }
            )
        } else {
            val previewView = remember {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    keepScreenOn = true
                }
            }

            val configuration = LocalConfiguration.current

            // Keep CameraX Preview, ImageAnalysis, ImageCapture, VideoCapture, and OverlayEffect
            // synchronized across display rotations (including 180° flips) and physical orientation changes.
            LaunchedEffect(configuration.orientation, configuration.screenWidthDp, configuration.screenHeightDp) {
                viewModel.onDisplayRotationChanged(
                    CameraRotationUtils.resolveDisplayRotation(context, previewView)
                )
            }

            DisposableEffect(context, lifecycleOwner, previewView) {
                val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                val mainHandler = Handler(Looper.getMainLooper())
                var lastReportedDisplayRotation = CameraRotationUtils.resolveDisplayRotation(context, previewView)
                var lastSensorRotation = lastReportedDisplayRotation
                viewModel.onDisplayRotationChanged(lastReportedDisplayRotation)

                val syncDisplayRotation: () -> Unit = {
                    val rot = CameraRotationUtils.resolveDisplayRotation(context, previewView)
                    if (rot != lastReportedDisplayRotation) {
                        lastReportedDisplayRotation = rot
                        lastSensorRotation = rot
                        viewModel.onDisplayRotationChanged(rot)
                    }
                }

                val displayListener = object : DisplayManager.DisplayListener {
                    override fun onDisplayAdded(displayId: Int) = Unit
                    override fun onDisplayRemoved(displayId: Int) = Unit
                    override fun onDisplayChanged(displayId: Int) {
                        val currentDisplayId = previewView.display?.displayId
                        if (currentDisplayId == null || currentDisplayId == displayId) {
                            syncDisplayRotation()
                        }
                    }
                }
                displayManager?.registerDisplayListener(displayListener, mainHandler)

                val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    syncDisplayRotation()
                }
                previewView.addOnLayoutChangeListener(layoutListener)

                val orientationListener = object : OrientationEventListener(context) {
                    override fun onOrientationChanged(orientation: Int) {
                        if (orientation == ORIENTATION_UNKNOWN) return
                        val nextRotation = CameraRotationUtils.orientationDegreesToSurfaceRotation(
                            orientationDegrees = orientation,
                            previousRotation = lastSensorRotation
                        )
                        if (nextRotation != lastSensorRotation) {
                            lastSensorRotation = nextRotation
                            viewModel.onDeviceOrientationChanged(nextRotation)
                        }
                    }
                }
                if (orientationListener.canDetectOrientation()) {
                    orientationListener.enable()
                }

                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            syncDisplayRotation()
                            if (orientationListener.canDetectOrientation()) {
                                orientationListener.enable()
                            }
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            orientationListener.disable()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                    orientationListener.disable()
                    previewView.removeOnLayoutChangeListener(layoutListener)
                    displayManager?.unregisterDisplayListener(displayListener)
                }
            }

            // Re-bind camera whenever mode, lens facing, photo format, video config, or video overlay state changes
            val videoOverlayActive = uiState.shootMode.isVideoMode &&
                uiState.filmFilter != com.example.model.FilmFilter.NONE
            LaunchedEffect(
                uiState.hasCameraPermission,
                uiState.shootMode,
                uiState.isBackCamera,
                uiState.captureFormat,
                uiState.videoQuality,
                uiState.videoFps,
                videoOverlayActive
            ) {
                if (!uiState.isRecording) {
                    viewModel.bindCamera(lifecycleOwner, previewView)
                }
            }

            var tapPoint by remember { mutableStateOf<Offset?>(null) }
            var tapKey by remember { mutableLongStateOf(0L) }

            // 1. Live Hardware Viewfinder + Tap-to-Focus
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(previewView) {
                        detectTapGestures { offset ->
                            tapPoint = offset
                            tapKey = System.currentTimeMillis()
                            haptics.click()
                            viewModel.tapToFocus(previewView, offset.x, offset.y)
                        }
                    }
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("camera_preview_view")
                )

                // 2. Live Analog Film / Polaroid Frame Overlay
                FilmFilterOverlay(filter = uiState.filmFilter)

                // 3. Focus Peaking Live Edge Overlay
                FocusPeakingOverlay(
                    peakingBitmap = peakingBitmap,
                    enabled = uiState.focusPeakingEnabled
                )

                // 4. Framing Grid Overlay
                GridOverlayCanvas(gridType = uiState.gridOverlay)

                // 5. Tap-to-Focus Cinema Reticle
                TapFocusReticle(tapPoint = tapPoint, triggerKey = tapKey)
            }

            // 6. Safe-Drawing HUD Layer: Configurable Left or Right Controls + Mirrored Monitoring
            val isRightHand = uiState.controlHandedness == ControlHandedness.RIGHT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                // ERGONOMIC CONTROLS + ADJACENT ZOOM SLIDER (LEFT OR RIGHT)
                LeftHandControlDeck(
                    state = uiState,
                    haptics = haptics,
                    onSelectMode = viewModel::selectShootMode,
                    onTriggerShutter = viewModel::triggerPrimaryShutter,
                    onFlipCamera = viewModel::toggleCameraFacing,
                    onOpenSettings = { viewModel.setSettingsSheetOpen(true) },
                    onSelectControl = viewModel::selectManualControl,
                    onEvChange = viewModel::setEvIndex,
                    onIsoChange = viewModel::setManualIso,
                    onShutterChange = viewModel::setManualShutterNs,
                    onResetAuto = viewModel::resetToAutoExposure,
                    onZoomChange = viewModel::setZoomRatio,
                    onToggleHistogram = viewModel::toggleHistogram,
                    onTogglePeaking = viewModel::toggleFocusPeaking,
                    onCycleGrid = viewModel::cycleGridOverlay,
                    onCycleFormat = viewModel::cycleCaptureFormat,
                    onToggleFilmPicker = viewModel::toggleFilmPicker,
                    onSelectFilmFilter = viewModel::setFilmFilter,
                    modifier = Modifier.align(
                        if (isRightHand) Alignment.CenterEnd else Alignment.CenterStart
                    )
                )

                // MONITORING TELEMETRY + LIVE HISTOGRAM (OPPOSITE TOP CORNER)
                Column(
                    modifier = Modifier.align(
                        if (isRightHand) Alignment.TopStart else Alignment.TopEnd
                    ),
                    horizontalAlignment = if (isRightHand) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryHud(state = uiState)
                    LiveHistogramCard(
                        histogram = uiState.histogram,
                        visible = uiState.histogramEnabled
                    )
                }

                // METADATA LOG TRIGGER + STATUS BANNER + NON-INTRUSIVE QR PILL (OPPOSITE BOTTOM CORNER)
                val clipboardManager = LocalClipboardManager.current
                val qrCopiedMsg = stringResource(R.string.qr_copied_banner)
                val qrOpenErrMsg = stringResource(R.string.qr_open_error_banner)
                LaunchedEffect(uiState.detectedQr?.rawValue) {
                    if (uiState.detectedQr != null) {
                        haptics.tick()
                    }
                }
                val openQrUri: (String) -> Unit = { uriString ->
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.isSuccess
                    if (!launched) {
                        viewModel.notifyStatus(qrOpenErrMsg)
                    }
                }
                val copyQrText: (String) -> Unit = { value ->
                    clipboardManager.setText(AnnotatedString(value))
                    viewModel.notifyStatus(qrCopiedMsg)
                }

                Column(
                    modifier = Modifier.align(
                        if (isRightHand) Alignment.BottomStart else Alignment.BottomEnd
                    ),
                    horizontalAlignment = if (isRightHand) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QrDetectionPill(
                        qrResult = uiState.detectedQr,
                        haptics = haptics,
                        onOpenUri = openQrUri,
                        onCopyText = copyQrText,
                        onExpandDetail = { viewModel.setQrDetailExpanded(true) },
                        onDismiss = viewModel::dismissDetectedQr
                    )

                    AnimatedVisibility(
                        visible = uiState.statusBanner != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        uiState.statusBanner?.let { banner ->
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CarbonElevated.copy(alpha = 0.90f))
                                    .border(1.dp, SignalAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = banner,
                                    style = TelemetryMonoStyle,
                                    color = LnsTextPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CarbonSurface.copy(alpha = 0.84f))
                            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.click()
                                viewModel.setMetadataSheetOpen(true)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("metadata_log_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DataObject,
                            contentDescription = stringResource(R.string.cd_open_metadata_log),
                            tint = SignalAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "LOG (${uiState.captureLogs.size})",
                            style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
                            color = LnsTextPrimary
                        )
                    }
                }
            }
        }

        if (uiState.isMetadataSheetOpen) {
            MetadataLogSheet(
                logs = uiState.captureLogs,
                haptics = haptics,
                onExportJsonString = viewModel::exportLogsJson,
                onClearLogs = viewModel::clearCaptureLogs,
                onDismiss = { viewModel.setMetadataSheetOpen(false) }
            )
        }

        if (uiState.isSettingsSheetOpen) {
            SettingsSheet(
                state = uiState,
                haptics = haptics,
                onSetCaptureFormat = viewModel::setCaptureFormat,
                onSetVideoQuality = viewModel::setVideoQuality,
                onSetVideoFps = viewModel::setVideoFps,
                onSetGridOverlay = viewModel::setGridOverlay,
                onSetPeakingColor = viewModel::setFocusPeakingColor,
                onSetPeakingSensitivity = viewModel::setPeakingSensitivity,
                onSetHapticsEnabled = viewModel::setHapticsEnabled,
                onSetMetadataLoggingEnabled = viewModel::setMetadataLoggingEnabled,
                onSetControlHandedness = viewModel::setControlHandedness,
                onSetFilmFilter = viewModel::setFilmFilter,
                onSetQrScannerEnabled = viewModel::setQrScannerEnabled,
                onDismiss = { viewModel.setSettingsSheetOpen(false) }
            )
        }

        val activeQr = uiState.detectedQr
        if (uiState.isQrDetailExpanded && activeQr != null) {
            val clipboardManager = LocalClipboardManager.current
            val qrCopiedMsg = stringResource(R.string.qr_copied_banner)
            val qrOpenErrMsg = stringResource(R.string.qr_open_error_banner)
            QrDetailDialog(
                qrResult = activeQr,
                haptics = haptics,
                onOpenUri = { uriString ->
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.isSuccess
                    if (!launched) {
                        viewModel.notifyStatus(qrOpenErrMsg)
                    }
                },
                onCopyText = { value ->
                    clipboardManager.setText(AnnotatedString(value))
                    viewModel.notifyStatus(qrCopiedMsg)
                },
                onDismiss = { viewModel.setQrDetailExpanded(false) }
            )
        }
    }
}

@Composable
private fun PermissionOnboardingView(
    permissionRequestedOnce: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSystemSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CarbonSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SignalAmberDim)
                    .border(1.dp, SignalAmber, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = SignalAmber,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "LNS",
                style = MaterialTheme.typography.displaySmall,
                color = LnsTextPrimary
            )
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = SignalAmber
            )
            Text(
                text = stringResource(R.string.permission_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = LnsTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = ObsidianBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("grant_camera_permission_button")
            ) {
                Text(
                    text = stringResource(R.string.permission_grant_button),
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (permissionRequestedOnce) {
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.permission_settings_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = LnsTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
