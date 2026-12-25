# Bifrost v24 verification

- Bifrost-v24.apk: 7084192 bytes; SHA-256: c93644ac5289b2a92ed27cd3a0fbb70aa507497ee5828b5578791430581d9e71.
- Package com.aistra.hail.suitepreview; version 1.11.0-frost.24 / 59; minimum Android API 26 and target 36. Verified archive integrity, signature continuity, and compiled Home title and Firewall resources.
- Offline Gradle release build, release-vital lint, R8, and resource shrinking passed.
- Source wiring checked all five primary pages and the fixed status strip, including pinning when search or selection is active. 25 scroll-policy checks tested upward/downward motion, partial deltas and clamps. 34 backdrop/fade samples and 33 swipe-policy cases passed. The 14 UI structure checks, App Lock, Firewall and suite checks also passed.
- The Android 11 emulator did not finish booting in time. Header motion on a device was not verified.

Device check: starting near the top of each main section, scroll up slowly. The header should travel with the scroll toward the status bar and disappear, revealing more list content. Scroll down to bring the header back. Repeat with Search and Select open, and with both Glass and Material appearances.
