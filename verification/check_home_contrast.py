from pathlib import Path
import xml.etree.ElementTree as ET

def roles(path):
    data = {}
    for f in Path(path).glob("*.xml"):
        for e in ET.parse(f).getroot().findall("color"):
            if e.text and e.text.strip().startswith("#"):
                data[e.get("name")] = e.text.strip()
    return data

def luminance(hex_rgb):
    h = hex_rgb[1:][-6:]
    c = [int(h[i:i+2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x < 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return sum(x * y for x, y in zip(c, (0.2126, 0.7152, 0.0722)))

def check(label, data, pairs):
    results = []
    for a, b in pairs:
        x, y = sorted((luminance(data[a]), luminance(data[b])))
        results.append((y + 0.05) / (x + 0.05))
    assert min(results) >= 4.5, (label, results)
    print(f"{label}: {len(results)} static role pairs >=4.5:1 (lowest {min(results):.2f}:1)")

for night in ("", "-night"):
    m = roles("app/src/main/res/values" + night)
    pairs = [("on" + x.title()[0] + x[1:], x) for x in ("primary", "primaryContainer", "secondaryContainer", "tertiaryContainer")]
    pairs += [("onSurface", "surface"), ("onSurface", "surfaceContainerHigh"), ("onSurfaceVariant", "surfaceContainerHigh")]
    check("Material " + (night or "light"), m, [("md_theme_" + a, "md_theme_" + b) for a,b in pairs])
    g = roles("applock/src/main/res/values")
    if night: g.update(roles("applock/src/main/res/values-night"))
    pairs = [("on_" + x, x) for x in ("primary", "primary_container", "secondary_container", "tertiary_container")]
    pairs += [("text", x) for x in ("top", "bottom", "raised")] + [("muted", "raised")]
    check("Glass " + (night or "light"), g, [("bf_glass_" + a, "bf_glass_" + b) for a,b in pairs])
