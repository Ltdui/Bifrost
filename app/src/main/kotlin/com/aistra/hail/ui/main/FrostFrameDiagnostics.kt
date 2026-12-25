package com.aistra.hail.ui.main

import android.util.Log
import android.view.Window
import androidx.metrics.performance.FrameDataApi24
import androidx.metrics.performance.FrameDataApi31
import androidx.metrics.performance.JankStats
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicLongArray

/**
 * Opt-in local test build only. Fixed histograms avoid per-frame logs, strings,
 * retained FrameData objects, identifiers, credentials or network traffic.
 * JankStats heuristic and measured deadline overrun are reported separately.
 */
internal class FrostFrameDiagnostics(window: Window) {
    private class Histogram(private val min: Int, private val max: Int) {
        private val bins = AtomicLongArray(max - min + 1)
        fun add(nanos: Long) {
            val rounded = Math.round(nanos / 1_000_000.0).coerceIn(min.toLong(), max.toLong()).toInt()
            bins.incrementAndGet(rounded - min)
        }
        fun summary(): String {
            val counts = LongArray(bins.length()) { bins.get(it) }
            val count = counts.sum()
            if (count == 0L) return "unavailable"
            fun percentile(fraction: Double): Int {
                val rank = kotlin.math.ceil(count * fraction).toLong()
                var seen = 0L
                for (i in counts.indices) {
                    seen += counts[i]
                    if (seen >= rank) return i + min
                }
                return max
            }
            return "${percentile(.50)}/${percentile(.95)}/${percentile(.99)} ms approx (n=$count)"
        }
    }
    private val total = AtomicLong()
    private val janky = AtomicLong()
    private val deadlineMisses = AtomicLong()
    private val deadlines = AtomicLong()
    private val ui = Histogram(0, 250)
    private val cpu = Histogram(0, 250)
    private val rendering = Histogram(0, 250)
    private val overrun = Histogram(-250, 250)
    private val tracking = JankStats.createAndTrack(window) { frame ->
        ui.add(frame.frameDurationUiNanos)
        if (frame is FrameDataApi24) cpu.add(frame.frameDurationCpuNanos)
        if (android.os.Build.VERSION.SDK_INT >= 31 && frame is FrameDataApi31) {
            rendering.add(frame.frameDurationTotalNanos)
            overrun.add(frame.frameOverrunNanos)
            if (frame.frameOverrunNanos > 0L) deadlineMisses.incrementAndGet()
            deadlines.incrementAndGet()
        }
        if (frame.isJank) janky.incrementAndGet()
        total.incrementAndGet()
    }

    fun stop() {
        tracking.isTrackingEnabled = false
        val count = total.get()
        if (count > 0) Log.i("BifrostFrameStats",
            "frames=$count heuristicJank=${janky.get()} deadlineMisses=${deadlineMisses.get()}/${deadlines.get()} " +
                "P50/P95/P99 ui=${ui.summary()} cpu=${cpu.summary()} total=${rendering.summary()} " +
                "overrun=${overrun.summary()} (histogram +/-250ms saturated)")
    }
}
