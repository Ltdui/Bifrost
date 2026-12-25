from pathlib import Path
from zipfile import ZipFile
import re, sys
app=Path('app/src/main/kotlin/com/aistra/hail/ui/apps')
header=app/'FrostFreezeHeader.kt'
rail=app/'AppsFilterRail.kt'
h=header.read_text(); r=rail.read_text()
assert 'AppsFilterRail(state, onKind, onState, onInternetOnly)' in h
assert 'LazyRow(' not in h
assert r.index('Row(Modifier.horizontalScroll(kindScroll)') < r.index('Box(Modifier.width(11.dp)') < r.index('LazyRow(')
assert 'rememberScrollState()' in r and 'rememberLazyListState()' in r
assert 'Modifier.width(1.dp).height(34.dp)' in r
assert 'pinnedKindCap(available)' in r
assert 'placeRelative(kinds.width + separator.width' in r
assert 'CompositingStrategy.Offscreen' in r and 'BlendMode.DstIn' in r
assert 'if (edge.width > 0f && state.canScrollBackward)' in r
assert r.count('SpringFilterChip(')==10
assert r.count('Layout(')==1
with ZipFile(sys.argv[1]) as z:
    old=z.read('Hail-Frost-Suite/'+str(header)).decode()
    # Exactly the original 10 chip predicates, labels and callbacks (no selection changes).
    get=lambda s: sorted(re.findall(r'SpringFilterChip\(([^\n]*?)\)\s*(?:\}|\n)',s))
    assert get(old)==get(r),(get(old),get(r))
    a=old.index('            LazyRow(contentPadding =')
    b=old.index('            if (state.mode == FrostAppsMode.Browse)',a)
    expected=old[:a]+'            AppsFilterRail(state, onKind, onState, onInternetOnly)\n'+old[b:]
    expected=expected.replace('import dev.pranav.appintro.motion.SpringFilterChip\n','').replace('import androidx.compose.foundation.lazy.LazyRow\n','')
    assert h==expected
    unchanged=0
    for n in z.namelist():
        if n.endswith('/') or not n.startswith('Hail-Frost-Suite/'):continue
        p=n.removeprefix('Hail-Frost-Suite/')
        if p not in ('app/build.gradle.kts',str(header)):
            assert Path(p).read_bytes()==z.read(n),p
            unchanged+=1
    print(f'PASS split rail and all 10 filter callbacks, {unchanged} existing files byte-identical.')
