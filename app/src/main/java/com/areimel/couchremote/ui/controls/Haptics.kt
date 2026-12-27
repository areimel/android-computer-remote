package com.areimel.couchremote.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.areimel.couchremote.skin.LocalSkinStyle

/**
 * The tick every control gives on press. Returns a no-op when the skin turns haptics off,
 * so controls call it without checking.
 */
@Composable
fun rememberKeyHaptic(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val enabled = LocalSkinStyle.current.haptics
    return remember(haptics, enabled) {
        if (enabled) {
            { haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap) }
        } else {
            {}
        }
    }
}
