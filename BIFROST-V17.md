# Bifrost v17

- Freeze has the same header hierarchy as Firewall and App Lock: Search, Select, and app/status filters. It retains the overflow menus, batch actions, sorting and managed Home-app settings. System apps still trigger the existing warning when first shown.
- Swipe navigation no longer walks the view hierarchy on finger-down. It checks competing horizontal controls only after recognizing an eligible horizontal swipe. Swipe transitions place the incoming page before its first rendered frame; tap navigation and the user's disabled-animation preference retain their existing behavior.
- Android Quick Settings adds **Bifrost Freeze**, **Bifrost Firewall** and **Bifrost App Lock**. These tiles open the relevant page and stay neutral; they are not on/off switches. The original Freeze action tile is unchanged.
- Add the **Bifrost quick access** widget via the launcher widget picker to jump to any of the three sections. No automatic rules, authentication bypasses, per-app lock shortcuts, or background polling were added.

## Build

Use JDK 21 and Android SDK 37. The project uses Git metadata to name its builds. If building from the ZIP, initialize a local repo as shown (skip the Git commands if already in a tracked checkout):
```sh
git init
git -c user.name="Build" -c user.email="build@example.invalid" commit --allow-empty -m "[release] Bifrost 17"
./gradlew -PfrostFirewallPreview=true :app:assembleRelease
```

For in-place installation, Android requires the same signer as your current Bifrost APK. The distributed update is signed with the existing preview certificate; a locally built APK need not have that signer. No private signing keys are included.

The upstream Hail and AppLock license files and attribution are included. Refer to BUILD-AND-VERIFICATION.md for checks and limits.
