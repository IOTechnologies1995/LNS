package com.example.camera

import android.content.Context
import android.os.Build
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.min

/**
 * Utilities for resolving display rotation and converting accelerometer orientation
 * angles to CameraX Surface.ROTATION_* constants with diagonal hysteresis.
 */
object CameraRotationUtils {

    fun resolveDisplayRotation(context: Context, anchorView: View? = null): Int {
        anchorView?.display?.let { return it.rotation }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display?.rotation }.getOrNull()?.let { return it }
        }
        @Suppress("DEPRECATION")
        val legacyDisplay = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        return legacyDisplay?.rotation ?: Surface.ROTATION_0
    }

    /**
     * Converts Android OrientationEventListener degrees [0, 359] to Surface.ROTATION_*
     * with hysteresis around the 45-degree quadrant boundaries to avoid oscillation.
     */
    fun orientationDegreesToSurfaceRotation(
        orientationDegrees: Int,
        previousRotation: Int = Surface.ROTATION_0,
        hysteresisDegrees: Int = 10
    ): Int {
        if (orientationDegrees == OrientationEventListener.ORIENTATION_UNKNOWN || orientationDegrees < 0) {
            return previousRotation
        }
        val normalized = ((orientationDegrees % 360) + 360) % 360
        val previousCenter = when (previousRotation) {
            Surface.ROTATION_0 -> 0
            Surface.ROTATION_270 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_90 -> 270
            else -> 0
        }
        val rawDiff = abs(normalized - previousCenter)
        val circularDist = min(rawDiff, 360 - rawDiff)
        if (circularDist <= 45 + hysteresisDegrees) {
            return previousRotation
        }

        return when (normalized) {
            in 45 until 135 -> Surface.ROTATION_270
            in 135 until 225 -> Surface.ROTATION_180
            in 225 until 315 -> Surface.ROTATION_90
            else -> Surface.ROTATION_0
        }
    }
}
