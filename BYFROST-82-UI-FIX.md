# Byfrost v82 — batch header visibility and Settings heading contrast

Base: the delivered v81 security build source (versionCode 81), not the older v80 GitHub tag. No security/service/firewall/backup/row-control implementation or package/signing identity was changed.

## Fixes requested on the phone
- The normal Apps title row contained a static `UnifiedColumnIcons()` legend that looked like batch controls even with no selected apps. Removed that entire browse-only legend. The real batch actions now render only if `state.mode == FrostAppsMode.Batch && state.selected > 0`. The first selected app makes the three header actions visible; deselecting the last app, leaving Batch, or opening HomeList removes them. They are present during selected search results; the existing filters, batch checkbox, action menus, stale-selection validation, and per-app row controls remain unchanged. No action runs from the header without a selection.
- The new Compose Settings masthead (introduced when fixing its scroll chain) inherited the default black content color because it is not wrapped by a Material Surface. This matches the user's screenshot: Settings text, terminal and help icon were black on the dark canvas, while the rest of Settings was light. Set the title and all three possible action icons (Terminal, Owner Removal, Help) explicitly to the current `MaterialTheme.colorScheme.onBackground` and provide that color for the local button/ripple context. No hardcoded white or black; preserves light/dark, dynamic wallpaper colors and the Glass palette. No Settings scroll behavior or button callback changed.

## Verification
The host batch policy suite adds 210 cases (mode vs counts, entry/select/add/deselect/exit and stale count). The current source check rejects any reintroduced browse legend, confirms batch state/selection wiring and verifies explicit title and icon tint. Static contrast checks for Material day/night and Glass gradient stops yield at least 4.5:1: light Material 16.02:1, dark Material 14.99:1, light Glass ≥12.07:1, dark Glass ≥13.02:1. These are resource contrast calculations, **not rendered-phone measurements**; dynamic wallpaper variants use the active semantic color role.

Compared against the actual v81 ZIP: 607 previous files byte-identical, 7 targeted files changed. Security integration and suite checks passed. The previous v81 reports describe that version's Android test compilation/full lint baseline and security changes; v82 is an incremental UI fix only.

## Device checks (not performed here)
Install as an update without uninstalling. Open normal Apps: no three title-row icons; row controls remain. Enter selection mode with no selected items: no batch icons. Select one/multiple apps: header icons appear, use the appropriate confirmed batch menu, PIN for App Lock; deselect all: icons disappear. Repeat while searching, leaving selection and navigating back. Open Settings in both light/dark and Glass/dynamic modes; title and terminal/help must stay legible. Confirm the same scroll behavior via an actual phone test. No physical Moto G73, emulator, or new FrameTimeline benchmark was available.

## Actual signed build
Gradle 9.5.1 build successful in 15m23s, 216/216 tasks executed. Integrated host suite (including 210 batch visibility cases), 14 source checks, security policy checks, 3 JUnit tests, Kotlin/Java compilation, R8, resource shrinking and release fatal lint passed. After the Settings screenshot, the updated combined source and contrast checks were also run against the exact v81 source archive; all passed. Full lint baseline and Android instrumentation test compilation were verified in v81, not rerun as separate tasks for this small v82 UI change.

- APK label: Byfrost; same package com.aistra.hail.freezehold.stable72; versionCode 82; minSdk 26 / targetSdk 36.
- 7,234,802 bytes (6.90 MiB), SHA-256: `0c43472bd5942ed21d7599468b0b11b330662dd9a8b2315041c04f4c31e080fd`.
- APK Signature Scheme v2 verified RSA 3072-bit previous certificate SHA-256: `988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7`. Zipalign 16 KiB passed. Baseline profile 11,141 bytes, metadata 1,254 bytes.
- Binary manifest confirms v81 private security components remain non-exported. R8 mapping confirms batch action strip and updated SettingsHeading composed with the color value. Physical device rendering/security test unavailable.
