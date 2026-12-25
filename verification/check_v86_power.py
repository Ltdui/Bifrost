"""Power policy wiring; exact preservation of v85 enforcement/credentials when an archive is supplied."""
from pathlib import Path
import sys, zipfile
A=Path('app/src/main/kotlin/com/aistra/hail')
L=Path('applock/src/main/java/dev/pranav/applock')
sh=(L/'shizuku/ShizukuActivityManager.kt').read_text()
usage=(L/'services/UsageLockService.kt').read_text()
shservice=(L/'services/ShizukuAppLockService.kt').read_text()
fw=(A/'firewall/HailFirewallService.kt').read_text()
assert 'foregroundPollDelay(running, powerManager.isInteractive, 175L)' in sh
assert 'Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT' in sh
assert 'handler.removeCallbacks(checkForegroundRunnable)' in sh
assert 'if (!running || !powerManager.isInteractive) return' in sh
assert 'tasks.filterVisible().forEach' in sh and 'onForegroundAppChanged(packageName, className, timeMillis)' in sh
assert 'AppLockManager.isAppTemporarilyUnlocked' in sh
assert 'foregroundPollDelay(isServiceRunning, powerManager.isInteractive, 250L)' in usage
assert 'stopMonitoringTimer()' in usage and 'timer?.cancel()' in usage
assert 'monitorMain.removeCallbacksAndMessages(null)' in usage and 'monitorGeneration++' in usage
assert 'addAction(Intent.ACTION_SCREEN_ON)' in usage and 'addAction(Intent.ACTION_USER_PRESENT)' in usage
assert 'monitorMain.post {' in usage and 'monitorCurrent(generation) && previousForegroundPackage == currentPackage' in usage
assert 'AppLockManager.enterUsingTimedUnlock(packageName, appLockRepository.getUnlockTimeDuration())' in usage
assert 'if (message == lastNotificationText) return' in shservice and '.setOnlyAlertOnce(true)' in shservice
assert 'capabilitySnapshots.remove(network)' in fw and 'reconcileCapabilityEvent(previous, current, mode, confirmed)' in fw
assert 'FirewallMode.SHIZUKU -> hasShizuku()' in fw and 'FirewallMode.VPN -> tunnel != null && !vpnRevoked' in fw
assert 'private val binderReceived = Shizuku.OnBinderReceivedListener { reconcile.trySend(Unit) }' in fw
assert 'private val binderDead = Shizuku.OnBinderDeadListener { reconcile.trySend(Unit) }' in fw
assert 'ServiceCompat.startForeground(this, ID, notification(FirewallMode.STARTING)' in fw
assert 'FirewallPrefs.confirmTargets(confirmed, policy)' in fw and 'FirewallPrefs.updateMode(mode)' in fw
assert 'refreshFirewallNotification(lastNotificationMode, mode)' in fw and 'manager.notify(ID, notification(mode))' in fw
assert 'if (intent?.action == APPLY && vpnRevoked && !otherVpn()' in fw
assert 'if (otherVpn()) { publish(FirewallMode.OTHER_VPN); return }' in fw
assert 'publish(FirewallMode.SHIZUKU, blocked, config)' in fw and 'FirewallMode.VPN_WITH_STALE_RULES, blocked, config' in fw
motion=(A/'ui/main/FrostMotionFragment.kt').read_text()
tokens=(A/'ui/main/FrostNavMotion.kt').read_text()
tile=(A/'services/QSTileService.kt').read_text()
api=(A/'app/HailApi.kt').read_text()
assert 'SAFE_SEEK_DURATION_MS = 2L' in tokens and 'EXIT_MS = SAFE_SEEK_DURATION_MS' in tokens
assert 'this.duration = FrostNavMotion.SAFE_SEEK_DURATION_MS' in motion
from xml.etree import ElementTree as ET
ns='{http://schemas.android.com/apk/res/android}'
for file in Path('app/src/main/res/animator').glob('frost_*.xml'):
    assert int(ET.parse(file).getroot().get(ns+'duration')) >= 2
assert 'val intent = HailApi.intent(' in tile and 'PendingIntent.FLAG_IMMUTABLE' in tile
assert 'HailData.tileAction == HailData.AUTO_FREEZE_AFTER_LOCK && HailData.autoFreezeAfterLock' in tile
assert 'com.aistra.hail.ui.api.TrustedApiActivity' in api
manifest=ET.parse('app/src/main/AndroidManifest.xml').getroot()
assert manifest.find(".//activity[@"+ns+"name='.ui.api.TrustedApiActivity']").get(ns+'exported') == 'false'
assert 'android.permission.BIND_QUICK_SETTINGS_TILE' in Path('app/src/main/AndroidManifest.xml').read_text()
print('PASS predictive Back no-op seek range, trusted immutable QS tile action, private API and one-shot semantics')
print('PASS screen-off stop, immediate wake, stale generation protection, event dedup, status delivery, unchanged fallback and relock gates')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        old={n.split('/',1)[1]:z.read(n) for n in z.namelist() if not n.endswith('/')}
    changed={p for p,v in old.items() if Path(p).read_bytes()!=v}
    expected={'app/build.gradle.kts', str(A/'firewall/HailFirewallService.kt'),
              str(L/'shizuku/ShizukuActivityManager.kt'), str(L/'services/UsageLockService.kt'),
              str(L/'services/ShizukuAppLockService.kt'), 'verification/run_policy_checks.sh',
              str(A/'ui/main/FrostNavMotion.kt'),str(A/'ui/main/FrostMotionFragment.kt'),
              str(A/'services/QSTileService.kt'),'verification/FrostNavMotionTest.kt',
              *[str(p) for p in Path('app/src/main/res/animator').glob('frost_*.xml')]}
    assert changed==expected,(changed-expected,expected-changed)
    def chunk(s,a,b): return s.split(a,1)[1].split(b,1)[0]
    oldfw=old[str(A/'firewall/HailFirewallService.kt')].decode()
    for a,b in [('private fun activePaths()', 'override fun onCreate()'),
                ('private fun installedTargets(', 'override fun onRevoke()')]:
        assert chunk(oldfw,a,b)==chunk(fw,a,b),a
    oldshservice=old[str(L/'services/ShizukuAppLockService.kt')].decode()
    assert oldshservice.split('private fun checkAndLockApp(',1)[1]==shservice.split('private fun checkAndLockApp(',1)[1]
    print(f'PASS {len(old)-len(changed)} v85 files byte-identical; Firewall rule enforcement and Shizuku actual lock gate byte-identical')
