# Hail Frost Suite preview
This edition incorporates the prior App Lock v0.16 source into the Hail Firewall v10 tree. It installs as one Android application, with one launcher entry and independent Freeze, Firewall and App Lock controls.

## Install and configure
- APK application ID: `com.aistra.hail.suitepreview`; version `1.11.0-frost.11` / 46; Android 8.0 / API 26 and above. Hail home, apps, firewall, settings and about remain available. App Lock has a separate destination in the floating bar and larger-window rail.
- Open **App Lock → Set up App Lock**. Create a PIN, pick apps and configure the desired App Lock backend. In Auto mode, Shizuku requires permission and permission to display over other apps; the owner may separately enable the App Lock Accessibility service in system settings for fallback. No service auto-reenables Accessibility after the owner revokes it. VPN fallback affects the firewall only.
- PIN is first by default. Enable fingerprint in App Lock settings and tap the fingerprint icon to invoke it. v0.16's in-memory PIN-attempt/session bugfix and existing relock choices are retained.
- This preview does not import a PIN, app selection, VPN grant or firewall rules from a separate installation. Don't run multiple overlay lockers or firewalls against the same apps at the same time. Android overlays are reactive, not a substitute for device/work-profile authentication; they cannot guarantee that no content will appear before a lock screen. App Lock's protected launcher shortcut is available for PIN-before-launch behavior.
- No firewall/freeze backend files were replaced. Per-transport firewall rules retain their existing strictest-rule behavior when several network paths coexist. The preview has separate App Lock and Firewall permissions/settings and a shared Android Shizuku provider; there is no requirement to install a second locker.
- PIN/pattern preferences, App Lock settings and audit logs are excluded from Android backup and device transfer.

## Build and checks
With JDK 21, Android SDK 37 and the checked-in Gradle version:
```sh
# Hail uses Git to set the build version; initialize a local Git repository if using the ZIP.
git init
git add .
git commit -m '[release] Hail Frost Suite preview'
./gradlew -PfrostFirewallPreview=true :app:assembleRelease
bash verification/run_policy_checks.sh   # Kotlin CLI and Python 3
```
The release build includes the project's R8, shrinking and release-vital lint configuration. Preview signing is build-local. Keep signing material out of the source archive.

## Sources and licenses
- [Hail](https://github.com/aistra0528/Hail) and the Hail Frost changes: see `LICENSE`.
- [AppLock](https://github.com/aload0/AppLock), via App Lock v0.16: copyright Pranav Purwar and contributors; see `APPLOCK-MIT-LICENSE.txt` and the feature module's upstream license assets.
