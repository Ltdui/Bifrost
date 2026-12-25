# Byfrost Stable 76 — modified files

Compared byte-for-byte with Stable 75: 7 modified, 3 added (verification/documents), zero deleted. 575 total source ZIP files.

## Modified
- **app/build.gradle.kts** — Stable 76 label and versionCode; signing/package remain same.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt** — Reference-style PIN capsule with original indicator animation, adaptive pinned fingerprint footer, active/off states.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt** — Extract original shape-morph animation as reusable presentation helper. PIN, biometric, keypad press and activity logic unchanged.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PinPromptLayoutPolicy.kt** — Responsive keypad dimensions, fingerprint visibility/enablement policy, masked indicator window.
- **applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/ProtectedAppIdentity.kt** — Use existing higher tonal surface to make identity card clearer.
- **applock/src/main/res/values/fullscreen_fork.xml** — Fingerprint-off label.
- **verification/PinPromptLayoutCases.kt** — Geometry, eligibility and masked-window host checks.

## Added
- **verification/check_v76_pin_motion.py** — Static checks of original animation, security and preserved source.
- **BYFROST-76-PIN-MOTION.md** — Correction, regression and release report.
- **V76-MODIFIED-FILES.md** — This manifest.
