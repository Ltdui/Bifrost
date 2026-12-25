# Contributing

Thanks for helping improve Byfrost.

1. Fork the repository and create a focused branch.
2. Follow existing Kotlin/Android conventions. Preserve package compatibility, authentication, firewall enforcement, theme tokens and accessibility.
3. Run the checks in [Build and verification](BUILD-AND-VERIFICATION.md). For performance work, provide comparable device traces rather than only changing animation durations.
4. Open a pull request explaining the problem, change, tests and any device behavior still unverified.

For UI changes, include before/after screenshots in both themes where possible. For service changes, test Shizuku and supported fallbacks, lifecycle recovery and failed operations. Never commit private signing material, PINs, device logs or generated build caches.

See [Security policy](SECURITY.md) for sensitive reports.
