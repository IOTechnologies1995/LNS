package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.GridOverlayType
import com.example.model.HistogramData
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HistogramBlue
import com.example.ui.theme.HistogramGreen
import com.example.ui.theme.HistogramLuma
import com.example.ui.theme.HistogramRed
import com.example.ui.theme.LnsTextMuted
import com.example.ui.theme.LnsTextPrimary
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TallyCrimson
import com.example.ui.theme.TelemetryMonoStyle
import kotlin.math.roundToInt

@Composable
fun GridOverlayCanvas(
    gridType: GridOverlayType,
    modifier: Modifier = Modifier
) {
    if (gridType == GridOverlayType.OFF) return

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("viewfinder_grid_overlay")
    ) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.34f)
        val shadowColor = Color.Black.copy(alpha = 0.30f)
        val strokePx = 1.dp.toPx()

        fun drawGuideLine(start: Offset, end: Offset) {
            drawLine(
                color = shadowColor,
                start = start + Offset(1f, 1f),
                end = end + Offset(1f, 1f),
                strokeWidth = strokePx * 1.6f
            )
            drawLine(
                color = lineColor,
                start = start,
                end = end,
                strokeWidth = strokePx
            )
        }

        when (gridType) {
            GridOverlayType.THIRDS -> {
                val x1 = w / 3f
                val x2 = (2f * w) / 3f
                val y1 = h / 3f
                val y2 = (2f * h) / 3f
                drawGuideLine(Offset(x1, 0f), Offset(x1, h))
                drawGuideLine(Offset(x2, 0f), Offset(x2, h))
                drawGuideLine(Offset(0f, y1), Offset(w, y1))
                drawGuideLine(Offset(0f, y2), Offset(w, y2))
            }
            GridOverlayType.GOLDEN -> {
                val phiRatio = 0.381966f
                val invPhi = 1f - phiRatio
                val x1 = w * phiRatio
                val x2 = w * invPhi
                val y1 = h * phiRatio
                val y2 = h * invPhi
                drawGuideLine(Offset(x1, 0f), Offset(x1, h))
                drawGuideLine(Offset(x2, 0f), Offset(x2, h))
                drawGuideLine(Offset(0f, y1), Offset(w, y1))
                drawGuideLine(Offset(0f, y2), Offset(w, y2))
            }
            GridOverlayType.CROSSHAIR -> {
                val cx = w / 2f
                val cy = h / 2f
                val arm = 24.dp.toPx()
                drawGuideLine(Offset(cx - arm, cy), Offset(cx + arm, cy))
                drawGuideLine(Offset(cx, cy - arm), Offset(cx, cy + arm))
                drawCircle(
                    color = lineColor,
                    radius = 36.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = strokePx)
                )
            }
            GridOverlayType.CINEMA_239 -> {
                // Frame 2.39:1 scope bars inside current viewport
                val targetHeight = (w / 2.39f).coerceAtMost(h * 0.85f)
                val barHeight = ((h - targetHeight) / 2f).coerceAtLeast(0f)
                if (barHeight > 2f) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.58f),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(w, barHeight)
                    )
                    drawRect(
                        color = Color.Black.copy(alpha = 0.58f),
                        topLeft = Offset(0f, h - barHeight),
                        size = androidx.compose.ui.geometry.Size(w, barHeight)
                    )
                    drawGuideLine(Offset(0f, barHeight), Offset(w, barHeight))
                    drawGuideLine(Offset(0f, h - barHeight), Offset(w, h - barHeight))
                }
            }
            GridOverlayType.OFF -> Unit
        }
    }
}

@Composable
fun FocusPeakingOverlay(
    peakingBitmap: Bitmap?,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || peakingBitmap == null) return
    val imageBitmap = remember(peakingBitmap) { peakingBitmap.asImageBitmap() }
    Image(
        bitmap = imageBitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_peaking_overlay")
    )
}

@Composable
fun TapFocusReticle(
    tapPoint: Offset?,
    triggerKey: Long,
    modifier: Modifier = Modifier
) {
    if (tapPoint == null) return
    val scale = remember(triggerKey) { Animatable(1.35f) }
    val alpha = remember(triggerKey) { Animatable(1f) }

    LaunchedEffect(triggerKey) {
        scale.snapTo(1.35f)
        alpha.snapTo(1f)
        scale.animateTo(1.0f, animationSpec = tween(180))
        kotlinx.coroutines.delay(1400L)
        alpha.animateTo(0f, animationSpec = tween(350))
    }

    val boxSize = 68.dp
    val halfPx = with(LocalDensity.current) { (boxSize / 2).toPx() }

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = (tapPoint.x - halfPx).roundToInt(),
                    y = (tapPoint.y - halfPx).roundToInt()
                )
            }
            .size(boxSize)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val currentAlpha = alpha.value
            if (currentAlpha <= 0.01f) return@Canvas
            val s = scale.value
            val inset = (size.width * (1f - 1f / s)) / 2f
            val left = inset
            val top = inset
            val right = size.width - inset
            val bottom = size.height - inset
            val corner = 12.dp.toPx()
            val stroke = 1.8.dp.toPx()
            val color = SignalAmber.copy(alpha = currentAlpha)

            // Four L-brackets
            drawLine(color, Offset(left, top), Offset(left + corner, top), stroke)
            drawLine(color, Offset(left, top), Offset(left, top + corner), stroke)

            drawLine(color, Offset(right, top), Offset(right - corner, top), stroke)
            drawLine(color, Offset(right, top), Offset(right, top + corner), stroke)

            drawLine(color, Offset(left, bottom), Offset(left + corner, bottom), stroke)
            drawLine(color, Offset(left, bottom), Offset(left, bottom - corner), stroke)

            drawLine(color, Offset(right, bottom), Offset(right - corner, bottom), stroke)
            drawLine(color, Offset(right, bottom), Offset(right, bottom - corner), stroke)

            drawCircle(
                color = color.copy(alpha = currentAlpha * 0.7f),
                radius = 2.dp.toPx(),
                center = center
            )
        }
    }
}

@Composable
fun LiveHistogramCard(
    histogram: HistogramData,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(156.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CarbonSurface.copy(alpha = 0.78f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("live_histogram_card"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HIST RGB+Y",
                    style = TelemetryMonoStyle.copy(fontSize = androidx.compose.ui.unit.TextUnit.Unspecified),
                    color = LnsTextMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val sColor = if (histogram.shadowClipPct > 3f) SignalAmber else LnsTextMuted
                    val hColor = if (histogram.highlightClipPct > 2f) TallyCrimson else LnsTextMuted
                    Text(
                        text = "S${histogram.shadowClipPct.roundToInt()}%",
                        style = TelemetryMonoStyle,
                        color = sColor
                    )
                    Text(
                        text = "H${histogram.highlightClipPct.roundToInt()}%",
                        style = TelemetryMonoStyle,
                        color = hColor
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val w = size.width
                val h = size.height
                val bins = histogram.lumaBins.size
                if (bins < 2) return@Canvas

                // Subtle 25 / 50 / 75% IRE grid lines
                val gridColor = Color.White.copy(alpha = 0.08f)
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 1f
                    )
                }

                fun drawChannel(values: FloatArray, strokeColor: Color, fillAlpha: Float) {
                    val path = Path()
                    val stepX = w / (values.size - 1).toFloat()
                    path.moveTo(0f, h)
                    for (i in values.indices) {
                        val x = i * stepX
                        val y = h - (values[i].coerceIn(0f, 1f) * (h - 2f))
                        path.lineTo(x, y)
                    }
                    path.lineTo(w, h)
                    path.close()
                    drawPath(
                        path = path,
                        color = strokeColor.copy(alpha = fillAlpha),
                        blendMode = BlendMode.Screen
                    )
                    val linePath = Path()
                    for (i in values.indices) {
                        val x = i * stepX
                        val y = h - (values[i].coerceIn(0f, 1f) * (h - 2f))
                        if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                    }
                    drawPath(
                        path = linePath,
                        color = strokeColor.copy(alpha = 0.85f),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }

                drawChannel(histogram.redBins, HistogramRed, 0.24f)
                drawChannel(histogram.greenBins, HistogramGreen, 0.24f)
                drawChannel(histogram.blueBins, HistogramBlue, 0.24f)
                drawChannel(histogram.lumaBins, HistogramLuma, 0.28f)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "AVG ${histogram.meanLumaPct.roundToInt()}% IRE",
                    style = TelemetryMonoStyle,
                    color = LnsTextPrimary.copy(alpha = 0.8f)
                )
                Text(
                    text = "0..255",
                    style = TelemetryMonoStyle,
                    color = LnsTextMuted
                )
            }
        }
    }
}
