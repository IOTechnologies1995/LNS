package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraUiState
import com.example.model.CaptureFormat
import com.example.model.ControlHandedness
import com.example.model.FilmFilter
import com.example.model.FocusPeakingColor
import com.example.model.GridOverlayType
import com.example.model.PeakingSensitivity
import com.example.model.VideoFpsOption
import com.example.model.VideoQualityOption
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: CameraUiState,
    haptics: LnsHaptics,
    onSetCaptureFormat: (CaptureFormat) -> Unit,
    onSetVideoQuality: (VideoQualityOption) -> Unit,
    onSetVideoFps: (VideoFpsOption) -> Unit,
    onSetGridOverlay: (GridOverlayType) -> Unit,
    onSetPeakingColor: (FocusPeakingColor) -> Unit,
    onSetPeakingSensitivity: (PeakingSensitivity) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetMetadataLoggingEnabled: (Boolean) -> Unit,
    onSetControlHandedness: (ControlHandedness) -> Unit = {},
    onSetFilmFilter: (FilmFilter) -> Unit = {},
    onSetQrScannerEnabled: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = LnsTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .testTag("settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = LnsTextPrimary
                    )
                    Text(
                        text = "SENSOR ID ${state.capabilities.cameraId} • RAW ${if (state.capabilities.supportsRaw) "READY" else "JPEG-ONLY"}",
                        style = TelemetryMonoStyle,
                        color = LnsTextMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = LnsTextSecondary
                    )
                }
            }

            // Controls Placement (Left / Right)
            SettingGroup(title = stringResource(R.string.settings_control_handedness)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlHandedness.entries.forEach { side ->
                        OptionChip(
                            label = side.label,
                            selected = state.controlHandedness == side,
                            onClick = {
                                haptics.click()
                                onSetControlHandedness(side)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setting_handedness_${side.name.lowercase()}")
                        )
                    }
                }
            }

            // Film Stock & Instant Frame
            SettingGroup(title = stringResource(R.string.settings_film_filter)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilmFilter.entries.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { filter ->
                                OptionChip(
                                    label = filter.label,
                                    selected = state.filmFilter == filter,
                                    onClick = {
                                        haptics.click()
                                        onSetFilmFilter(filter)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setting_film_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Capture Format (Photo)
            SettingGroup(title = stringResource(R.string.settings_capture_format)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptureFormat.entries.forEach { format ->
                        OptionChip(
                            label = format.label,
                            selected = state.captureFormat == format,
                            onClick = {
                                haptics.click()
                                onSetCaptureFormat(format)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!state.capabilities.supportsRaw) {
                    Text(
                        text = stringResource(R.string.raw_unavailable_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = LnsTextMuted
                    )
                }
            }

            // Video Resolution
            SettingGroup(title = stringResource(R.string.settings_video_quality)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.capabilities.availableQualities.forEach { quality ->
                        OptionChip(
                            label = quality.label,
                            selected = state.videoQuality == quality,
                            onClick = {
                                haptics.click()
                                onSetVideoQuality(quality)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Video Target FPS
            SettingGroup(title = stringResource(R.string.settings_video_fps)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoFpsOption.entries.forEach { fps ->
                        OptionChip(
                            label = fps.label,
                            selected = state.videoFps == fps,
                            onClick = {
                                haptics.click()
                                onSetVideoFps(fps)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Framing Grid
            SettingGroup(title = stringResource(R.string.settings_grid_type)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GridOverlayType.entries.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { grid ->
                                OptionChip(
                                    label = grid.label,
                                    selected = state.gridOverlay == grid,
                                    onClick = {
                                        haptics.click()
                                        onSetGridOverlay(grid)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Focus Peaking Color & Sensitivity
            SettingGroup(title = stringResource(R.string.settings_peaking_color)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusPeakingColor.entries.forEach { color ->
                        OptionChip(
                            label = color.label,
                            selected = state.focusPeakingColor == color,
                            onClick = {
                                haptics.click()
                                onSetPeakingColor(color)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SettingGroup(title = stringResource(R.string.settings_peaking_sensitivity)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeakingSensitivity.entries.forEach { sens ->
                        OptionChip(
                            label = sens.label,
                            selected = state.peakingSensitivity == sens,
                            onClick = {
                                haptics.click()
                                onSetPeakingSensitivity(sens)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SettingSwitchRow(
                title = stringResource(R.string.settings_qr_scanner),
                checked = state.qrScannerEnabled,
                onCheckedChange = {
                    haptics.click()
                    onSetQrScannerEnabled(it)
                },
                modifier = Modifier.testTag("setting_qr_scanner_switch")
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_haptics),
                checked = state.hapticsEnabled,
                onCheckedChange = {
                    onSetHapticsEnabled(it)
                }
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_metadata_logging),
                checked = state.metadataLoggingEnabled,
                onCheckedChange = {
                    haptics.click()
                    onSetMetadataLoggingEnabled(it)
                }
            )
        }
    }
}

@Composable
private fun SettingGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonElevated)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = LnsTextSecondary
        )
        content()
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) SignalAmberDim else ObsidianBlack.copy(alpha = 0.65f))
            .border(
                1.dp,
                if (selected) SignalAmber else HairlineBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TelemetryMonoStyle,
            color = if (selected) SignalAmber else LnsTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonElevated)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = LnsTextPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = SignalAmber
            )
        )
    }
}
