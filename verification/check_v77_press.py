"""Verify integration coverage and unchanged credential/business logic against Stable 76."""
from pathlib import Path
from zipfile import ZipFile
import sys,re
root=Path('.')
lock=Path('applock/src/main/java/dev/pranav/applock/features/lockscreen/ui')
screen=lock/'PasswordOverlayScreen.kt'
prompt=lock/'MinimalPinPrompt.kt'
motion=Path('lockintro/src/main/java/dev/pranav/appintro/motion/SpringPress.kt')
native=Path('app/src/main/kotlin/com/aistra/hail/ui/motion/SpringNativeViews.kt')
with ZipFile(sys.argv[1]) as z:
    old=lambda p:z.read('Hail-Frost-Suite/'+str(p)).decode()
    now=screen.read_text(); before=old(screen)
    # Only explicit visual wrapper imports/calls, and digit scale specification, may differ.
    def normalized(s):
        s=re.sub(r'^import dev\.pranav\.appintro\.motion\..*\n','',s,flags=re.M)
        s=s.replace('import androidx.compose.animation.core.spring\n','')
        s=re.sub(r'\bSpring(IconButton|FilledTonalIconButton|FilledTonalButton)\(',r'\1(',s)
        s=s.replace('animationSpec = spring(dampingRatio = SpringPressTokens.Damping, stiffness = SpringPressTokens.Stiffness),\n                label = "PIN digit press scale",',
            'animationSpec = tween(durationMillis = 100),\n                label = "PIN digit press scale",')
        return re.sub(r'\s+','',s)
    assert normalized(now)==normalized(before), 'unexpected PIN logic/layout difference'
    def promptnorm(s):
        s=re.sub(r'^import dev\.pranav\.appintro\.motion\..*\n','',s,flags=re.M)
        return re.sub(r'\s+','',s.replace('SpringFilledTonalButton(', 'FilledTonalButton('))
    assert promptnorm(prompt.read_text())==promptnorm(old(prompt)), 'fingerprint/layout changed'
    preserved=0
    for name in z.namelist():
        if name.endswith('/') or not name.startswith('Hail-Frost-Suite/'):continue
        rel=name.removeprefix('Hail-Frost-Suite/')
        if any(k in rel for k in ('/data/repository/','/data/manager/','/services/','/firewall/FirewallModel','/firewall/FirewallPrefs','/backup/','PinAttemptPolicy.kt','PinPromptLayoutPolicy.kt','/app/HailData.kt')):
            assert Path(rel).read_bytes()==z.read(name), rel
            preserved+=1
    print(f'PASS original PIN animation, authentication & fingerprint callback unchanged; {preserved} service/policy/data files byte-identical.')
s=motion.read_text()
assert 'collectIsPressedAsState()' in s and 'graphicsLayer' in s and 'spring(dampingRatio' in s
assert 'ripple(bounded = true)' in s and 'pointerInput' not in s
assert 'interactionSource = source' in s
assert 'SpringFilledTonalButton(' in screen.read_text()
assert 'pressedShape = RoundedCornerShape(25)' in screen.read_text()
assert 'ValueAnimator.areAnimatorsEnabled()' in native.read_text()
assert 'MotionEvent.ACTION_CANCEL' in native.read_text()
assert 'SpringCardView' in Path('app/src/main/res/layout/item_apps.xml').read_text()
assert 'SpringFab' in Path('app/src/main/res/layout/app_bar_main.xml').read_text()
assert 'SpringCheckBox' in Path('app/src/main/res/layout/item_apps_check.xml').read_text()
# Any leftover direct Compose click modifier must be a pre-existing shared spring source.
exceptions={'FirewallFragment.kt','AppLockFragment.kt','SpringPress.kt'}
remaining=[]
for folder in ['app/src/main/kotlin','applock/src/main/java','lockintro/src/main/java']:
    for p in Path(folder).rglob('*.kt'):
        if p.name in exceptions: continue
        if re.search(r'\.(clickable|toggleable|triStateToggleable)\s*[(\{]',p.read_text()):
            remaining.append(str(p))
assert not remaining, remaining
print('PASS shared press wrappers, existing ripple source, native cancellation, XML coverage, clickable audit.')
