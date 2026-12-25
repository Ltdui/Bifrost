"""Static integration contracts against v73. Not Android runtime execution."""
from pathlib import Path
from zipfile import ZipFile
import sys
from xml.etree import ElementTree as ET
base=Path("app/src/main")
root=base/"kotlin/com/aistra/hail"
a="{http://schemas.android.com/apk/res/android}"
routes=ET.parse(base/"res/navigation/mobile_navigation.xml").getroot()
menu=ET.parse(base/"res/menu/nav_main.xml").getroot()
assert [x.get(a+"id").split("/")[-1] for x in menu]==["nav_home","nav_apps","nav_settings"]
assert all(x.get(a+"id").split("/")[-1] not in {"nav_firewall","nav_app_lock"} for x in routes)
main=(root/"ui/main/MainActivity.kt").read_text()
assert "intArrayOf(R.id.nav_home, R.id.nav_apps, R.id.nav_settings)" in main
assert "unifiedRouteSchema" in main and "consumeAppsFilter()" in main
assert "openFilteredApps(com.aistra.hail.ui.apps.FreezeState.Locked)" in main
assert "openFilteredApps(com.aistra.hail.ui.apps.FreezeState.NetworkBlocked)" in main
row=ET.parse(base/"res/layout/item_apps.xml").getroot()
controls=row.findall(".//com.aistra.hail.ui.apps.UnifiedControlView")
assert len(controls)==3
assert all(x.get(a+"layout_width")==x.get(a+"layout_height")=="48dp" for x in controls)
assert not any(x.get(a+"id")=="@+id/app_state" for x in row.iter())
assert row.find(".//ViewStub").get(a+"visibility")=="gone"
adapter=(root/"ui/apps/AppsAdapter.kt").read_text()
fragment=(root/"ui/apps/AppsFragment.kt").read_text()
model=(root/"ui/apps/AppsViewModel.kt").read_text()
assert "ListAdapter<FrostAppRow" in adapter and "setHasStableIds(true)" in adapter
assert "getChangePayload" in adapter and "bindPartial" in adapter and "bindControls(changes)" in adapter
assert "bindingAdapter !== adapter" in adapter and "owner = null" in adapter
assert "setRecycledViewPool(activity.freezeRowPool)" in fragment and "swapAdapter(null, true)" in fragment
assert "AppLockCredentialDialog" in fragment and "pendingLock.value !== request" in fragment
assert "managementRequestCurrent(isResumed, editorEpoch, request.epoch" in fragment
assert "editorEpoch++" in fragment and "pendingLock.value = null" in fragment
assert "SuiteLockTools.removeRules" in fragment and "eligibleForLock" in fragment
assert "FirewallPrefs.setRules" in fragment and "FirewallPrefs.replaceRule" in fragment
assert "prior.first.copy(rules = key.rules) == key" in model and "projectRules(row, key)" in model
assert "InstalledAppsRepository.snapshots" in model and "AppIconCache.loadIconBitmapAsync" in adapter
fw=(root/"firewall/FirewallPrefs.kt").read_text()
service=(root/"firewall/HailFirewallService.kt").read_text()
assert "Confirmation(val policy: FirewallPolicy, val targets: Set<String>)" in fw
assert "publish(FirewallMode.SHIZUKU, blocked, config)" in service
assert "FirewallMode.VPN_WITH_STALE_RULES, blocked, config" in service
assert "it.policy == config" in model
with ZipFile(sys.argv[1]) as z:
    checked=0
    for name in z.namelist():
        if name.endswith("/") or not name.startswith("Hail-Frost-Suite/"): continue
        rel=name.removeprefix("Hail-Frost-Suite/")
        if rel.startswith(("applock/","lockhidden/","lockintro/","lockpattern/","app/src/main/kotlin/com/aistra/hail/backup/",
                           "app/src/main/kotlin/com/aistra/hail/app/","app/src/main/kotlin/com/aistra/hail/utils/InstalledAppsRepository.kt",
                           "app/src/main/kotlin/com/aistra/hail/utils/AppIconCache.kt","app/src/main/kotlin/com/aistra/hail/ui/main/FrostMotionFragment.kt",
                           "app/src/main/kotlin/com/aistra/hail/ui/main/FrostNavMotion.kt","app/src/main/res/layout/activity_main.xml")):
            assert Path(rel).read_bytes()==z.read(name), rel
            checked+=1
    print(f"PASS unified routes, 48dp controls, payloads, credential guards, confirmation wiring, {checked} byte-identical protection/cache/motion files")
