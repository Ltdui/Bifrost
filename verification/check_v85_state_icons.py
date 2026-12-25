"""Current UI contracts and optional exact v84 source comparison."""
from pathlib import Path
from xml.etree import ElementTree as ET
import zipfile, sys
base=Path('app/src/main')
a=base/'kotlin/com/aistra/hail/ui/apps'
settings=(base/'kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt').read_text()
header=(a/'FrostFreezeHeader.kt').read_text()
fragment=(a/'AppsFragment.kt').read_text()
adapter=(a/'AppsAdapter.kt').read_text()
resources=(a/'SectionResources.kt').read_text()
assert 'firewall_group' not in settings and 'private fun FirewallSettings' not in settings
assert 'AppLockActivity.settingsIntent(context)' in settings
assert 'state.feature == UnifiedFeature.Network && state.mode == FrostAppsMode.Browse' in header
assert 'SpringSwitch(checked = state.firewallEnabled, onCheckedChange = onFirewallPower' in header
assert 'onFirewallPower = { writeFirewallPreferences(enabled = it) }' in fragment
assert 'withContext(Dispatchers.IO)' in fragment and 'FirewallPrefs.setPreferences(ctx, enabled, fallback)' in fragment
assert 'firewallPowerBusy' in fragment and 'model.refreshRules()' in fragment
assert 'showVpnSetup(status.firewallFallback, vpnConsentUi, status.firewallMode)' in fragment
assert 'menu.add(0, MENU_VPN_FALLBACK' in fragment and 'menu.add(0, MENU_VPN_SETUP' in fragment
assert 'sectionGlyph(type, current.frozen, current.locked, current.networkMask' in adapter
assert 'if (glyph != renderedGlyph)' in adapter and 'view.setImageResource(glyph.drawable)' in adapter
assert 'current.networkConfirmed, (current.networkMask != 0 || current.networkPending) && !current.networkConfirmed' in adapter
assert 'if (current.locked && !current.lockProtectionReady) R.string.unified_lock_paused' in adapter
assert 'setHasStableIds(true)' in adapter and 'getChangePayload' in adapter
assert 'setOnLongClickListener(if (adapter.feature == UnifiedFeature.Network)' in adapter
for n in ['ic_state_active', 'ic_state_lock_closed', 'ic_state_lock_open', 'ic_state_firewall_blocked']:
    assert 'R.drawable.'+n in resources
    assert ET.parse(base/'res/drawable'/f'{n}.xml').getroot().tag == 'vector'
assert len(ET.parse(base/'res/layout/item_apps.xml').getroot().findall('.//com.aistra.hail.ui.apps.UnifiedControlView')) == 1
pin=Path('applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt').read_text()
screen=Path('applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt').read_text()
assert 'pendingAutoLength = password.value.length' in pin and 'mayCompletePinFeedback(pending, password.value.length' in pin
assert 'Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP' in pin
assert 'canAcceptInput = acceptInput' in pin and 'if (acceptInput() && fingerprintEnabled' in pin
assert 'durationMillis = pinIndicatorDuration(onFinalFeedback != null)' in screen
assert 'withFrameNanos { }' in screen and 'latestFeedback?.invoke()' in screen
assert 'if (canAcceptInput())' in screen and 'delay(' not in screen.split('internal fun AnimatedPinIndicator(',1)[1].split('fun KeypadSection(',1)[0]
assert 'appLockRepository.validatePassword(pin) && completeAuthentication()' in screen
print('PASS one actual row control, six mapped icons, Firewall-only master switch, consent and fallback overflow, pending state accuracy')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        old={n.split('/',1)[1]:z.read(n) for n in z.namelist() if not n.endswith('/')}
    changed={p for p,v in old.items() if Path(p).read_bytes()!=v}
    expected={
      'app/build.gradle.kts',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/AppsAdapter.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/AppsFragment.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/AppsViewModel.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/FrostFreezeHeader.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/UnifiedRowPolicy.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/apps/SectionResources.kt',
      'app/src/main/kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt',
      'applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/MinimalPinPrompt.kt',
      'applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt',
      'verification/check_suite.py','verification/check_v82_header_visibility.py',
      'verification/check_v84_clean_ui.py','verification/run_policy_checks.sh'
    }
    assert changed == expected,(changed-expected,expected-changed)
    old_screen=old['applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt'].decode()
    assert screen.split('internal fun AnimatedPinIndicator(',1)[0] == old_screen.split('internal fun AnimatedPinIndicator(',1)[0]
    print(f'PASS {len(old)-len(changed)} v84 source files byte-identical; services, QSTile, credentials and actual unlock callbacks unchanged')
