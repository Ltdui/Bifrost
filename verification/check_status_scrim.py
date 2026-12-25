from pathlib import Path

src = Path(__file__).resolve().parents[1] / 'app/src/main/kotlin/com/aistra/hail/ui'
main = (src / 'main/MainActivity.kt').read_text()
edge = (src / 'main/FrostEdgeContent.kt').read_text()
settings = (src / 'settings/SettingsFragment.kt').read_text()
mobile = main.split('private fun placeStatusInset()', 1)[1].split('var usesNavigationRail', 1)[0]
assert all(direction in mobile for direction in ['R.id.nav_home', 'R.id.nav_settings',
    'R.id.nav_apps', 'R.id.nav_firewall', 'R.id.nav_app_lock'])
assert 'insetInToolbar || insetInPage) 0 else statusInset' in mobile
assert 'outlineProvider = null' in main and 'height = if (top > 0) top + statusFadeTail else 0' in main
assert 'WindowInsets.statusBars.union(WindowInsets.displayCutout)' in edge
assert 'padding(top = frostTopHeaderSpace())' in (src / 'main/FrostCollapsingHeader.kt').read_text()
assert 'padding(top = frostTopHeaderSpace())' in (src / 'apps/AppsFragment.kt').read_text()
assert '.nestedScroll(rememberNestedScrollInteropConnection())' in settings
assert 'hide(WindowInsetsCompat' not in main
assert 'LinearGradient' in (src / 'main/FrostStatusScrim.kt').read_text()
print('PASS shadowless status fade, movable top inset, and visible system bars')
