# Device performance verification — Stable 74 vs 75

No physical Moto G73 or Android emulator was attached for this build. The owner's Stable 74 trace is real (see BYFROST-75-TRACE-AND-LAYOUT.md). Stable 75 remains unmeasured. Do not interpret host tests or build success as measured rendering performance. Do not uninstall/downgrade a user's current installation for a benchmark.

## Phone-only comparison (Moto G73 Android 14)
1. Enable Developer options (tap Build number 7 times), then open System tracing.
   Record Graphics, View, CPU scheduling, CPU frequency, window/activity categories,
   and app tracing if available. Set the same system animation scale, display
   refresh setting, theme, installed app inventory, battery and thermal conditions.
2. Stable 74 / Stable 75: record 20–30 seconds of Home -> Apps -> Settings ->
   Home, matching duration, scroll distance, and switching frequency.
   Stable 74 already has a 23.615-second trace with 16 navigation markers.
   Repeat quick and normal switching, then capture scrolling separately.
   Label capture versions explicitly and avoid protected-content/PIN entry.
3. Do not enter a PIN or open protected apps while recording the shared trace.
   Save a private Drive link and a separate short video for visible flicker/blank frames.
4. Verify both light and dark, portrait and landscape, normal and large font.
   Confirm all three controls are distinct, 48dp targets; long labels ellipsize,
   header columns align; TalkBack announces feature, app, state and network options.
5. Install Stable 75 over Stable 74 without uninstalling. Check existing managed
   apps, tags, whitelist, PIN, per-app network rules, settings and backup remain.
6. On disposable test apps, independently freeze/unfreeze with Shizuku, set PIN
   rules in both directions (wrong PIN/cancel/pause must not write), block/allow
   Wi-Fi and mobile together and separately, including VPN fallback/no consent and
   missing or shared UID. Confirm actual traffic denial on the current network
   and real lock enforcement; saved rule indication is not proof of enforcement.
   Test batch operations and failure counts, quickly switch tabs during operations,
   check Home cards open relevant filters, back, search, restore scroll/filter.
7. Compare Perfetto FrameTimeline unique app surface tokens; actual P50/P95/P99,
   overrun and positive overruns, app deadline missed, Buffer Stuffing, and
   RV CreateView, RV OnLayout, main/RenderThread slices. Normalize counts by
   number of navigation markers and compare similar windows. Report what is
   unavailable; no fixed 120 Hz or FPS claim. At 120 Hz the nominal frame period
   is 8.33 ms, not necessarily the pipeline deadline.

## ADB and opt-in profiling (optional)
* Production: ./gradlew :app:assembleRelease -PfrostHoldPreview=true.
* Profileable release: add -PfrostProfileable=true.
* JankStats test: add -PfrostDiagnostics=true. Aggregate approximate UI,
  CPU, total duration, overrun, heuristic jank via
  adb logcat -s BifrostFrameStats:I. No remote telemetry.
* Composition diagnostics: add -PfrostComposeTracing=true.
* Run bash verification/collect_transition_frames.sh and
  python3 verification/summarize_framestats.py <dump>/framestats.txt.
* Macrobenchmark (separate optional module, not run in ordinary release):
  ./gradlew :macrobenchmark:connectedBenchmarkAndroidTest -PfrostBenchmark=true -PfrostHoldPreview=true -PfrostProfileable=true.
  Three equally weighted tab targets; six directed pairs, rapid switching,
  scrolling/switching, cold/warm startup. Device portrait LTR, controlled settings,
  test-app permissions, and completed login if needed. Capture JSON and traces.
  Do not downgrade the owner's phone to manufacture before measurements.
* Use the supplied perfetto_summary.sql, perfetto_navigation.sql,
  perfetto_layout.sql, perfetto_rv.sql, perfetto_focused.sql with Perfetto Trace Processor. Trace scope
  is the same package on both releases; confirm version separately.

Official documentation: https://perfetto.dev/docs/analysis/trace-processor ;
https://developer.android.com/topic/performance/tracing/on-device ;
https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics ;
https://developer.android.com/topic/performance/jankstats .
