"""Palette contrast and source contracts; not a device or frame timing test."""
from itertools import product
from pathlib import Path
from xml.etree.ElementTree import parse
root = Path(__file__).resolve().parents[1]
app = root / 'app/src/main/kotlin/com/aistra/hail'
lock = root / 'applock/src/main/java/dev/pranav/applock'
res = root / 'applock/src/main/res'

def rgba(value):
    n = value.strip().removeprefix('#')
    if len(n) == 6:
        n = 'FF' + n
    return [int(n[i:i+2], 16) / 255 for i in (0, 2, 4, 6)]

def luminance(color):
    return sum(w * (c / 12.92 if c <= .04045 else ((c + .055) / 1.055)**2.4)
               for c, w in zip(color[1:], (.2126, .7152, .0722)))

def contrast(a, b):
    x, y = sorted((luminance(a), luminance(b)))
    return (y + .05) / (x + .05)

def over(fg, bg):
    return [1] + [a * fg[0] + b * (1 - fg[0]) for a,b in zip(fg[1:], bg[1:])]

values = 0
for folder in ('values', 'values-night'):
    c = {e.attrib['name'].removeprefix('bf_glass_'): rgba(e.text) for e in parse(res/folder/'bifrost_glass_colors.xml').getroot()}
    bg = [c[x] for x in ('top', 'mid', 'bottom', 'surface', 'raised', 'bright')]
    assert all(x[0] == 1 for x in bg), 'PIN/backdrop and solid dialog surfaces must stay opaque'
    surfaces = bg + [over(c[a], x) for a, x in product(('card_start', 'card_end', 'nav_start', 'nav_end'), bg[:3])]
    ratios = [contrast(c[name], x) for name, x in product(('text', 'muted', 'primary'), surfaces)]
    assert min(ratios) >= 4.5, (folder, min(ratios))
    pairs = [('on_primary','primary'),('on_secondary','secondary'),('on_tertiary','tertiary'),
             ('on_primary_container','primary_container'),
             ('on_secondary_container','secondary_container'),('on_tertiary_container','tertiary_container')]
    assert min(contrast(c[a], c[b]) for a,b in pairs) >= 4.5
    values += len(ratios) + len(pairs)
    print(f'{folder}: lowest standard foreground contrast {min(ratios):.2f}:1')

main = (app/'ui/main/MainActivity.kt').read_text()
theme = (app/'ui/theme/Theme.kt').read_text()
settings = (app/'ui/settings/SettingsFragment.kt').read_text()
capsule = (app/'ui/main/FrostCapsuleMotion.kt').read_text()
pin = (lock/'features/lockscreen/ui/LockPromptBackdrop.kt').read_text()
assert 'setTheme(R.style.Theme_Hail_Glass)' in main and 'ThemeOverlay_Hail_GlassSurfaces' in main
assert 'bifrostWallpaperScheme(darkTheme)' in theme and 'bifrostGlassScheme' in theme
assert 'key = BifrostGlass.KEY' in settings and 'key = BifrostPalette.KEY' in settings
assert 'registerOnSharedPreferenceChangeListener(visualStyleChanged)' in main
assert 'key == BifrostGlass.KEY || key == BifrostPalette.KEY' in main
assert 'unregisterOnSharedPreferenceChangeListener(visualStyleChanged)' in main
assert 'R.color.bf_glass_top' in pin and 'R.color.bf_glass_bottom' in pin
assert 'override fun onBoundsChange' in capsule and 'LinearGradient' not in capsule.split('override fun draw(canvas: Canvas)', 1)[1]
assert 'drawWithCache' in (app/'ui/home/FrostDashboard.kt').read_text()
assert not any(x in (app/'ui/theme/FrostGlass.kt').read_text() for x in ('RenderEffect', 'BlurEffect', 'saveLayer'))
for page in ('firewall/FirewallFragment.kt', 'ui/lock/AppLockFragment.kt', 'ui/apps/FrostFreezeHeader.kt', 'ui/about/AboutFragment.kt', 'ui/frost/FrostDetails.kt'):
    assert 'color = frostPageColor()' in (app/page).read_text()
print(f'PASS {values} light/dark contrast checks, theme switch, shared surface, and opaque PIN sources')
