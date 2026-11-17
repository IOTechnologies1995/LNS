package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

class LnsHaptics(
    private val view: View,
    private val enabledProvider: () -> Boolean
) {
    fun tick() {
        if (!enabledProvider()) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    fun click() {
        if (!enabledProvider()) return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun confirm() {
        if (!enabledProvider()) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberLnsHaptics(enabled: Boolean): LnsHaptics {
    val view = LocalView.current
    val currentEnabled = remember { booleanArrayOf(enabled) }
    currentEnabled[0] = enabled
    return remember(view) {
        LnsHaptics(view = view, enabledProvider = { currentEnabled[0] })
    }
}
