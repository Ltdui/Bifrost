# Byfrost 68 — Touch + portable settings backup

Based on the version 65-derived Touch 67 source, not version 66 hardening. Touch spring and round ripple are retained. Version code 68; package and original signing configuration are unchanged. Build in the environment that has the original v65 signing key:

    ./gradlew :app:assembleRelease -PfrostHoldPreview=true

Settings → Backup & restore:
- Create backup uses Android's document picker and saves a .byfrostbackup file.
- Restore opens a user-selected file, validates the whole bounded versioned format and SHA-256 corruption check, previews counts, asks for confirmation, and uses the existing App Lock credential dialog if configured. A clean installation must first set up its own credential if the file includes App Lock configuration/rules.
- Includes all Hail default settings, managed app list, tags/pins/whitelist, firewall network masks/enabled/fallback, and portable App Lock options, locked apps, exclusions, anti-uninstall app selections. A different privileged working mode or unavailable App Lock backend is retained for explicit selection in Settings. Missing/ineligible protected apps are skipped, with a count.
- Never exports or imports the PIN/password/pattern (including hashes), current credential type, temporary unlock state, device-admin activation, permission grants, actual frozen state or privileged firewall bookkeeping. Those system capabilities need manual reauthorization; actual app data and pinned launcher shortcuts are not included. No account or network upload by the app itself.
- The backup is not encrypted and contains the owner's app list, so keep it private. SHA-256 protects against accidental corruption, not deliberate modification; the restore credential and confirmation gates still apply.
- Writes are scoped to the declared preference keys, not arbitrary files or entire private stores. Managed files use AtomicFile. If a store fails, restoration of the previous snapshot is attempted; there is no claim of cross-store atomicity on process death. Existing lock sessions are cleared after successful restore, and services/shortcuts are reconciled without replaying freeze operations.

Verification: 25 JVM checks for round trip (including Bengali tags), malformed/oversized/truncated/tampered files, unknown/credential keys, invalid types and credential setup/verification gates. Kotlin adapter compilation checked using SDK 37.2 and project-signature harness; resource XML compiled separately. Tests do not establish physical-device SAF, authentication UI, service lifecycle or actual APK behavior. Full Gradle build/signer unavailable in Dot environment; use the original signer to retain the current installation. Do not install over v66 without assessing its credential storage changes.
