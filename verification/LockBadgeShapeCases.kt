package dev.pranav.applock.features.lockscreen.ui

fun main() {
    var cases = 0
    fun verify(value: Boolean) { check(value); cases++ }
    val seen = mutableSetOf<Int>()
    for (i in 0..1023) {
        val pkg = "com.example.protected.$i"
        val selected = lockBadgeShapeIndex(pkg, false)
        seen.add(selected)
        verify(selected in 0 until LOCK_BADGE_SHAPE_COUNT)
        verify(selected == lockBadgeShapeIndex(pkg, false))
        verify(lockBadgeShapeIndex(pkg, true) == 0)
    }
    verify(seen.size == LOCK_BADGE_SHAPE_COUNT)
    verify(lockBadgeShapeIndex(null, false) == 0)
    verify(lockBadgeShapeIndex("", false) == 0)
    verify(lockBadgeShapeIndex(" ", false) == 0)
    println("$cases stable decorative shape selection cases passed; all $LOCK_BADGE_SHAPE_COUNT shapes exercised")
}
