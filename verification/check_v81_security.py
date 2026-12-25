"""Read-only security wiring assertions. Actual Android permission/Keystore tests need a device."""
from pathlib import Path
from xml.etree import ElementTree as ET
A=Path("app/src/main/kotlin/com/aistra/hail")
L=Path("applock/src/main/java/dev/pranav/applock")
ns="{http://schemas.android.com/apk/res/android}"
app={e.get(ns+"name"):e for e in ET.parse("app/src/main/AndroidManifest.xml").getroot().find("application")}
lock={e.get(ns+"name"):e for e in ET.parse("applock/src/main/AndroidManifest.xml").getroot().find("application")}
assert app[".ui.api.TrustedApiActivity"].get(ns+"exported")=="false"
assert app[".utils.UninstallResultReceiver"].get(ns+"exported")=="false"
assert lock[".features.lockscreen.ui.SecureLaunchActivity"].get(ns+"exported")=="false"
assert lock[".services.ShizukuAppLockService"].find("property").get(ns+"name")=="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
api=(A/"ui/api/ApiActivity.kt").read_text()
assert "if (trustedInternal) executeOnce()" in api and "else showExternalConfirmation()" in api
assert "AppLockCredentialDialog(" in api and "onVerified = ::executeOnce" in api and "if (executed || isFinishing)" in api
assert "SecureLaunchActivity.intent(this@ApiActivity, pkg)" in api and "ensureLaunchIntentExists(pkg)" in api
assert "startActivity(it)" not in api
for f in ["ui/home/PagerFragment.kt","ui/frost/FrostActionsFragment.kt","utils/HShortcuts.kt"]:
    assert "HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH" in (A/f).read_text()
assert "TrustedApiActivity" in (A/"app/HailApi.kt").read_text()
assert "enterUsingTimedUnlock" not in (L/"features/lockscreen/ui/PasswordOverlayScreen.kt").read_text()
for f,m in [("SetPasswordScreen.kt","PIN"),("PatternSetPasswordScreen.kt","PATTERN"),("AlphanumericSetPasswordScreen.kt","PASSWORD")]:
    s=(L/"features/setpassword/ui"/f).read_text()
    assert s.count("setCredential(PreferencesRepository.LOCK_TYPE_"+m)==(2 if m=="PIN" else 1)
    assert "alreadyVerified" in s
nav=(L/"core/navigation/AppNavigator.kt").read_text()
assert nav.count("CredentialSetupGate(navController, application.appLockRepository)")==3
prefs=(L/"data/repository/PreferencesRepository.kt").read_text()
assert "protectCredential" in prefs and "verifyProtectedCredential" in prefs and "KEY_LOCK_TYPE, lockType" in prefs
assert "remove(KEY_PASSWORD)" in prefs and "remove(KEY_PATTERN)" in prefs and "throttle.reject" in prefs
assert "AndroidKeyStore" in (L/"core/utils/SecurityUtils.kt").read_text()
assert "shouldAutoSubmitPin" in (L/"features/lockscreen/ui/MinimalPinPrompt.kt").read_text()
assert "AutoFreezeService.instance" not in (A/"work/AutoFreezeWorker.kt").read_text()
assert "Result.retry()" in (A/"work/AutoFreezeWorker.kt").read_text()
assert "UninstallRequests.submit" in (A/"utils/HPolicy.kt").read_text() and "UninstallRequests.submit" in (A/"utils/HDhizuku.kt").read_text()
assert "STATUS_SUCCESS" in (A/"utils/UninstallRequests.kt").read_text()
assert "BoundedProcess.run" in (A/"utils/HShell.kt").read_text() and "BoundedProcess.run" in (A/"utils/HShizuku.kt").read_text()
assert "Thread.sleep" not in (A/"xposed/LaunchAppHook.kt").read_text()
assert "copyChannelExactly(source, out)" in (A/"utils/HFiles.kt").read_text()
assert "throw EOFException" in (A/"utils/FileChannelCopy.kt").read_text()
assert "logcat -d" not in (L/"core/utils/LogUtils.kt").read_text()
paths=ET.parse("applock/src/main/res/xml/lock_file_paths.xml").getroot()
assert len(paths)==1 and paths[0].get("path")=="byfrost-log-export/"
assert "clearAllLogs()" not in (L/"core/broadcast/BootReceiver.kt").read_text()
grad=Path("app/build.gradle.kts").read_text()
assert 'signingConfigs.getByName("debug")' not in grad and "Release signing.properties is required" in grad
assert int(__import__("re").search(r"versionCode\s*=\s*(\d+)", grad).group(1)) >= 81 and 'holdPreview -> "com.aistra.hail.freezehold.stable72"' in grad
assert "verifyPolicy" in Path("build.gradle.kts").read_text()
assert "pull_request:" in Path(".github/workflows/android.yml").read_text()
print("PASS security integration wiring: private privileged route, credential migration/throttle, workers, installer callbacks, narrow logs, bounded processes, signing/CI.")
