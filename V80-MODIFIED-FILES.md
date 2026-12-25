# Byfrost: settings scroll and adaptive launcher icon update

Base: Byfrost 79 Final; update versionCode 80. The visible label and output APK name are simply Byfrost. The package ID and signing identity are retained.

## Modified source/resources (10)
- `app/build.gradle.kts` — Byfrost-only label/file, increment versionCode.
- `app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt` — settings owns its header/insets; native wrapper no longer collapses the Settings toolbar; release vertical gestures promptly to their original child.
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostComposeSwipe.kt` — platform-slop vertical/diagonal gesture yield.
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostSwipePolicy.kt` — shared, testable gesture direction policy.
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostHeaderScrollPolicy.kt` — clamp the available signed delta itself, avoiding fractional-pixel overconsumption.
- `app/src/main/kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt` — one Compose nested-scroll chain, original Settings masthead/actions in Compose, stable scroll saver ID and asynchronously cached icon-pack metadata.
- `app/src/main/res/values/frost_motion_ids.xml` — stable Settings ComposeView ID.
- `app/src/main/res/drawable/ic_launcher_background.xml` and `ic_launcher_foreground.xml` — light adaptive icon palette, same graphic paths.
- `verification/check_collapsing_headers.py` — validate new Settings header ownership.

## New resources/tests/reports (6)
- `app/src/main/res/drawable-night/ic_launcher_background.xml` and `ic_launcher_foreground.xml` — exact original dark resources.
- `verification/SettingsScrollCases.kt`
- `verification/check_v80_scroll.py`
- `V80-MODIFIED-FILES.md`
- `BYFROST-80-SCROLL-REPORT.md`

The previous 584 files are unchanged byte for byte, including the previous unified Apps screen, security and firewall services, backup format, and all previously delivered filter-rail code. No new dependency, signing key or package.
