"""Guard the neutral palette, not a screenshot test."""
from pathlib import Path
from xml.etree.ElementTree import parse

root = Path(__file__).resolve().parents[1] / 'applock/src/main/res'
roles = ('top', 'mid', 'bottom', 'surface', 'raised', 'bright',
         'card_start', 'card_end', 'nav_start', 'nav_end')
for folder in ('values', 'values-night'):
    colors = {x.get('name', '').removeprefix('bf_glass_'): x.text for x in
              parse(root / folder / 'bifrost_glass_colors.xml').getroot()}
    for role in roles:
        rgb = bytes.fromhex(colors[role][-6:])
        assert max(rgb) - min(rgb) <= 12, (folder, role, colors[role])
    material = {x.get('name'): x.text for x in
                parse(root.parents[3] / 'app/src/main/res' / folder / 'colors.xml').getroot()}
    for glass, m3 in (
        ('primary', 'primary'), ('on_primary', 'onPrimary'),
        ('primary_container','primaryContainer'), ('on_primary_container','onPrimaryContainer'),
        ('secondary', 'secondary'), ('on_secondary', 'onSecondary'),
        ('secondary_container', 'secondaryContainer'), ('on_secondary_container','onSecondaryContainer'),
        ('tertiary', 'tertiary'), ('on_tertiary', 'onTertiary'),
        ('tertiary_container', 'tertiaryContainer'), ('on_tertiary_container', 'onTertiaryContainer'),
    ):
        assert colors[glass] == material['md_theme_' + m3], (folder, glass)
    for role in ('card_start', 'card_end', 'nav_start', 'nav_end', 'border'):
        value = colors[role]
        assert len(value) == 9 and 0 < int(value[1:3], 16) < 255, (folder, role, value)
print('PASS low-chroma Glass palette and translucency; Material control and fill colors match')
