package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraFormatters
import com.example.model.CaptureLogEntry
import com.example.model.FilmFilter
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
import com.example.ui.theme.TelemetryMonoStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataLogSheet(
    logs: List<CaptureLogEntry>,
    haptics: LnsHaptics,
    onExportJsonString: () -> String,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(onExportJsonString().toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = LnsTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 600.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .testTag("metadata_log_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.metadata_log_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = LnsTextPrimary
                    )
                    Text(
                        text = "${logs.size} logged capture${if (logs.size == 1) "" else "s"}",
                        style = TelemetryMonoStyle,
                        color = LnsTextMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (logs.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.click()
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "LNS Session Metadata Log")
                                    putExtra(Intent.EXTRA_TEXT, onExportJsonString())
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Metadata JSON"))
                            },
                            modifier = Modifier.testTag("share_metadata_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share metadata log",
                                tint = SignalAmber
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.click()
                                exportDocumentLauncher.launch("lns_metadata_${System.currentTimeMillis()}.json")
                            },
                            modifier = Modifier.testTag("export_metadata_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = stringResource(R.string.metadata_export_json),
                                tint = PeakingCyan
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.click()
                                onClearLogs()
                            },
                            modifier = Modifier.testTag("clear_metadata_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = stringResource(R.string.metadata_clear_log),
                                tint = TallyCrimson
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_sheet),
                            tint = LnsTextSecondary
                        )
                    }
                }
            }

            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarbonElevated)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.metadata_log_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LnsTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(logs, key = { it.id }) { entry ->
                        MetadataEntryCard(entry = entry)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataEntryCard(entry: CaptureLogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonElevated)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(SignalAmberDim)
                        .border(1.dp, SignalAmber.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = entry.formatLabel,
                        style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = SignalAmber
                    )
                }
                Text(
                    text = entry.mode.fullLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = LnsTextPrimary
                )
            }
            Text(
                text = entry.timestampIso.substringAfter('T').substringBefore('.'),
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
        }

        Text(
            text = entry.fileName,
            style = TelemetryMonoStyle,
            color = LnsTextSecondary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetaChip("ISO", "${entry.iso} ${if (entry.isManualExposure) "MAN" else "AE"}")
            MetaChip("SHUTTER", entry.shutterLabel)
            MetaChip("EV", CameraFormatters.formatEv(entry.evCompensationStops))
            MetaChip("OPTICS", String.format(Locale.US, "f/%.1f • %.1fmm", entry.aperture, entry.focalLengthMm))
            MetaChip("ZOOM", String.format(Locale.US, "%.1fx", entry.zoomRatio))
            MetaChip("RES", entry.resolutionLabel)
            if (entry.filmFilter != FilmFilter.NONE) {
                MetaChip("LOOK", entry.filmFilter.label)
            }
            if (entry.fps != null) {
                MetaChip("FPS", "${entry.fps}p")
            }
            if (entry.durationMs != null) {
                MetaChip("DUR", CameraFormatters.formatTimecode(entry.durationMs))
            }
            MetaChip("SIZE", CameraFormatters.formatFileSize(entry.fileSizeBytes))
            MetaChip(
                "LUMA",
                "${entry.meanLumaPct.roundToInt()}% (S${entry.shadowClipPct.roundToInt()}% H${entry.highlightClipPct.roundToInt()}%)"
            )
            MetaChip("FOCUS", "${entry.afState} • ${CameraFormatters.formatFocusDistance(entry.focusDistanceDiopters)}")
        }

        if (entry.exifSummary.isNotEmpty()) {
            val summaryText = entry.exifSummary.entries.joinToString("  |  ") { "${it.key}: ${it.value}" }
            Text(
                text = summaryText,
                style = TelemetryMonoStyle,
                color = LnsTextMuted
            )
        }
    }
}

@Composable
private fun MetaChip(label: String, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianBlack.copy(alpha = 0.65f))
            .border(1.dp, HairlineBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = TelemetryMonoStyle, color = LnsTextMuted)
        Text(text = value, style = TelemetryMonoStyle, color = LnsTextPrimary)
    }
}
