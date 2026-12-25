# Bifrost v28 • Edge-to-edge status fade

Based on Bifrost v27. The clock, battery and system navigation are not hidden.
The selected tab pill, swipe motion and app behavior remain unchanged.

The app's previous opaque cover was elevated and cast a shadow at the status
bar boundary. The replacement has no outline or shadow. Its cached tonal scrim
covers the icon region more strongly and fades to transparent 18 dp below
the top inset, following the app's existing backdrop. No screenshot capture,
live blur, dependency or separate system bar is added by this change.

The top inset is carried by the scrollable headers on Home, Freeze, Firewall,
App Lock and Settings. It is respected at rest and while pinned for editing,
and moves with the header when collapsed so content can travel under the
system icons. Non-primary screens retain their fixed safe inset.

## Code
- `MainActivity.kt`: shared scrim, insets and inset positioning by destination.
- `FrostStatusScrim.kt` and `FrostBackdropTones.kt`: shadowless gradient and stops.
- `FrostEdgeContent.kt`, `FrostCollapsingHeader.kt`, `AppsFragment.kt`: top inset
  travels with the collapsible page headers.
- `AppLockFragment.kt`: updated inset ownership comment.
- `verification/FrostStatusScrimCases.kt`, `verification/check_status_scrim.py`:
  gradient geometry, opacity and integration checks.
- `app/build.gradle.kts`: 1.11.0-frost.28 (63), the same app ID and min SDK.

Build: `./gradlew :app:assembleRelease -PfrostFirewallPreview=true` with
JDK 21, SDK 37 and the existing release signing configuration.
No signing secrets are distributed with the source.

## Automated source checks
34 status-gradient assertions, 38 swipe/drag checks, 25 collapsing-header
checks and 34 backdrop checks passed, along with the static integration checks
for visible system bars, Freeze/Firewall/App Lock headers and navigation.
These checks do not measure visual fidelity on a real device.
