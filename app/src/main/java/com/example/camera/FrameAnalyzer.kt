package com.example.camera

import android.graphics.Bitmap
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.FocusPeakingColor
import com.example.model.HistogramData
import com.example.model.PeakingSensitivity
import com.example.model.QrScanResult
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max

/**
 * Low-latency YUV_420_888 analyzer that computes:
 * 1) 64-bin Luma + RGB Histogram with shadow/highlight clipping percentages
 * 2) Real-time Sobel edge detection bitmap for Focus Peaking overlay
 *
 * Uses pre-allocated primitive arrays to avoid per-frame GC stalls.
 */
class FrameAnalyzer(
    private val onHistogramUpdated: (HistogramData) -> Unit,
    private val onPeakingBitmapUpdated: (Bitmap?) -> Unit,
    private val onQrDetected: (QrScanResult?) -> Unit = {}
) : ImageAnalysis.Analyzer {

    @Volatile
    var histogramEnabled: Boolean = true

    @Volatile
    var focusPeakingEnabled: Boolean = false

    @Volatile
    var qrScannerEnabled: Boolean = true

    @Volatile
    var isRecording: Boolean = false

    @Volatile
    var peakingColor: FocusPeakingColor = FocusPeakingColor.AMBER

    @Volatile
    var peakingSensitivity: PeakingSensitivity = PeakingSensitivity.MEDIUM

    private val rawLuma = IntArray(64)
    private val rawRed = IntArray(64)
    private val rawGreen = IntArray(64)
    private val rawBlue = IntArray(64)

    private var peakingPixels = IntArray(0)
    private var lumaGrid = IntArray(0)
    private var peakingBitmapA: Bitmap? = null
    private var peakingBitmapB: Bitmap? = null
    private var useBufferA = true

    private var lastHistogramEmitMs = 0L
    private var lastQrScanMs = 0L
    private var lastQrHitMs = 0L
    private var hasActiveQrEmission = false
    private val qrScanInFlight = AtomicBoolean(false)
    private var qrNv21Buffer = ByteArray(0)

    private val qrScanner: BarcodeScanner? by lazy {
        runCatching {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            BarcodeScanning.getClient(options)
        }.getOrNull()
    }

    override fun analyze(image: ImageProxy) {
        try {
            val needHist = histogramEnabled
            val needPeak = focusPeakingEnabled
            val needQr = qrScannerEnabled && !isRecording
            if (!needHist && !needPeak && !needQr) {
                return
            }

            val planes = image.planes
            if (planes.isEmpty()) return

            val width = image.width
            val height = image.height
            if (width <= 8 || height <= 8) return

            val now = System.currentTimeMillis()
            if (needHist && planes.size >= 3) {
                if (now - lastHistogramEmitMs >= 50L) { // ~20Hz crisp HUD update
                    lastHistogramEmitMs = now
                    computeHistogram(image, width, height)
                }
            }

            if (needPeak) {
                computeFocusPeaking(image, width, height)
            }

            if (needQr && now - lastQrScanMs >= 260L) {
                lastQrScanMs = now
                scanQrCodeAsync(image, width, height, now)
            } else if (!needQr && hasActiveQrEmission) {
                hasActiveQrEmission = false
                onQrDetected(null)
            }
        } finally {
            image.close()
        }
    }

    private fun scanQrCodeAsync(image: ImageProxy, width: Int, height: Int, nowMs: Long) {
        val scanner = qrScanner ?: return
        if (!qrScanInFlight.compareAndSet(false, true)) return

        try {
            val yPlane = image.planes[0]
            val yBuffer = yPlane.buffer
            val rowStride = yPlane.rowStride
            val pixelStride = yPlane.pixelStride
            val ySize = width * height
            val totalNv21Size = ySize + (ySize / 2)

            if (qrNv21Buffer.size != totalNv21Size) {
                qrNv21Buffer = ByteArray(totalNv21Size)
                qrNv21Buffer.fill(0x80.toByte(), fromIndex = ySize, toIndex = totalNv21Size)
            }

            if (pixelStride == 1 && rowStride == width && yBuffer.remaining() >= ySize) {
                yBuffer.duplicate().apply { rewind() }.get(qrNv21Buffer, 0, ySize)
            } else {
                val dup = yBuffer.duplicate()
                val limit = dup.limit()
                var dstIdx = 0
                for (row in 0 until height) {
                    val rowStart = row * rowStride
                    if (pixelStride == 1 && rowStart + width <= limit) {
                        dup.position(rowStart)
                        dup.get(qrNv21Buffer, dstIdx, width)
                        dstIdx += width
                    } else {
                        for (col in 0 until width) {
                            val srcIdx = rowStart + col * pixelStride
                            qrNv21Buffer[dstIdx++] = if (srcIdx < limit) dup.get(srcIdx) else 0
                        }
                    }
                }
            }

            val inputImage = InputImage.fromByteArray(
                qrNv21Buffer,
                width,
                height,
                image.imageInfo.rotationDegrees,
                InputImage.IMAGE_FORMAT_NV21
            )

            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val hit = barcodes.firstNotNullOfOrNull {
                        QrCodeParser.fromMlKitBarcode(it, System.currentTimeMillis())
                    }
                    if (hit != null) {
                        lastQrHitMs = System.currentTimeMillis()
                        hasActiveQrEmission = true
                        onQrDetected(hit)
                    } else if (hasActiveQrEmission && (nowMs - lastQrHitMs) > 2200L) {
                        hasActiveQrEmission = false
                        onQrDetected(null)
                    }
                }
                .addOnCompleteListener {
                    qrScanInFlight.set(false)
                }
        } catch (_: Exception) {
            qrScanInFlight.set(false)
        }
    }

    private fun computeHistogram(image: ImageProxy, width: Int, height: Int) {
        rawLuma.fill(0)
        rawRed.fill(0)
        rawGreen.fill(0)
        rawBlue.fill(0)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        val step = 6 // Subsample every 6th pixel in X & Y for <1.5ms analysis
        var sampleCount = 0
        var shadowClipCount = 0
        var highlightClipCount = 0
        var lumaSum = 0L

        var y = 0
        while (y < height) {
            val yRowOffset = y * yRowStride
            val uvRowOffset = (y shr 1) * uvRowStride
            var x = 0
            while (x < width) {
                val yIdx = yRowOffset + x * yPixelStride
                val uvIdx = uvRowOffset + (x shr 1) * uvPixelStride

                if (yIdx < yBuffer.limit() && uvIdx < uBuffer.limit() && uvIdx < vBuffer.limit()) {
                    val yVal = yBuffer.get(yIdx).toInt() and 0xFF
                    val uVal = (uBuffer.get(uvIdx).toInt() and 0xFF) - 128
                    val vVal = (vBuffer.get(uvIdx).toInt() and 0xFF) - 128

                    // Fast integer BT.601 YUV -> RGB
                    val r = (yVal + ((1436 * vVal) shr 10)).coerceIn(0, 255)
                    val g = (yVal - ((352 * uVal + 731 * vVal) shr 10)).coerceIn(0, 255)
                    val b = (yVal + ((1814 * uVal) shr 10)).coerceIn(0, 255)

                    rawLuma[yVal shr 2]++
                    rawRed[r shr 2]++
                    rawGreen[g shr 2]++
                    rawBlue[b shr 2]++

                    if (yVal <= 6) shadowClipCount++
                    if (yVal >= 249) highlightClipCount++
                    lumaSum += yVal
                    sampleCount++
                }
                x += step
            }
            y += step
        }

        if (sampleCount == 0) return

        var maxBin = 1
        for (i in 0 until 64) {
            if (rawLuma[i] > maxBin) maxBin = rawLuma[i]
            if (rawRed[i] > maxBin) maxBin = rawRed[i]
            if (rawGreen[i] > maxBin) maxBin = rawGreen[i]
            if (rawBlue[i] > maxBin) maxBin = rawBlue[i]
        }

        val invMax = 1f / maxBin.toFloat()
        val lBins = FloatArray(64)
        val rBins = FloatArray(64)
        val gBins = FloatArray(64)
        val bBins = FloatArray(64)

        for (i in 0 until 64) {
            lBins[i] = (rawLuma[i] * invMax).coerceIn(0f, 1f)
            rBins[i] = (rawRed[i] * invMax).coerceIn(0f, 1f)
            gBins[i] = (rawGreen[i] * invMax).coerceIn(0f, 1f)
            bBins[i] = (rawBlue[i] * invMax).coerceIn(0f, 1f)
        }

        onHistogramUpdated(
            HistogramData(
                lumaBins = lBins,
                redBins = rBins,
                greenBins = gBins,
                blueBins = bBins,
                shadowClipPct = (shadowClipCount * 100f) / sampleCount,
                highlightClipPct = (highlightClipCount * 100f) / sampleCount,
                meanLumaPct = ((lumaSum / sampleCount.toFloat()) / 255f) * 100f
            )
        )
    }

    private fun computeFocusPeaking(image: ImageProxy, srcWidth: Int, srcHeight: Int) {
        val yPlane = image.planes[0]
        val yBuffer = yPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride

        // Downsample to ~160px along short edge for crisp, sub-4ms Sobel edge map
        val step = max(2, minOf(srcWidth, srcHeight) / 160)
        val gridW = srcWidth / step
        val gridH = srcHeight / step
        if (gridW < 4 || gridH < 4) return

        val rotation = image.imageInfo.rotationDegrees
        val outW = if (rotation == 90 || rotation == 270) gridH else gridW
        val outH = if (rotation == 90 || rotation == 270) gridW else gridH

        val neededSize = gridW * gridH
        if (lumaGrid.size < neededSize) {
            lumaGrid = IntArray(neededSize)
        }
        if (peakingPixels.size < outW * outH) {
            peakingPixels = IntArray(outW * outH)
        }

        // Fill sampled luma grid
        for (gy in 0 until gridH) {
            val rowOffset = (gy * step) * yRowStride
            val gridRowOffset = gy * gridW
            for (gx in 0 until gridW) {
                val idx = rowOffset + (gx * step) * yPixelStride
                lumaGrid[gridRowOffset + gx] = if (idx < yBuffer.limit()) {
                    yBuffer.get(idx).toInt() and 0xFF
                } else 0
            }
        }

        peakingPixels.fill(0)
        val threshold = peakingSensitivity.threshold
        val baseRgb = peakingColor.argb and 0x00FFFFFF

        for (gy in 1 until gridH - 1) {
            val rPrev = (gy - 1) * gridW
            val rCurr = gy * gridW
            val rNext = (gy + 1) * gridW

            for (gx in 1 until gridW - 1) {
                val tl = lumaGrid[rPrev + gx - 1]
                val tc = lumaGrid[rPrev + gx]
                val tr = lumaGrid[rPrev + gx + 1]
                val ml = lumaGrid[rCurr + gx - 1]
                val mr = lumaGrid[rCurr + gx + 1]
                val bl = lumaGrid[rNext + gx - 1]
                val bc = lumaGrid[rNext + gx]
                val br = lumaGrid[rNext + gx + 1]

                val gxGrad = -tl + tr - 2 * ml + 2 * mr - bl + br
                val gyGrad = -tl - 2 * tc - tr + bl + 2 * bc + br
                val mag = abs(gxGrad) + abs(gyGrad)

                if (mag > threshold) {
                    val alpha = ((mag - threshold) * 2).coerceIn(90, 235)
                    val pixel = (alpha shl 24) or baseRgb
                    val outIdx = when (rotation) {
                        90 -> gx * outW + (outW - 1 - gy)
                        180 -> (outH - 1 - gy) * outW + (outW - 1 - gx)
                        270 -> (outH - 1 - gx) * outW + gy
                        else -> gy * outW + gx
                    }
                    if (outIdx in peakingPixels.indices) {
                        peakingPixels[outIdx] = pixel
                    }
                }
            }
        }

        // Double-buffer bitmaps so Compose never reads a bitmap while we mutate it
        val targetBitmap = if (useBufferA) {
            if (peakingBitmapA == null || peakingBitmapA?.width != outW || peakingBitmapA?.height != outH) {
                peakingBitmapA = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            }
            peakingBitmapA!!
        } else {
            if (peakingBitmapB == null || peakingBitmapB?.width != outW || peakingBitmapB?.height != outH) {
                peakingBitmapB = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            }
            peakingBitmapB!!
        }
        useBufferA = !useBufferA

        targetBitmap.setPixels(peakingPixels, 0, outW, 0, 0, outW, outH)
        onPeakingBitmapUpdated(targetBitmap)
    }

    fun clearPeaking() {
        onPeakingBitmapUpdated(null)
    }

    fun release() {
        runCatching { qrScanner?.close() }
    }
}
