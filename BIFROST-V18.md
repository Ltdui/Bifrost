# Bifrost v18

- **Home → Managed apps:** a normal tap now opens the app instead of the Bifrost details screen. If the app is frozen, Bifrost thaws it first through the existing working mode. If this operation is denied, it stops and shows a message. The existing App Lock authentication still applies to protected apps. Long-press still offers management actions and Suite app controls. The Freeze tab's batch selection and details entry are unchanged.
- **Firewall and App Lock:** center-screen horizontal swipe now uses the same adjacent-tab navigation as Home and Freeze. App Lock supports it in both setup and the app list. Gesture edges, keyboard, TalkBack, child scrolling, and authentication dialogs retain priority. Bottom-pill taps are unchanged.
- Bifrost v17 user data, Quick Settings tiles, app widget, and existing lock/firewall modes are retained.

## Build from source

Use JDK 21 and Android SDK 37. Initialize a local Git checkout if starting from the ZIP, because the project uses Git metadata:

```sh
git init
git -c user.name="Build" -c user.email="build@example.invalid" commit --allow-empty -m "[release] Bifrost 18"
./gradlew -PfrostFirewallPreview=true :app:assembleRelease
```

This uses the preview app ID. In-place updates also require the existing signing certificate. No private signing keys are included. See BUILD-AND-VERIFICATION.md for the verified metadata and limits.
