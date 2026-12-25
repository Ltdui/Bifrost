"""Check Home-only tap/hold wiring and preservation; not runtime proof."""
import sys
from pathlib import Path
from xml.etree import ElementTree as E
from zipfile import ZipFile

p = Path("app/src/main")
c = p / "kotlin/com/aistra/hail"
main=(c/"ui/main/MainActivity.kt").read_text()
pager=(c/"ui/home/PagerFragment.kt").read_text()
assert "homeFreezeShortcutOwner === owner && owner.isResumed" in main
assert "hostNavController.currentDestination?.id == R.id.nav_home" in main
assert "bottomMargin += dp(FROST_PILL_SCROLL_CLEARANCE_DP)" in main
assert "marginRelative(isRtl, end = true, bottom = true)" in main
assert "homeFreezeScrollClearance()" in pager
assert "if (isResumed && query.isBlank() && !multiselect) freezeNonWhitelistedManaged()" in pager
shortcut = main.split("internal fun setHomeFreezeShortcut", 1)[1].split("lateinit var appbar", 1)[0]
assert "View.OnLongClickListener" in shortcut
assert "onHold()" in shortcut and "true // Consume the hold" in shortcut
assert "setOnLongClickListener(null)" in shortcut
assert "destination.id != R.id.nav_home" in main and main.count("setOnLongClickListener(null)") >= 2
assert "::freezeBothLists" in pager
hold = pager.split("private fun freezeBothLists",1)[1].split("private fun runBothFreezeLists",1)[0]
assert "Dialog" not in hold and "runBothFreezeLists(mode," in hold
assert "setAnchorView" in pager and "R.id.bottom_nav" in pager
assert "eligibleHoldBatch(context, current)" in pager
assert "targetCount - changed.size" in pager
assert "!mode.endsWith(HailData.STOP)" in pager
assert "entry.whitelisted" not in pager.split("private fun eligibleHoldBatch", 1)[1].split("private fun freezeBothLists", 1)[0]
A="{http://schemas.android.com/apk/res/android}"
for layout in ("layout","layout-land"):
    root=E.parse(p/"res"/layout/"app_bar_main.xml").getroot()
    fab=next(x for x in root if x.get(A+"id")=="@+id/fab")
    assert fab.tag.endswith(".FloatingActionButton")
    assert fab.get(A+"layout_gravity")=="bottom|end"
    assert fab.get(A+"contentDescription")=="@string/frost_freeze_shortcut_label"
    assert fab.get(A+"visibility")=="gone"

with ZipFile(sys.argv[1]) as prior:
    for rel in (
        c/"app/AppManager.kt",
        c/"firewall/FirewallPrefs.kt",
        c/"ui/home/FrostDashboard.kt",
        p/"res/drawable/ic_launcher_foreground.xml",
    ):
        assert rel.read_bytes()==prior.read("Hail-Frost-Suite/"+rel.as_posix()), rel

print("Home-only FAB and safe spacing checked; Firewall, engine, and v15 branding source unchanged.")
