# Byfrost Android build and verification (current)
Current source: versionCode 86 (battery monitoring, Back crash and Quick Settings fixes). Older v24 record is retained in BUILD-AND-VERIFICATION-v24-ARCHIVE.md.

Use JDK 21, Android SDK 37.2, Gradle wrapper 9.5.1. The old performance reports describe their respective historical builds, not new benchmarks. See [v86 report](BYFROST-86-POWER-CRASH.md) for current build and host checks, and [v81 security report](BYFROST-81-SECURITY-REPORT.md) for the earlier security review. Physical-device validation is still outstanding.

## Signed release
Configure your own private signing.properties based on the sample. Never commit it or a private key.
```sh
./gradlew verifyPolicy :lockintro:testDebugUnitTest :app:assembleRelease -PfrostHoldPreview=true
```
The preview flag selects the established com.aistra.hail.freezehold.stable72 package ID. A certificate mismatch prevents in-place updates; do not uninstall a user's existing app to bypass this.

Release packaging refuses absent signing properties unless explicitly opted into unsigned CI output. CI does not publish signed APKs and never uses debug signing as a release fallback.

## CI / device checks
```sh
./gradlew verifyPolicy :lockintro:testDebugUnitTest :applock:assembleDebugAndroidTest :app:lintRelease :app:assembleRelease -PfrostHoldPreview=true -PallowUnsignedRelease=true
```
GitHub Actions checks main and pull requests. The Android instrumentation suite is compiled in CI; on an authorized Android device run `./gradlew :applock:connectedDebugAndroidTest`. Do not interpret host-side checks as actual Android/Keystore/hardware tests.
