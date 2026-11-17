package com.example.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.FilmFilter
import kotlin.math.min
import kotlin.random.Random

/**
 * Applies authentic analog film stock color grading, procedural film grain,
 * cinema gate masks (16mm / Super 8mm), and Polaroid instant frames onto captured JPEG bitmaps.
 */
object FilmFilterProcessor {

    fun applyToBitmap(source: Bitmap, filter: FilmFilter): Bitmap {
        if (filter == FilmFilter.NONE) return source

        return when (filter) {
            FilmFilter.NONE -> source
            FilmFilter.FILM_35MM -> render35mm(source)
            FilmFilter.FILM_16MM -> render16mm(source)
            FilmFilter.SUPER_8MM -> renderSuper8(source)
            FilmFilter.POLAROID_FRAME -> renderPolaroid(source)
        }
    }

    private fun render35mm(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Warm Portra-inspired color grading with lifted midtones
        val cm = ColorMatrix(
            floatArrayOf(
                1.08f, 0.04f, -0.02f, 0f, 8f,
                0.02f, 1.03f, 0.01f, 0f, 4f,
                -0.02f, 0.02f, 0.94f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        drawVignette(canvas, out.width, out.height, strength = 0.28f)
        drawGrain(canvas, out.width, out.height, density = 0.016f, alpha = 28)

        // Subtle 35mm cinema border & amber date stamp
        val shortEdge = min(out.width, out.height).toFloat()
        val barH = shortEdge * 0.032f
        val borderPaint = Paint().apply { color = Color.rgb(10, 11, 13) }
        canvas.drawRect(0f, 0f, out.width.toFloat(), barH, borderPaint)
        canvas.drawRect(0f, out.height - barH, out.width.toFloat(), out.height.toFloat(), borderPaint)

        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 149, 26)
            typeface = Typeface.MONOSPACE
            textSize = (shortEdge * 0.024f).coerceAtLeast(18f)
        }
        canvas.drawText(
            "35MM • 400",
            out.width - stampPaint.measureText("35MM • 400") - shortEdge * 0.035f,
            out.height - barH - shortEdge * 0.025f,
            stampPaint
        )
        return out
    }

    private fun render16mm(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Rich indie 16mm matrix: deep contrast, subtle emerald shadows
        val cm = ColorMatrix(
            floatArrayOf(
                1.04f, -0.02f, 0.02f, 0f, -6f,
                0.01f, 1.07f, 0.03f, 0f, 2f,
                0.02f, 0.04f, 0.96f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        drawVignette(canvas, out.width, out.height, strength = 0.38f)
        drawGrain(canvas, out.width, out.height, density = 0.028f, alpha = 42)

        // Rounded 16mm gate aperture mask
        val shortEdge = min(out.width, out.height).toFloat()
        val inset = shortEdge * 0.038f
        val radius = shortEdge * 0.045f
        drawGateMask(canvas, out.width.toFloat(), out.height.toFloat(), inset, radius, withSprocket = false)
        return out
    }

    private fun renderSuper8(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Vintage Kodachrome Super 8mm amber/sepia wash + warm contrast
        val cm = ColorMatrix(
            floatArrayOf(
                1.14f, 0.08f, -0.04f, 0f, 14f,
                0.04f, 1.02f, -0.02f, 0f, 8f,
                -0.06f, 0.02f, 0.78f, 0f, 4f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        drawVignette(canvas, out.width, out.height, strength = 0.46f)
        drawGrain(canvas, out.width, out.height, density = 0.038f, alpha = 54)

        val shortEdge = min(out.width, out.height).toFloat()
        val inset = shortEdge * 0.055f
        val radius = shortEdge * 0.065f
        drawGateMask(canvas, out.width.toFloat(), out.height.toFloat(), inset, radius, withSprocket = true)
        return out
    }

    private fun renderPolaroid(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val shortEdge = min(w, h).toFloat()
        val sidePad = (shortEdge * 0.072f).toInt().coerceAtLeast(24)
        val topPad = sidePad
        val bottomPad = (shortEdge * 0.24f).toInt().coerceAtLeast(84)

        val totalW = w + sidePad * 2
        val totalH = h + topPad + bottomPad
        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Archival warm Polaroid paper stock
        canvas.drawColor(Color.rgb(244, 240, 232))

        // Creamy faded instant film color grade
        val cm = ColorMatrix(
            floatArrayOf(
                1.04f, 0.05f, 0.02f, 0f, 14f,
                0.03f, 1.02f, 0.02f, 0f, 12f,
                0.01f, 0.04f, 0.94f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.save()
        canvas.translate(sidePad.toFloat(), topPad.toFloat())
        canvas.drawBitmap(source, 0f, 0f, photoPaint)
        drawVignette(canvas, w, h, strength = 0.22f)
        canvas.restore()

        // Inner paper bevel shadow around photo window
        val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (shortEdge * 0.004f).coerceAtLeast(2f)
            color = Color.argb(46, 30, 28, 24)
        }
        canvas.drawRect(
            sidePad.toFloat(),
            topPad.toFloat(),
            (sidePad + w).toFloat(),
            (topPad + h).toFloat(),
            bevelPaint
        )

        // Minimal LNS instant imprint in bottom chin
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 52, 48, 42)
            typeface = Typeface.MONOSPACE
            textSize = (shortEdge * 0.030f).coerceAtLeast(22f)
            letterSpacing = 0.14f
        }
        val label = "LNS • INSTANT"
        val textW = labelPaint.measureText(label)
        canvas.drawText(
            label,
            (totalW - textW) / 2f,
            topPad + h + bottomPad * 0.62f,
            labelPaint
        )
        return out
    }

    private fun drawVignette(canvas: Canvas, w: Int, h: Int, strength: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val radius = min(w, h) * 0.78f
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                radius.coerceAtLeast(1f),
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((strength * 140).toInt().coerceIn(0, 220), 6, 7, 9),
                    Color.argb((strength * 235).toInt().coerceIn(0, 255), 5, 5, 7)
                ),
                floatArrayOf(0.45f, 0.82f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vignettePaint)
    }

    private fun drawGrain(canvas: Canvas, w: Int, h: Int, density: Float, alpha: Int) {
        val count = ((w * h) * density * 0.02f).toInt().coerceIn(1800, 18000)
        val rnd = Random(System.nanoTime())
        val lightGrain = Paint().apply {
            color = Color.argb(alpha, 245, 242, 232)
            strokeWidth = (min(w, h) * 0.0018f).coerceAtLeast(1.5f)
        }
        val darkGrain = Paint().apply {
            color = Color.argb(alpha, 18, 16, 14)
            strokeWidth = lightGrain.strokeWidth
        }
        val wf = w.toFloat()
        val hf = h.toFloat()
        for (i in 0 until count) {
            val x = rnd.nextFloat() * wf
            val y = rnd.nextFloat() * hf
            canvas.drawPoint(x, y, if ((i and 1) == 0) lightGrain else darkGrain)
        }
    }

    private fun drawGateMask(
        canvas: Canvas,
        w: Float,
        h: Float,
        inset: Float,
        radius: Float,
        withSprocket: Boolean
    ) {
        val gatePath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(0f, 0f, w, h, Path.Direction.CW)
            addRoundRect(
                RectF(inset, inset, w - inset, h - inset),
                radius,
                radius,
                Path.Direction.CCW
            )
        }
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(8, 9, 11)
        }
        canvas.drawPath(gatePath, maskPaint)

        if (withSprocket) {
            // Iconic Super 8mm registration perforation along the left gate edge
            val perfW = inset * 1.35f
            val perfH = min(w, h) * 0.14f
            val perfTop = (h - perfH) / 2f
            val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 7, 8)
            }
            val perfRect = RectF(0f, perfTop, inset + perfW * 0.45f, perfTop + perfH)
            canvas.drawRoundRect(perfRect, radius * 0.45f, radius * 0.45f, perfPaint)

            // Subtle bright edge catchlight inside perforation
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(65, 255, 215, 160)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
            }
            canvas.drawRoundRect(perfRect, radius * 0.45f, radius * 0.45f, rimPaint)
        }
    }
}
