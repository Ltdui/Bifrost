"""Verify wiring and preservation against the actual v79 source archive."""
import pathlib, sys, zipfile, xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
with zipfile.ZipFile(sys.argv[1]) as old:
    previous={n.split('/',1)[1]:old.read(n) for n in old.namelist() if n.startswith('Hail-Frost-Suite/') and not n.endswith('/')}
base='app/src/main/'
pkg=base+'kotlin/com/aistra/hail/'
changed={k for k,v in previous.items() if (root/k).read_bytes()!=v}
expected={'app/build.gradle.kts',pkg+'ui/main/MainActivity.kt',pkg+'ui/main/FrostComposeSwipe.kt',pkg+'ui/main/FrostSwipePolicy.kt',pkg+'ui/main/FrostHeaderScrollPolicy.kt',pkg+'ui/settings/SettingsFragment.kt',base+'res/values/frost_motion_ids.xml',base+'res/drawable/ic_launcher_background.xml',base+'res/drawable/ic_launcher_foreground.xml','verification/check_collapsing_headers.py'}
assert changed==expected,(changed-expected,expected-changed)
s=(root/(pkg+'ui/settings/SettingsFragment.kt')).read_text()
assert 'FrostCollapsingColumn(modifier.fillMaxSize()' in s
assert 'rememberNestedScrollInteropConnection' not in s
assert 'state = scroll' in s and 'rememberLazyListState()' in s and 'Modifier.weight(1f)' in s
assert 'id = R.id.frost_settings_compose' in s
assert 'IconPack.installedPacks()' in s.split('val labels = withContext(Dispatchers.IO)',1)[1].split('if (iconPackLabels',1)[0]
assert s.count('IconPack.installedPacks()')==1 and s.count('loadLabel(app.packageManager)')==1
assert 'onClick = ::showTerminalDialog' in s and 'activity.ownerRemoveDialog()' in s and 'HUI.openLink(HailData.URL_README)' in s
for key in ('working_mode_group','automation_group','firewall_group','app_lock_group','appearance_group','shortcuts_group','backup_group','about_suite'):
    assert f'item(key = "{key}")' in s
# Security-sensitive settings operations are unchanged.
old=previous[pkg+'ui/settings/SettingsFragment.kt'].decode()
for a,b in [('private fun applyBackup(', 'private val firewallVpnConsent'),('private fun FirewallSettings()', 'private fun showExcludedApps()')]:
    assert old.split(a,1)[1].split(b,1)[0]==s.split(a,1)[1].split(b,1)[0],a
main=(root/(pkg+'ui/main/MainActivity.kt')).read_text()
assert 'configureHeaderScroll(destination.id == R.id.nav_home)' in main
assert 'val insetInPage = statusDestination == R.id.nav_apps || statusDestination == R.id.nav_settings' in main
assert 'frostSwipeShouldYield(dx, dy, verticalGestureSlop)' in main
assert 'frostSwipeShouldYield(delta.x, delta.y, viewConfiguration.touchSlop)' in (root/(pkg+'ui/main/FrostComposeSwipe.kt')).read_text()
grad=(root/'app/build.gradle.kts').read_text()
assert 'versionCode = 80' in grad and 'manifestPlaceholders["hailLauncherLabel"] = "Byfrost"' in grad
assert 'holdPreview -> "com.aistra.hail.freezehold.stable72"' in grad
assert 'isMinifyEnabled = true' in grad and 'isShrinkResources = true' in grad
ns='{http://schemas.android.com/apk/res/android}'
for file in ('ic_launcher_background.xml','ic_launcher_foreground.xml'):
    day=root/(base+'res/drawable/'+file); night=root/(base+'res/drawable-night/'+file)
    assert night.read_bytes()==previous[base+'res/drawable/'+file]
    dp=[p.get(ns+'pathData') for p in ET.parse(day).iter('path')]
    np=[p.get(ns+'pathData') for p in ET.parse(night).iter('path')]
    assert dp==np and day.read_bytes()!=night.read_bytes()
print(f'PASS {len(previous)-len(changed)} original files byte-identical; {len(changed)} targeted changes; preserved feature callbacks; day/night icon geometry and package.')
