package dev.pranav.applock.features.lockscreen.ui

/** Pure layout sizing; does not read or validate credentials. */
internal data class PinPromptLayout(
    val horizontal: Boolean,
    val compact: Boolean,
    val gapDp: Float,
    val keyWidthDp: Float,
    val keyHeightDp: Float,
    val badgeDp: Float,
    val topDp: Float,
)

internal fun pinPromptLayout(widthDp: Float, heightDp: Float, biometric: Boolean): PinPromptLayout {
    val horizontal = widthDp > heightDp && widthDp >= 520f
    val compact = heightDp < 650f || widthDp < 320f
    val gap = if (compact) 8f else 14f
    val available = if (horizontal) widthDp * .48f - 20f else widthDp - 40f
    val keyWidth = ((available - gap * 2) / 3).coerceIn(48f, 100f)
    val top = (heightDp * .057f).coerceIn(8f, 42f)
    // Budget for the heading, card, PIN dots, spacing and optional fingerprint
    // before sizing the four keypad rows. Short/high-font windows can scroll.
    val portraitChrome = (if (compact) 230f else 302f) + top + gap * 3 +
        (if (compact) 32f else 52f) + if (biometric) (if (compact) 60f else 66f) else 0f
    val heightLimit = if (horizontal) (heightDp - (if (biometric) 78f else 24f) - gap * 3) / 4f
        else (heightDp - portraitChrome) / 4f
    val keyHeight = minOf(keyWidth * .78f, heightLimit).coerceIn(48f, 80f)
    return PinPromptLayout(horizontal, compact, gap, keyWidth, keyHeight,
        if (compact || horizontal) 56f else 78f, top)
}


/** Visibility and ability to authenticate are deliberately independent. */
internal enum class FingerprintPillState { Hidden, Disabled, Enabled }
internal fun fingerprintPillState(management: Boolean, biometricConfigured: Boolean): FingerprintPillState = when {
    management -> FingerprintPillState.Hidden
    biometricConfigured -> FingerprintPillState.Enabled
    else -> FingerprintPillState.Disabled
}

internal data class PinDotWindow(val start: Int, val count: Int)
internal fun pinDotWindow(length: Int, compact: Boolean): PinDotWindow {
    val maxVisible = if (compact) 6 else 8
    val count = maxOf(4, length.coerceAtMost(maxVisible))
    return PinDotWindow((length - count).coerceAtLeast(0), count)
}
