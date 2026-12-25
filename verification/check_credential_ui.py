"""Verify reuse of the existing full-screen PIN UI and preservation of runtime enforcement."""
from pathlib import Path
from zipfile import ZipFile
import sys
import re

base=Path("applock/src/main/java/dev/pranav/applock")
ui=(base/"ui/components/AppLockCredentialDialog.kt").read_text()
for token in ("LockPromptBackdrop", "usePlatformDefaultWidth = false", "SecureFlagPolicy.SecureOn", "Lifecycle.Event.ON_PAUSE", "Lifecycle.State.RESUMED", "showBiometricButton = false", "dismissOnBackPress = true", "AppLockTheme"):
    assert token in ui, token
assert "PinPasswordOverlayScreen(" in ui or "MinimalPinPrompt(" in ui
assert "rememberSaveable" not in ui
assert "onDismissRequest" in ui
with ZipFile(sys.argv[1]) as prior:
    for f in (
        base/"services/AppLockManager.kt",
        base/"features/settings/ui/SettingsScreen.kt",
        base/"SingleAppLockActivity.kt",
    ):
        assert f.read_bytes()==prior.read("Hail-Frost-Suite/"+f.as_posix()), f
    screen = base/"features/lockscreen/ui/PasswordOverlayScreen.kt"
    previous = prior.read("Hail-Frost-Suite/"+screen.as_posix()).decode()
    current = screen.read_text()
    def guard_code(source):
        # v19 changes only imports and the opaque window styling branch.
        source = re.sub(r'^import (dev\.pranav\.applock\.ui\.theme\.BifrostGlass|android\.graphics\.drawable\.ColorDrawable)\s*$', '', source, flags=re.M)
        source = re.sub(r'        if \(BifrostGlass\.enabled\(this\)\) \{\n[^\n]*\n        \}\n', '', source)
        return tuple(line for line in source.splitlines() if line.strip())
    assert guard_code(current) == guard_code(previous), "auth logic changed"
print("Full-width, secure rule-confirmation UI shares the app-lock keypad; existing app enforcement and settings callers are unchanged.")
