"""Regression wiring for the trace-identified RecyclerView hotspot."""
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile
import sys
root = Path("app/src/main/kotlin/com/aistra/hail")
adapter=(root/"ui/apps/AppsAdapter.kt").read_text()
fragment=(root/"ui/apps/AppsFragment.kt").read_text()
main=(root/"ui/main/MainActivity.kt").read_text()
icon=(root/"utils/AppIconCache.kt").read_text()
a="{http://schemas.android.com/apk/res/android}"
row=ET.parse("app/src/main/res/layout/item_apps.xml").getroot()
check=ET.parse("app/src/main/res/layout/item_apps_check.xml").getroot()
stub=row.find(".//ViewStub")
assert stub is not None and stub.get(a+"visibility")=="gone"
assert stub.get(a+"layout")=="@layout/item_apps_check"
assert row.find(".//com.google.android.material.checkbox.MaterialCheckBox") is None
with ZipFile(sys.argv[1]) as baseline:
    old=ET.fromstring(baseline.read("Hail-Frost-Suite/app/src/main/res/layout/item_apps.xml")).find(".//com.google.android.material.checkbox.MaterialCheckBox")
    assert old is not None
    for attr in ("id","layout_width","layout_height","gravity"):
        assert old.get(a+attr)==check.get(a+attr),attr
assert stub.get(a+"layout_width")==check.get(a+"layout_width")
assert stub.get(a+"layout_height")==check.get(a+"layout_height")
assert "class ViewHolder(" in adapter and "inner class ViewHolder" not in adapter
assert "val adapter = owner ?: return" in adapter and "bindingAdapter !== adapter" in adapter
recycle=adapter.split("fun recycle()")[1].split("fun bindInfo")[0]
assert all(token in recycle for token in ("owner = null","row = null","iconJob?.cancel()","iconJob = null"))
bind=adapter.split("fun bindSelection()")[1].split("companion object")[0]
assert bind.index("adapter.mode == FrostAppsMode.Browse") < bind.index("ensureCheckBox()")
assert "FrostAppsMode.HomeList -> HailData.isChecked" in bind and "FrostAppsMode.Batch ->" in bind
assert "adapter.onHomeCheck(current.info.packageName, checked)" in adapter
assert "adapter.onBatchCheck(current.info.packageName, checked)" in adapter
assert "setRecycledViewPool(activity.freezeRowPool)" in fragment
assert "swapAdapter(appsAdapter, true)" in fragment and "swapAdapter(null, true)" in fragment
assert "setMaxRecycledViews(0, 24)" in main and "freezeRowPool.clear()" in main
assert "view.layoutParams?.width?.takeIf { it > 0 }" in icon
print("PASS trace-driven lazy checkbox, same dimensions, adapter ownership, recycled listener cleanup, compatible bounded pool and icon key")
