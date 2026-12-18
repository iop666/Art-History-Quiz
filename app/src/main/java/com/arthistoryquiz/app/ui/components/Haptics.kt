package com.arthistoryquiz.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

fun performAnswerHaptic(view: View, correct: Boolean, enabled: Boolean) {
    if (!enabled) return
    val constant = if (correct) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
    }
    view.performHapticFeedback(constant)
}

fun performTickHaptic(view: View, enabled: Boolean) {
    if (!enabled) return
    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
}
