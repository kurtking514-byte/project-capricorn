package io.github.kurtking514_byte.capricorn.ui

import android.view.HapticFeedbackConstants
import android.view.View

/*
 * 10.8: tiny keyboard-like buzzes on the calm home (no sounds). They go through the view's own haptic
 * feedback, so they follow Android's "touch feedback" / vibration setting: off there = off here.
 */

/** Send, the chat pill opening, tapping the island. */
internal const val TICK_TAP = HapticFeedbackConstants.KEYBOARD_TAP
/** A page landing. */
internal const val TICK_PAGE = HapticFeedbackConstants.CLOCK_TICK

internal fun tick(view: View, kind: Int = TICK_TAP) {
    view.performHapticFeedback(kind)
}
