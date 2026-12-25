package dev.pranav.applock.features.lockscreen.ui

/** Decorative-only, stable pseudo-random selection; never used for identity or authentication. */
internal const val LOCK_BADGE_SHAPE_COUNT = 14

internal fun lockBadgeShapeIndex(packageName: String?, management: Boolean): Int {
    if (management || packageName.isNullOrBlank()) return 0
    // Mix the package identifier so adjacent names don't simply cycle through shapes.
    var hash = 0x811c9dc5.toInt()
    for (c in packageName) hash = (hash xor c.code) * 16777619
    return Math.floorMod(hash xor (hash ushr 16), LOCK_BADGE_SHAPE_COUNT)
}
