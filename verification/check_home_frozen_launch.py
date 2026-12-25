"""Check that the actual Managed apps tap wires to protected thaw-and-launch."""
from pathlib import Path

src = Path(__file__).resolve().parents[1] / "app/src/main/kotlin/com/aistra/hail/ui/home"
pager = (src / "PagerFragment.kt").read_text()
adapter = (src / "PagerAdapter.kt").read_text()
assert "onItemClick" in adapter and "onItemLongClick" in adapter
tap = pager.split("override fun onItemClick", 1)[1].split("override fun onItemLongClick", 1)[0]
assert tap.index("if (multiselect)") < tap.index("info.applicationInfo == null") < tap.index("launchApp(info.packageName)")
assert "openSuiteApp" not in tap
hold = pager.split("override fun onItemLongClick", 1)[1].split("private fun tagDialog", 1)[0]
assert "activity.openSuiteApp(pkg)" in hold
launch = pager.split("private fun launchApp(", 1)[1].split("private fun setListFrozen", 1)[0]
assert launch.index("if (AppManager.isAppFrozen(packageName))") < launch.index("if (!AppManager.setAppFrozen(packageName, false))")
assert launch.index("R.string.permission_denied") < launch.index("return") < launch.index("getLaunchIntentForPackage")
assert "lock.isProtectEnabled() && lock.isAppLocked(packageName)" in launch
assert "SecureLaunchActivity.intent(requireContext(), packageName) else launcher" in launch
assert "startActivity(intent)" in launch
print("PASS active and frozen managed taps, permission gating, App Lock dispatch and preserved long press")
