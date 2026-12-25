from xml.etree import ElementTree as ET
from pathlib import Path
root=Path('app/src/main')
manifest=ET.parse(root/'AndroidManifest.xml').getroot()
a='{http://schemas.android.com/apk/res/android}'
assert any(p.get(a+'name')=='android.permission.RECEIVE_BOOT_COMPLETED' for p in manifest.findall('uses-permission'))
service=next(x for x in manifest.findall('application/service') if x.get(a+'name')=='.firewall.HailFirewallService')
assert service.get(a+'permission')=='android.permission.BIND_VPN_SERVICE'
assert service.get(a+'exported')=='false'
assert service.find('intent-filter/action').get(a+'name')=='android.net.VpnService'
receiver=next(x for x in manifest.findall('application/receiver') if x.get(a+'name')=='.firewall.FirewallBootReceiver')
assert receiver.get(a+'exported')=='false'
assert {i.get(a+'name') for i in receiver.findall('intent-filter/action')}=={'android.intent.action.BOOT_COMPLETED','android.intent.action.MY_PACKAGE_REPLACED'}
d=root/'kotlin/com/aistra/hail/firewall'
vpn=(d/'HailFirewallService.kt').read_text()
assert '.addRoute("0.0.0.0", 0)' in vpn and '.addRoute("::", 0)' in vpn
assert 'builder.addAllowedApplication(name)' in vpn and 'allowBypass(' not in vpn
assert 'if (otherVpn())' in vpn and 'VpnService.prepare(this) != null' in vpn
assert 'onRevoke()' in vpn
assert vpn.index('if (!replaceVpn(blocked))') < vpn.rindex('restorePrivileged(emptySet())')
assert 'bootNeedsFirewall(policy.enabled' in (d/'FirewallBootReceiver.kt').read_text()
assert ET.parse(root/'res/navigation/mobile_navigation.xml').find("fragment[@"+a+"id='@+id/nav_firewall']") is not None
print('Boot receiver, VPN isolation, transition and navigation checks passed')
