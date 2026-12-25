# Byfrost Stable 75 — modified files

Compared byte-for-byte with Stable 74: 15 modified, 7 added, zero deleted source files. 572 total source archive files. Security and settings persistence are preserved.

## Modified
- **app/build.gradle.kts** — versionCode 75 and Stable 75 label; keep package/signing.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/AppsAdapter.kt** — Feature-scoped busy state and existing partial updates; unchanged row cache/recycling.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/AppsFragment.kt** — Seed existing list projection before first measure; route per-feature progress.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/FrostFreezeHeader.kt** — Move three legend icons beside Apps heading, compact bounded status text.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedControlView.kt** — Draw-only operation indicator, static batch ring, respect motion settings.
- **app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedRowPolicy.kt** — Feature identity for progress.
- **app/src/main/kotlin/com/aistra/hail/ui/home/FrostDashboard.kt** — Remove repeated intrinsic tile measure; cached number formatting; lifecycle-aware active mode.
- **app/src/main/kotlin/com/aistra/hail/ui/home/HomeGridPolicy.kt** — Pure repeat-projection decision logic.
- **app/src/main/kotlin/com/aistra/hail/ui/home/PagerFragment.kt** — Warm Home seed, stable request coalescing, snapshot-safe query cache, live service recheck, initial grid sizing.
- **app/src/main/res/layout/item_apps.xml** — One-line middle-ellipsized package names; original card and controls.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt** — Adaptive reference-inspired PIN layout and masked dot capsule; original session/auth callbacks.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt** — Optional keypad pill geometry/typography only; original unlock Activity, submit logic, palettes.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/ProtectedAppIdentity.kt** — Rounded actual app identity card; async icon and stable placeholder.
- **applock/src/main/res/values/fullscreen_fork.xml** — Fingerprint and masked state accessible labels.
- **verification/DEVICE-PERFORMANCE.md** — Updated v74-to-v75 device-only protocol.

## Added
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PinPromptLayoutPolicy.kt** — Pure adaptive geometry policy.
- **verification/PinPromptLayoutCases.kt** — 128 host geometry cases, minimum 48dp.
- **verification/HomeProjectionCases.kt** — 16 request coalescing/stale-job cases.
- **verification/check_v75_layout.py** — Static layout and original security/cache/palette comparison.
- **verification/perfetto_focused.sql** — Reproducible navigation-window matched-deadline and traversal detail.
- **BYFROST-75-TRACE-AND-LAYOUT.md** — Measured trace and release report.
- **V75-MODIFIED-FILES.md** — This manifest.
