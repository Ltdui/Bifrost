# Byfrost Stable 79 Final

This is the final release requested by the owner. Base: the exact Stable 78 source archive. Only the Apps filter-rail presentation and release version metadata changed.

## Final filter rail
- All, User and System stay on the leading side when the status filters are swiped. A thin 1dp theme-aware rounded vertical divider separates the groups.
- Frozen, Active, Locked, Network blocked, Not locked, Network allowed and Internet permission are an independent horizontal lazy list. The first chip starts after the divider; as chips scroll toward it, their leading 12dp fades progressively into the actual underlying surface. The other edge and the three leading app-kind filters are not masked.
- A lane-local cached alpha mask reveals the real Light/Dark/Dynamic/Glass backdrop without painting a black rectangle or layering full-screen effects; it reads scroll state in drawing instead of recomposing or remeasuring the Apps screen for every scroll frame. No artificial delay or animation timer was added.
- Layout uses the actual measured pane width and measures the three children once. The leading group uses natural width with a 64% upper bound after the divider; the right group takes the remaining width. On very narrow windows or larger font settings the leading three chips can scroll independently if they otherwise cannot fit; the two scrollers never share state. Relative placement and fade direction support RTL. Native chip pressed states and semantics are unchanged. Search and batch mode use the same rail.
- All ten existing filter predicates, strings and callbacks are unchanged. No filter, selection, firewall, freeze, App Lock, authentication, cache or persistence logic changed.

## Preserved from earlier releases
- Home / Apps / Settings; floating 88% / 66dp / 33dp navigation pill; unified native app list; batch select all and grouped feature actions; App Lock PIN shape morph, Spring + Ripple and fingerprint footer; rounded menus/chips/cards from v78; success-freeze popup removal; dynamic wallpaper colors and themes.
- Existing Shizuku, Accessibility and VPN fallback, whitelists, backup/restore and services. Signed update uses the same package, key and certificate. Key is kept separately, never in the source archive.
- Earlier Perfetto traces and reports remain preserved in the archive. No new physical trace or 120Hz benchmark was captured for this release; prior numbers must not be represented as v79 results.

## Verification
- Static comparison against exact v78 source: all ten callback expressions unchanged; 586 of 588 previous files byte identical. Same three route destinations, secure entry, App Lock credential authorization, singleton Shizuku provider, backup exclusions and live Firewall edits checked.
- New host-only 864 split-rail geometry/density/font-content/RTL scenarios passed, including narrow/wide windows and both logical fade directions. Native hit testing, actual draw output, TalkBack and swipe behavior on Moto G73 remain unverified.
- Prior host regressions re-run: backend readiness/failover, relock/PIN, 128 keypad geometry, 4 biometric eligibility, 514 masked window, boot 10, firewall paths 42 and batch 22, quick freeze 5 and managed hold 20, Home grid 13 and projection 16, route readiness 10, 6 directed pairs + 100 interrupted sequences, motion 13, drag 26, swipe 25, latest-tab 9, projection cache 13, catalog 13, icon pack 9, backup 25, unified filter/projection/epoch 284, 7 grouped actions/256 selection/512 stale-menu cases, 17 analytic spring checks. No device-side authentication or firewall enforcement claims.
- User's physical-device validation is not available in this build environment. On install: swipe just the right filters left and right; check divider fade and stationary leading filters; select a filter, search, select all in batch, switch tabs, and use normal feature controls. Light/dark and large-font tests are recommended if doing further device validation. This is a final handoff, not a promise of another build.

## Signed release

- Gradle :app:assembleRelease BUILD SUCCESSFUL in 23m 38s (200 tasks executed). Kotlin/Java compile, optimized R8/resource shrink, fatal release lint, packaging and signing passed.
- Label Byfrost Stable 79 Final; versionCode 79; versionName 1.11.0-frost.28-hold.2-touch.1-backup.1-perf.1-motion.1-cache.1-ready.1-render.1-trace.1-unified.1-locklayout.1-pinmotion.1-press.1-batchheader.1-filterrail.1-final.
- APK 7,181,970 bytes (6.85 MiB, +24 bytes vs v78). SHA-256 206d0a345682773c5a088c8b7a6de6c992cfd3d167414c8b38b4e40d707e74ea.
- Package com.aistra.hail.freezehold.stable72, minSDK 26, targetSDK 36, arm64-v8a / armeabi-v7a / x86 / x86_64. APK signature scheme v2 verified against the same certificate SHA-256 988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7; 16 KiB alignment verified. Baseline profile 11,217 bytes, profile metadata 1,274 bytes; production profileable shell disabled. R8 mapping confirms new split rail code in release.
- Install over Stable 78 without uninstalling. The exact source archive includes all earlier reports and source changes and does not contain signing properties or private key data. Keep this as the requested final build.
