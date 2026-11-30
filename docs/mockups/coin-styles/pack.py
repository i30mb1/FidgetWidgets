"""Packs coin-styles/<style>/export into the app's assets (assets/coin/<style>): sprites at 2/3 size as WebP."""
import json, os, glob, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
K = 2 / 3
for style in sys.argv[1:] or ['paper', 'nothing']:
    src = os.path.join(HERE, style, 'export')
    dst = os.path.join(HERE, '..', '..', '..', 'app', 'src', 'main', 'assets', 'coin', style)
    os.makedirs(dst, exist_ok=True)
    total = 0
    names = ['bg', 'shadow', 'edge', 'glasses'] + ['turn_%02d' % i for i in range(24)]
    for n in names:
        f = os.path.join(src, n + '.png')
        if not os.path.exists(f):
            print(style, 'MISSING', n); continue
        im = Image.open(f)
        im = im.resize((max(1, round(im.width * K)), max(1, round(im.height * K))), Image.LANCZOS)
        out = os.path.join(dst, n + '.webp')
        if n == 'bg':
            im.convert('RGB').save(out, 'WEBP', quality=92, method=6)
        else:
            im.convert('RGBA').save(out, 'WEBP', quality=92, method=6)
        total += os.path.getsize(out)
    meta = json.load(open(os.path.join(src, 'meta.json'), encoding='utf-8'))
    json.dump(meta, open(os.path.join(dst, 'meta.json'), 'w', encoding='utf-8'))
    print(style, total // 1024, 'KB', meta)
