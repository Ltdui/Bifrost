# Byfrost 65 – Home icon press feedback
Based on the original Byfrost 65 source, not the later hardening build. Only the Managed apps grid touch visuals and recycling cleanup are changed. The existing tap, long press, accessibility, Freeze, Firewall and App Lock logic are unchanged.

- 0.90x icon/frame press and damped spring return; label and click target remain stationary.
- Theme-aware native ripple clipped to the icon circle, rather than rectangular highlight.
- Recycled or detached rows reset to normal scale; system disabled animations are respected.

Version code 67 is set for an update from 65. This is intentionally based on 65; do not use it as a direct replacement for 66 with changed credentials, without verifying migration and backing up/unlocking first. To retain signing compatibility, build on the original version 65 signing environment using the original key:
`./gradlew :app:assembleRelease -PfrostHoldPreview=true`

Validation: the two new Kotlin classes compiled independently against SDK 37.2 with Kotlin 2.3.21; motion tests and existing managed-tap/long-press policy check passed. AAPT2 compiled both edited XML resources. Full project build in this environment was blocked fetching the pinned Gradle distribution (network unavailable); the old key is not included. No physical-device or full UI verification.
