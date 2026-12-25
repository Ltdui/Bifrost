# Byfrost 68 Backup Preview
This is the source matching the separately signed Byfrost-68-Backup-Preview.apk. The Preview is based on v65 + Touch 67 + Backup 68, not the v66 hardening branch.

Build with JDK 21, official Gradle 9.5.1, Android SDK 37.2 and build-tools 36/37. Gradle resolved the original pinned dependencies (AGP 9.2.1, Kotlin 2.4.0). The only project configuration changes from Backup 68 are using the installed 37.2 compile SDK, ordering official plugin repositories, Preview package com.aistra.hail.freezehold.backup68 and launcher name Byfrost Preview.

    ./gradlew :app:assembleRelease -PfrostHoldPreview=true

The APK uses a separate RSA release signing certificate, not the original v65/v66 signer. No key or signing passwords are included. The original app can remain installed, but its private settings do not migrate automatically. Test only the Preview's own backup/export and restore. Do not enable both copies' Firewall or App Lock services at once; local VPN is exclusive per profile. Android device permissions must be granted manually.

Release build SUCCESS (200 tasks), including lintVital, R8 and packaging. APK SHA-256:
5c39714b0f654248e2bdd75f3f299eaafe8903f03699e55cfebf7483b730f23b
Signing cert SHA-256:
4fbfaf88f7a7b115c724c17e3ac0c0b090792f38e05b361994c3d1fb64bfe6b9
APK v2 signature and zipalign verified; universal arm64, armeabi-v7a, x86 and x86_64. No emulator/physical device UI or actual SAF picker test, and no original-app upgrade compatibility claimed.
