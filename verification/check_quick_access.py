"""Validate source-level Android registration and navigation-only quick access."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1] / 'app/src/main'
pkg = root / 'kotlin/com/aistra/hail'
key = '{http://schemas.android.com/apk/res/android}'
app = ET.parse(root / 'AndroidManifest.xml').getroot().find('application')
tiles = {x.get(key+'name'): x for x in app.findall('service')}
widget = next(x for x in app.findall('receiver') if x.get(key+'name') == '.receiver.SuiteAccessWidget')
assert widget.get(key+'exported') == 'false'
assert '.services.QSTileService' in tiles
tile_src = (pkg / 'services/SuiteEntryTileService.kt').read_text()
widget_src = (pkg / 'receiver/SuiteAccessWidget.kt').read_text()
route = (pkg / 'ui/main/MainActivity.kt').read_text()
intents = (pkg / 'utils/SuiteEntrypoints.kt').read_text()
assert all(a in tile_src for a in ['Tile.STATE_INACTIVE', 'unlockAndRun', 'startActivityAndCollapse'])
assert 'FLAG_IMMUTABLE' in intents and 'MainActivity::class.java' in intents
assert 'if (!entryAllowed' in route and 'onAuthenticationSucceeded' in route
assert not any(x in tile_src+widget_src for x in ['setFrozen', 'setEnabled', 'removeRules', 'addLocked'])
for dest, tile, nav in [('FREEZE', 'Freeze', 'apps'), ('FIREWALL', 'Firewall', 'firewall'), ('APP_LOCK', 'AppLock', 'app_lock')]:
    key_name = 'OPEN_' + dest
    service = tiles['.services.Open'+tile+'TileService']
    assert service.get(key+'permission') == 'android.permission.BIND_QUICK_SETTINGS_TILE'
    assert f'SuiteEntrypoints.{key_name}' in tile_src and f'SuiteEntrypoints.{key_name}' in widget_src
    assert f'SuiteEntrypoints.{key_name} -> R.id.nav_{nav}' in route
    assert 'com.aistra.hail.action.'+key_name in intents
print('PASS quick access registration, neutral tiles, immutable intents, and gated routes')
