# Byfrost: scroll and launcher update

## Evidence and root-cause analysis
User recording: 384×854, 9.729 seconds, approximately 30 FPS. It shows the Settings page repeatedly scrolling through Automation, Firewall, Appearance, Shortcuts, and Backup. The recording demonstrates the perceived interruption; without touch velocity markers or a FrameTimeline trace it cannot establish the input speed, device frame timings, or the precise cause of each interruption.

The exact v79 source has three relevant defects/risks:
1. The Settings LazyColumn was connected to a native CoordinatorLayout/AppBarLayout (scroll|enterAlways) using rememberNestedScrollInteropConnection. Drag and fling deltas crossed the Compose/View boundary, and the changing native masthead geometry was managed independently from the logical list. This is a potential source of conflicting scroll consumption or layout work; not proven causal solely by the recording.
2. Appearance was one lazy section. Whenever it entered composition, IconPack.installedPacks() made three synchronous PackageManager queries, and its label lookup could also call PackageManager on the UI thread. This is a concrete avoidable main-thread stall risk.
3. Legacy tab swipe recognition waited until a 20dp vertical displacement before giving up. Touch slop can be crossed much earlier. A diagonal gesture should be yielded permanently to the child rather than later cancelling its touch history. The shared header delta helper also subtracted nearly equal floats, and the new fractional-input test exposed a real tiny overconsumption of the supplied scroll delta.

## Actual fixes
Settings now uses the same Compose collapsing-header component already used by legacy Firewall/App Lock screens, with a non-scrolling native masthead removed only on Settings. One Compose scroll chain receives both drag and default fling, without a custom fling multiplier, artificial delay, timer or velocity intercept. The Compose header consumes only available signed pixels up to its actual remaining height; whatever remains belongs to the LazyColumn. It collapses and returns with the same signed scroll, the status scrim and floating navigation stay, the original title/help/terminal or owner-removal actions remain with 48dp targets and spring/ripple feedback. Settings has a stable ComposeView ID for saveable list state.

The icon-pack list and labels are loaded asynchronously on Dispatchers.IO outside the lazy group, with a fragment-view-recreation cache and a refresh based on the installed app catalog and selection. A failure retains the last successful choices. No PackageManager calls are made solely as a result of the appearance group entering the viewport. The native and Compose tab recognizers share the platform touch-slop vertical/diagonal yield policy. The existing 64dp tab completion/direction thresholds, nav animation system and child control priority are retained.

Title is now Byfrost, with no Stable/version suffix in its launcher label or APK filename. Internal versionCode 80 supports in-place update from 79. Adaptive icon default resources use a light background and deeper rainbow/accent shades; drawable-night contains the original dark artwork byte-identically. The monochrome layer for supported themed icons stays intact. This is standard Android resource qualification, not a forced launcher restart, duplicate alias or activity switch. The launcher decides when it reloads cached icons and whether its own themed/icon pack tint overrides the colors. An app-only theme override does not necessarily change the launcher's configuration. Preview was rendered directly from the two vector resources, not a live Moto launcher capture.

## Verified scope and limitations
The same signing identity and stable72 package are required; inspect the release APK before delivery. The regression tests below are host logic/source checks, not physical-device timings or hardware authentication. No Moto G73 attached and no usable Android emulator, so 120Hz, actual fling feel, launcher refresh and one-to-one visual rendering have not been measured. A 30fps screen recording cannot demonstrate the 8.33ms frame budget.

### Device test
- Install Byfrost.apk over the installed 79 (do not uninstall); confirm user data, Home/Apps/Settings and security configuration persist.
- In Settings, start slow and fast upward/downward drags on text, disabled rows, empty spaces and near sliders; fling, interrupt with a new touch, reverse and repeat. Stop near middle and edges; no unexpected tab change. Confirm horizontal slider gestures still adjust only the slider, and deliberate horizontal tab swipe still navigates.
- Repeat Home/Apps lists and filter rail, navigate away and back; verify retained settings/search/scroll, independent freeze/firewall/lock actions, PIN, biometric and VPN/Shizuku behavior.
- Toggle system light/dark, return to launcher; label Byfrost only and corresponding icon on launchers that resolve refreshed resources. If themed icons or third-party pack enabled, their override takes priority.
- Capture identical 20–30s on-device Perfetto test for Settings scroll up/down and rapid repeated flings. Compare FrameTimeline P50/P95/P99, jank and app-deadline misses (not just recorded video FPS) against the same prior journey; inspect Main thread and RenderThread. No fabricated benchmarks.

Official references: https://developer.android.com/develop/ui/compose/touch-input/scroll/nested-scroll-modifiers ; https://developer.android.com/guide/topics/resources/providing-resources ; https://developer.android.com/develop/ui/compose/system/icon_design_adaptive .

### Host test results (completed)
- The newly added 684 direction-yield and scroll-delta conservation cases passed. The first run identified the fractional-pixel overconsumption; the corrected clamp passed the complete re-run, along with all 25 previous header clamping checks.
- 25 swipe target, 26 bounded drag offset, 13 route motion, 9 latest-tab coalescing, 10 route readiness, 6 directed pairs and 100 interruption cases passed.
- 16 backend readiness, relock/PIN policy, 128 keypad geometry, 4 biometric eligibility, 514 masked-window, 10 boot, 42 network, 22 firewall batch, 5 quick-freeze, 20 managed-hold, 13 home grid and 16 home projection cases passed.
- 13 projection-cache, 13 catalog, 9 icon pack, 25 backup, 284 unified projection/epoch, 7 grouped actions, 256 selection, 512 stale batch menu, 864 split-rail geometry and 17 spring assertions passed.
- suite integration, collapsing header, gesture integration and v79 exact-source comparison passed. 584 files byte-identical; 10 targeted files modified. No existing feature's service or credential implementation was changed.

### Release verification (completed)
Gradle 9.5.1 release build successful in 18m 30s, 200/200 tasks executed. Kotlin and Java compilation, R8 minification, resource shrinking, fatal release lint and APK packaging completed.

- Label: Byfrost; package: com.aistra.hail.freezehold.stable72; versionCode: 80; SDK 26–target 36.
- APK: 7,201,882 bytes (6.87 MiB). SHA-256: 032e624cdd642ebd3e6bff1197b2e6928014150b8590d4ab8f1343885259c828.
- apksigner verifies RSA 3072-bit v2 signature; previous certificate SHA-256 matches 988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7.
- 16 KiB zipalign verified; arm64-v8a, armeabi-v7a, x86, x86_64. Baseline profile 11,169 bytes, profile metadata 1,256 bytes; normal release is not shell-profileable.
- Resource table contains both default and night adaptive icon foreground/background configurations, plus the monochrome layer. R8 mapping includes SettingsHeading. The package and versionCode support in-place upgrade, but actual installation on Moto was not performed here.
