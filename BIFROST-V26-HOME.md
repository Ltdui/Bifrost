# Bifrost v26 — Home redesign

Baseline: Bifrost v24 and the supplied v24-era Home screenshot. The screenshot is a reference, not a source of app counts or a test of v26. This build intentionally excludes v25's Storage & Cleanup features.

Home keeps its app bar, search, selection, overflow and bottom navigation. It adds a compact Home-only Bento dashboard, a separate Shizuku connection result and working method label, and count-bearing All / Frozen / Active filters. Cards use the existing Material/Glass/wallpaper-derived theme roles, stacking for narrow widths or large fonts. The two large Home dashboard buttons were removed at the user’s request. The floating snowflake remains in its original location with the same one-tap non-whitelisted Freeze action and original scroll clearance and visibility rules. Existing app-management commands, including the overflow actions, are unchanged.
The existing RecyclerView keeps app icon pack support, grayscale preference, tap/long-press, selections and tags. Rows now use stable package keys, immutable render snapshots and per-row cancellable icon loads. Normal phone widths use four columns by default; narrow windows and larger text use fewer. Frozen apps have readable text and snowflake badges. Active rows have a check badge. App state is also exposed to accessibility services.
Chips filter only the existing managed group; search still spans its original scope. Current-group tag/bulk/export operations still cover the complete pre-chip group. Select all in selection mode selects what is visible. Live counts read Hail, Firewall and App Lock state and never use screenshot values.

## Changed source files

- `app/build.gradle.kts`: version 1.11.0-frost.26 / 61. No package, SDK, dependency or signing configuration change.
- `app/src/main/kotlin/com/aistra/hail/ui/home/FrostDashboard.kt`: Home dashboard, captions and chips.
- `app/src/main/kotlin/com/aistra/hail/ui/home/HomeGridPolicy.kt`: adaptive columns, count and filter policy.
- `app/src/main/kotlin/com/aistra/hail/ui/home/PagerFragment.kt`: existing Home screen wiring, working mode/status display, reactive counts and filter state.
- `app/src/main/kotlin/com/aistra/hail/ui/home/PagerAdapter.kt`: app row rendering, accessibility, RecyclerView stable IDs and icon loading.
- `app/src/main/res/layout/item_home.xml`, `app/src/main/res/drawable/ic_home_active.xml`, `app/src/main/res/values/bifrost_home.xml`: layouts, icon and strings.
- `app/src/main/res/values/themes.xml`: Home-only toolbar title size.
- `verification/HomeGridPolicyTest.kt`, `verification/check_home_contrast.py`: focused checks.

## Build instructions

Use JDK 21, Android SDK 37 and the checked-in Gradle wrapper. The source ZIP excludes Git metadata, local paths and signing credentials. Create a local Git commit before building: the existing Gradle scripts read its commit ID and subject. Use `./gradlew -PfrostFirewallPreview=true :app:assembleRelease` for the Bifrost app ID, `com.aistra.hail.suitepreview`. A locally signed build can replace the supplied APK only when both APKs use the same signing certificate.

Contrast checks compare the declared opaque static role pairs, not pixel measurements or certification with every wallpaper. [Android accessibility guidance](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility).
