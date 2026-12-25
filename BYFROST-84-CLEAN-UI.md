# Byfrost v84 – Clean UI and expressive lock badge

Based on the delivered v83 source.

## Implemented changes
- Firewall and App Lock lists: remove duplicate Settings links and routine healthy backend labels. The normal Shizuku/VPN state does not occupy a row. Not-ready, paused, failed or applying statuses still appear when relevant; actual Settings features remain available.
- Firewall Settings: hide healthy routine backend text, retain meaningful warnings/write errors. Show Set up Local VPN only when fallback is enabled, consent is needed or the platform consent state is uncertain. On normal Android, the own-package VPN app-op read is performed on IO when Settings resumes, after consent results or policy/backend updates. It is strictly presentation-only; it never grants or changes a VPN permission. Explicit user setup is still the only UI path calling VpnService.prepare. The service's actual authorization, enforcement and other-VPN safeguards are byte-identical. If the platform does not support the read, the setup affordance remains recoverable. Permission revocation or explicit NEED_CONSENT status can bring it back.
- Navigation pill: unselected icon centers mathematically within its existing fixed tab bounds; selected icon and label keep their existing measured label slot. Translate only the icon, interruptibly using the existing navigation spring, including reduced-motion handling. Five destinations remain.
- PIN lock screen: replace the top circular lock badge with one of 14 Material 3 Expressive shapes keyed deterministically to the protected package name. The shape is stable across typing, layout and theme changes; different packages select from the palette, so two apps can share a shape. Management PIN prompts retain circular decoration. Colors, badge dimensions, PIN dots, keypad, fingerprint and PIN verification callbacks are unchanged.
- Eight previous source files modified, 614 remain byte-identical. Actual App Lock authentication/credential backend, firewall logic, Shizuku, Accessibility, backup, navigation routes and persisted data stay intact.

## Verification
- Pinned Gradle 9.5.1, JDK 21. verifyPolicy, :lockintro:testDebugUnitTest, :app:assembleRelease -PfrostHoldPreview=true.
- 15,050 new status/consent/nav geometry cases plus 3,076 stable decorative-shape cases; all 14 shapes exercised. Existing 14 source checks, 76 isolated section checks, batch, security, backup, scroll, firewall and motion suites passed. Three JUnit tests passed (up-to-date in the successful incremental rebuild).
- An initial test-run script changed while an incremental user request arrived; reran with frozen inputs. Resolved the Compose toShape invocation by converting the remembered polygon from composable context. Final build **SUCCESSFUL** in 7m05s, 216 tasks (84 executed, 132 up-to-date). R8/resource shrinking/fatal release lint completed.
- APK: 7,233,145 bytes (~6.90 MiB). APK v2 signature verified, RSA 3072, same certificate SHA-256 988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7. Package com.aistra.hail.freezehold.stable72, app label Byfrost, versionCode 84, minSdk 26, targetSdk 36; arm64-v8a, armeabi-v7a, x86, x86_64; 16 KiB page alignment passed. Baseline profile 11,194 bytes, metadata 1,265 bytes.
- APK SHA-256 aa65f926f9adf23eec178e2e90991b957bdb6aecf6672d3f7336c9828b04d87f

## Limits
No connected Android device or emulator; actual visual alignment, shape clipping, existing consent recognition on the user's Motorola Android 14, consent revocation, network enforcement and frame timing remain device tests. The read-only app-op uses an AOSP operation name, not a public SDK permission constant, and is only used as a UI hint. This does not certify protection or guarantee 120 FPS. Update v83 in place, without uninstalling.

Relevant official references:
- https://developer.android.com/reference/android/net/VpnService#prepare(android.content.Context)
- https://developer.android.com/reference/android/app/AppOpsManager
- https://android.googlesource.com/platform/frameworks/base/+/2035ac8/core/java/android/app/AppOpsManager.java
- https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android15-release/services/core/java/com/android/server/connectivity/Vpn.java
- https://developer.android.com/reference/kotlin/androidx/compose/material3/MaterialShapes

GitHub publication has not been performed.
