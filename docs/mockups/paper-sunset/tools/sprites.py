"""Cut the sun and the moon out of their black / white renders (raw/sprites_*, raw/moon_*) into straight-alpha PNGs.

  A = 1 - (W - B) / (W0 - B0)      the card over a flat white and a flat black backdrop through the same lens
  rgb = B / A                      the card's own colour (over black it is premultiplied)
Writes export/sun.png, export/moon.png and export/sprites.json (each sprite's box in frame pixels, the post's scale).
"""
import json, os
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
import sys
WIDE = 'wide' in sys.argv
RAW, OUT = os.path.join(ROOT, 'raw', *(['wide'] if WIDE else [])), os.path.join(ROOT, 'export', *(['wide'] if WIDE else []))
os.makedirs(OUT, exist_ok=True)
load = lambda n: np.asarray(Image.open(os.path.join(RAW, n)).convert('RGB'), dtype=np.float32) / 255.0
info = {}
for kind, name in (('sprites', 'sun'), ('moon', 'moon')):
    B, W, B0, W0 = (load(f'{kind}_{s}.png') for s in ('B', 'W', 'B0', 'W0'))
    span = np.maximum(W0 - B0, 0.05)
    A = np.clip(1 - ((W - B) / span).mean(axis=2), 0, 1)
    A[A < 0.02] = 0
    rgb = np.clip(B / np.maximum(A, 1e-3)[..., None], 0, 1)
    ys, xs = np.where(A > 0)
    x0, y0, x1, y1 = xs.min() - 2, ys.min() - 2, xs.max() + 3, ys.max() + 3
    px = np.dstack([rgb[y0:y1, x0:x1] * 255, A[y0:y1, x0:x1, None] * 255]).round().astype(np.uint8)
    Image.fromarray(px, 'RGBA').save(os.path.join(OUT, f'{name}.png'), optimize=True)
    info[name] = {'x': int(x0), 'y': int(y0), 'w': int(x1 - x0), 'h': int(y1 - y0)}
meta = json.load(open(os.path.join(RAW, 'sprites_meta.json')))
info['post'] = {'top': meta['top'], 'bottom': meta['bottom'], 'ticks': meta['ticks'], 'h': 'h = (minutes / 60) ^ 0.6'}
info['frame'] = meta['frame']
json.dump(info, open(os.path.join(OUT, 'sprites.json'), 'w'), indent=1)
print(json.dumps(info))
