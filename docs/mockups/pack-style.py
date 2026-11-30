"""Packs one style's sprite export into the app's assets: python pack-style.py <export dir> <assets subfolder>
(e.g. runner-styles/export_a runner/nothing). Every PNG at 2/3 size as WebP (opaque ones without alpha), meta.json as is."""
import json, os, glob, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, sys.argv[1])
DST = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'assets', *sys.argv[2].split('/'))
K = 2 / 3
os.makedirs(DST, exist_ok=True)
for f in glob.glob(os.path.join(DST, '*.webp')):
    os.remove(f)
total = n = 0
for f in sorted(glob.glob(os.path.join(SRC, '*.png'))):
    name = os.path.basename(f)[:-4]
    if name.startswith('mock') or name.startswith('check') or name.endswith('_sheet'):
        continue
    im = Image.open(f)
    im = im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS)
    out = os.path.join(DST, name + '.webp')
    opaque = im.mode == 'RGB' or (im.mode == 'RGBA' and im.getextrema()[3][0] == 255)
    if opaque:
        im.convert('RGB').save(out, 'WEBP', quality=90, method=6)
    else:
        im.convert('RGBA').save(out, 'WEBP', quality=90, method=6)
    total += os.path.getsize(out)
    n += 1
d = json.load(open(os.path.join(SRC, 'meta.json'), encoding='utf-8'))
json.dump(d, open(os.path.join(DST, 'meta.json'), 'w', encoding='utf-8'), ensure_ascii=False)
print(n, 'sprites,', total // 1024, 'KB ->', sys.argv[2])
