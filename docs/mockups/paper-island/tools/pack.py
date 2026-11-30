"""Packs export/ into the app's assets: sprites at 2/3 size (1040 px wide frame) as WebP."""
import json, os, glob
from PIL import Image

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(HERE, 'export')
DST = os.path.join(HERE, '..', '..', '..', 'app', 'src', 'main', 'assets', 'island')
K = 2 / 3
os.makedirs(DST, exist_ok=True)
for f in glob.glob(os.path.join(DST, '*')):
    os.remove(f)
meta = json.load(open(os.path.join(SRC, 'pieces.json'), encoding='utf-8'))
pieces = meta['pieces'] if isinstance(meta, dict) else meta
total = 0
for name in sorted(os.listdir(SRC)):
    if not name.endswith('.png'):
        continue
    im = Image.open(os.path.join(SRC, name))
    im = im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS)
    out = os.path.join(DST, name[:-4] + '.webp')
    if name == 'ground.png':
        im.convert('RGB').save(out, 'WEBP', quality=92, method=6)
    else:
        im.save(out, 'WEBP', quality=92, method=6, exact=False)
    total += os.path.getsize(out)
LIFE = os.path.join(SRC, 'life')
if os.path.isdir(LIFE):
    for name in sorted(os.listdir(LIFE)):
        if not name.endswith('.png'):
            continue
        im = Image.open(os.path.join(LIFE, name))
        im = im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS)
        out = os.path.join(DST, 'life_' + name[:-4] + '.webp')
        im.save(out, 'WEBP', quality=92, method=6, exact=False)
        total += os.path.getsize(out)
json.dump({'width': 1560, 'pitch': 43, 'pieces': pieces}, open(os.path.join(DST, 'pieces.json'), 'w', encoding='utf-8'), ensure_ascii=False)
print(len(pieces), 'pieces,', total // 1024, 'KB')
print(json.dumps(pieces[10], ensure_ascii=False))
