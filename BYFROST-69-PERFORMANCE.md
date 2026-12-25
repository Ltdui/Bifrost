# Byfrost 69 — Performance pass

Baseline: Byfrost 68 Backup Preview source. Android 14 / Moto G73 (120 Hz) is the target, not a tested device.
Version 69, application ID for the same preview variant: `com.aistra.hail.freezehold.backup68`.
No new dependency, SDK/ABI, package, theme, database, preference schema or signing configuration change intended.
This is a performance pass, not a certified production release.

## Audit findings and fixes
A source-wide pattern scan covered 214 Kotlin/Java production source files (approximately 31k lines before final motion additions), followed by targeted flow inspection. This is static analysis, not an exhaustive per-line review or runtime profiling.

| Area | Baseline bottleneck | Implemented change |
|---|---|---|
| Home | Comparator repeatedly read each AppInfo name through PackageManager on the UI thread, then repeated queries during row and dashboard state construction. | Lifecycle-bound cancellable IO snapshot of labels and package metadata, fresh local Collator on Default, immutable captured fields, one metadata query per app for presentation, reuse snapshot for search, 100 ms search debounce, and no further dataset update after view destruction. |
| Freeze list | Search reread labels and freeze status; install/update sort comparators repeatedly performed PackageManager IPC. | ViewModel catalog reused for search; refresh rebuilds live snapshot. CPU filtering/sorting on Default and package reads on IO. Date keys are obtained once per row for a date sort. Stable IDs and existing DiffUtil; disable redundant change animations. |
| Home freeze tap/normal group actions | Filtering and blocking backend operation on main. | Single non-cancellable progress dialog with lifecycle-bound IO work for ordinary actions, retaining existing backend result checks and toast handling; no optimistic success. Long-press's existing protected target logic retained. |
| Touch motion | Previous home-specific curve and independent indicator timing. | Shared FrostMotion damping 0.8 and stiffness 500; native View clip/ripple remains; Compose interaction-driven graphics layers for dashboard, firewall and lock rows; matching spring release; nav icon/label scale without layout resize. Existing clickable/toggleable accessibility roles kept. |
| App icon cache | Large heap fraction and number of decoder workers could amplify memory/CPU competition. | Bound Hail UI bitmap LRU to 2–24 MiB and workers to 1–2; avoid duplicate fallback decoding under loader lock. Changes are an unmeasured tradeoff; cache hit rate needs real profiling. |
| Firewall list | Repeated identical UID eligibility lookups for shared UID groups. | Per-scan UID memoization while the existing live rule-write eligibility checks remain authoritative. Stable lazy keys and content type. |
| App Lock UI | Search/filter state not saveable across recreation. | Saveable query, visibility and filters, stable lazy content type and shape-clipped toggle ripple. Credential state remains unsaved. |

Existing native circular Home icon ripple, native navigation pill ripple, and Material Compose ripples are reused, rather than adding a second ripple layer. Compose uses its Material indication (not an Android RippleDrawable); the ripple respects the shape. The navigation dimensions, dynamic color, light/dark themes, icon-pack paths and backup format stay as in baseline.

## Scope intentionally retained / remaining work
- The existing VPN reconcile channel, Shizuku firewall paths, UID protection, enforcement code, authentication, accessibility and detection services have not been rewritten or had their polling cadence reduced. Changing these without a phone could weaken protection.
- The Shizuku foreground detector still polls Binder on its existing main Handler; synchronous firewall preference commits, coupled unfreeze/remove transactions, details/API launch checks, and some settings actions still need device-guided threading review. Home auto-freeze service reconciliation still performs live state checks. A Home normal batch run can complete partially if the lifecycle ends.
- No new navigation architecture, predictive-back implementation, Baseline Profile, JankStats or Macrobenchmark module added. Existing transitions and saved back-stack policy retained; global spring feedback is not yet wired into every legacy dialog, icon button, settings row, or PIN keypad. No claim of full 120Hz optimization.
- Potential tradeoffs: snapshot metadata can become stale while a list is open; refresh/resume resets it. Smaller icon cache can trade memory for redecoding. The foreground monitoring and asynchronous actions require actual device tests to check for race conditions.
- Existing release R8/resource shrinking enabled; no new shrink rules. Package ID and signing configuration stay unchanged in delivered source.

## Before/after (device evidence)
| Metric | v68 before | v69 after |
|---|---|---|
| Cold/warm startup | not measured | not measured |
| Frame CPU duration / overrun P50, P90, P95, P99 | not measured | not measured |
| Janky/frozen frames and navigation latency | not measured | not measured |
| Scroll throughput, CPU, RSS/PSS, GC, battery | not measured | not measured |

Static improvement: Home previously queried label/metadata repeatedly inside comparisons (order O(N log N) in ordinary sorts); the new presentation loop reads metadata once per managed app and uses in-memory names for sorting. Search over an unchanged loaded snapshot requires no extra package scan in default name order. This is an operation-count argument, not an Android timing benchmark.

## Device benchmark and release gate
1. Use an isolated Moto G73 Android 14 test profile with the same installed app set, equivalent rules, themes, icon pack and platform refresh settings for both builds. Keep temperature, battery, power mode, and compilation mode comparable. Don't uninstall the real app or force stop active protections. For cold/warm startup measurements only, use a dedicated test device/profile without active protection of real data. Never leave protections disabled afterward.
2. Sign with the original certificate. Compare SHA-256 signer fingerprints with `apksigner verify --print-certs` before any update; match application ID. Run `adb install -r` only if the certificates match; do not uninstall to work around a mismatch. Export settings backup safely first.
3. Run at least 10 repetitions of cold and warm startup and fixed 10-second Home, Freeze, Firewall, and Lock list scroll journeys and tab changes, with search and batch controls. Use AndroidX Macrobenchmark StartupTimingMetric and FrameTimingMetric, same compilation mode both runs. Inspect frame overrun percentiles and trace UI/Binder/disk/GC with Perfetto FrameTimeline. Repeat with real Shizuku and fallback activity enabled, and test system animation scale zero, TalkBack, dark mode, rotation, predictive/back gesture, and long lists.
4. For quick manual recording, reset app frame counters via `adb shell dumpsys gfxinfo com.aistra.hail.freezehold.backup68 reset`, perform identical journey, save `adb shell dumpsys gfxinfo com.aistra.hail.freezehold.backup68 framestats` and `adb shell dumpsys meminfo com.aistra.hail.freezehold.backup68` to files for both. Record CPU/GC and battery over comparable traces. At 120Hz display interval is 8.33 ms; 90 Hz 11.11 ms, 60Hz 16.67 ms. Use actual system-selected refresh rate, not a forced rate.
5. Regression: verify single & batch freeze/unfreeze (including denied permission, missing package, protected app and mode changes); confirm actual network blocked/allowed separately on Wi-Fi/mobile/both and fallback; verify App Lock PIN, wrong PIN cooldown, locked launch, no content flash, repeated task switching, Shizuku lost/recovered, Accessibility fallback; then rotate/resume, use search/filter and navigation state, theme changes, icon pack and backup/restore (including invalid file and auth). Compare persisted user data before and after a same-certificate upgrade.

Official measurement references:
- https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics
- https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview
- https://developer.android.com/tools/dumpsys

## Signing and build
The previous preview certificate SHA-256 is 4fbfaf88f7a7b115c724c17e3ac0c0b090792f38e05b361994c3d1fb64bfe6b9.
The private key used to sign v68 was not available in the current workspace. Do not use a fresh/debug key or change package ID to bypass this requirement. Build in an environment with the existing private key and matching signing.properties. The source archive retains the original signing configuration; the unsigned validation build is produced by setting signingConfig = null in a temporary local build copy only.
`./gradlew :app:assembleRelease -PfrostHoldPreview=true` (Gradle 9.5.1, JDK21, SDK 37.2). Verify signer and package before installing. Do not share signing credentials publicly.

## Verified build and host test results
- Gradle :app:assembleRelease: BUILD SUCCESSFUL in 14m 18s; 199 tasks executed; Kotlin/Java compilation, release lintVital, R8 and resource shrinking, and package assembly passed.
- Unsigned APK size: 7149964 bytes (~6.82 MiB), SHA-256 73ab707cdc264cc170b01fb63fc45fbd1fb43a34142097e1ae36329822b0e354.
- aapt badging verified package, version 69, min SDK 26, target 36, four ABIs (arm64-v8a, armeabi-v7a, x86, x86_64). zipalign 16 KiB check passed. apksigner correctly rejects the unsigned artifact; not installable until signed with original signer.
- Prior policy regression suite passed: backend ready/lost/recovered and 16 combinations; relock presets & timers; PIN constraints and request checks; 10 boot/package; 42 network-path/migration/rules; 22 firewall batch; 5 quick-freeze target checks; source route checks.
- BackupFormat: 25 checks; FrostMotion: 17 assertions; credential source preservation, firewall routing/controls, Home thaw-launch authorization, status fade and swipe route source checks passed. These are JVM/static tests only.
- Existing enforcement, backup, preferences, resources and manifest are byte-identical to the v68 source archive (except the explicitly modified UI and presentation helper files). No device/runtime performance or protection claims were verified.
