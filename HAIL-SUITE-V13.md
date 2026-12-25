# Hail Frost Suite v13
The five tabs and v12 shared per-app page remain. This preview updates v12 in-place when Android recognizes the same signing certificate.

- **Settings** is the single starting point for Freeze working mode and automation, the Firewall master switch and VPN fallback, and App Lock settings. App Lock settings require the configured credential. Existing protected settings and permissions remain available.
- **App Lock** now opens its own app list inside the tab after inline authentication. The one-time setup can still open separately. List and multi-select use the existing App Lock preferences, and leaving the tab expires the current authorization. Removing a rule is not a device unlock.
- **Firewall** has a select button. Choose apps or **Select visible**, then change network rules. The dialog explicitly distinguishes **Block** from **Allow** and lets you pick Wi-Fi, mobile data and roaming. Unchecked network categories and other apps' rules are unchanged. Protected/shared-UID apps remain unavailable. If the firewall is off, setting new rules does not turn it on.
- **Freeze** retains its existing multi-select for batch actions. The single-app page remains available from app names outside selection mode.
- The VPN and App Lock backends still depend on their existing Android permissions. The combined app still supports Android 8 and newer.
