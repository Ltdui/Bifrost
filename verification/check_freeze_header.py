"""Structural checks for the independent Freeze-tab header; not a runtime UI test."""
import re
from pathlib import Path
from xml.etree import ElementTree as ET

root = Path(__file__).resolve().parents[1]
main = root / "app/src/main"
apps = main / "kotlin/com/aistra/hail/ui/apps"
android = "{http://schemas.android.com/apk/res/android}"

layout = ET.parse(main / "res/layout/fragment_apps.xml").getroot()
header, rows = list(layout)
assert header.tag.endswith(".ComposeView") and header.get(android + "id") == "@+id/apps_header"
assert any(el.get(android + "id") == "@+id/recycler_view" for el in rows.iter())

navigation = ET.parse(main / "res/navigation/mobile_navigation.xml")
assert any(el.get(android + "id") == "@+id/nav_apps"
           and el.get(android + "name", "").endswith(".AppsFragment") for el in navigation.iter())

source = (apps / "FrostFreezeHeader.kt").read_text()
values = {e.get("name") for f in (main / "res/values").glob("*.xml") for e in ET.parse(f).getroot()}
assert set(re.findall(r"(?<!android\.)R.string.([a-z_0-9]+)", source)) <= values
for option in ("FreezeKind.All", "FreezeKind.User", "FreezeKind.System",
               "FreezeState.Frozen", "FreezeState.Active"):
    assert source.count(option) >= 2

fragment = (apps / "AppsFragment.kt").read_text()
assert "freeze_system_app" in fragment and "if (system && !HailData.filterSystemApps)" in fragment
assert "batchPackages.retainAll(visible)" in fragment
assert "MENU_HOME_LIST" in fragment and "R.menu.menu_apps_action" in fragment
for binding in ("onSearch", "onSelect", "onMore", "onQuery", "onKind", "onState"):
    assert binding + " =" in fragment

menu = ET.parse(main / "res/menu/menu_apps.xml")
ids = {el.get(android + "id", "").removeprefix("@+id/") for el in menu.iter()}
assert {"filter_all_freeze_apps", "filter_user_apps", "filter_system_apps",
        "filter_frozen_apps", "filter_unfrozen_apps",
        "sort_by_name", "sort_by_update", "sort_by_install"} <= ids
print("PASS Freeze header layout, controls, system warning, batch scope, sort and Home actions")
