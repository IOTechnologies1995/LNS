package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FilmFilter
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.random.Random

/**
 * Low-latency 60fps real-time viewfinder overlay for analog film stocks and instant frames:
 * - 35mm: Warm Portra halation wash, subtle cinema border, animated fine grain, 35MM • 400 stamp
 * - 16mm: Cool-emerald indie contrast wash, rounded gate aperture mask, medium grain, 16MM • 500T
 * - Super 8mm: Vintage Kodachrome amber wash, rounded gate + left sprocket perforation, lively grain
 * - Polaroid Frame: Creamy instant-film fade + archival off-white paper matte with bottom chin
 */
@Composable
fun FilmFilterOverlay(
    filter: FilmFilter,
    modifier: Modifier = Modifier
) {
    if (filter == FilmFilter.NONE) return

    // Lightweight 15fps seed tick for organic living film grain without saturating main thread
    var grainTick by remember(filter) { mutableIntStateOf(0) }
    LaunchedEffect(filter) {
        if (filter == FilmFilter.FILM_35MM ||
            filter == FilmFilter.FILM_16MM ||
            filter == FilmFilter.SUPER_8MM
        ) {
            while (true) {
                delay(66L)
                grainTick++
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("film_filter_overlay_${filter.name.lowercase()}")
    ) {
        val w = size.width
        val h = size.height
        val shortEdge = min(w, h)

        when (filter) {
            FilmFilter.NONE -> Unit

            FilmFilter.FILM_35MM -> {
                // Warm golden highlight halation + subtle vignette
                drawRect(
                    color = Color(0xFFFFB74D).copy(alpha = 0.085f),
                    blendMode = BlendMode.Screen
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.34f)
                        ),
                        center = center,
                        radius = shortEdge * 0.85f
                    )
                )
                drawLiveGrain(grainTick, w, h, count = 240, alpha = 0.14f)

                val barH = shortEdge * 0.034f
                drawRect(Color(0xFF0A0B0D), Offset.Zero, Size(w, barH))
                drawRect(Color(0xFF0A0B0D), Offset(0f, h - barH), Size(w, barH))

                val stamp = textMeasurer.measure(
                    text = filter.badgeCode,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFFFF951A).copy(alpha = 0.85f)
                    )
                )
                drawText(
                    textLayoutResult = stamp,
                    topLeft = Offset(
                        x = (w - stamp.size.width) / 2f,
                        y = h - barH - stamp.size.height - 8.dp.toPx()
                    )
                )
            }

            FilmFilter.FILM_16MM -> {
                // Indie 16mm cool-teal shadows + organic grain + rounded gate
                drawRect(
                    color = Color(0xFF1D5255).copy(alpha = 0.11f),
                    blendMode = BlendMode.Overlay
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.44f)
                        ),
                        center = center,
                        radius = shortEdge * 0.80f
                    )
                )
                drawLiveGrain(grainTick, w, h, count = 380, alpha = 0.19f)

                val inset = shortEdge * 0.036f
                val corner = shortEdge * 0.05f
                val gatePath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, w, h))
                    addRoundRect(
                        RoundRect(
                            left = inset,
                            top = inset,
                            right = w - inset,
                            bottom = h - inset,
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    )
                }
                drawPath(gatePath, Color(0xFF07080A))

                val stamp = textMeasurer.measure(
                    text = filter.badgeCode,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                )
                drawText(
                    textLayoutResult = stamp,
                    topLeft = Offset(
                        x = (w - stamp.size.width) / 2f,
                        y = h - inset - stamp.size.height - 8.dp.toPx()
                    )
                )
            }

            FilmFilter.SUPER_8MM -> {
                // Vintage Kodachrome warm amber wash + heavier grain + rounded gate + sprocket notch
                drawRect(
                    color = Color(0xFFD9822B).copy(alpha = 0.14f),
                    blendMode = BlendMode.Softlight
                )
                drawRect(
                    color = Color(0xFFFFD080).copy(alpha = 0.06f)
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f)
                        ),
                        center = center,
                        radius = shortEdge * 0.76f
                    )
                )
                drawLiveGrain(grainTick, w, h, count = 520, alpha = 0.24f)

                val inset = shortEdge * 0.052f
                val corner = shortEdge * 0.072f
                val gatePath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, w, h))
                    addRoundRect(
                        RoundRect(
                            left = inset,
                            top = inset,
                            right = w - inset,
                            bottom = h - inset,
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    )
                }
                drawPath(gatePath, Color(0xFF07080A))

                // Super 8mm left-edge registration sprocket perforation
                val perfW = inset * 1.45f
                val perfH = shortEdge * 0.14f
                val perfTop = (h - perfH) / 2f
                drawRoundRect(
                    color = Color(0xFF050607),
                    topLeft = Offset(0f, perfTop),
                    size = Size(perfW, perfH),
                    cornerRadius = CornerRadius(corner * 0.45f, corner * 0.45f)
                )
                drawRoundRect(
                    color = Color(0xFFFFD7A0).copy(alpha = 0.22f),
                    topLeft = Offset(0f, perfTop),
                    size = Size(perfW, perfH),
                    cornerRadius = CornerRadius(corner * 0.45f, corner * 0.45f),
                    style = Stroke(width = 1.dp.toPx())
                )

                val stamp = textMeasurer.measure(
                    text = filter.badgeCode,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = Color(0xFFFFC166).copy(alpha = 0.65f)
                    )
                )
                drawText(
                    textLayoutResult = stamp,
                    topLeft = Offset(
                        x = (w - stamp.size.width) / 2f,
                        y = h - inset - stamp.size.height - 8.dp.toPx()
                    )
                )
            }

            FilmFilter.POLAROID_FRAME -> {
                // Warm creamy instant-film fade inside the window
                drawRect(
                    color = Color(0xFFF6E7CB).copy(alpha = 0.09f)
                )

                // Archival cream paper border with wider Polaroid bottom chin
                val sideBorder = shortEdge * 0.068f
                val topBorder = shortEdge * 0.068f
                val bottomBorder = shortEdge * 0.22f

                val framePath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, w, h))
                    addRect(
                        Rect(
                            left = sideBorder,
                            top = topBorder,
                            right = w - sideBorder,
                            bottom = h - bottomBorder
                        )
                    )
                }
                drawPath(framePath, Color(0xFFF3EFE6).copy(alpha = 0.96f))

                // Inner shadow bevel along photo cutout
                drawRect(
                    color = Color(0xFF28241E).copy(alpha = 0.25f),
                    topLeft = Offset(sideBorder, topBorder),
                    size = Size(w - sideBorder * 2f, h - topBorder - bottomBorder),
                    style = Stroke(width = 2.dp.toPx())
                )

                val label = textMeasurer.measure(
                    text = filter.badgeCode,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 1.8.sp,
                        color = Color(0xFF3A3630).copy(alpha = 0.72f)
                    )
                )
                drawText(
                    textLayoutResult = label,
                    topLeft = Offset(
                        x = (w - label.size.width) / 2f,
                        y = h - bottomBorder + (bottomBorder - label.size.height) * 0.42f
                    )
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLiveGrain(
    seed: Int,
    w: Float,
    h: Float,
    count: Int,
    alpha: Float
) {
    val rnd = Random(seed * 7919 + 13)
    val dotSize = 1.6.dp.toPx()
    for (i in 0 until count) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val isLight = (i and 1) == 0
        drawRect(
            color = if (isLight) {
                Color(0xFFF5F1E6).copy(alpha = alpha)
            } else {
                Color(0xFF141210).copy(alpha = alpha)
            },
            topLeft = Offset(x, y),
            size = Size(dotSize, dotSize)
        )
    }
}
