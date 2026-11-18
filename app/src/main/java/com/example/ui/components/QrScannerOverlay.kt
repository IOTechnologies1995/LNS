package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.QrPayloadType
import com.example.model.QrScanResult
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

@Composable
fun QrDetectionPill(
    qrResult: QrScanResult?,
    haptics: LnsHaptics,
    onOpenUri: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onExpandDetail: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = qrResult != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        qrResult?.let { result ->
            Row(
                modifier = Modifier
                    .widthIn(max = 264.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CarbonSurface.copy(alpha = 0.90f))
                    .border(1.dp, SignalAmber.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.click()
                        onExpandDetail()
                    }
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("qr_detection_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = iconForQrType(result.type),
                    contentDescription = null,
                    tint = SignalAmber,
                    modifier = Modifier.size(18.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = result.type.badgeLabel,
                        style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = SignalAmber,
                        maxLines = 1
                    )
                    Text(
                        text = result.displayText,
                        style = MaterialTheme.typography.bodySmall,
                        color = LnsTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val actionUri = result.actionUri
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SignalAmberDim)
                        .border(1.dp, SignalAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                        .clickable {
                            haptics.click()
                            if (actionUri != null) {
                                onOpenUri(actionUri)
                            } else {
                                onCopyText(result.wifiPassword ?: result.rawValue)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("qr_action_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(
                            if (actionUri != null) R.string.qr_open_action else R.string.qr_copy_action
                        ),
                        style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = SignalAmber,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("qr_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_dismiss_qr),
                        tint = LnsTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QrDetailDialog(
    qrResult: QrScanResult,
    haptics: LnsHaptics,
    onOpenUri: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CarbonSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(16.dp)
                .testTag("qr_detail_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Icon(
                        imageVector = iconForQrType(qrResult.type),
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.qr_detail_title),
                            style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold),
                            color = LnsTextPrimary
                        )
                        Text(
                            text = qrResult.type.badgeLabel,
                            style = TelemetryMonoStyle,
                            color = SignalAmber
                        )
                    }
                }
                IconButton(onClick = {
                    haptics.click()
                    onDismiss()
                }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = LnsTextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarbonElevated)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (qrResult.type == QrPayloadType.WIFI && !qrResult.wifiSsid.isNullOrBlank()) {
                    Text(
                        text = "NETWORK: ${qrResult.wifiSsid}",
                        style = TelemetryMonoStyle,
                        color = LnsTextPrimary
                    )
                    if (!qrResult.wifiPassword.isNullOrEmpty()) {
                        Text(
                            text = "PASSKEY: ${qrResult.wifiPassword}",
                            style = TelemetryMonoStyle,
                            color = LnsTextSecondary
                        )
                    }
                } else {
                    Text(
                        text = qrResult.rawValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LnsTextPrimary
                    )
                }
                if (qrResult.actionUri != null) {
                    Text(
                        text = qrResult.actionUri,
                        style = TelemetryMonoStyle,
                        color = LnsTextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.click()
                        onCopyText(qrResult.wifiPassword ?: qrResult.rawValue)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = LnsTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.qr_copy_action),
                        style = TelemetryMonoStyle,
                        color = LnsTextPrimary
                    )
                }

                qrResult.actionUri?.let { uri ->
                    Button(
                        onClick = {
                            haptics.click()
                            onOpenUri(uri)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalAmber,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.qr_open_action),
                            style = TelemetryMonoStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun iconForQrType(type: QrPayloadType): ImageVector = when (type) {
    QrPayloadType.URL -> Icons.Filled.Language
    QrPayloadType.WIFI -> Icons.Filled.Wifi
    QrPayloadType.EMAIL -> Icons.Filled.Email
    QrPayloadType.PHONE -> Icons.Filled.Phone
    QrPayloadType.GEO -> Icons.Filled.LocationOn
    QrPayloadType.SMS, QrPayloadType.TEXT -> Icons.Filled.QrCode2
}
