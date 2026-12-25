"""Static wiring and byte-for-byte protection checks against v72 (not device tests)."""
from pathlib import Path
from zipfile import ZipFile
import sys
root = Path("app/src/main/kotlin/com/aistra/hail")
nav = (root/"ui/main/MainActivity.kt").read_text()
motion = (root/"ui/main/FrostMotionFragment.kt").read_text()
lock = (root/"ui/lock/AppLockFragment.kt").read_text()
catalog = (root/"utils/InstalledAppsRepository.kt").read_text()
freeze = (root/"ui/apps/AppsViewModel.kt").read_text()
assert "onRouteAnimatorStarted(this@FrostMotionFragment)" in motion
assert "host.finishRouteHandoff" not in motion
assert "ObjectAnimator.ofFloat(page, View.TRANSLATION_X" in motion
assert "page.alpha = FrostNavMotion.ENTRY_OPACITY" in motion
assert "ObjectAnimator.ofFloat(page, View.ALPHA, FrostNavMotion" not in motion
assert "AnimatorSet" not in motion
assert "postponeEnterTransition()" in motion and "drawHost.doOnPreDraw" in motion
assert "routeHandoff.complete(ticket)" in nav and "primaryNavigationFragment !== fragment" in nav
assert "InstalledAppsRepository.requestRefresh" not in nav.split("private fun dispatchPrimary")[1].split("internal fun openFrostPanel")[0]
assert "if (initialized || state.value?.networkReady != true) requestRefresh()" in catalog
assert "if (inFlightKey == key && filterJob?.isActive == true) return" in freeze
assert "override fun onStart()" in lock and "if (route == LockRoute.Hidden) preparePresentation(isConfigured())" in lock
assert "if (!editorActive || !isResumed || epoch != token" in lock
assert "confirmation?.takeIf { editorActive }" in lock
assert "confirmation by remember(epoch)" in lock
assert "route = LockRoute.Hidden" in lock.split("override fun onPause()")[1].split("override fun onStop()")[0]
assert "route = LockRoute.Hidden" in lock.split("override fun onStop()")[1].split("private fun updateRules")[0]
assert "AppLockCredentialDialog" in lock and "onVerified" in lock
assert "editorActive = false" in lock
projection = (root/"ui/main/FrostProjection.kt").read_text()
fw = (root/"firewall/FirewallFragment.kt").read_text()
assert "cache.mostRecentMatching" in projection and "last?.first == key" in projection
assert "old.copy(snapshot = incoming.snapshot) == incoming" in fw and "interactive = ready" in fw
assert "old.copy(catalog = incoming.catalog) == incoming" in lock and "interactive = ready" in lock
with ZipFile(sys.argv[1]) as baseline:
    groups = ["applock/", "lockhidden/", "lockintro/", "lockpattern/",
              "app/src/main/kotlin/com/aistra/hail/firewall/FirewallPrefs.kt",
              "app/src/main/kotlin/com/aistra/hail/firewall/HailFirewallService.kt",
              "app/src/main/kotlin/com/aistra/hail/backup/",
              "app/src/main/kotlin/com/aistra/hail/app/",
              "app/src/main/res/layout/activity_main.xml",
              "app/src/main/res/navigation/mobile_navigation.xml"]
    checked = 0
    for name in baseline.namelist():
        if not name.startswith("Hail-Frost-Suite/") or name.endswith("/"): continue
        path = name.removeprefix("Hail-Frost-Suite/")
        if any(path.startswith(group) for group in groups):
            assert Path(path).read_bytes() == baseline.read(name), path
            checked += 1
    print(f"PASS rendering handoff, route guards, cache scheduling, and {checked} unchanged protection/UI files")
