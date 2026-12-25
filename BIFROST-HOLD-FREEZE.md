# Bifrost v28 · Hold-to-freeze preview

Based on the delivered Bifrost v28 source. The Home snowflake's ordinary tap
still freezes active non-whitelisted **managed** apps. On long press, the same
button previews active managed apps across the current tags and both whitelist
states. Only after confirmation does it run one batch. It does not change
whitelist entries, schedule anything, add unmanaged apps, or affect Firewall or
App Lock. Long press is consumed, so it never also triggers the ordinary tap.

This bulk route excludes system/updated-system packages, system UIDs, Bifrost,
known privilege managers, Home launchers, active input methods, VPN apps,
enabled accessibility services, active device admins, and default phone/SMS
apps. If the app cannot determine the protected set, it skips the batch. It
rechecks the target set and backend before writes, performs writes off the UI
thread, and reports how many succeeded or were skipped. When supported by the
current freeze method, Undo restores only packages reported as changed by this
batch. Force Stop is not an undoable Android operation; restart an app by
opening it. Frozen apps may miss notifications while frozen.

## Device check

1. In Home add two nonessential apps to Managed apps; whitelist one. Keep the
   system launcher, keyboard, and privilege manager outside the test.
2. Tap the snowflake. Only the non-whitelisted app should freeze.
3. Restore it, hold the snowflake, and cancel. Both should remain active.
4. Hold again and confirm. The dialog should show two active targets and one
   whitelisted item; both should freeze. In Disable/Suspend, Undo should
   restore those two without touching apps frozen before the batch.
5. Open Search or change tabs. The Home shortcut no longer handles touches.

## Build

Use the existing Gradle wrapper, JDK 21, and Android SDK 37. Run
`./gradlew :app:assembleRelease -PfrostHoldPreview=true` for the isolated test
package `com.aistra.hail.freezehold`. Its settings are separate from existing
Bifrost installs; reselect the working mode, add managed apps, and configure
Shizuku permissions as appropriate. No signing key is included.

Tests: 20 new Kotlin policy assertions plus 5 existing short-tap cases; static
listener, confirmation, cancellation path, backend, and unchanged-engine checks
are in `verification/check_home_quick_freeze.py`. None of these are a freeze test
on the Moto G73.

The Android protection resolver was compiled separately against Android SDK 36
and the Home wiring checks passed. Full APK assembly did not reach application
compilation in this workspace: Gradle could not resolve the
`com.android.library:9.2.1` plugin over its repository connection. The ZIP
contains source, not an installable APK.
