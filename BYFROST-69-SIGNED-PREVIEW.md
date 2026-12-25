# Byfrost 69 Performance — separately signed test variant

The owner explicitly authorized a new separate signed APK after the unsigned v69 package was rejected on Android. This is the v69 performance source with only the preview application ID and visible label changed.

- Application ID: com.aistra.hail.freezehold.performance69
- Version code: 69
- Display label: Byfrost Performance
- Build command: ./gradlew :app:assembleRelease -PfrostHoldPreview=true
- A dedicated new signing certificate is used. This APK is not an in-place update of v65 or v68, and does not migrate private settings automatically.
- Keep the old app installed. If desired, use the built-in Backup/Restore to transfer supported preferences and lists from v68; set a new PIN if required, reauthorize Shizuku/VPN/Accessibility, and keep backup private. Do not run both apps' firewall or App Lock services simultaneously. Device testing is still required.
- The previous report documents the unsigned v69 source and package. All performance implementation and host regression evidence still apply to the unchanged code. No phone-based benchmark or 120FPS claim is made.
- Private signing material is not included. Future upgrades must use the same package and signing certificate; if the key is unavailable, do not replace or uninstall a working app to bypass a mismatch.

## Signed artifact verification
- BUILD SUCCESSFUL (17m 26s, 200 tasks executed), including R8, resource shrinking and release lint.
- APK signature scheme v2 verifies. RSA 3072-bit, one signer; certificate SHA-256: 805e825ce80c51b443c537894fddf995097dd8731a4869c5967080ccce15ceef.
- ZIP alignment 16 KiB passed. Package, version, application label, min SDK 26, target SDK 36 and four ABIs confirmed with aapt.
- The application provider authorities are unique to the new package (Shizuku, file provider, AndroidX startup); the Dhizuku server provider is a query, not an application provider.
- Artifact: 7,154,060 bytes (~6.82 MiB); SHA-256 f95a389baf540233ffc2928c359c296391f679e83cb59352121d4991612d655a.
