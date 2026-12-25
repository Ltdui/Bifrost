# Byfrost

Byfrost (Bifrost) is an Android app combining app freezing, App Lock and firewall management in a unified interface.

[Download the signed APK from GitHub Releases](https://github.com/Ltdui/Bifrost/releases)

## Features
- Unified Apps list: freeze/unfreeze, PIN-authorized App Lock, firewall block/allow and per-network controls.
- Shizuku integration, Accessibility and VPN fallback where supported.
- Material 3 Expressive UI with system dynamic colors, light/dark themes, floating navigation and spring/ripple touch feedback.
- Search, filters, batch management, and settings backup/restore (credential secrets excluded).
- Settings scroll/fling improvements and light/dark adaptive launcher icons in the versionCode 80 release.

## Release requirements
The provided signed APK has package ID `com.aistra.hail.freezehold.stable72`, versionCode 80, minSdk 26 and targetSdk 36. Existing installs with the same package and certificate can be updated without uninstalling. Installations signed by other keys are not update-compatible. Physical Moto G73 testing is not claimed.

## Build from source

Use JDK 21 and Android SDK 37.2; configure the Android SDK and run:

```sh
chmod +x gradlew
./gradlew :app:assembleRelease -PfrostHoldPreview=true
```

The release build uses R8 and resource shrinking. To sign your own build, copy `signing.properties.sample` to `signing.properties` and configure **your own** key. Neither the original private signing key nor its password is published. A self-signed APK cannot update installations signed with our release key.

See [the scroll fix report](BYFROST-80-SCROLL-REPORT.md) for build results, host tests and device-test limitations, and [the modified file list](V80-MODIFIED-FILES.md) for changes.

## License and upstream
Byfrost is derived from [Hail](https://github.com/aistra0528/Hail) (GPL-3.0) with App Lock components derived from [AppLock](https://github.com/aload0/AppLock). This is an independent fork, not an official upstream release. See [LICENSE](LICENSE), [AppLock license](APPLOCK-MIT-LICENSE.txt), [upstream README](UPSTREAM-HAIL-README.md) and the included component notices. The original build sources and their license notices remain included.
