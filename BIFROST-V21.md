# Bifrost v21: Wallpaper colors

Android 12+ supplies the wallpaper/system Material palette. The shared **Settings → Appearance → Wallpaper colors** preference applies to Material, Frosted Glass, and App Lock. It defaults on if no value has been saved; an existing explicit choice is retained. Android 8–11 use the built-in light/dark palette and do not display the unavailable switch.

- Material uses Android's palette for surfaces and accents.
- Frosted Glass keeps gray backgrounds, panels and the floating navigation shell. Buttons, switches, selection fills, the keypad, and related foregrounds use paired Material roles.
- App Lock uses the same palette in settings, credential confirmations, and the protected-app prompt. The lock backdrop remains opaque; PIN/biometric behavior and service permissions are unchanged.
- The keypad uses a light tint of the accent for number keys and falls back to its neutral fill if the tint would drop text contrast below 4.5:1.
- No wallpaper-image access, new permissions, dependency, background poller or animation was added. Some phones use the accent selected in their system wallpaper settings.

See BUILD-AND-VERIFICATION.md for artifact details and actual verification.
