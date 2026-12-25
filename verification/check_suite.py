"""Static invariants, not a device test."""
from pathlib import Path
from xml.etree import ElementTree as E
A="{http://schemas.android.com/apk/res/android}"
app=Path("app/src/main")
lock=Path("applock/src/main")
menu=E.parse(app/"res/menu/nav_main.xml")
ids={it.get(A+"id").split("/")[-1] for it in menu.getroot()}
assert ids=={"nav_home","nav_apps","nav_firewall","nav_app_lock","nav_settings"}
routes=E.parse(app/"res/navigation/mobile_navigation.xml")
assert ids <= {it.get(A+"id").split("/")[-1] for it in routes.getroot()}
manifest=E.parse(lock/"AndroidManifest.xml").getroot().find("application")
byname={n.get(A+"name"):n for n in manifest}
assert byname[".MainActivity"].get(A+"exported")=="false"
assert list(byname[".MainActivity"].iter("intent-filter"))==[]
assert byname[".features.lockscreen.ui.PasswordOverlayActivity"].get(A+"exported")=="false"
assert byname[".services.AppLockAccessibilityService"].get(A+"permission") == "android.permission.BIND_ACCESSIBILITY_SERVICE"
assert "rikka.shizuku.ShizukuProvider" not in byname
assert byname[".core.broadcast.BootReceiver"].get(A+"directBootAware")=="false"
for f in ("hail_suite_backup.xml","hail_suite_transfer.xml"):
    exclude=E.parse(app/"res/xml"/f).getroot()
    for n in ("app_lock_prefs.xml","app_lock_settings.xml","audit_log.txt"):
        assert n in {e.get("path") for e in exclude.iter("exclude")}
assert "enabled_accessibility_services" not in (lock/"java/dev/pranav/applock/core/utils/AccessibilitySettingsHelper.kt").read_text()
print("Suite integration checks passed: five destinations, private entry and PIN prompt, singleton Shizuku provider, and backup exclusions.")

# The About page remains in the route graph, reachable under Settings.
assert "nav_about" in {it.get(A+"id").split("/")[-1] for it in routes.getroot()}
assert byname[".SingleAppLockActivity"].get(A+"exported") == "false"
assert list(byname[".SingleAppLockActivity"].iter("intent-filter")) == []
editor=(lock/"java/dev/pranav/applock/SingleAppLockActivity.kt").read_text()
assert "pendingRule == requested" in editor and "if (apply && isEligible(this, target))" in editor
assert "AppLockCredentialDialog(" in editor and "override fun onPause()" in editor
p=app/"kotlin/com/aistra/hail"
detail=(p/"ui/frost/FrostActionsFragment.kt").read_text()
assert "SuiteAppControls(pkg, revision" in detail and "HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH" in detail
assert "SecureLaunchActivity.intent" in (p/"ui/api/ApiActivity.kt").read_text()
controls=(p/"ui/frost/SuiteAppControls.kt").read_text()
assert "FirewallPrefs.toggleRule" in controls and "repo.addLockedApp" not in controls and "repo.removeLockedApp" not in controls
assert "activity.openSuiteAbout" in (p/"ui/settings/SettingsFragment.kt").read_text().replace("activity::","activity.")
print("Unified page checks passed: reachable About, private authenticated lock editor, route to the existing secure launch gate, and live firewall edits.")
settings=(p/"ui/settings/SettingsFragment.kt").read_text()
firewall=(p/"firewall/FirewallFragment.kt").read_text()
locktab=(p/"ui/lock/AppLockFragment.kt").read_text()
entry=(lock/"java/dev/pranav/applock/MainActivity.kt").read_text()
assert "SettingsGroup(R.string.hail_fw_title" not in settings and "settingsIntent(context)" in settings
assert "onFirewallPower" in (p/"ui/apps/FrostFreezeHeader.kt").read_text()
assert "FirewallBatchDialog" in firewall and "R.string.suite_select_visible" in firewall
assert "FirewallPrefs.setRules(context, activeSelection" in firewall
assert "showSettings" not in firewall and "SuiteLockTools.removeRules" in locktab
assert "epoch != token" in locktab and "override fun onPause()" in locktab
assert "override fun onStop()" in entry and "settingsAuthorized = false" in entry
assert "if (configured) LockRoute.Rules(epoch) else LockRoute.Setup" in locktab
assert "route != LockRoute.Rules(token) || !isConfigured()" in locktab
assert not any(n in locktab for n in ("validatePassword", "validatePattern", "InlineCredential", "LockRoute.Auth"))
assert "onAuthSuccess = allow" in entry and "settingsOnly) window.addFlags" in entry
secure=(lock/"java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt").read_text()
assert "validatePassword" in secure and "onBiometricAuth" in secure
master=(lock/"java/dev/pranav/applock/features/settings/ui/SettingsScreen.kt").read_text()
assert "pendingProtection == requested" in master and "if (apply)" in master
assert "AppLockCredentialDialog(" in master
assert "LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { pendingProtection = null }" in master
print("Direct tab entry, first-time setup, authenticated rule and master changes, and foreground-only updates checked.")
