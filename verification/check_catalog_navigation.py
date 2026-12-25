"""Static integration guard. Use the v70 source ZIP to verify unchanged security logic."""
from pathlib import Path
import sys
from zipfile import ZipFile
a=Path("app/src/main/kotlin/com/aistra/hail")
catalog=(a/"utils/InstalledAppsRepository.kt").read_text()
vm=(a/"ui/apps/AppsViewModel.kt").read_text()
home=(a/"ui/home/PagerFragment.kt").read_text()
fw=(a/"firewall/FirewallFragment.kt").read_text()
lock=(a/"ui/lock/AppLockFragment.kt").read_text()
nav=(a/"ui/main/MainActivity.kt").read_text()
motion=(a/"ui/main/FrostMotionFragment.kt").read_text()
icons=(a/"utils/AppIconCache.kt").read_text()
assert 'getInstalledApplications()' in catalog
assert 'CoroutineScope(SupervisorJob() + Dispatchers.IO)' in catalog
assert 'policy.begin(' in catalog and 'policy.finish(' in catalog
assert 'if (result != null) state.value = result' in catalog
assert 'state.value = null' not in catalog
assert 'if (previous == null)' in catalog and 'networkReady = false' in catalog
for screen in (vm,fw,lock):
    assert 'InstalledAppsRepository.snapshots' in screen
    assert 'getInstalledApplications(' not in screen and '.loadLabel(' not in screen
assert 'snapshot?.byPackage' in home and 'warmHomes[warmKey]' in home
assert 'app.info.peek(' in fw and 'app.info?.peek(' in lock and 'decodeStripes' in icons
assert 'postFrameCallback(tabFrame)' in nav and 'tabRequests.take()' in nav
assert 'setRestoreState(true)' in nav and 'setPopUpTo(hostNavController.graph.findStartDestination().id, false, true)' in nav
assert 'if (!enter)' in motion and 'FrostNavMotion.EXIT_MS' in motion and 'FrostNavMotion.ENTRY_OPACITY' in motion
assert 'routeMotion?.cancel()' in motion
assert 'epoch != token' in lock and 'route = LockRoute.Hidden' in lock and 'SingleAppLockActivity.isEligible(ctx, it)' in lock
assert 'SaveableStateProvider("lockRulesPresentation")' in lock and 'confirmation by remember(epoch)' in lock
assert 'FirewallPrefs.toggleRule(context,' in fw and 'FirewallPrefs.setRules(context,' in fw
with ZipFile(sys.argv[1]) as z:
    for f in [a/"firewall/FirewallPrefs.kt",a/"firewall/HailFirewallService.kt",a/"backup/BackupFormat.kt",
              Path("applock/src/main/java/dev/pranav/applock/services/AppLockManager.kt"),
              Path("applock/src/main/java/dev/pranav/applock/services/AppLockAccessibilityService.kt")]:
        assert f.read_bytes()==z.read("Hail-Frost-Suite/"+f.as_posix()),f
    # Only the successful result notifies the presentation cache; backend dispatch is unchanged.
    manager=a/"app/AppManager.kt"
    new=manager.read_text().replace('(packageName != BuildConfig.APPLICATION_ID && when (HailData.workingMode) {','packageName != BuildConfig.APPLICATION_ID && when (HailData.workingMode) {').replace('}).also { if (it) InstalledAppsRepository.markDirty() }','}')
    assert new==z.read("Hail-Frost-Suite/"+manager.as_posix()).decode()
print("Warm cache, latest-frame navigation, no zero-alpha transition and live enforcement integration checks passed")
