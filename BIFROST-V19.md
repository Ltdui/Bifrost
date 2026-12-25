# Bifrost v19 — optional Frosted Glass

Choose **Settings → Appearance → Visual style → Frosted Glass**. **Material** remains the default and can be restored from the same setting. This setting changes appearance, not any Freeze, Firewall, App Lock, or permission behavior.

- A blue-violet backdrop spans the app, including behind the two system bars. Existing System/Light/Dark theme choices still apply. Glass has its own light and dark color sets; the Dynamic Color preference is preserved and resumes when Material is chosen.
- Frosted cards and edge highlights use simple gradients and translucent tints. The navigation capsule moves a single selected marker, its shell gradient is cached when resized, and the Home badge paths are cached by the renderer. Existing Android animation scaling is respected by the navigation; there is no live blur, animated wallpaper, or per-row image processing.
- PIN prompts remain opaque with a matching gradient, so the target app is not visible behind the prompt. Authentication logic and the existing secure window flags are unchanged.
- Existing widgets, shortcuts, and Android-controlled screens remain functional and do not require changes.

## Build from ZIP

Use JDK 21 and Android SDK 37. The build reads Git metadata:
```sh
git init
git -c user.name="Build" -c user.email="build@example.invalid" commit --allow-empty -m "[release] Bifrost 19"
./gradlew -PfrostFirewallPreview=true :app:assembleRelease
```

An Android in-place update requires the same package ID and signer. No signing keys are included. See BUILD-AND-VERIFICATION.md for test details.
