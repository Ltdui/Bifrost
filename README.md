<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="120" alt="Byfrost app icon">

# Byfrost

**Freeze apps. Control network access. Protect your apps.**

A lightweight, open-source Android app manager with a native Material 3 Expressive interface.

[![Release](https://img.shields.io/github/v/release/Ltdui/Bifrost?label=release)](https://github.com/Ltdui/Bifrost/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Ltdui/Bifrost/total?label=downloads)](https://github.com/Ltdui/Bifrost/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
[![Verification](https://github.com/Ltdui/Bifrost/actions/workflows/android.yml/badge.svg)](https://github.com/Ltdui/Bifrost/actions/workflows/android.yml)

[**Download Byfrost.apk**](https://github.com/Ltdui/Bifrost/releases/latest/download/Byfrost.apk) · [Release notes](https://github.com/Ltdui/Bifrost/releases/latest) · [Report a bug](https://github.com/Ltdui/Bifrost/issues/new/choose)

</div>

## Features

| Feature | What it does |
| --- | --- |
| **Freeze** | Freeze and unfreeze installed apps using a supported working mode; batch actions, whitelist and one-shot Freeze all Quick Settings tile. |
| **Firewall** | Block or allow network access, with Wi-Fi and mobile rules; Shizuku where supported and an on-device VPN fallback. |
| **App Lock** | Protect selected apps with PIN, pattern or password and optional biometrics; PIN/credential-gated management. |
| **Home** | View feature status and jump straight to the relevant section. |
| **Settings** | Manage working modes, themes, icon packs and backup/restore. Credential secrets are excluded from backups. |

Five separate destinations keep the UI simple. The app follows system light/dark and dynamic colors, with rounded controls, spring press feedback and bounded ripples. Installed-app metadata and icons are cached; screen-off monitoring is reduced without weakening normal interactive security checks.

## Download & install

1. Open the [latest release](https://github.com/Ltdui/Bifrost/releases/latest) and download **Byfrost.apk**.
2. Allow installation from your browser or file manager if Android requests it.
3. Complete the in-app setup for the features you want to use.

If upgrading an existing release, install over it **without uninstalling** to preserve data. The package name and signing certificate must match. An independently signed APK is not update-compatible.

### Requirements

| | |
| --- | --- |
| Minimum Android | Android 8.0 (API 26) |
| Release build | 86 |
| Package ID | `com.aistra.hail.freezehold.stable72` |
| Target SDK | 36 |
| Architectures | ARM64, ARMv7, x86, x86-64 |
| APK size | ~6.90 MiB |

Shizuku is recommended for supported non-root operations; actual capabilities depend on the backend, Android version, user profile and permissions. App Lock can use supported Accessibility/Usage Stats fallbacks. VPN fallback requires Android's VPN consent and may conflict with another active VPN. Protected system components are deliberately excluded from lock rules. This is not an early-boot firewall kill switch.

## What's new

- Reduced background monitoring while the screen is off and avoided redundant healthy firewall reconciliations and repeated notifications.
- Corrected a predictive Back animation seek-range crash and the internal Freeze all tile's unintended authentication prompt.
- Separate Freeze, Firewall and App Lock sections with state-aware action icons, improved PIN feedback and security hardening.
- Release build, signing, alignment and host checks passed. Physical-device battery, frame-timing and crash regression tests are still needed.

See [CHANGELOG.md](CHANGELOG.md) and [the v86 verification report](BYFROST-86-POWER-CRASH.md).

## Development

JDK 21 · Android SDK 37.2 · Gradle 9.5.1 (wrapper).

```sh
chmod +x gradlew
./gradlew verifyPolicy :lockintro:testDebugUnitTest
```

For local release verification without a private release key:

```sh
./gradlew :app:lintRelease :app:assembleRelease -PfrostHoldPreview=true -PallowUnsignedRelease=true
```

To produce an independently signed release, configure your own private `signing.properties` using [the sample](signing.properties.sample). Never commit keys or credentials. The public signed download uses the established release certificate.

| Module | Responsibility |
| --- | --- |
| [app](app/) | Dashboard, installed-app management, firewall, navigation and settings |
| [applock](applock/) | Authentication, lock screen and supported monitoring backends |
| [lockintro](lockintro/) | Shared UI and touch motion |
| [lockpattern](lockpattern/) | Pattern input |
| [lockhidden](lockhidden/) | Compile-only platform stubs |
| [verification](verification/) | Host policy checks and optional device benchmarks |

More: [Build and verification](BUILD-AND-VERIFICATION.md) · [Documentation index](docs/README.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md).

## Credits & license

Byfrost is an independent fork derived from [Hail](https://github.com/aistra0528/Hail) and incorporates App Lock components from [AppLock](https://github.com/aload0/AppLock), with firewall behavior informed by de1984 references. It is not an official upstream release.

See [GPL license](LICENSE), [AppLock MIT notice](APPLOCK-MIT-LICENSE.txt), [upstream Hail README](UPSTREAM-HAIL-README.md) and the component-specific notices. The original upstream documentation, artwork and historical build reports are kept for attribution and reproducibility. Upstream screenshots do not represent the current Byfrost interface.
