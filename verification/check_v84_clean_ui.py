"""Static wiring and optional comparison against the delivered v83 archive."""
from pathlib import Path
import zipfile, sys
a = Path('app/src/main/kotlin/com/aistra/hail')
main=(a/'ui/main/MainActivity.kt').read_text()
settings=(a/'ui/settings/SettingsFragment.kt').read_text()
header=(a/'ui/apps/FrostFreezeHeader.kt').read_text()
fragment=(a/'ui/apps/AppsFragment.kt').read_text()
model=(a/'ui/apps/AppsViewModel.kt').read_text()
assert 'onSettings:' not in header and 'onSettings = activity::openSettingsTab' not in fragment
assert 'state.warningLabel?.let' in header and 'takeIf { it.loaded }' in fragment
assert 'loaded = true' in model and 'showFirewallStatus(status.firewallMode' in fragment
# v85 intentionally relocates the exact consent affordance from Settings to Firewall.
assert 'showFirewallStatus(status.firewallMode, status.firewallEnabled, onList = false)' in fragment
assert 'showVpnSetup(status.firewallFallback, vpnConsentUi, status.firewallMode)' in fragment
assert 'if (result.resultCode == Activity.RESULT_OK)' in fragment and 'vpnConsentUi = VpnConsentUi.Granted' in fragment
probe=fragment.split('private fun refreshVpnConsent()',1)[1].split('private val firewallVpnConsent',1)[0]
assert 'withContext(Dispatchers.IO)' in probe and 'unsafeCheckOpNoThrow' in probe and 'owner.packageName' in probe
assert 'VpnService.prepare' not in probe and 'FirewallPrefs.request' not in probe
assert fragment.count('VpnService.prepare(ctx)') == 1
assert 'private fun authorizeFirewallVpn()' in fragment and 'firewallVpnConsent.launch(intent)' in fragment
assert 'AppLockActivity.settingsIntent(context)' in settings and 'AppLockActivity.setupIntent(context)' in settings
assert 'alignTabIcon(tab, animate = true)' in main and 'navIconOffset(tab.root.height' in main
assert 'icon.animate().translationY(target)' in main and 'FrostNavMotion.springStep(it)' in main
assert 'if (selected) View.VISIBLE else View.INVISIBLE' in main
assert 'navTabs.values.forEach { alignTabIcon(it, animate = false) }' in main
pin=Path('applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt').read_text()
assert 'remember(lockedAppPackageName, managementTitle != null)' in pin
assert 'lockBadgeShapeIndex(lockedAppPackageName, managementTitle != null)' in pin
assert 'Surface(shape = badgeShape, color = colors.primary, contentColor = colors.onPrimary' in pin
assert pin.count('MaterialShapes.') == 14
assert 'onPinAttempt?.invoke(password.value)' in pin and 'repository.isBiometricAuthEnabled()' in pin
print('PASS clean section headers, warning preservation, consent-aware setup, read-only passive probe, real app lock Settings, no-layout nav centering')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        old={n.split('/',1)[1]:z.read(n) for n in z.namelist() if not n.endswith('/')}
    changed={p for p,v in old.items() if Path(p).read_bytes()!=v}
    expected={
        'app/build.gradle.kts',
        'app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/apps/AppsFragment.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/apps/AppsViewModel.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/apps/FrostFreezeHeader.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt',
        'verification/run_policy_checks.sh',
        'applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt',
    }
    assert changed == expected,(changed-expected,expected-changed)
    print(f'PASS {len(old)-len(changed)} v83 files remain byte-identical, including enforcement/authentication and backend services')
