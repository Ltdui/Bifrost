# Byfrost v83 – Separate sections

## Scope
Latest v82 source, rather than rolling back to v73. The unified Apps screen is replaced with five independently navigable destinations: Home, Freeze, Firewall, App Lock, Settings. The floating pill retains its 88% width, 66dp height, shape, dynamic colors and spring/ripple behavior; only the selected label is visible (labels are not remeasured when selection changes). Individual lists reuse the existing native RecyclerView, adapter and retained catalog/icon caches, but only one actual feature control is inflated in a row instead of three.

- Freeze: the snowflake is the only primary control; batch Freeze/Unfreeze, Home-list membership, tags, advanced Freeze actions and app management remain available.
- Firewall: shield toggles all network rules; row tap or shield long-press opens Wi-Fi/mobile choices. Saved rules and confirmed enforcement remain distinguished. The only batch menu contains firewall actions.
- App Lock: padlock or row tap opens the existing credential-gated enable/disable operation; batch lock changes are also gated. Only eligible applications and previously locked entries are shown.
- Search, scroll state, app-kind/status filters and selection belong to the individual destinations. Firewall/App Lock do not inherit Freeze's frozen/active filtering. Dashboard shortcuts target the relevant route and filter; normal bottom-navigation switches restore the prior tab state.
- The first incomplete catalog result is not used to publish an empty Firewall list before eligibility is available. Previous rows remain available during refresh; inactive sections cancel projection and rule query work. Shared warm projections are bounded to three (one per section), not independent installed-app scans. Existing startup backend recovery remains available.
- v82 dark-theme Settings heading fix is unchanged. Security-sensitive enforcement, credential, service, backup, cache, and Settings files are byte-for-byte identical to v82 (235 designated files checked). The setup/PIN logic, signing configuration, Shizuku, Accessibility and VPN backends were not replaced.
- The one-time v82 navigation-schema migration discards incompatible transient navigation state, not persistent user settings or rules.

## Verified build
- Build: pinned Gradle 9.5.1 / JDK 21; verifyPolicy, :lockintro:testDebugUnitTest and :app:assembleRelease, -PfrostHoldPreview=true. **BUILD SUCCESSFUL**, 216 executed tasks, 16m21s.
- 76 new host section policy cases; 210 v82 batch visibility cases; 284 existing filter/projection/authorization checks; 14 integration/source checks; three JUnit tests, all passed. Existing host backup, firewall, security, motion and scroll checks passed.
- R8, resource shrink and fatal release lint completed. Baseline profile compiled (11,163 bytes plus 1,260-byte metadata); added manual class targets for two new destinations, not device-generated metrics.
- Existing Macrobenchmark source now targets all 20 directed five-tab pairs, rapid switching and scrolling across tabs. This test was NOT executed on a physical device.
- Signed APK: 7,233,201 bytes (6.90 MiB), APK Signature Scheme v2 verified, RSA 3072. Package com.aistra.hail.freezehold.stable72, versionCode 83, app label Byfrost, minSdk 26, targetSdk 36; arm64-v8a, armeabi-v7a, x86, x86_64. 16 KiB zip alignment passed.
- Certificate SHA-256: 988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7 (same as v82).
- APK SHA-256: 63364b2e71553f4ab32ff2c03f7ad38722b9dc52010a45563b15884116b61b3b
- Same package/key and higher version permit an in-place update from v82. Do not uninstall before updating.

## Device validation still required
No connected Android device or emulator was available. This build and host verification do not prove frame-time targets, visual fidelity, or real Shizuku/VPN/App Lock behavior. On Moto G73 Android 14, confirm all five tabs, back, rapid switching, scroll/fling, large text and dark/light palettes; independent search/filter, row and batch actions, PIN failure/success/cancel, firewall partial rules/confirmed status, and protection after reboot. Capture Perfetto FrameTimeline and Macrobenchmark FrameTimingMetric under identical journeys before/after; report P50/P95/P99 and jank rather than claim 120fps. GitHub publication is not part of this build verification.
