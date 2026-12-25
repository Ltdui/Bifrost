"""Static visual and runtime-guard contracts; not an Android runtime test."""
from pathlib import Path
from zipfile import ZipFile
import re,sys
from xml.etree import ElementTree as ET
root=Path("app/src/main/kotlin/com/aistra/hail")
lock=Path("applock/src/main/java/dev/pranav/applock")
ui=lock/"features/lockscreen/ui"
prompt=(ui/"MinimalPinPrompt.kt").read_text()
assert "FontFamily.SansSerif" in prompt and "ProtectedAppIdentity" in prompt
assert "MaskedPinDots(password.value.length, failed)" in prompt
assert "showBiometricButton && managementTitle == null" in prompt and "onClick = onBiometricAuth" in prompt
assert "minLength = 4" in prompt and "repository.isAutoUnlockEnabled()" in prompt
assert "onPinAttempt?.invoke(password.value)" in prompt and "showBiometricButton = false" in prompt
assert "rememberSaveable" not in prompt
assert "verticalScroll" in prompt and "pinPromptLayout" in prompt
assert "pillLayout = true" in prompt and "buttonHeightOverride = keyHeight" in prompt
identity=(ui/"ProtectedAppIdentity.kt").read_text()
assert "withContext(Dispatchers.IO)" in identity and "packageName, iconPixels" in identity
assert "Icons.Outlined.VerifiedUser" in identity and "FontFamily.SansSerif" in identity
header=(root/"ui/apps/FrostFreezeHeader.kt").read_text()
title=header.split("if (!state.searchOpen) {",1)[1].split("} else OutlinedTextField",1)[0]
assert "UnifiedColumnIcons()" in title
assert header.count("UnifiedColumnIcons()")==2
assert "maxLines = 2, overflow = TextOverflow.Ellipsis" in header
a="{http://schemas.android.com/apk/res/android}"
row=ET.parse("app/src/main/res/layout/item_apps.xml").getroot()
package=next(x for x in row.iter() if x.get(a+"id")=="@+id/app_desc")
assert package.get(a+"maxLines")=="1" and package.get(a+"ellipsize")=="middle"
assert len(row.findall(".//com.aistra.hail.ui.apps.UnifiedControlView"))==3
ctrl=(root/"ui/apps/UnifiedControlView.kt").read_text()
assert "canvas.drawArc" in ctrl and "ValueAnimator.areAnimatorsEnabled()" in ctrl
assert "animateWorking" in ctrl
adapter=(root/"ui/apps/AppsAdapter.kt").read_text()
assert "adapter.busyFeature == type" in adapter and "working && adapter.busy.size == 1" in adapter
apps=(root/"ui/apps/AppsFragment.kt").read_text()
assert "model.result.value?.let { warm ->" in apps and "appsAdapter.submitList(warm.rows)" in apps
assert "managementRequestCurrent" in apps and "AppLockCredentialDialog" in apps
home=(root/"ui/home/PagerFragment.kt").read_text()
assert home.index("seedWarmHome(currentWarmKey())")<home.index("val dashboardAdapter")
assert "homeProjectionDecision" in home and "HomeProjectionDecision.ReusePresentation" in home
assert "app.reconcileAutoFreezeFromHome()" in home
assert "submittedHomeRows != filtered" in home
assert "homeMetadataCatalog === request.catalog" in home
assert "IntrinsicSize.Min" not in (root/"ui/home/FrostDashboard.kt").read_text()
with ZipFile(sys.argv[1]) as z:
    prev=lambda p:z.read("Hail-Frost-Suite/"+str(p))
    old=prev(ui/"PasswordOverlayScreen.kt").decode()
    new=(ui/"PasswordOverlayScreen.kt").read_text()
    # The complete real authentication Activity is byte identical (except one visual sp import).
    assert old.split("open class PasswordOverlayActivity",1)[1].split("@OptIn(ExperimentalMaterial3ExpressiveApi",1)[0] == new.split("open class PasswordOverlayActivity",1)[1].split("@OptIn(ExperimentalMaterial3ExpressiveApi",1)[0]
    # Existing input and submit/validate logic is byte identical.
    assert old.split("private fun addDigitToPassword",1)[1].split("fun KeypadRow",1)[0] == new.split("private fun addDigitToPassword",1)[1].split("fun KeypadRow",1)[0]
    kal=lambda s:s.split("val digitFill =",1)[1].split("// Retain the original",1)[0]
    assert kal(old)==kal(new), "keypad palette changed"
    allowed={str(ui/"MinimalPinPrompt.kt"),str(ui/"ProtectedAppIdentity.kt"),str(ui/"PasswordOverlayScreen.kt"),"applock/src/main/res/values/fullscreen_fork.xml"}
    checked=0
    for name in z.namelist():
        if name.endswith("/") or not name.startswith("Hail-Frost-Suite/"): continue
        rel=name.removeprefix("Hail-Frost-Suite/")
        if rel not in allowed and rel.startswith(("applock/","lockhidden/","lockintro/","lockpattern/",
            "app/src/main/kotlin/com/aistra/hail/backup/","app/src/main/kotlin/com/aistra/hail/app/",
            "app/src/main/kotlin/com/aistra/hail/firewall/","app/src/main/kotlin/com/aistra/hail/utils/InstalledAppsRepository.kt",
            "app/src/main/kotlin/com/aistra/hail/utils/AppIconCache.kt","app/src/main/kotlin/com/aistra/hail/ui/main/",
            "app/src/main/res/navigation/","app/src/main/res/layout/activity_main.xml")):
            assert Path(rel).read_bytes()==z.read(name),rel
            checked+=1
    print(f"PASS new layout and control wiring, existing keypad palette/validation, {checked} unchanged security/cache/navigation source files")
