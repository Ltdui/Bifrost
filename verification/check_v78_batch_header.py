from pathlib import Path
from zipfile import ZipFile
import sys
app = Path('app/src/main/kotlin/com/aistra/hail/ui/apps')
header = (app/'FrostFreezeHeader.kt').read_text()
frag = (app/'AppsFragment.kt').read_text()
assert header.index('SpringIconButton(onClick = ::toggleSearch)') < header.index('SpringIconButton(onClick = onSelectShown') < header.index('SpringIconButton(onClick = { hideKeyboard(); onSelect() }')
assert 'if (!state.searchOpen || selecting)' in header and 'if (state.searchOpen) OutlinedTextField' in header
assert 'BatchFeatureIcons(enabled = state.selected > 0' in header
assert 'R.string.suite_selected_count' in header
assert 'R.string.suite_select_visible' not in header and 'R.string.frost_apps_batch' not in header
assert all(f'onAction(UnifiedFeature.{f})' in header for f in ('Freeze','Lock','Network'))
assert header.count('Modifier.size(48.dp)') >= 4
assert 'BatchFeatureAction.EnableLock -> lock(packages, true)' in frag
assert 'BatchFeatureAction.DisableLock -> lock(packages, false)' in frag
assert 'BatchFeatureAction.NetworkOptions -> openNetworkBatch(packages)' in frag
assert 'MENU_BATCH_MORE -> { openMoreBatch(); true }' in frag
assert 'batchMenuCurrent(model.mode == FrostAppsMode.Batch, model.batchPackages, packages)' in frag
assert 'toggleShownBatchSelection(model.batchPackages, shown)' in frag
with ZipFile(sys.argv[1]) as z:
    old = z.read('Hail-Frost-Suite/'+str(app/'AppsFragment.kt')).decode()
    # Freeze/unfreeze, actual lock verification, networking, security handlers and credential dialog unchanged.
    assert old[old.index('    private fun canEdit()'):old.index('    internal fun consumeDashboardFilter()')] == frag[frag.index('    private fun canEdit()'):frag.index('    internal fun consumeDashboardFilter()')]
    assert old[old.index('                    pendingLock.value?.let'):old.index('        model.ruleStatus.observe')] == frag[frag.index('                    pendingLock.value?.let'):frag.index('        model.ruleStatus.observe')]
    allowed={'app/build.gradle.kts',str(app/'AppsFragment.kt'),str(app/'FrostFreezeHeader.kt'),str(app/'UnifiedRowPolicy.kt'),'app/src/main/res/values/unified_apps.xml','app/src/main/res/values/themes.xml','app/src/main/kotlin/com/aistra/hail/ui/home/PagerFragment.kt'}
    homepath = 'app/src/main/kotlin/com/aistra/hail/ui/home/PagerFragment.kt'
    oldhome = z.read('Hail-Frost-Suite/'+homepath).decode()
    home = Path(homepath).read_text()
    assert oldhome[:oldhome.index('                val result = Snackbar.make(activity.fab,\n                    getString(if (undo)')] == home[:home.index('                // No persistent white success snackbar.')]
    assert oldhome[oldhome.index('            } finally {', oldhome.index('                val result = Snackbar.make(activity.fab,\n                    getString(if (undo)')):] == home[home.index('            } finally {', home.index('                // No persistent white success snackbar.')):]
    assert 'if (unsuccessful > 0)' in home and 'HUI.showToast' in home
    assert 'android:contextPopupMenuStyle' in Path('app/src/main/res/values/themes.xml').read_text()
    assert 'android:radius="20dp"' in Path('app/src/main/res/drawable/frost_context_menu_background.xml').read_text()
    allowed.update({
        'app/src/main/kotlin/com/aistra/hail/ui/theme/Theme.kt',
        'applock/src/main/java/dev/pranav/applock/ui/theme/Theme.kt',
        'lockintro/src/main/java/dev/pranav/appintro/motion/SpringPress.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/settings/SpringPreferences.kt',
        'applock/src/main/java/dev/pranav/applock/features/settings/ui/SettingsScreen.kt',
        'applock/src/main/java/dev/pranav/applock/features/applist/ui/MainScreen.kt',
        'app/src/main/kotlin/com/aistra/hail/firewall/FirewallFragment.kt',
        'app/src/main/kotlin/com/aistra/hail/ui/frost/FrostDetails.kt',
    })
    for theme in ('app/src/main/kotlin/com/aistra/hail/ui/theme/Theme.kt','applock/src/main/java/dev/pranav/applock/ui/theme/Theme.kt'):
        assert 'shapes = ByfrostShapes' in Path(theme).read_text()
    shapes = Path('lockintro/src/main/java/dev/pranav/appintro/theme/ByfrostShapes.kt').read_text()
    for size in (16,18,20,24,28,36): assert f'RoundedCornerShape({size}.dp)' in shapes
    assert 'shape = RoundedCornerShape(50), interactionSource = source' in Path('lockintro/src/main/java/dev/pranav/appintro/motion/SpringPress.kt').read_text()
    assert 'shape = RoundedCornerShape(20.dp)' in Path('app/src/main/kotlin/com/aistra/hail/ui/settings/SpringPreferences.kt').read_text()
    theme = Path('app/src/main/res/values/themes.xml').read_text()
    assert 'Widget.Hail.RoundedOverflowMenu' in theme and 'Widget.Hail.RoundedPopupMenu' in theme
    # Explicit PIN prompt and route motion must remain byte identical, even when shared default corners change.
    checked=0
    for name in z.namelist():
        if name.endswith('/') or not name.startswith('Hail-Frost-Suite/'): continue
        rel=name.removeprefix('Hail-Frost-Suite/')
        if rel not in allowed:
            assert Path(rel).read_bytes()==z.read(name),rel
            checked+=1
    print(f'PASS batch header routing, security and operations byte-identical, {checked} existing files unchanged.')
