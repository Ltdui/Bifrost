"""Assert batch-only visibility and exact preservation of every unrelated v81 source file."""
from pathlib import Path
import sys, zipfile, re
root=Path(__file__).resolve().parents[1]
A='app/src/main/kotlin/com/aistra/hail/ui/apps/'
if len(sys.argv) > 1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        old={n.split('/',1)[1]:z.read(n) for n in z.namelist() if not n.endswith('/')}
    changed={p for p,v in old.items() if (root/p).read_bytes()!=v}
    expected={'app/build.gradle.kts',A+'FrostFreezeHeader.kt',A+'UnifiedRowPolicy.kt','verification/BatchHeaderCases.kt','verification/check_v81_security.py','verification/run_policy_checks.sh','app/src/main/kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt'}
    assert changed==expected,(changed-expected,expected-changed)
    print(f'PASS {len(old)-len(changed)} v81 files byte-identical; {len(changed)} targeted changes.')
s=(root/(A+'FrostFreezeHeader.kt')).read_text()
assert 'UnifiedColumnIcons' not in s
assert 'if (showBatchHeaderActions(selecting, state.selected)) {' in s
assert 'BatchFeatureIcons(feature = state.feature, enabled = state.selected > 0' in s
assert 'val selecting = state.mode == FrostAppsMode.Batch' in s
assert s.count('BatchFeatureIcons(')==2
assert 'AppsFilterRail(state, onKind, onState, onInternetOnly)' in s
assert 'SpringIconButton(onClick = onSelectShown' in s
assert 'if (!state.searchOpen || selecting)' in s
policy=(root/(A+'UnifiedRowPolicy.kt')).read_text()
assert 'batch && selectedCount > 0' in policy
assert int(re.search(r"versionCode\s*=\s*(\d+)", (root/'app/build.gradle.kts').read_text()).group(1)) >= 82
print('PASS no browse legend, no empty batch actions, preserved filter/selection wiring.')

# The enclosing canvas is not a Surface, so do not inherit Compose's default black.
heading=(root/'app/src/main/kotlin/com/aistra/hail/ui/settings/SettingsFragment.kt').read_text().split('private fun SettingsHeading()',1)[1].split('private fun FirewallSettings()',1)[0].split('private fun SettingsGroup(',1)[0]
assert 'val headingColor = MaterialTheme.colorScheme.onBackground' in heading
assert 'CompositionLocalProvider(LocalContentColor provides headingColor)' in heading
assert 'color = headingColor' in heading and heading.count('tint = headingColor') == 3
# Both theme resource palettes use a contrasting foreground/background pair.
import xml.etree.ElementTree as ET
def relative_luminance(rgb):
    channels=[int(rgb.lstrip('#')[i:i+2],16)/255 for i in (0,2,4)]
    linear=[x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4 for x in channels]
    return sum(a*b for a,b in zip(linear,[.2126,.7152,.0722]))
for values in ('values','values-night'):
    colors={e.get('name'):e.text.strip() for e in ET.parse(root/'app/src/main/res'/values/'colors.xml').getroot().findall('color')}
    fg,bg=sorted([relative_luminance(colors['md_theme_onBackground']),relative_luminance(colors['md_theme_surface'])])
    contrast=(bg+.05)/(fg+.05)
    assert contrast>=4.5,(values,contrast)
    print(f'PASS {values} header foreground contrast {contrast:.2f}:1 (static palette)')
    glass={e.get('name'):e.text.strip() for e in ET.parse(root/'applock/src/main/res'/values/'bifrost_glass_colors.xml').getroot().findall('color')}
    contrasts=[]
    for stop in ('bf_glass_top','bf_glass_mid','bf_glass_bottom'):
        fg,bg=sorted([relative_luminance(glass['bf_glass_text']),relative_luminance(glass[stop])])
        contrasts.append((bg+.05)/(fg+.05))
    assert min(contrasts)>=4.5,(values,contrasts)
    print(f'PASS {values} glass header foreground contrast {min(contrasts):.2f}:1 or better across stops')
print('PASS explicit theme-aware masthead title and all three action tints.')
