from pathlib import Path
from xml.etree.ElementTree import parse

root = Path(__file__).resolve().parents[1] / "app/src/main"
src = root / "kotlin/com/aistra/hail"
ns = "{http://schemas.android.com/apk/res-auto}"
for folder in ("layout", "layout-land"):
    tree = parse(root / f"res/{folder}/app_bar_main.xml")
    toolbar = tree.find(".//com.google.android.material.appbar.MaterialToolbar")
    assert toolbar.get(ns + "layout_scrollFlags") == "scroll|enterAlways"
freeze = parse(root / "res/layout/fragment_apps.xml")
assert freeze.getroot().tag == "androidx.coordinatorlayout.widget.CoordinatorLayout"
assert freeze.find(".//androidx.compose.ui.platform.ComposeView").get(ns + "layout_scrollFlags") == "scroll|enterAlways"
apps = (src / "ui/apps/AppsFragment.kt").read_text()
assert "model.searchExpanded || model.mode == FrostAppsMode.Batch" in apps
home = (src / "ui/home/PagerFragment.kt").read_text()
assert "pinHomeHeader(multiselect || homeSearchExpanded)" in home
assert "else getString(R.string.app_name)" in home
settings = (src / "ui/settings/SettingsFragment.kt").read_text()
assert "FrostCollapsingColumn(" in settings and "rememberNestedScrollInteropConnection" not in settings
fw = (src / "firewall/FirewallFragment.kt").read_text()
lock = (src / "ui/lock/AppLockFragment.kt").read_text()
assert "FrostCollapsingColumn(" in fw and "pinned = searchOpen || selectMode" in fw
assert lock.count("FrostCollapsingColumn(") == 2 and "pinned = searchOpen || selecting || confirmation != null" in lock
main = (src / "ui/main/MainActivity.kt").read_text()
assert "root.addView(statusCover" in main and "appbar.setExpanded(true, false)" in main
shared = (src / "ui/main/FrostCollapsingHeader.kt").read_text()
assert "abs(available.x) > abs(available.y)" in shared
assert "frostHeaderScroll(current, height, delta)" in shared
assert "clipToBounds()" in shared and "header.placeRelative(0, -hidden)" in shared
print("Collapsing header, status strip and pinned edit controls wired across all primary sections.")
