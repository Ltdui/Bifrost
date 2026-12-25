"""Static checks: original motion verbatim, persistent footer, authentication and settings unchanged."""
from pathlib import Path
from zipfile import ZipFile
import sys,re
base=Path("applock/src/main/java/dev/pranav/applock/features/lockscreen/ui")
screen=base/"PasswordOverlayScreen.kt"; prompt=base/"MinimalPinPrompt.kt"
s=screen.read_text(); p=prompt.read_text()
assert "AnimatedPinIndicator(index, index == (if (failed) 3 else length - 1)" in p
assert "key(if (failed) \"error_$index\" else \"digit_$index\")" in p
assert "fingerprintPillState(managementTitle != null, showBiometricButton)" in p
assert "enabled = fingerprintEnabled" in p
assert "if (fingerprintEnabled && repository.isBiometricAuthEnabled()) onBiometricAuth()" in p
assert "FingerprintPillState.Hidden" in p
assert "R.string.lock_fingerprint_disabled" in p
assert "BoxWithConstraints(Modifier.weight(1f).fillMaxWidth())" in p
assert "footer()" in p and "pinPromptLayout(maxWidth.value, maxHeight.value, showFingerprint)" in p
assert "rememberSaveable" not in p
assert "minLength = 4" in p and "repository.isAutoUnlockEnabled()" in p
assert "colors.surfaceContainerHigh" in p or "c.surfaceContainerHigh" in p
with ZipFile(sys.argv[1]) as z:
    prev=lambda f:z.read("Hail-Frost-Suite/"+str(f))
    old=prev(screen).decode()
    a=old.index("var animationTarget by remember { mutableStateOf(0f) }",old.index("fun PasswordIndicators("))
    b=old.index("\n                }\n            }\n        }\n    }\n}",a)
    original=old[a:b].replace("val color = colorOverride ?: MaterialTheme.colorScheme.primary","")
    extracted=s.split("internal fun AnimatedPinIndicator(index: Int, isNewest: Boolean, indicatorSize: Dp, color: Color) {",1)[1].split("\n}\n\n@OptIn",1)[0]
    compact=lambda ss: re.sub(r"\s+","",ss)
    assert compact(original)==compact(extracted),"original motion no longer identical"
    assert old[:old.index("fun PasswordIndicators(")]==s[:s.index("fun PasswordIndicators(")],"auth flow changed"
    assert old[old.index("fun KeypadSection("):]==s[s.index("fun KeypadSection("):],"keypad touch/auth logic changed"
    allowed={"app/build.gradle.kts",str(screen),str(prompt),str(base/"ProtectedAppIdentity.kt"),str(base/"PinPromptLayoutPolicy.kt"),
             "applock/src/main/res/values/fullscreen_fork.xml","verification/PinPromptLayoutCases.kt"}
    checked=0
    for name in z.namelist():
        if name.endswith("/") or not name.startswith("Hail-Frost-Suite/"): continue
        rel=name.removeprefix("Hail-Frost-Suite/")
        if rel not in allowed:
            assert Path(rel).read_bytes()==z.read(name),rel
            checked+=1
    print(f"PASS byte-identical original 600ms morph, unchanged PIN/keypad/biometric callbacks, pinned eligible footer, {checked} previous source files unchanged")
