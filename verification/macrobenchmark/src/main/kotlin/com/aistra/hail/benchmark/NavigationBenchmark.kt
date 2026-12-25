package com.aistra.hail.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Run on portrait LTR Android 14+ test device, normal UI animation settings. */
@RunWith(AndroidJUnit4::class)
class NavigationBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()
    private val target = "com.aistra.hail.freezehold.stable72"

    private fun MacrobenchmarkScope.tapTab(index: Int, settled: Boolean = true) {
        val bar = device.findObject(By.res(target, "bottom_nav"))
            ?: error("Navigation pill not found: use portrait phone and complete app login before test")
        val rect = bar.visibleBounds
        check(rect.width() > 0 && rect.height() > 0)
        // The actual View navigation pill has five equal weighted item widths.
        check(device.click(rect.left + (rect.width() * (2 * index + 1)) / 10, rect.centerY()))
        if (settled) device.waitForIdle()
    }

    private fun MacrobenchmarkScope.openPill() {
        pressHome()
        startActivityAndWait()
        check(device.wait(Until.hasObject(By.res(target, "bottom_nav")), 5_000))
        tapTab(0)
    }

    @Test fun allDirectedTabPairs() = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        setupBlock = { openPill() },
    ) {
        for (from in 0..4) for (to in 0..4) if (from != to) {
            tapTab(from)
            tapTab(to)
        }
    }

    @Test fun rapidSwitching() = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        setupBlock = { openPill() },
    ) {
        repeat(3) {
            for (tab in intArrayOf(4, 1, 0, 2, 3, 1, 4, 2, 0)) tapTab(tab, settled = false)
        }
        device.waitForIdle()
    }

    @Test fun scrollAndSwitch() = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        setupBlock = { openPill() },
    ) {
        for (tab in intArrayOf(1, 2, 3, 4, 0)) {
            tapTab(tab)
            val w = device.displayWidth
            val h = device.displayHeight
            device.swipe(w / 2, h * 3 / 4, w / 2, h / 3, 8)
            tapTab((tab + 1) % 5, settled = false)
        }
        device.waitForIdle()
    }

    @Test fun coldStartup() = startup(StartupMode.COLD)
    @Test fun warmStartup() = startup(StartupMode.WARM)
    private fun startup(mode: StartupMode) = benchmark.measureRepeated(
        packageName = target,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = mode,
        iterations = 5,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }
}
