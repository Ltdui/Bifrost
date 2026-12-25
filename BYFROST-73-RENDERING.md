# Byfrost Stable 73 — rendering, navigation, and verification report

## সংক্ষেপে
Moto G73-এর Stable 72 trace-এ ৭২৫টি সম্পূর্ণ frame পাওয়া গেছে। ৩৪৯টি
(৪৮.১৪%) FrameTimeline jank-tagged, ৩১টি (৪.২৮%) app deadline missed।
P95/P99 actual frame duration ১৮.২২১/৪৫.৩৭৬ ms। Navigation-এর ৩০০ ms
সময়ের মধ্যে ৭০.৭০% frame jank-tagged; মূল দীর্ঘ কাজ RecyclerView
layout ও hidden checkbox inflation। Stable 73-এ এই row-এর lazy checkbox,
activity-scoped bounded recycling, icon-size cache, layout-ready navigation
handoff, opaque 6dp spring এবং App Lock-এর আগে থেকেই management UI প্রস্তুত
করা যুক্ত হয়েছে। একই package এবং আগের সংরক্ষিত signing certificate রাখা হয়েছে।
Release build ও host tests ফোনের smoothness নিশ্চিত করে না: Stable 73-এর
একই পদ্ধতির trace পাওয়ার পরেই improvement মাপা যাবে।


## Baseline and measurement limits

The prior Stable 72 source was audited before editing. It is a hybrid Android
Views/Fragments and Jetpack Compose application: native Navigation/FragmentManager
owns destination lifecycle; the firewall and lock lists use Compose; Home and
Freeze use RecyclerView. A Compose-only navigation redesign would be inappropriate.
The source exposes several concrete architectural defects, but their contribution
to actual missed frames is not established without a device trace.

Target: Motorola Moto G73 5G, Android 14, nominal 120 Hz / 8.33 ms at that refresh
rate. No directly attached Android test device was available. During the v73 build
the user supplied an actual v72 Perfetto trace through their restricted Google Drive.
I downloaded the 43,090,612-byte file and analyzed it locally using official Perfetto
Trace Processor v60.0 (94182a3dc), not a screen-recording FPS estimate. The trace
contains a 19.229-second recording and exactly 725 complete, unique FrameTimeline
surface frames for the actual Stable 72 MainActivity process and layer.
Trace SHA-256: e7b576009032c142fec11593080ad3d70686611f1cb2d9941caf80acb268759d.
Scope is that one app layer. No unrelated app contents are included. The importer
reported 15,338 systrace parse failures, so unparsed event categories cannot be
ruled out, but the 725/725 frame records each matched one expected deadline.
Initial source changes preceded receipt of the phone trace. The measured evidence
enabled the additional targeted Freeze row inflation/recycling change below.
No v73 trace yet; no claim about achieved 120 FPS, zero blanks or under 1% jank.
See verification/DEVICE-PERFORMANCE.md for the paired measurement plan.

## Source audit and implemented corrections

| v72 code observation | v73 implementation | Verification |
| --- | --- | --- |
| App Lock's composable route was Hidden until onResume; FragmentManager may keep a destination STARTED while entry effects run. The early view therefore showed only its header even with warm list data. | Prepare the management presentation in onStart. Preserve its same epoch through resume when configuration is unchanged. Recheck actual credentials/configuration at resume; editing and dialog authorization remain explicitly RESUMED/epoch-gated. Pause/stop clear stage and pending confirmations, including interrupted pre-resume entries. | Source checks plus existing credential/lock policy tests. Native timing still needs device. |
| Parent pre-draw could release a postponed transition even if the incoming root had not received nonzero dimensions. | Wait for the incoming page's nonzero layout, then one parent pre-draw. Remove layout and draw callbacks on cancel, stop, destroy and rapid retarget. No timer, bitmap, overlay or screen-wide canvas snapshot. | Source and generation guards. |
| Navigation destination, app bar geometry, and marker animation started at different lifecycle events. | Reuse the NavController destination and generation ticket. Apply header/inset geometry once at the incoming view-created stage before layout; start pill marker at the entering Animator's start callback. Fragment resume remains the checked fallback; stale fragments cannot retarget it. | 20 directed pairs and 100 interrupted sequences in host logic. |
| Entry root alpha 0.96 through 1.0 and two animated full-window properties can require offscreen blend work. Full-window fade is also prone to visible blank edges. | Use an opaque incoming root with one property transform, 6dp maximum translation, 180ms normalized spring, stiffness 400 / damping 0.90. Keep immediate outgoing retirement (0ms) after layout readiness. This is a deliberately opaque, Material-inspired alternative to literal full-page fade-through, not a 120ms simultaneous fade. No full-width slide, fixed refresh rate, artificial delay or slow-motion masking. | Numeric curve and code checks; actual GPU cost is NOT measured. |
| Per-frame analytic spring recomputed exponential and trigonometric expressions for each page / marker sample and on retarget. | Precompute 257 normalized samples once; linear interpolation on animation frames. Both indicator and content use identical response and duration. The host comparison of the lookup against the analytic response yielded max normalized error 0.00002655713. | Pure host test. This is numerical accuracy, not an FPS benchmark. |
| Changing selected tab re-created theme colors, masks and ripple drawables on transition frames. | Pre-create theme-aware selected and unselected ripple objects and colors per tab. Marker interpolation reuses a RectF; starts from current rendered rectangle on retarget. Existing press scale, dimensions, labels, dynamic colors and pill background retained. | Source review; device interaction walkthrough pending. |
| Catalog start on each screen and dispatchPrimary could request an installed-app scan despite shared data. | Process cache start is idempotent. Remove extra scan request from navigation dispatch; foreground refresh, package/locale invalidation, explicit manual refresh, and local freeze mutations retain live checks. Shared data and bounded icon cache persist. | Single-flight, expiry and invalidation tests; package scans are background IO. |
| When a new snapshot arrived while a screen was disposed, exact projection cache key no longer matched, so previously visible list disappeared on warm return. | Reuse the newest compatible projection for Firewall/App Lock across changed catalog generations, only if query, filters, package identity, and current rule set are identical. Projection is explicitly non-current and rule controls remain gated until exact refresh. No reuse for changed credentials/policy or different filter. | 13 LRU/fallback assertions including incompatible policy rejection; static control guards. |
| Freeze ViewModel could start duplicate filtering for the same key (initial query/refresh), and allocated a second full ApplicationInfo list to check if apps exist. | Coalesce an already-active identical projection; emit only changed results; replace redundant list with boolean availability. Home catalog collection now starts at STARTED so warm content can populate before enter effects end. | Static checks, existing regression policy tests. |
| Actual phone trace isolated a 54.621ms layout, including 53.562ms RecyclerView OnLayout, one 12.076ms RV CreateView and a 9.206ms hidden MaterialCheckBox construction. Many other row inflations consumed about 2.0–2.7ms each. | Replace the hidden checkbox in normal Browse rows with a ViewStub; inflate the exact same 48dp MaterialCheckBox only when management selection is required. Keep a dedicated Activity-scoped pool of at most 24 compatible Freeze row holders and reuse it across tab destruction. Non-inner holder clears bound adapter, row and icon job when recycled; fresh bind validates adapter ownership. No pooled Compose screens or cross-theme reuse. Use exact fixed XML icon width to avoid different cold/warm bitmap cache keys. | Source/adapter guards and release build; actual v73 row inflation/frame time still needs a trace. |
| No opt-in numeric frame telemetry or repeatable benchmark journey. | Add app trace labels for route-ready, catalog read and icon decode; local JankStats diagnostics with bounded histograms, explicit profileable build flag; optional Macrobenchmark journeys and gfxinfo parser; separate optional Compose Runtime tracing build flag. No telemetry or shell profileable access is enabled in normal APK. | Host parser fixture test, build and optional harness compile status below; no physical-device run. |

## Preserved scope and security

- Package com.aistra.hail.freezehold.stable72; release versionCode increased to 73.
- Original five tabs, dynamic theme, light/dark, floating navigation shell
  88% width / 66dp height / rounded background, back stack restoration,
  search/filter/scroll saveable state, original touch behavior.
- Freeze/unfreeze and batch controls, Shizuku, VPN firewall fallback, App Lock
  protection/authentication, Accessibility fallback, portable backup and restore.
- Firewall rule enforcement, lock authentication and services, backup and freeze
  application code are byte-identical to v72. UI presentation cache does not authorize
  operations. Rule changes stay credential-confirmed and current-lifecycle-gated.
- A host assertion is not a device regression test. In particular, actual VPN state,
  Shizuku integration, accessibility, overlay/PIN, theme, large lists, predictive back,
  and visible flicker must be tested on a real phone.
- R8 and resource shrinking remain on; manually authored baseline rules extended for
  marker/spring and lock lifecycle. Startup rules unchanged (not device-trained).
- Remaining potential cost sites: cold preference read, service reconciliation
  (main-thread serialized safety-critical backend handoff), RecyclerView diff/layout,
  glass mode drawing, and first-time screen composition. No unsafe changes to live
  service enforcement just to defer work. Trace data is required before reworking
  these or making GPU/main-thread attribution claims.

## Before/after device metrics

| Metric | Stable 72 | Stable 73 |
| --- | --- | --- |
| Expected display interval (most frequent) | 8.3ms (910 sampled intervals), consistent with 120Hz | Not measured |
| FrameTimeline actual duration P50/P95/P99 | 5.924 / 18.221 / 45.376 ms | Not measured |
| FrameTimeline deadline overrun P50/P95/P99 | -5.241 / +15.099 / +56.959 ms | Not measured |
| Actual frame count / max duration | 725 / 75.078 ms | Not measured |
| All FrameTimeline jank-tagged frames | 349 / 725 = 48.14% | Not measured |
| Frames with Buffer Stuffing tag (including overlaps) | 318 / 725 = 43.86% | Not measured |
| App Deadline Missed (including overlaps) | 31 / 725 = 4.28% | Not measured |
| Actual end later than matched expected deadline | 94 / 725 = 12.97% | Not measured |
| FrameTimeline >700ms actual durations | 0 of 725 | Not measured |
| Main Choreographer#doFrame P50/P95/P99/max | 0.615 / 5.230 / 32.095 / 70.954 ms (1,064 callbacks, not all produce frames) | Not measured |
| RenderThread DrawFrame P50/P95/P99/max | 3.672 / 6.225 / 9.867 / 14.353 ms (721 slices) | Not measured |
| Scheduled CPU running time | Main 2.030s / RenderThread 2.748s during 19.229s | Not measured |
| GPU workload, visible blank/flicker count | 1 explicit SF GPU deadline jank tag; no direct GPU utilization or pixel-level blank count | Not measured |
| Cold/warm startup and navigation latency | No controlled startup sample; 20 navigation dispatch slices P95 2.182ms, not end-to-end latency | Not measured |
| Thermal / battery / memory | Not measured | Not measured |

### What the measured baseline establishes
- 20 primary-navigation trace markers. A frame starting within 300ms after any
  marker belongs to the approximate navigation window (union of windows): 413
  frames, 292 jank-tagged (70.70%), P99 64.809ms. Outside those windows: 312
  frames, 57 jank-tagged (18.27%), P99 24.101ms. 29 of 31 app-deadline misses
  were in those navigation windows. Windowing is a heuristic, not exact route
  timing.
- Jank categories: 376 None, 312 Buffer Stuffing only, 26 App Deadline Missed only,
  5 App Deadline Missed + Buffer Stuffing, 5 Prediction Error, and 1 SurfaceFlinger
  GPU Deadline Missed + Buffer Stuffing. 312 buffer-stuffing-only frames completed
  on time in the app but were presented late. Do not equate all 48.14% tagged frames
  with slow application CPU. Positive actual-minus-expected deadline overrun,
  app-deadline miss, and jank classification are three different measures.
- Linked app-deadline-only frames (24 matched out of 26) show UI P95 63.812ms versus
  RenderThread P95 9.827ms. Top slow Choreographer frames were overwhelmingly
  traversal: 70.954ms frame / 70.937ms traversal; 64.321ms / 63.999ms.
  Main layout P95 18.552ms / max 54.621ms. Compose:recompose P95 1.170ms / max
  5.524ms. Deepest slow layout included RecyclerView OnLayout and repeated row
  creation, including MaterialCheckBox. Across the full trace, all 79
  RV CreateView slices fell inside approximate navigation windows (P50 2.377ms,
  P95 2.800ms, max 12.076ms), and 75 MaterialCheckBox construction slices
  occurred in those windows (P95 1.003ms, max 9.206ms). RV bind P95 was just
  0.191ms across 79 binds. RV OnLayout P95 was 50.092ms inside navigation versus
  3.666ms outside. Reusing compatible holders and not constructing invisible
  controls directly targets this measured disparity. These measured slices point to
  inflation/layout, not merely spring duration, as the dominant application-side
  long-frame hotspot. Buffer queue backlog dominates presentation tags; we cannot
  assert a causal reduction from v73 without a matched after trace.
- SurfaceFlinger expected display timestamps have a modal 8.3ms interval with
  some 11.1ms and multiples; no fixed refresh rate is forced. App's expected
  FrameTimeline render budget in the paired records is 12ms (pipeline deadline),
  which is different from the physical display interval. Do not calculate average
  FPS from 725 frames divided by the entire trace, which includes idle time.
- Reproducible local queries: verification/perfetto_summary.sql,
  verification/perfetto_navigation.sql, verification/perfetto_layout.sql, verification/perfetto_rv.sql.
  References: https://perfetto.dev/docs/data-sources/frametimeline and
  https://perfetto.dev/docs/analysis/trace-processor. No raw trace data is included
  in source or release files.

The lookup-curve accuracy above is a deterministic host calculation and not a
measurement of a phone frame. The after column will be populated only from an actual matched Stable 73 recording. Trace markers and test procedure are supplied for this.

## Host regression results
- 10 readiness assertions, all 20 directed tab pairs, 100 rapid interrupted
  sequence cases; 9 latest-tab coalescing assertions.
- 13 motion checks, 26 bounded drag cases, 33 swipe cases.
- 13 projection LRU/empty/fallback checks; 13 catalog single-flight, expiry and retry checks.
- 16 backend readiness combinations, PIN/relock checks, boot policy, 42 network-path
  cases, 22 firewall batch checks, 5 quick-freeze cases, suite integration.
- 25 portable backup format / corruption / schema / credential gate checks.
- Source checks: 190 protection and UI files unchanged, readiness, live state
  gating, app lock credential dialog, firewall and managed Home launch.
- 5 parser fixture checks (synthetic data to test parser only, not benchmark evidence).
- Trace-driven Freeze row static regression check passed: lazy checkbox identical size, proper adapter ownership, detached callbacks, pool limit 24 and stable icon width key.

## Build / artifact verification

- Final release build: **BUILD SUCCESSFUL in 15m 23s**; 200 actionable tasks,
  36 executed, 164 up-to-date. Kotlin compilation, R8 and release lint passed.
  This is the second build, incorporating the actual trace-driven row fix.
- Final APK: Byfrost-73-Stable-Signed.apk, 7,222,265 bytes (6.89 MiB).
  v72 was 7,221,514 bytes; difference +751 bytes (+0.0104%).
- VersionCode 73; versionName 1.11.0-frost.28-hold.2-touch.1-backup.1-perf.1-motion.1-cache.1-ready.1-render.1-trace.1.
- Package unchanged: com.aistra.hail.freezehold.stable72. Min SDK 26, target SDK 36,
  all four ABIs (arm64-v8a, armeabi-v7a, x86, x86_64).
- apksigner verification passed: v2, one RSA 3072 signer, SHA-256 certificate
  fingerprint 988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7
  matches saved v72 signing key. No credentials in the deliverables.
- APK SHA-256: 0931de5e5201fd652f186b9fdb5dc1b34a8a51d9730be2e894dbbc0d9ed509e1.
- zipalign verification passed with 16KB pages. R8 mapping includes updated
  Freeze holder. APK includes baseline.prof (11,278 bytes) and baseline.profm
  (1,288 bytes), classes.dex and classes2.dex. Baseline rules manually extended;
  startup rules unchanged. No claim of profile-trained timing.
- Optional Macrobenchmark source is excluded from the regular release build;
  its instrumentation has not been compiled or executed on a physical device.
  JankStats code compiles in the app release, tracking disabled by default;
  an opt-in diagnostics build/runtime test and Compose inspector run remain pending.
- Install as an update over Stable 72; do not uninstall. No installation or
  on-device functionality/after-frame benchmark has been independently executed.
  Collect the same Stable 73 trace and provide it from private Drive. Actual
  measured after numbers will replace the pending column, not synthetic estimates.
