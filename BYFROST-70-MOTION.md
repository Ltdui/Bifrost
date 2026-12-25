# Byfrost Motion 70 — transition optimization

Base: v69 Performance Signed source. Separate installable test package `com.aistra.hail.freezehold.motion70`, versionCode 70, display label Byfrost Motion. New signer; does not update v69. The previous signer was unavailable in the build workspace. Keep the old installation and its data. Do not run both firewall or App Lock systems simultaneously.

## Root-cause audit (source, not a recorded device trace)
- The old swipe preview synchronously allocated an ARGB bitmap (up to 2.1 million pixels, or approximately 8.4 MB before other overhead) on the UI thread, traversed both page and header with `View.draw(Canvas)`, hid live content, and positioned a bitmap overlay for the full screen width. Repeated gestures could cause allocation/GC pressure, CPU rendering and large translations; trace evidence is still required to quantify actual missed frames.
- Tab taps had a separate incoming-only translation; swipe used a different path, timing and a full-width outgoing overlay. The indicator had its own 340ms curve, so it could continue after content had settled. Layout callbacks could snap the running indicator.
- Repeated nav selection rebuilt backgrounds/tints on every destination. Compose destination root views lacked fixed IDs for view-state restoration; asynchronous RecyclerView lists could restore before rows were submitted.

## Changes
- A single native FragmentManager-managed fade-through-style transition for tab taps, swipe commits, and detail navigation. Outgoing opacity falls over 150ms; entering opacity rises over 220ms against the same persistent themed surface, paired with 20dp directional translation. This is a custom fade-through-inspired motion rather than a byte-for-byte implementation of the Material library transition; the intentional alpha overlap avoids both pages being fully transparent in the normal handoff.
- Central route spring: stiffness 400, damping 0.85, normalized analytic response over the declared duration. No full-width translation; the live swipe preview has resistance and is capped at +/-20dp. A canceled gesture returns to zero with the spring, and a committed gesture hands its current offset to the outgoing native animator.
- No bitmap screenshot, manual Canvas drawing, overlay or delayed replacement at swipe time. View render properties (translation/alpha) animate without changing layout or Compose state on every frame. Cancellation and view destruction clean up the animator. Native FragmentManager coordinates entering/exiting effects; rapid selection starts from current outgoing position/opacity. Velocity is not mathematically continuous on retarget; position is retained. Host and fragment lifecycle checks retain the normal navigation contract.
- Pill indicator shares the 220ms spring and retargets from its current geometry. Navigation dimensions unchanged. Avoid recreating unaffected tab drawables, and no longer snap the indicator for a same-size layout callback.
- Navigation still uses saveState/restoreState and singleTop, and native pop effects reverse direction. RecyclerView state restoration waits for async adapter data; Home and Freeze query/header state saved; Firewall/App Lock Compose roots have stable IDs so rememberSaveable can restore on recreation. Existing App Lock route epoch and auth lifecycle remain unchanged; credential prompts and sensitive confirmation state are not persisted.
- System animator/transition scales are respected; zero disables the new motion, and existing TalkBack and keyboard swipe guards remain. No change to refresh rate, design, permission enforcement, backup format, or feature set. The main navigation operation has a Perfetto-compatible trace section `Bifrost:primary-navigation`.

## Verification available here
- Host tests: 18 motion assertions (duration, endpoint, bounds, monotonic response and retarget), 26 bounded drag offsets and 33 RTL/adjacent swipe cases.
- Static integration: guarded Compose and View swipes, nested horizontal controls, edge gesture exclusion, transition and save/restore wiring, absence of capture/overlay, Home protected launch, firewall controls, status fade. Existing backend, PIN/relock, firewall batch and quick-freeze policy suite passed.
- No physical Android device or emulator available. There are **no** real Perfetto, Macrobenchmark, JankStats, frame-time, GC, memory, latency or FPS results for v69 or v70. The 8.4 MB figure is the old code's allocation upper bound, not a measured peak. No guarantee of zero flicker, no dropped frames or stable 120Hz; device test required.

## Device benchmark protocol (Moto G73, Android 14)
Use separate test installations, same app inventory/profile, restored supported settings, and same battery, thermal conditions, refresh/animation settings and compilation mode. Ensure only one firewall/lock service is active. For baseline test use v69; for after use v70.

1. Warm both versions, select Home. On each, use the same 10 full five-tab tap sequences; 10 horizontal swipe sequences; short canceled swipes; rapid alternation before a transition ends; details/back; and scroll/search followed by leaving/returning to each tab. Test RTL, large text, landscape, 0x animations and TalkBack, keyboard edges. Verify the visible selected destination, scroll position, query, and no content flash while App Lock authentication remains required.
2. Perfetto: capture Android Studio System Trace / Perfetto with FrameTimeline, scheduling, gfx, view, memory/GC, and app trace markers enabled. Inspect UI and render threads around Bifrost:primary-navigation; compare the baseline bitmap allocation and main-thread draw span with v70; record missed vs expected frame deadlines and investigate causes. At 120Hz the interval is 8.33ms (actual rate is system-selected).
3. Macrobenchmark: Android Studio benchmark module, non-debuggable profileable target build, `FrameTimingMetric()` with `BenchmarkRule/measureRepeated` (same compilation mode, at least 10 iterations), using UIAutomator content descriptions for the bottom destinations rather than fixed coordinates. Record frameDurationCpuMs and frameOverrunMs P50/P90/P95/P99 for taps and swipes separately. Trace capture is included in each benchmark run. Retest one route on both packages with identical conditions.
4. JankStats: use an optional benchmark-only build with AndroidX metrics-performance, register `JankStats.createAndTrack(window, OnFrameListener)` and tag route switching via `PerformanceMetricsState`. Aggregate frame count, isJank count, frame duration and route tag on the callback thread (copy values needed before it returns); report after each scenario, not per frame. Disable/unregister in stopped test Activity. Keep instrumentation out of the production build to avoid measurement overhead. No benchmark module or JankStats dependency has been added to the shipped source.
5. Basic supplemental metrics with ADB-compatible shell: `adb shell dumpsys gfxinfo <package> reset`; perform the defined journey; collect `adb shell dumpsys gfxinfo <package> framestats` and `adb shell dumpsys meminfo <package>`. Keep traces and app metadata private. The supplied device script only reads frame and memory metrics after a manual journey.
6. Release gate: repeat freeze, thaw, batch, real network block on both transports, Shizuku lost/recovered, VPN and Accessibility fallback, secure lock PIN, theme/icon pack, actual backup and restore. Never disable real protection merely to obtain startup tests.

Official references:
- https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview
- https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics
- https://developer.android.com/topic/performance/jankstats
- https://developer.android.com/blog/posts/leveling-guide-for-your-performance-journey
- https://developer.android.com/tools/dumpsys

## Signed release artifact
- Gradle assembleRelease: BUILD SUCCESSFUL in 18m 10s; 200 tasks executed, including release Kotlin/Java compilation, lintVital, R8, resource shrinking, and packaging.
- APK Signature Scheme v2 verified; RSA 3072-bit; certificate SHA-256 b30776e28e923dee3cbd984aef994a421ba29d03bb4c41b9d89bbce1f0ad0db5. 16 KiB zipalign verified.
- 7,155,876 bytes (~6.82 MiB); SHA-256 652188fefa7d26a97bb0b4a2944044320955c491706e8ffe2cccc65872e1fb20.
- Manifest confirmed separate package, v70, minimum SDK 26, target SDK 36, arm64-v8a, armeabi-v7a, x86, x86_64, unique app-owned providers; Dhizuku provider is just a query.
- BackupFormat 25 host checks passed; existing credential enforcement files and freeze/firewall protection source checks passed. No actual device installation, behavior or timing verified here.
- Build from the source with `./gradlew :app:assembleRelease -PfrostHoldPreview=true`; SDK 37.2, JDK 21 and Gradle 9.5.1. The archive does not include private signing credentials; future upgrades need the original v70 signer.
