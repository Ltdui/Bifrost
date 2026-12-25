"""Source integration checks; live Android overlay and visual refresh require a device."""
from pathlib import Path
from xml.etree.ElementTree import parse

root = Path(__file__).resolve().parents[1]
host = root / "app/src/main/kotlin/com/aistra/hail"
lock = root / "applock/src/main/java/dev/pranav/applock"
lock_ui = lock / "features/lockscreen/ui"

def read(path):
    return path.read_text()

policy = read(lock / "ui/theme/BifrostPalette.kt")
assert 'KEY = "frost_dynamic_color"' in policy and "DEFAULT = true" in policy
assert "getBoolean(KEY, DEFAULT)" in policy and "VERSION_CODES.S" in policy
assert "dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)" in policy
settings = read(host / "ui/settings/SettingsFragment.kt")
setting = settings.split("key = BifrostPalette.KEY")[1].split("SettingsDivider()")[0]
assert "defaultValue = BifrostPalette.DEFAULT" in setting and "enabled = !isGlass" not in setting

for path in (host / "ui/theme/Theme.kt", lock / "ui/theme/Theme.kt"):
    theme = read(path)
    assert "bifrostWallpaperScheme(darkTheme)" in theme
    assert "bifrostGlassScheme(colorScheme, wallpaper != null)" in theme
    assert "LocalBifrostWallpaperColors provides (wallpaper != null)" in theme

main = read(host / "ui/main/MainActivity.kt")
assert "BifrostPalette.enabled(this)" in main
assert "ThemeOverlay_Material3_DynamicColors_DayNight" in main
assert main.index("ThemeOverlay_Material3_DynamicColors_DayNight") < main.index("ThemeOverlay_Hail_GlassSurfaces")
assert "key == BifrostPalette.KEY" in main
theme_xml = parse(root / "app/src/main/res/values/bifrost_glass.xml").getroot()
glass_surfaces = theme_xml.find("./style[@name='ThemeOverlay.Hail.GlassSurfaces']")
assert glass_surfaces is not None
assert all(item.attrib["name"] not in {"colorPrimary", "colorOnPrimary", "colorPrimaryContainer",
                                      "colorSecondary", "colorTertiary"} for item in glass_surfaces)
sc = read(lock / "ui/theme/BifrostGlass.kt")
for role in ("primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "secondary", "onSecondary",
             "secondaryContainer", "onSecondaryContainer", "tertiary", "onTertiary", "tertiaryContainer",
             "onTertiaryContainer", "surfaceTint"):
    assert f"{role} = if (wallpaper) base.{role} else" in sc

backdrop = read(lock_ui / "LockPromptBackdrop.kt")
assert "wallpaper -> palette.surface" in backdrop and "wallpaper -> palette.surfaceContainer" in backdrop
assert "glass -> colorResource(R.color.bf_glass_top)" in backdrop
for path in (lock_ui / "PasswordOverlayScreen.kt", lock_ui / "LockScreenOverlayManager.kt",
             lock / "ui/components/AppLockCredentialDialog.kt"):
    assert "lockPromptWindowColor(" in read(path)
keypad = read(lock_ui / "PasswordOverlayScreen.kt").split("fun KeypadRow(")[1]
assert "lerp(base, palette.primaryContainer, 0.45f)" in keypad
assert "calculateContrast" in keypad and ">= 4.5" in keypad
assert "onPrimaryContainer" in keypad and "onSecondaryContainer" in keypad

print("PASS wallpaper preference, both themes, native overlay order, shared color roles, PIN routes and contrast guard")
