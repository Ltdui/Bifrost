package dev.pranav.applock.features.lockscreen.ui

internal fun pinIndicatorDuration(finalFeedback: Boolean): Int = if (finalFeedback) 140 else 600

internal fun mayCompletePinFeedback(pendingLength: Int?, actualLength: Int,
                                    resumed: Boolean, autoSubmitAllowed: Boolean): Boolean =
    pendingLength != null && pendingLength == actualLength && actualLength >= 4 &&
        resumed && autoSubmitAllowed
