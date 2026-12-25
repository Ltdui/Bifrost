# Byfrost Stable 76 — App Lock correction

## কী ঠিক করা হয়েছে
Stable 75-এর ফোনের screenshot-এ identity card ও PIN dots-এর capsule যথেষ্ট
আলাদা বোঝা যাচ্ছিল না; keypad খুব নিচে ছিল এবং fingerprint option দেখা যায়নি।
ব্যবহারকারী বলেছেন আগের PIN চাপার effect ফেরত দিতে এবং reference-এর মতো নিচে
fingerprint রাখতে। Stable 76 শুধুমাত্র এই App Lock presentation সংশোধন করে।
Stable 75-এর navigation, Apps screen, performance fixes ও user data অক্ষত।

- Original animated PIN indicator restored: 600 ms FastOutSlowInEasing,
  the existing sequence of expressive shapes for the newest entered digit,
  original scale and collapse-to-circle parameters. The animation body is
  factored from the preexisting PasswordIndicators implementation, and its
  content is verified equivalent (ignoring whitespace and the passed color).
  The new masked capsule calls the same helper for each filled digit; four
  empty placeholders remain, not a fixed four-digit credential. Normal
  indicator is 22dp (old size), compact size 18dp. PIN digits themselves are
  never displayed. Wrong PIN retains error feedback, and the same validation,
  length and session are used. Old keypad 1.2x digit press scale, color
  animation, pressed shape, and haptics are byte-identical.
- Fingerprint option now reserves a real bottom footer outside the
  vertically scrollable header/keypad in portrait, and below the right
  keypad pane in landscape. It is not hidden when biometrics is off; the
  disabled pill reads "Fingerprint off". If the existing App Lock biometric
  setting is enabled, "Use fingerprint" invokes only the original callback
  after rechecking the setting. No automatic biometric invocation or new
  authorization path. App Lock management PIN dialogs still never display
  fingerprint or permit it to change a rule.
- Previous source used showBiometricButton && managementTitle==null to
  decide whether to compose the pill. isBiometricAuthEnabled defaults to
  false. The screenshot does not prove the preference value, and the
  preceding scrollable layout could also put enabled footer offscreen.
  The new pinned footer addresses both visibility cases. To make the button
  usable when off: Settings → App Lock settings → Biometric Authentication
  (requires enrolled supported device biometrics). Existing setting and
  PIN remain unchanged; no biometric enablement behind user's back.
- Existing opaque light/dark/dynamic-color palette retained. Identity card
  and indicator capsule use the existing surfaceContainerHigh tone for
  tonal separation from the body. Slightly wider pill keypad (max 100dp),
  normal 14dp gaps, and reserved bottom space more closely match the
  supplied reference while keeping responsive compact/landscape layout.
  All buttons retain at least 48dp target in tested geometry. Small or
  large-font windows can scroll the content without hiding fingerprint.
- No changes to App Lock enforcement, foreground service, Shizuku/VPN,
  settings settings schema, credentials, backup, app-list cache, or
  the Stable 75 route handoff/navigation motion.

## Verification
- 128 pure layout geometry cases (minimum target and width bounds),
  4 biometric-visibility/eligibility cases and 514 masked-window cases
  (0–256 entered digits, compact and normal).
- Static checks compare original 600 ms animation and original input/submit
  logic / keypad implementation byte-for-byte-equivalent with Stable 75.
  The original lock activity/security paths and 565 of 572 prior source
  files are unchanged; 7 files modified, plus new verification and reports.
- Existing PIN/authentication, relock, auto-backend, freeze, firewall,
  backup, icon-map, Home and navigation projection/motion tests passed.
  Static 3-tab and private authentication/backup integration checks run.
- No connected physical Android device/emulator. Therefore actual matching
  rendered pixels, fingerprint hardware acceptance, screen-reader delivery,
  PIN press animation on real Moto G73, and any Stable 76 frame timings
  remain unmeasured. Stable 74 measured before/after report retained in
  the source, and Stable 75 performance changes retained, but no new
  measured device performance claim.
- Device acceptance: install directly over Stable 75 without uninstalling;
  open an app protected by App Lock, test PIN entry, delete, wrong PIN,
  correct PIN, and check fingerprint pill at the bottom. If off, enable
  Biometric Authentication in the original settings and confirm that tap
  invokes the system fingerprint dialog; cancel must not unlock. Test
  light/dark, system animation setting, rotated/small window. Confirm
  management rule changes require the configured credential and do not
  show fingerprint. Use disposable test apps. Keep portable backup.

## Signed release verification
- BUILD SUCCESSFUL in 14m 6s, 200 tasks executed: Kotlin/Java, release
  fatal lint, R8 and resource shrinking. Existing Gradle and SDK unchanged.
- Package com.aistra.hail.freezehold.stable72, versionCode 76, label
  Byfrost Stable 76, min SDK 26, target SDK 36 and four original ABIs.
- APK Signature Scheme v2 verified, RSA 3072, signer SHA-256
  988e6d5d15e52a9d8020c526d6634e68e3bc9e0a1c2974853bee2526d0199ab7
  matches Stable 75 exactly. 16KB alignment verified.
- APK SHA-256 d86a87cd0ca9fd567798e1d229ce62d4c4005d9540d53185c8d27acf65728d7d.
- Size 7,178,566 bytes (6.846 MiB), 448 bytes above Stable 75.
  Baseline profile (11,067 bytes) and metadata (1,261 bytes) retained,
  production shell profiling disabled. New "Fingerprint off" string
  verified in compiled APK resources. Release is compatible by package,
  signer and version increment; actual installation and UI on the phone
  remain to be tested.
