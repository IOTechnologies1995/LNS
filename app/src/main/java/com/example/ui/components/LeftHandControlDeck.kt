package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CameraFormatters
import com.example.model.CameraUiState
import com.example.model.ControlHandedness
import com.example.model.FilmFilter
import com.example.model.GridOverlayType
import com.example.model.ManualControlType
import com.example.model.ShootMode
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LnsTextMuted
import com.example.ui.theme.LnsTextPrimary
import com.example.ui.theme.LnsTextSecondary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PeakingCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberDim
import com.example.ui.theme.TallyCrimson
import com.example.ui.theme.TelemetryMonoLargeStyle
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.TitaniumSurface
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Left-Handed Ergonomic Control Deck:
 * Always anchored on the LEFT side of the screen for one-handed operation.
 * Includes:
 * 1. Far-left Primary Rail: Settings, Flip, Mode Switcher, Shutter/Record Trigger, Manual Pills, Quick HUD Toggles
 * 2. Adjacent Vertical Zoom Slider Strip right next to the controls
 * 3. Expandable Precision Tactile Ruler when EV, ISO, or Shutter Speed is selected
 */
@Composable
fun LeftHandControlDeck(
    state: CameraUiState,
    haptics: LnsHaptics,
    onSelectMode: (ShootMode) -> Unit,
    onTriggerShutter: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectControl: (ManualControlType) -> Unit,
    onEvChange: (Int) -> Unit,
    onIsoChange: (Int) -> Unit,
    onShutterChange: (Long) -> Unit,
    onResetAuto: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleHistogram: () -> Unit,
    onTogglePeaking: () -> Unit,
    onCycleGrid: () -> Unit,
    onCycleFormat: () -> Unit,
    onToggleFilmPicker: () -> Unit = {},
    onSelectFilmFilter: (FilmFilter) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRightHand = state.controlHandedness == ControlHandedness.RIGHT
    val slideOffsetSign = if (isRightHand) 1 else -1

    Row(
        modifier = modifier
            .fillMaxHeight()
            .testTag("left_hand_control_deck"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isRightHand) {
            PrimaryLeftControlRail(
                state = state,
                haptics = haptics,
                onSelectMode = onSelectMode,
                onTriggerShutter = onTriggerShutter,
                onFlipCamera = onFlipCamera,
                onOpenSettings = onOpenSettings,
                onSelectControl = onSelectControl,
                onToggleHistogram = onToggleHistogram,
                onTogglePeaking = onTogglePeaking,
                onCycleGrid = onCycleGrid,
                onCycleFormat = onCycleFormat,
                onToggleFilmPicker = onToggleFilmPicker
            )

            VerticalZoomSliderStrip(
                minZoom = state.capabilities.minZoom,
                maxZoom = state.capabilities.maxZoom,
                currentZoom = state.zoomRatio,
                haptics = haptics,
                onZoomChange = onZoomChange
            )
        }

        AnimatedVisibility(
            visible = state.activeControl != ManualControlType.NONE,
            enter = fadeIn() + slideInHorizontally { slideOffsetSign * (it / 2) },
            exit = fadeOut() + slideOutHorizontally { slideOffsetSign * (it / 2) }
        ) {
            ManualPrecisionDial(
                state = state,
                haptics = haptics,
                onEvChange = onEvChange,
                onIsoChange = onIsoChange,
                onShutterChange = onShutterChange,
                onResetAuto = onResetAuto,
                onClose = {
                    haptics.click()
                    onSelectControl(ManualControlType.NONE)
                }
            )
        }

        AnimatedVisibility(
            visible = state.isFilmPickerOpen,
            enter = fadeIn() + slideInHorizontally { slideOffsetSign * (it / 2) },
            exit = fadeOut() + slideOutHorizontally { slideOffsetSign * (it / 2) }
        ) {
            FilmStockPickerPanel(
                selectedFilter = state.filmFilter,
                haptics = haptics,
                onSelectFilter = { filter ->
                    onSelectFilmFilter(filter)
                },
                onClose = {
                    haptics.click()
                    onToggleFilmPicker()
                }
            )
        }

        if (isRightHand) {
            VerticalZoomSliderStrip(
                minZoom = state.capabilities.minZoom,
                maxZoom = state.capabilities.maxZoom,
                currentZoom = state.zoomRatio,
                haptics = haptics,
                onZoomChange = onZoomChange
            )

            PrimaryLeftControlRail(
                state = state,
                haptics = haptics,
                onSelectMode = onSelectMode,
                onTriggerShutter = onTriggerShutter,
                onFlipCamera = onFlipCamera,
                onOpenSettings = onOpenSettings,
                onSelectControl = onSelectControl,
                onToggleHistogram = onToggleHistogram,
                onTogglePeaking = onTogglePeaking,
                onCycleGrid = onCycleGrid,
                onCycleFormat = onCycleFormat,
                onToggleFilmPicker = onToggleFilmPicker
            )
        }
    }
}

@Composable
private fun PrimaryLeftControlRail(
    state: CameraUiState,
    haptics: LnsHaptics,
    onSelectMode: (ShootMode) -> Unit,
    onTriggerShutter: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectControl: (ManualControlType) -> Unit,
    onToggleHistogram: () -> Unit,
    onTogglePeaking: () -> Unit,
    onCycleGrid: () -> Unit,
    onCycleFormat: () -> Unit,
    onToggleFilmPicker: () -> Unit
) {
    val railScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CarbonSurface.copy(alpha = 0.86f))
            .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
            .verticalScroll(railScroll)
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag("left_primary_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Utility Row: Settings + Camera Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.click()
                    onOpenSettings()
                },
                modifier = Modifier
                    .size(34.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = LnsTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    if (!state.isRecording) {
                        haptics.click()
                        onFlipCamera()
                    }
                },
                enabled = !state.isRecording,
                modifier = Modifier
                    .size(34.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("flip_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_flip_camera),
                    tint = if (state.isRecording) LnsTextMuted else LnsTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Mode Switcher Stack (CAMCORDER / PRO PHOTO / PRO VIDEO)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBlack.copy(alpha = 0.6f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            ShootMode.entries.forEach { mode ->
                val selected = state.shootMode == mode
                val bgColor by animateColorAsState(
                    targetValue = if (selected) SignalAmber else Color.Transparent,
                    label = "mode_bg"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(bgColor)
                        .clickable(enabled = !state.isRecording) {
                            haptics.click()
                            onSelectMode(mode)
                        }
                        .testTag("mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) ObsidianBlack else LnsTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Tactile Primary Shutter / Record Button
        ShutterRecordTrigger(
            isVideoMode = state.shootMode.isVideoMode,
            isRecording = state.isRecording,
            isCapturing = state.isCapturingPhoto,
            onClick = {
                haptics.confirm()
                onTriggerShutter()
            }
        )

        // Real-time Manual Exposure Pills (EV / ISO / SS)
        val evStops = if (state.isManualExposure) 0f else state.evIndex * state.capabilities.evStep
        val activeIso = if (state.isManualExposure) state.manualIso else state.telemetry.iso
        val activeShutter = if (state.isManualExposure) state.manualShutterNs else state.telemetry.shutterNs

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ManualParamPill(
                label = "EV",
                value = CameraFormatters.formatEv(evStops),
                isSelected = state.activeControl == ManualControlType.EV,
                isManualActive = !state.isManualExposure && state.evIndex != 0,
                onClick = {
                    haptics.click()
                    onSelectControl(ManualControlType.EV)
                },
                tag = "control_pill_ev"
            )

            if (state.shootMode != ShootMode.CAMCORDER) {
                ManualParamPill(
                    label = "ISO",
                    value = activeIso.toString(),
                    isSelected = state.activeControl == ManualControlType.ISO,
                    isManualActive = state.isManualExposure,
                    onClick = {
                        haptics.click()
                        onSelectControl(ManualControlType.ISO)
                    },
                    tag = "control_pill_iso"
                )
                ManualParamPill(
                    label = "SS",
                    value = CameraFormatters.formatShutterSpeed(activeShutter),
                    isSelected = state.activeControl == ManualControlType.SHUTTER,
                    isManualActive = state.isManualExposure,
                    onClick = {
                        haptics.click()
                        onSelectControl(ManualControlType.SHUTTER)
                    },
                    tag = "control_pill_shutter"
                )
            }
        }

        // Quick Pro Assist Toggles
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (state.shootMode == ShootMode.PRO_PHOTO) {
                QuickHudToggle(
                    label = state.captureFormat.label,
                    active = state.captureFormat != com.example.model.CaptureFormat.JPEG,
                    accentColor = SignalAmber,
                    onClick = {
                        haptics.click()
                        onCycleFormat()
                    },
                    tag = "toggle_raw_format"
                )
            }
            QuickHudToggle(
                label = "HIST",
                active = state.histogramEnabled,
                accentColor = SignalAmber,
                onClick = {
                    haptics.click()
                    onToggleHistogram()
                },
                tag = "toggle_histogram"
            )
            QuickHudToggle(
                label = "PEAK",
                active = state.focusPeakingEnabled,
                accentColor = PeakingCyan,
                onClick = {
                    haptics.click()
                    onTogglePeaking()
                },
                tag = "toggle_peaking"
            )
            QuickHudToggle(
                label = if (state.gridOverlay == GridOverlayType.OFF) "GRID" else state.gridOverlay.label.take(4).uppercase(),
                active = state.gridOverlay != GridOverlayType.OFF,
                accentColor = SignalAmber,
                onClick = {
                    haptics.click()
                    onCycleGrid()
                },
                tag = "toggle_grid"
            )
            QuickHudToggle(
                label = if (state.filmFilter == FilmFilter.NONE) "FILM" else state.filmFilter.shortLabel,
                active = state.filmFilter != FilmFilter.NONE || state.isFilmPickerOpen,
                accentColor = SignalAmber,
                onClick = {
                    haptics.click()
                    onToggleFilmPicker()
                },
                tag = "toggle_film_picker"
            )
        }
    }
}

@Composable
private fun FilmStockPickerPanel(
    selectedFilter: FilmFilter,
    haptics: LnsHaptics,
    onSelectFilter: (FilmFilter) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(114.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonElevated.copy(alpha = 0.94f))
            .border(1.dp, SignalAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp)
            .testTag("film_stock_picker_panel"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "FILM / FRAME",
            style = MaterialTheme.typography.labelSmall,
            color = SignalAmber
        )

        FilmFilter.entries.forEach { filter ->
            val selected = selectedFilter == filter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) SignalAmberDim else ObsidianBlack.copy(alpha = 0.7f))
                    .border(
                        1.dp,
                        if (selected) SignalAmber else HairlineBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable {
                        haptics.click()
                        onSelectFilter(filter)
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("film_option_${filter.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = filter.label,
                    style = TelemetryMonoStyle.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) SignalAmber else LnsTextPrimary,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(ObsidianBlack.copy(alpha = 0.45f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "DONE",
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
        }
    }
}

@Composable
private fun ShutterRecordTrigger(
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 22.dp else 44.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "shutter_inner_size"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 6.dp else 22.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "shutter_inner_corner"
    )
    val innerColor by animateColorAsState(
        targetValue = when {
            isVideoMode -> TallyCrimson
            isCapturing -> SignalAmber
            else -> LnsTextPrimary
        },
        label = "shutter_inner_color"
    )

    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(ObsidianBlack)
            .border(
                width = 2.5.dp,
                color = if (isRecording) TallyCrimson else LnsTextPrimary.copy(alpha = 0.85f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("primary_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor)
        )
    }
}

@Composable
private fun ManualParamPill(
    label: String,
    value: String,
    isSelected: Boolean,
    isManualActive: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val borderColor = when {
        isSelected -> SignalAmber
        isManualActive -> SignalAmber.copy(alpha = 0.6f)
        else -> HairlineBorder
    }
    val bgColor = when {
        isSelected -> SignalAmberDim
        else -> TitaniumSurface.copy(alpha = 0.72f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected || isManualActive) SignalAmber else LnsTextMuted
        )
        Text(
            text = value,
            style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
            color = LnsTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickHudToggle(
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) accentColor.copy(alpha = 0.16f) else ObsidianBlack.copy(alpha = 0.55f))
            .border(
                1.dp,
                if (active) accentColor.copy(alpha = 0.8f) else HairlineBorder.copy(alpha = 0.6f),
                RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TelemetryMonoStyle,
            color = if (active) accentColor else LnsTextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Vertical Zoom Slider positioned right next to the left-hand controls
 * for seamless one-handed zoom adjustment while monitoring the frame.
 */
@Composable
fun VerticalZoomSliderStrip(
    minZoom: Float,
    maxZoom: Float,
    currentZoom: Float,
    haptics: LnsHaptics,
    onZoomChange: (Float) -> Unit
) {
    val safeMax = maxZoom.coerceAtLeast(minZoom + 0.5f)
    val fraction = ((currentZoom - minZoom) / (safeMax - minZoom)).coerceIn(0f, 1f)
    var lastDetentBucket by remember { mutableIntStateOf((currentZoom * 4f).roundToInt()) }

    fun updateZoomFromRatio(newRatio: Float) {
        val clamped = newRatio.coerceIn(minZoom, safeMax)
        val bucket = (clamped * 4f).roundToInt()
        if (bucket != lastDetentBucket) {
            lastDetentBucket = bucket
            haptics.tick()
        }
        onZoomChange(clamped)
    }

    Column(
        modifier = Modifier
            .width(46.dp)
            .heightIn(min = 240.dp, max = 360.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonSurface.copy(alpha = 0.78f))
            .border(1.dp, HairlineBorder.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("zoom_slider_strip"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = String.format(Locale.US, "%.1fx", currentZoom),
            style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
            color = SignalAmber,
            maxLines = 1
        )

        // Interactive Vertical Zoom Track
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(minZoom, safeMax) {
                    detectTapGestures { offset ->
                        val f = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        updateZoomFromRatio(minZoom + f * (safeMax - minZoom))
                    }
                }
                .pointerInput(minZoom, safeMax) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val f = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        updateZoomFromRatio(minZoom + f * (safeMax - minZoom))
                    }
                }
                .testTag("zoom_slider_track")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val topPad = 10.dp.toPx()
                val bottomPad = size.height - 10.dp.toPx()
                val trackHeight = (bottomPad - topPad).coerceAtLeast(1f)

                // Background ruler ticks
                val tickCount = 12
                for (i in 0..tickCount) {
                    val y = topPad + (i / tickCount.toFloat()) * trackHeight
                    val tickHalf = if (i % 3 == 0) 8.dp.toPx() else 4.dp.toPx()
                    drawLine(
                        color = HairlineBorder,
                        start = Offset(cx - tickHalf, y),
                        end = Offset(cx + tickHalf, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Active vertical track fill
                val thumbY = bottomPad - fraction * trackHeight
                drawLine(
                    color = HairlineBorder,
                    start = Offset(cx, topPad),
                    end = Offset(cx, bottomPad),
                    strokeWidth = 2.5.dp.toPx()
                )
                drawLine(
                    color = SignalAmber,
                    start = Offset(cx, thumbY),
                    end = Offset(cx, bottomPad),
                    strokeWidth = 3.dp.toPx()
                )

                // Precision Thumb Indicator
                drawCircle(
                    color = ObsidianBlack,
                    radius = 8.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = SignalAmber,
                    radius = 6.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
            }
        }

        // Quick focal stop presets
        val presets = remember(minZoom, safeMax) {
            listOf(1f, 2f, 5f).filter { it >= minZoom - 0.05f && it <= safeMax + 0.05f }
                .ifEmpty { listOf(minZoom) }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            presets.reversed().forEach { preset ->
                val active = kotlin.math.abs(currentZoom - preset) < 0.15f
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) SignalAmberDim else ObsidianBlack.copy(alpha = 0.55f))
                        .border(
                            1.dp,
                            if (active) SignalAmber else HairlineBorder.copy(alpha = 0.6f),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            haptics.click()
                            onZoomChange(preset.coerceIn(minZoom, safeMax))
                        }
                        .testTag("zoom_preset_${preset.toInt()}x"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${preset.toInt()}x",
                        style = TelemetryMonoStyle,
                        color = if (active) SignalAmber else LnsTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualPrecisionDial(
    state: CameraUiState,
    haptics: LnsHaptics,
    onEvChange: (Int) -> Unit,
    onIsoChange: (Int) -> Unit,
    onShutterChange: (Long) -> Unit,
    onResetAuto: () -> Unit,
    onClose: () -> Unit
) {
    val caps = state.capabilities
    val isoStops = remember(caps.isoRange) {
        CameraFormatters.standardIsoStops.filter {
            it in caps.isoRange.lower..caps.isoRange.upper
        }.ifEmpty { listOf(caps.isoRange.lower, caps.isoRange.upper) }
    }
    val shutterStops = remember(caps.shutterRangeNs) {
        CameraFormatters.standardShutterStopsNs.filter {
            it in caps.shutterRangeNs.lower..caps.shutterRangeNs.upper
        }.ifEmpty { listOf(caps.shutterRangeNs.lower, caps.shutterRangeNs.upper) }
    }

    val (title, displayVal, totalSteps, currentStep) = when (state.activeControl) {
        ManualControlType.EV -> {
            val minEv = caps.evIndexRange.lower
            val maxEv = caps.evIndexRange.upper
            val steps = (maxEv - minEv).coerceAtLeast(1)
            val idx = (state.evIndex - minEv).coerceIn(0, steps)
            Quadruple(
                "EXPOSURE",
                CameraFormatters.formatEv(state.evIndex * caps.evStep),
                steps,
                idx
            )
        }
        ManualControlType.ISO -> {
            val closestIdx = isoStops.indices.minByOrNull {
                kotlin.math.abs(isoStops[it] - state.manualIso)
            } ?: 0
            Quadruple(
                "ISO GAIN",
                state.manualIso.toString(),
                (isoStops.size - 1).coerceAtLeast(1),
                closestIdx
            )
        }
        ManualControlType.SHUTTER -> {
            val closestIdx = shutterStops.indices.minByOrNull {
                kotlin.math.abs(shutterStops[it] - state.manualShutterNs)
            } ?: 0
            Quadruple(
                "SHUTTER",
                CameraFormatters.formatShutterSpeed(state.manualShutterNs),
                (shutterStops.size - 1).coerceAtLeast(1),
                closestIdx
            )
        }
        ManualControlType.NONE -> Quadruple("", "", 1, 0)
    }

    var lastReportedStep by remember(state.activeControl) { mutableIntStateOf(currentStep) }

    fun applyStep(stepIdx: Int) {
        val clamped = stepIdx.coerceIn(0, totalSteps)
        if (clamped != lastReportedStep) {
            lastReportedStep = clamped
            haptics.tick()
        }
        when (state.activeControl) {
            ManualControlType.EV -> onEvChange(caps.evIndexRange.lower + clamped)
            ManualControlType.ISO -> onIsoChange(isoStops[clamped])
            ManualControlType.SHUTTER -> onShutterChange(shutterStops[clamped])
            ManualControlType.NONE -> Unit
        }
    }

    Column(
        modifier = Modifier
            .width(74.dp)
            .height(276.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonElevated.copy(alpha = 0.92f))
            .border(1.dp, SignalAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag("manual_precision_dial"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = SignalAmber
        )
        Text(
            text = displayVal,
            style = TelemetryMonoLargeStyle,
            color = LnsTextPrimary,
            maxLines = 1
        )

        // Vertical Stop Scrubber
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(state.activeControl, totalSteps) {
                    detectTapGestures { offset ->
                        val frac = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        applyStep((frac * totalSteps).roundToInt())
                    }
                }
                .pointerInput(state.activeControl, totalSteps) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        applyStep((frac * totalSteps).roundToInt())
                    }
                }
                .testTag("manual_dial_scrubber")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val topPad = 8.dp.toPx()
                val bottomPad = size.height - 8.dp.toPx()
                val h = (bottomPad - topPad).coerceAtLeast(1f)
                val cx = size.width / 2f

                for (i in 0..totalSteps) {
                    val f = i / totalSteps.toFloat()
                    val y = bottomPad - f * h
                    val isCurrent = i == currentStep
                    val halfW = if (isCurrent) 22.dp.toPx() else if (i % 3 == 0) 14.dp.toPx() else 8.dp.toPx()
                    drawLine(
                        color = if (isCurrent) SignalAmber else HairlineBorder,
                        start = Offset(cx - halfW, y),
                        end = Offset(cx + halfW, y),
                        strokeWidth = if (isCurrent) 2.6.dp.toPx() else 1.2.dp.toPx()
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBlack.copy(alpha = 0.7f))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(6.dp))
                    .clickable {
                        haptics.click()
                        onResetAuto()
                    }
                    .testTag("manual_dial_auto_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AUTO",
                    style = TelemetryMonoStyle,
                    color = if (!state.isManualExposure) SignalAmber else LnsTextSecondary
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(ObsidianBlack.copy(alpha = 0.45f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "DONE",
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
