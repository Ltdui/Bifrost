"""Cross-check brand resources and confirmation routes against shipped v14 sources."""
from pathlib import Path
from xml.etree import ElementTree as E
from zipfile import ZipFile
import sys

app = Path("app/src/main")
lock = Path("applock/src/main/java/dev/pranav/applock")
namespace = "{http://schemas.android.com/apk/res/android}"
res = app / "res"
with ZipFile(sys.argv[1]) as previous:
    for rel in (
        "applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PasswordOverlayScreen.kt",
        "applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/PatternLockScreen.kt",
        "applock/src/main/java/dev/pranav/applock/features/lockscreen/ui/AlphanumericPasswordOverlayScreen.kt",
        "applock/src/main/java/dev/pranav/applock/services/AppLockManager.kt",
        "app/src/main/kotlin/com/aistra/hail/firewall/FirewallPrefs.kt",
        "app/src/main/kotlin/com/aistra/hail/firewall/HailFirewallService.kt",
        "app/src/main/kotlin/com/aistra/hail/ui/main/MainActivity.kt",
    ):
        assert Path(rel).read_bytes() == previous.read("Hail-Frost-Suite/" + rel), rel

for sdk, layers in ((26, {"foreground","background"}), (33, {"foreground","background","monochrome"})):
    icon = E.parse(res / f"mipmap-anydpi-v{sdk}/ic_launcher.xml").getroot()
    assert icon.tag == "adaptive-icon" and {x.tag for x in icon} == layers
    for layer in icon:
        path = res / "drawable" / (layer.get(namespace+"drawable").split("/")[-1]+".xml")
        assert E.parse(path).getroot().tag == "vector", path

home = (app / "kotlin/com/aistra/hail/ui/home/FrostDashboard.kt").read_text()
assert all("BifrostHeroBadge(Icons.Outlined."+x in home for x in ("AcUnit","Lock","Shield"))
assert E.parse(res / "values/strings.xml").find("string[@name='app_name']").text == "Bifrost"

primary = (app/"kotlin/com/aistra/hail/ui/lock/AppLockFragment.kt").read_text()
legacy = (lock/"features/applist/ui/MainScreen.kt").read_text()
dialog = (lock/"ui/components/AppLockCredentialDialog.kt").read_text()
master = (lock/"features/settings/ui/SettingsScreen.kt").read_text()
editor = (lock/"SingleAppLockActivity.kt").read_text()
assert all("AppLockCredentialDialog(" in x and "onVerified" in x for x in (primary, legacy, master, editor))
assert all("AddToHomeScreen" not in x and "SecureLaunchActivity.pin(" not in x and "pinProtectedShortcut(" not in x for x in (primary,legacy))
assert "confirmation === change" in primary and "confirmation = PendingLock(setOf(app.pkg), next)" in primary
assert "pendingRule == requested" in editor and "pendingRule = null" in editor
assert "pendingProtection == requested" in master and "pendingProtection = null" in master
assert "rememberSaveable" not in dialog and "SecureFlagPolicy.SecureOn" in dialog
assert "Lifecycle.Event.ON_PAUSE" in dialog and "Lifecycle.State.RESUMED" in dialog
assert "if (valid)" in dialog and "consumed = true" in dialog
assert "validatePassword(value)" in dialog and "validatePattern(value)" in dialog
print("Bifrost adaptive and monochrome vectors, three Home badges, no shortcut controls, and credential-gated rule paths verified statically.")
print("Protected-app PIN/pattern/password behavior plus Firewall and main navigation selected sources matched v14 byte for byte.")
