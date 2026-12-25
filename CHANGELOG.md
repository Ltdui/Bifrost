# Changelog

All release numbers below refer to Android versionCode. The installed app label remains **Byfrost**.

## v86 — 2026-12-26

### Fixed
- Predictive Back: removed the invalid zero-duration seek range in AndroidX Fragment animations.
- Trusted one-shot Freeze all Quick Settings action no longer routes through the exported API authentication flow.

### Improved
- Stop Shizuku and Usage Stats polling when the screen is noninteractive; restart on wake without lowering interactive cadence.
- Deduplicate equivalent healthy firewall network events and unchanged service notification text.
- Retain required foreground-service notifications and existing security checks.

[Verification and limitations](BYFROST-86-POWER-CRASH.md) · [Modified files](V86-MODIFIED-FILES.md)

## v85
- State-dependent Freeze, App Lock and Firewall action glyphs.
- Firewall master control moved to Firewall; final PIN digit provides animation feedback before auto-submit.
- [Report](BYFROST-85-STATE-ICONS.md)

## v84
- Cleaner normal backend UI, VPN consent prompt only when needed, centered unselected nav icons and stable per-app lock badge shapes.
- [Report](BYFROST-84-CLEAN-UI.md)

## v83
- Restore separate Home, Freeze, Firewall, App Lock and Settings destinations, shared caching and independent screen state.
- [Report](BYFROST-83-SEPARATE-SECTIONS.md)

## v82
- Selection-only batch toolbar and theme-aware Settings headings.
- [Report](BYFROST-82-UI-FIX.md)

## v81
- Credential-gated external API, secure protected-app launches, credential migration and throttling, asynchronous operations, safer workers and log export, release signing and CI hardening.
- [Report](BYFROST-81-SECURITY-REPORT.md)

## v80 and earlier
- See [previous releases](https://github.com/Ltdui/Bifrost/releases) and the [documentation archive](docs/README.md).
