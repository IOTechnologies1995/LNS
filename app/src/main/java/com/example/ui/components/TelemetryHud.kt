package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CameraFormatters
import com.example.model.CameraUiState
import com.example.model.ShootMode
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LnsTextMuted
import com.example.ui.theme.LnsTextPrimary
import com.example.ui.theme.LnsTextSecondary
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TallyCrimson
import com.example.ui.theme.TallyCrimsonDim
import com.example.ui.theme.TelemetryMonoLargeStyle
import com.example.ui.theme.TelemetryMonoStyle
import java.util.Locale

@Composable
fun TelemetryHud(
    state: CameraUiState,
    modifier: Modifier = Modifier
) {
    val activeIso = if (state.isManualExposure) state.manualIso else state.telemetry.iso
    val activeShutter = if (state.isManualExposure) state.manualShutterNs else state.telemetry.shutterNs
    val evStops = if (state.isManualExposure) 0f else state.evIndex * state.capabilities.evStep

    Column(
        modifier = modifier.testTag("telemetry_hud"),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Recording Tally + Live Audio Meter
        if (state.isRecording) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TallyCrimsonDim)
                    .border(1.dp, TallyCrimson, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("recording_tally_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(TallyCrimson)
                )
                Text(
                    text = "REC ${CameraFormatters.formatTimecode(state.recordingDurationMs)}",
                    style = TelemetryMonoLargeStyle,
                    color = LnsTextPrimary
                )
                // Audio VU bar
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CarbonSurface)
                ) {
                    val levelColor by animateColorAsState(
                        targetValue = when {
                            state.audioAmplitude > 0.85f -> TallyCrimson
                            state.audioAmplitude > 0.6f -> SignalAmber
                            else -> PhosphorGreen
                        },
                        label = "vu_color"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(state.audioAmplitude.coerceIn(0.05f, 1f))
                            .background(levelColor)
                    )
                }
            }
        }

        // Primary Exposure + Lens Strip
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(CarbonSurface.copy(alpha = 0.78f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryCell(
                label = if (state.isManualExposure) "EXP MAN" else "EXP AE",
                value = if (state.isManualExposure) "LOCK" else CameraFormatters.formatEv(evStops),
                highlight = state.isManualExposure
            )
            TelemetryCell(
                label = "ISO",
                value = activeIso.toString(),
                highlight = state.isManualExposure
            )
            TelemetryCell(
                label = "SHUTTER",
                value = CameraFormatters.formatShutterSpeed(activeShutter),
                highlight = state.isManualExposure
            )
            TelemetryCell(
                label = "OPTICS",
                value = String.format(
                    Locale.US,
                    "f/%.1f • %dmm",
                    state.telemetry.aperture,
                    (state.capabilities.focalLengthMm * state.zoomRatio).toInt()
                ),
                highlight = false
            )
        }

        // Secondary Format + Focus + AF/AE Status Strip
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CarbonSurface.copy(alpha = 0.72f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modeBadge = when (state.shootMode) {
                ShootMode.CAMCORDER -> "CAM ${state.videoQuality.label.substringBefore(" ")}"
                ShootMode.PRO_VIDEO -> "PRO ${state.videoQuality.label.substringBefore(" ")} ${state.videoFps.label}"
                ShootMode.PRO_PHOTO -> state.captureFormat.label
            }
            Text(
                text = modeBadge,
                style = TelemetryMonoStyle,
                color = SignalAmber
            )
            Text(
                text = "•",
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
            Text(
                text = "AF ${state.telemetry.afState}",
                style = TelemetryMonoStyle,
                color = LnsTextSecondary
            )
            Text(
                text = "•",
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
            Text(
                text = CameraFormatters.formatFocusDistance(state.telemetry.focusDistanceDiopters),
                style = TelemetryMonoStyle,
                color = LnsTextSecondary
            )
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    highlight: Boolean
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = TelemetryMonoStyle.copy(fontSize = androidx.compose.ui.unit.TextUnit.Unspecified),
            color = LnsTextMuted
        )
        Text(
            text = value,
            style = TelemetryMonoStyle,
            color = if (highlight) SignalAmber else LnsTextPrimary
        )
    }
}
