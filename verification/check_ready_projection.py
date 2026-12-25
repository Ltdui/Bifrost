"""Static wiring checks. A native device run is still required for transition timing."""
from pathlib import Path
from zipfile import ZipFile
import sys
a=Path("app/src/main/kotlin/com/aistra/hail")
nav=(a/"ui/main/MainActivity.kt").read_text()
fragment=(a/"ui/main/FrostMotionFragment.kt").read_text()
projection=(a/"ui/main/FrostProjection.kt").read_text()
catalog=(a/"utils/InstalledAppsRepository.kt").read_text()
fw=(a/"firewall/FirewallFragment.kt").read_text()
lock=(a/"ui/lock/AppLockFragment.kt").read_text()
assert "postponeEnterTransition()" in fragment and "drawHost.doOnPreDraw" in fragment
assert "startPostponedEnterTransition()" in fragment and "readiness?.removeListener()" in fragment
assert "routeHandoff.complete(ticket)" in nav and "primaryNavigationFragment !== fragment" in nav
assert "destination.className != fragment.javaClass.name" in nav
assert "setRestoreState(true)" in nav and "postFrameCallback(tabFrame)" in nav
assert "Bitmap.createBitmap" not in fragment
assert "withContext(Dispatchers.Default)" in projection and "exact ?: last?.second" in projection
assert "LaunchedEffect(key)" in projection and "last?.first == key" in projection
for s in (fw,lock):
    assert "collectAsStateWithLifecycle()" in s
    assert "frostProjection(" in s and "interactive = ready" in s
    assert "CatalogIcon" in s and "contentType =" in s
    assert "getInstalledApplications(" not in s and ".loadLabel(" not in s
assert "if (result != null) state.value = result" in catalog
assert "getInstalledApplications()" in catalog and "Dispatchers.IO" in catalog
assert "epoch != token" in lock and "route = LockRoute.Hidden" in lock
assert "confirmation by remember(epoch)" in lock and "SingleAppLockActivity.isEligible(ctx, it)" in lock
assert "FirewallPrefs.toggleRule(context," in fw and "FirewallPrefs.setRules(context," in fw
with ZipFile(sys.argv[1]) as z:
    for f in (a/"firewall/FirewallPrefs.kt",a/"firewall/HailFirewallService.kt",a/"backup/BackupFormat.kt",a/"HailApp.kt",
          Path("applock/src/main/java/dev/pranav/applock/services/AppLockManager.kt"),
          Path("applock/src/main/java/dev/pranav/applock/services/AppLockAccessibilityService.kt"),
          Path("applock/src/main/java/dev/pranav/applock/ui/components/AppLockCredentialDialog.kt")):
        assert f.read_bytes()==z.read("Hail-Frost-Suite/"+f.as_posix()),f
    mgr=a/"app/AppManager.kt"
    assert mgr.read_text()==z.read("Hail-Frost-Suite/"+mgr.as_posix()).decode()
print("Layout readiness, generation guard, async stable UI projection, lifecycle collection and unchanged enforcement checks passed")
