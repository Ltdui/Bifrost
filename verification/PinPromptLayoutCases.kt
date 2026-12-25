package dev.pranav.applock.features.lockscreen.ui
fun main() {
    var n=0
    for (width in listOf(240f, 280f, 320f, 360f, 393f, 432f, 600f, 840f))
        for (height in listOf(240f, 320f, 400f, 540f, 640f, 720f, 840f, 1024f))
            for (bio in listOf(false,true)) {
                val p = pinPromptLayout(width, height, bio)
                check(p.keyWidthDp in 48f..100f)
                check(p.keyHeightDp in 48f..80f)
                check(p.gapDp in 8f..14f)
                check(p.badgeDp in 56f..78f)
                check(p.topDp in 8f..42f)
                check(p.horizontal == (width > height && width >= 520f))
                val keypadWidth = 3*p.keyWidthDp + 2*p.gapDp
                check(keypadWidth <= (if (p.horizontal) width*.5f-20f else width-40f) + .01f)
                n++
            }
    println("$n PIN geometry scenarios pass 48dp minimum and width bounds (not rendered-device screenshot tests)")
    for (management in listOf(false, true)) for (configured in listOf(false, true)) {
        val state = fingerprintPillState(management, configured)
        check(state == if (management) FingerprintPillState.Hidden else if (configured)
            FingerprintPillState.Enabled else FingerprintPillState.Disabled)
    }
    var dotChecks = 0
    for (compact in listOf(false,true)) for (length in 0..256) {
        val w = pinDotWindow(length,compact)
        check(w.count in 4..(if (compact) 6 else 8))
        check(w.start == (length - w.count).coerceAtLeast(0))
        check((w.start until w.start+w.count).count { it < length } == minOf(length,w.count))
        if (length > 0) check(length-1 in w.start until w.start+w.count)
        dotChecks++
    }
    println("4 fingerprint eligibility and $dotChecks masked-window cases pass (no hardware auth performed)")
}
