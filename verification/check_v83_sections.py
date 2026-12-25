"""Current v83 route and section contracts. Static checks, not device tests."""
from pathlib import Path
from xml.etree import ElementTree as ET
import zipfile, sys
root = Path('app/src/main')
a = '{http://schemas.android.com/apk/res/android}'
routes = {e.get(a+'id').split('/')[-1]: e.get(a+'name') for e in ET.parse(root/'res/navigation/mobile_navigation.xml').getroot()}
nav = [e.get(a+'id').split('/')[-1] for e in ET.parse(root/'res/menu/nav_main.xml').getroot()]
assert nav == ['nav_home','nav_apps','nav_firewall','nav_app_lock','nav_settings']
assert len({routes[k] for k in nav}) == 5
assert routes['nav_firewall'].endswith('FirewallSectionFragment') and routes['nav_app_lock'].endswith('LockSectionFragment')
code = root/'kotlin/com/aistra/hail'
main = (code/'ui/main/MainActivity.kt').read_text()
fragment = (code/'ui/apps/AppsFragment.kt').read_text()
adapter = (code/'ui/apps/AppsAdapter.kt').read_text()
model = (code/'ui/apps/AppsViewModel.kt').read_text()
header = (code/'ui/apps/FrostFreezeHeader.kt').read_text()
rail = (code/'ui/apps/AppsFilterRail.kt').read_text()
assert 'R.id.nav_home, R.id.nav_apps, R.id.nav_firewall, R.id.nav_app_lock, R.id.nav_settings' in main
assert 'requestedAppsDestination != destination' in main
assert 'openFilteredApps(R.id.nav_firewall,' in main and 'openFilteredApps(R.id.nav_app_lock,' in main
assert 'setRestoreState(true)' in main and 'setPopUpTo(hostNavController.graph.findStartDestination().id, false, true)' in main
assert 'isAppsSection(statusDestination)' in main and 'isAppsSection(tab)' in main
assert 'if (selected) View.VISIBLE else View.INVISIBLE' in main
row = ET.parse(root/'res/layout/item_apps.xml').getroot()
controls = row.findall('.//com.aistra.hail.ui.apps.UnifiedControlView')
assert len(controls)==1 and controls[0].get(a+'layout_width')==controls[0].get(a+'layout_height')=='48dp'
assert 'when (adapter.feature)' in adapter and 'binding.sectionControl.isVisible = browse' in adapter
assert 'setHasStableIds(true)' in adapter and 'getChangePayload' in adapter and 'bindPartial' in adapter
assert 'setRecycledViewPool(activity.freezeRowPool)' in fragment and 'swapAdapter(null, true)' in fragment
assert 'sectionFilters(state.feature)' in rail and 'BatchFeatureIcons(feature = state.feature' in header
assert 'showBatchHeaderActions(selecting, state.selected)' in header
assert 'feature != this.feature || !canEdit()' in fragment
assert 'AppLockCredentialDialog' in fragment and 'pendingLock.value !== request' in fragment
assert 'managementRequestCurrent(isResumed, editorEpoch, request.epoch' in fragment
assert 'SuiteLockTools.removeRules' in fragment and 'eligibleForLock' in fragment
assert 'FirewallPrefs.setRules' in fragment and 'FirewallPrefs.replaceRule' in fragment
assert 'AppsViewModel(requireActivity().application, feature)' in fragment
assert 'lastProjection[key.section]' in model and 'if (!screenActive) return' in model
assert 'model.deactivateScreen()' in fragment and 'model.activateScreen()' in fragment
assert 'section == UnifiedFeature.Network && !snapshot.networkReady' in model
assert 'InstalledAppsRepository.snapshots' in model and 'AppIconCache.loadIconBitmapAsync' in adapter
assert 'filterFrozenApps' in model and 'section != UnifiedFeature.Freeze || HailData.filterFrozenApps' in model
print('PASS five unique routes, isolated single-control rows, per-section filters, lifecycle, cache, authentication and network rule wiring')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        previous = {n.split('/',1)[1]:z.read(n) for n in z.namelist() if not n.endswith('/')}
    protected = ('applock/', 'lockintro/', 'lockpattern/', 'lockhidden/',
        'app/src/main/kotlin/com/aistra/hail/firewall/',
        'app/src/main/kotlin/com/aistra/hail/app/',
        'app/src/main/kotlin/com/aistra/hail/backup/',
        'app/src/main/kotlin/com/aistra/hail/utils/',
        'app/src/main/kotlin/com/aistra/hail/ui/api/',
        'app/src/main/kotlin/com/aistra/hail/ui/settings/',
        'app/src/main/kotlin/com/aistra/hail/work/',
        'app/src/main/AndroidManifest.xml')
    files = [p for p in previous if p.startswith(protected)]
    for p in files: assert Path(p).read_bytes() == previous[p], p
    print(f'PASS {len(files)} v82 protected files byte-identical (enforcement/credentials/services/settings/cache)')
