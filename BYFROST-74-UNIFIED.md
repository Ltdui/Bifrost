# Byfrost Stable 74 — Unified Apps & performance report

**সারাংশ:** Stable 73 থেকে Home / Apps / Settings তিনটি প্রধান ট্যাব। একটিমাত্র
Apps তালিকায় Freeze, App Lock ও Firewall-এর তিনটি স্বাধীন নিয়ন্ত্রণ। আগের
ডায়নামিক রং, rounded cards, navigation capsule, spring motion, app-data format,
App Lock credentials, Shizuku, VPN ও Accessibility backend সংরক্ষিত।
এই রিপোর্টে host/source-level checks এবং device-side measurements আলাদা রাখা হয়েছে।

## 1. Implementation
- Primary navigation graph and adaptive rail contain Home, Apps and Settings only.
  Legacy suite shortcut actions route to the same Apps destination with Frozen,
  Locked or Network Blocked filter. Existing home dashboard, detail and About
  panels remain available. A schema marker avoids restoring the obsolete five-tab
  transient navigation graph when upgrading; v74 tab navigation restores state.
- One RecyclerView/ListAdapter with package-keyed stable IDs, one shared installed
  catalog and FrostAppRow. Three horizontally aligned 48dp controls per card in
  portrait and landscape, rounded tonal backgrounds with native circular ripple
  and physics-based press animation; persistent pill dimensions unchanged.
  Accessibility descriptions give app, feature and state, and the Firewall
  long-press has a named accessibility action.
- The old badge is replaced by Freeze icon state. Freeze/unfreeze invokes existing
  AppManager on IO with live package eligibility and readback, no success before
  confirmation. In force-stop working modes Android may keep a package stopped
  until explicitly launched; a no-op unfreeze is reported as unconfirmed.
- App Lock changes (single and batch) use the original one-shot secure
  AppLockCredentialDialog, with the currently configured PIN/pattern/password.
  No biometric bypass, no reusable unlock authorization. Live eligibility and
  keyboard exclusions, resumed/epoch/configured checks, existing rule repository
  and unlock-state cleanup. Report rule membership separately from backend status.
- Firewall taps set both transport rules in one transaction; long press shows
  Wi-Fi/Mobile controls and commits both bits atomically. Batch all-network and
  transport-specific commands retained. Existing rule eligibility (installed,
  dedicated UID, INTERNET permission, own-package exclusion) remains authoritative.
  Successful persistence is distinguished from confirmed current-network enforcement:
  service reports only targets after an existing successful Shizuku/VPN apply,
  matched against the exact policy snapshot. Unknown/starting/error/fallback-off
  are not represented as confirmed blocking; stale privileged cleanup is labeled
  by existing status. Firewall disabled: rules are saved, not enforced until
  global protection is enabled. No change to network packet filtering commands,
  VPN routes, boot policy or fallback selection.
- Filters All, User, System, Frozen, Active, Locked, Network Blocked, Not locked,
  Network allowed, Internet permission; retained search, sort, Home list management,
  multi-selection, tags, export, whitelist and details. More batch actions opens
  the original panel. Setup and global settings remain in Settings.
- Old Firewall/App Lock screen implementation files are retained as legacy source
  (the shared header font and related helpers also remain). They are not registered
  primary navigation destinations and no hidden list is instantiated behind Apps.

## 2. Performance design / measured prior issue
Stable 72's genuine Moto G73 Perfetto trace (19.229 seconds, 725 complete app
surface frames and 20 navigation markers) identified RecyclerView initial row
creation and heavy layout, plus late presentation/Buffer Stuffing. See the
previous BYFROST-73-RENDERING.md report for methodology and import warning.
Stable 73 addressed this with lazy checkbox inflation, 24-holder Activity pool,
cached icon dimensions, opaque 6dp render-node transition and generation-qualified
route handoff. Those mechanisms are retained in Stable 74.
- One app list rather than switching between three separately composed lists.
- Only six directed primary tab pairs (vs twenty previously); same route handoff,
  natural frame coalescing and 180ms opaque spring motion, no added timed delay.
- Shared metadata/icon cache kept intact. Rule-only updates for existing unfiltered
  sorted rows reuse row references and copy only altered rows; membership filters
  reproject asynchronously. DiffUtil compares metadata and emits Freeze, Lock,
  Firewall bitmask payloads instead of rebinding app icon/name or unrelated icons.
  Grayscale icon reload occurs only when required by actual frozen state.
- Activity-owned holder pool, static holder with cleared ownership/job on recycle,
  lazy checkbox for batch/Home selection. Three simple View-based controls rather
  than nested Compose rows or three RecyclerViews. Theme colors resolved once per
  adapter; one mutable bounded ripple per control, fixed widths and no animated
  measurement. Extra controls do add work to first row creation; the effect must
  be measured, not assumed.
- Blocking package/permission checks and firewall rule commits use IO; projection
  filtering/sorting uses Default, existing main-thread-only backend reconciliation
  remains on its required dispatcher and missing-auto-backend retries are bounded.
  No new polling or libraries. App Lock rule writes retain the existing synchronous
  in-memory repository semantics after verified credential and live eligibility.
- Cached presentation remains during refresh; cold unpopulated list has a loading
  message. Same stable pool/cache, no second list hidden in the screen.

## 3. Verified metrics vs unknown
| Metric | Stable 72 (observed prior trace) | Stable 73 | Stable 74 |
|---|---:|---:|---:|
| Complete app surface frames | 725 | no trace | no trace |
| Frame duration P50 / P95 / P99 | 5.924 / 18.221 / 45.376 ms | unmeasured | unmeasured |
| Jank-tagged frames | 349/725 (48.14%) | unmeasured | unmeasured |
| Buffer Stuffing incl. overlaps | 318/725 (43.86%) | unmeasured | unmeasured |
| App Deadline Missed incl. overlaps | 31/725 (4.28%) | unmeasured | unmeasured |
| Positive deadline overrun | 94/725 (12.97%) | unmeasured | unmeasured |
| Navigation-window RV OnLayout P95 | 50.092 ms | unmeasured | unmeasured |
| RV CreateView | 79, all near navigation | unmeasured | unmeasured |
| Physical-device cold/warm startup, CPU/GPU, battery | not measured here | unmeasured | unmeasured |

The 120 Hz nominal frame period is 8.33ms. Prior jank tags are not equivalent to
CPU deadline misses. No new trace was captured on this cloud computer. Stable
73/74 frame comparison, no-visible-flicker, <1% jank, and 120 Hz smoothness remain
unverified. Macrobenchmark and JankStats harnesses are preserved/updated; not
executed on a device. Baseline profile hints are manually authored and updated
to unified controls, not device-generated measurements. See
verification/DEVICE-PERFORMANCE.md for phone-only and optional adb workflows.

## 4. Host regression checks (not physical device tests)
- 284 filter combinations, projection reuse and authorization epoch checks.
- 10 route readiness assertions, six directed pairs, 100 interrupted sequences;
  25 swipe-policy, 26 drag offset, 13 route motion, nine latest-tab coalescing.
- 13 bounded projection/reuse assertions, 13 catalog refresh/retry checks,
  nine icon pack mappings.
- 16 auto-backend readiness combinations plus failover, relock and PIN policy.
- 10 boot/package checks, 42 network path/rule migration checks and 22 firewall
  batch checks. Five quick-freeze, 20 managed hold/short-tap policy cases.
- 25 backup round-trip, schema/corruption and credential gate checks.
- Static unified graph/48dp/row payload/authorization/confirmation integration;
  191 protected source/cache/motion files byte-identical to v73. Existing
  private entry/overlay, permissions, provider and backup exclusions checked.
- No attached Android device or emulator: physical Shizuku, VPN, accessibility,
  PIN prompt interaction, actual packet filtering, upgrade, scrolling, theme
  clipping and frame timing are explicitly not verified. Use disposable test
  apps first and retain a portable settings backup.

## 5. Validated signed release
- Gradle 9.5.1, JDK 21, pinned existing Android Gradle Plugin 9.2.1, SDK 37.2;
  no new dependencies or signing key. Gradle distribution checksum verified.
- Release build completed: BUILD SUCCESSFUL in 21m 51s, 200 tasks executed.
  Kotlin and Java compilation, release fatal lint, R8 minification and resource
  shrinking passed. Existing unsupported compile SDK warning remains; target
  SDK remains 36. This is not an Android runtime certification.
- APK package: com.aistra.hail.freezehold.stable72
- versionCode: 74; launcher label: Byfrost Stable 74.
- versionName: 1.11.0-frost.28-hold.2-touch.1-backup.1-perf.1-motion.1-cache.1-ready.1-render.1-trace.1-unified.1
- min SDK 26, target SDK 36; arm64-v8a, armeabi-v7a, x86 and x86_64 retained.
- APK Signature Scheme v2 verified, RSA 3072. Signing certificate SHA-256:
  988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7
  (exact Stable 73 signer). 16KB zip alignment check passed.
- APK SHA-256: 51015f2539cf698193cf6223698f428435824273ab85833e0b5997c36be9cdd4
- APK 7,163,794 bytes (6.832 MiB), vs Stable 73 7,222,265 bytes; smaller by
  58,471 bytes (0.81%). Size is an artifact measurement, not proof of faster frames.
- Baseline profile 11,112 bytes and metadata 1,245 bytes present. Normal release
  profileable shell=false. Diagnostics remain opt-in.
- Inspected the actual shrunk APK binary resources: exactly three rail menu items,
  no FirewallFragment or AppLockFragment graph destinations; three lightweight
  controls present in item_apps, each width and height 48dp; checkbox layout remains
  independently inflated. Actual UI pixels and runtime behavior not measured.
- Upgrade eligibility is established by identical package, signer and increased
  version. Install Stable 74 directly over Stable 73; do not uninstall, and keep
  a portable settings backup. Device installation and retained-data verification
  must be performed on the user's phone.

No signing credential, raw trace, cache or local build output is distributed in
the source ZIP. Private signing key is retained separately for future updates.
