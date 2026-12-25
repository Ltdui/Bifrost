# Bifrost v27 — Primary-tab slide

Based on the exact Bifrost v26 release source; no feature, gate, application ID,
dependency, or minimum Android version changes.

- Home, Freeze, Firewall, App Lock and Settings keep their existing navigation,
  saved state and UI. On a horizontal drag, the outgoing page follows the
  finger; a short/cancelled drag returns it to its starting position. The next
  live page is opened only after the swipe commits, then moves in edge-to-edge
  beside the outgoing page. A tap slides directly to the tapped destination.
  Before release, the revealed area is the app backdrop, not a live preview.
- The navigation pill stays in place and uses its existing selection animation.
  The app toolbar travels with the page and the system status strip stays put.
- Start-of-screen system gestures, child controls, vertical scrolling, the
  keyboard and TalkBack retain existing precedence. Android's global animation
  settings are honored when motion is turned off.
- No continuous bitmap capture, no overlay window permission, and no saved or
  transmitted images. One bounded, in-memory frame (up to 2.1 megapixels) is
  used for the outgoing page. If a frame cannot be recorded, navigation works
  with the previous short entry animation. No live page is repeatedly created
  while dragging.

## Changed code
- `app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt`
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostPageSlide.kt`
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostComposeSwipe.kt`
- `app/src/main/kotlin/com/aistra/hail/ui/main/FrostSwipePolicy.kt`
- `app/build.gradle.kts` (version 1.11.0-frost.27 / 62)
- `verification/FrostSwipeCases.kt`, `verification/check_swipe_transition.py`

## Build
Use JDK 21, Android SDK 37, the project's Gradle version, and the existing
Bifrost signing configuration:
`./gradlew :app:assembleRelease -PfrostFirewallPreview=true`.
No signing data is included in this source archive.

## Source checks
33 swipe-policy cases (including all five tabs in LTR and RTL), five drag-offset
cases, 25 header cases, 34 backdrop cases and the static swipe/header integration
checks passed. These aren't on-device gesture or frame-timing measurements.
