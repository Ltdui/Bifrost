# Hail Frost Suite v12
This release reorganizes v11, retaining the same application ID, signing identity, Android 8.0 minimum and underlying feature engines.

## Where to find features
- **Home:** compact counts of currently frozen managed apps, saved firewall rules, and app selections for PIN protection. The counts describe what they say; a saved rule is not evidence that the Android VPN or Shizuku firewall is active. The modes still show real backend status. Existing tag pages, Freeze All and Unfreeze All remain.
- **Freeze:** full app catalog, search, filters and original batch operations. Tap a row to open its shared App controls page. The existing managed-app list on Home now opens the same page; **Launch** is the first action. The Firewall list opens the same page by tapping the app name, without turning off any of the existing network controls.
- **App controls:** Freeze or Unfreeze, Wi-Fi/mobile/roaming firewall switches, and an App Lock entry for the selected package. The firewall follows the same protected-app and shared-UID restrictions as its main tab. A private Android activity requires the existing PIN/pattern/password before mutating a lock rule. Authorization is not saved and is cleared on backgrounding. The Launch action uses the prior secure-launch flow if App Lock is on and the app is selected. This does not eliminate overlay timing for apps opened outside Hail.
- **Firewall:** existing Shizuku or local VPN modes, permission flow, filters and per-app network policy. Saving a per-app rule does not turn on the master switch or prompt for VPN permission from another page.
- **App Lock:** full v0.16-based feature settings, regular PIN-first unlock and the optional fingerprint icon, plus the existing Android permission handoffs.
- **Settings:** existing configuration and the **About Hail Frost Suite** page. Donations, credits and upstream licensing remain as included in their respective feature screens and source.
- No new service, dependency or data migration. When installed over the matching v11 preview, existing preferences stay in place. A different Hail or App Lock package is unaffected. This is a preview build, not an official upstream Hail update.

See HAIL-SUITE.md for the underlying firewall and Android App Lock limitations and the build commands. Use the version embedded in the actual APK for comparisons.
