"""Packs paper-advent/export into the app's assets (assets/advent): every sprite at 2/3 size as WebP, the JSON as is."""
import json, os, glob
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, 'paper-runner', 'export')
DST = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'assets', 'runner', 'paper')
K = 2 / 3
os.makedirs(DST, exist_ok=True)
for f in glob.glob(os.path.join(DST, '*')):
    os.remove(f)
total = n = 0
for f in sorted(glob.glob(os.path.join(SRC, '*.png'))):
    name = os.path.basename(f)[:-4]
    if name in ('mock',) or name.startswith('check') or name.endswith('_sheet'):
        continue
    im = Image.open(f)
    im = im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS)
    out = os.path.join(DST, name + '.webp')
    if name == 'sky':
        im.convert('RGB').save(out, 'WEBP', quality=92, method=6)
    else:
        im.convert('RGBA').save(out, 'WEBP', quality=90, method=6)
    total += os.path.getsize(out)
    n += 1
for j in ('meta.json',):
    d = json.load(open(os.path.join(SRC, j), encoding='utf-8'))
    if j == 'pieces.json' and isinstance(d, list):
        d = {'pieces': d}
    json.dump(d, open(os.path.join(DST, j), 'w', encoding='utf-8'), ensure_ascii=False)
print(n, 'sprites,', total // 1024, 'KB')
