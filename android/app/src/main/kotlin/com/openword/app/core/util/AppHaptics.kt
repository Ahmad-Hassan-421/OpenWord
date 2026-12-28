package com.openword.app.core.util

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Centralized haptic feedback utility respecting the user's preference (SDPRG 02.24). */
@Stable
class AppHaptics(
    private val enabled: Boolean = true,
    private val delegate: HapticFeedback? = null,
) {
    fun selection() {
        if (enabled) delegate?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun confirm() {
        if (enabled) delegate?.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

val LocalAppHaptics = staticCompositionLocalOf { AppHaptics() }
