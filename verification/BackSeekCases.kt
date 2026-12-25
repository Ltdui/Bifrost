package com.aistra.hail.ui.main

/** Reproduce androidx.fragment 1.8.9 AnimatorEffect.onProgress arithmetic observed
 * in the pinned fragment AAR bytecode. Platform progress is in [0,1]. */
private fun libraryPlayTime(duration: Long, progress: Float): Long {
    var time = (progress * duration).toLong()
    if (time == 0L) time = 1L
    if (time == duration) time = duration - 1
    return time
}

fun main() {
    // The reported Android 14 exception: duration 0, play time 1.
    check(libraryPlayTime(0,0.5f) !in 0L..0L)
    var n=0
    for (duration in listOf(FrostNavMotion.EXIT_MS,FrostNavMotion.SAFE_SEEK_DURATION_MS,FrostNavMotion.ENTER_MS)) {
        for (sample in 0..10000) {
            val t=libraryPlayTime(duration,sample/10000f)
            check(t in 0L..duration)
            n++
        }
    }
    println("$n predictive Back seek values verified, including reproduction of the zero-duration failure")
}
