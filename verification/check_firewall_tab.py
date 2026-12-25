from pathlib import Path
from xml.etree import ElementTree as ET
p=Path('app/src/main')
a='{http://schemas.android.com/apk/res/android}'
menu=ET.parse(p/'res/menu/nav_main.xml').getroot()
assert len(menu.findall('item')) == 5
assert any(e.get(a+'id')=='@+id/nav_firewall' for e in menu.findall('item'))
s=p/'kotlin/com/aistra/hail'
main=(s/'ui/main/MainActivity.kt').read_text()
assert 'R.id.nav_home, R.id.nav_apps, R.id.nav_firewall, R.id.nav_app_lock, R.id.nav_settings' in main
assert 'if (destination.id == R.id.nav_firewall) View.GONE' not in main
ui=(s/'firewall/FirewallFragment.kt').read_text()
assert 'contentColor = c.onBackground' in ui and 'color = c.onBackground' in ui
assert 'Modifier.size(48.dp).semantics' in ui
assert all(label in ui for label in ('WIFI_RULE','MOBILE_RULE','ALL_NETWORK_RULES','hail_fw_all_networks','hail_fw_frozen','hail_fw_internet','hail_fw_system'))
service=(s/'firewall/HailFirewallService.kt').read_text()
assert 'registerNetworkCallback' in service and 'unregisterNetworkCallback' in service
assert 'deniedOn(it, paths)' in service
assert 'associateWith { ALL_NETWORK_RULES }' in (s/'firewall/FirewallPrefs.kt').read_text()
print('Firewall tab, text foreground, controls, backend observation and legacy rule checks passed')
batch=(s/'firewall/FirewallBatchDialog.kt').read_text()
detail=(s/'ui/frost/SuiteAppControls.kt').read_text()
prefs=(s/'firewall/FirewallPrefs.kt').read_text()
assert 'FirewallPrefs.toggleRule(' in ui and 'FirewallPrefs.toggleRule(' in detail
assert 'state == ToggleableState.Indeterminate' in ui and 'R.string.hail_fw_partially_blocked' in detail
assert 'setNetworkMask(mask, bits, state != ToggleableState.On)' in batch
assert all('hail_fw_roaming' not in text for text in (ui, batch, detail))
assert 'val update = flipNetworkRule(current.rules, pkg, mask)' in prefs
assert 'TelephonyManager' not in service and 'networkPathMask(' in service
print('All networks is wired in the Firewall list, app details and batch editor.')
