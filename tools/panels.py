"""Render a self-contained GUI preview from test snapshots. No external images or network calls."""
import json
from pathlib import Path
root = Path(__file__).resolve().parents[1]
src = root / 'build/panels.json'
if not src.is_file():
    raise SystemExit('Run python build.py --test first')
data = json.loads(src.read_text(encoding="utf-8"))
for key, screen in data.items():
    for i, dest in screen['to'].items():
        assert i in screen['slots'] and dest in data and screen['slots'][i]['action'], (key,i,dest)
html = (root / 'tools/panels.html').read_text(encoding='utf-8')
for marker,ext in [('__WATCH_STYLE__','css'),('__WATCH_HTML__','html'),('__WATCH_JS__','js')]:
    assert html.count(marker)==1
    html=html.replace(marker,(root/'tools'/('watch.'+ext)).read_text(encoding='utf-8'))
assert html.count('__PANELS__') == 1
body = json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
out = root / 'build/TinyWorkshop-panels.html'
out.write_text(html.replace('__PANELS__',body),encoding='utf-8',newline='\n')
print(f'{len(data)} panels -> {out.name}')
