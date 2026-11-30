"""Cut the moving cards (animals, the front fence, birds, butterflies, smoke) out of raw/spr/ into export/cards/.

Every card was rendered alone in each of the six lights (?job=sprites2&state=N) over a flat black and a flat white
backdrop: A = 1 - (W - B) / (W0 - B0), rgb = B / A. All six lights of one card are cut to the same box, so the phone
can crossfade them. export/cards/cards.json: per card its box in frame pixels, its foot (the point it stands on), the
frame-pixel length of one world unit there, plus the pen slots, the way out, the barn door and the chimney top.
"""
import json, os
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
import sys
WIDE = 'wide' in sys.argv
RAW = os.path.join(ROOT, 'raw', *(['wide'] if WIDE else []), 'spr')
OUT = os.path.join(ROOT, 'export', *(['wide'] if WIDE else []), 'cards')
os.makedirs(OUT, exist_ok=True)
load = lambda n: np.asarray(Image.open(os.path.join(RAW, n)).convert('RGB'), dtype=np.float32) / 255.0
meta = json.load(open(os.path.join(RAW, 'meta.json')))
out = {k: meta[k] for k in ('frame', 'slots', 'out', 'barn', 'chimney', 'flowers', 'ref', 'sign', 'glyph')}
out['cards'] = {}
for name in meta['sprites']:
    alphas, colours = [], []
    for st in range(6):
        B, W, B0, W0 = load(f'{st}_{name}_B.png'), load(f'{st}_{name}_W.png'), load(f'{st}_B0.png'), load(f'{st}_W0.png')
        A = np.clip(1 - ((W - B) / np.maximum(W0 - B0, 0.05)).mean(axis=2), 0, 1)
        A[A < 0.02] = 0
        alphas.append(A); colours.append(np.clip(B / np.maximum(A, 1e-3)[..., None], 0, 1))
    m = np.max(alphas, axis=0) > 0
    ys, xs = np.where(m)
    hh, ww = m.shape
    x0, y0, x1, y1 = max(0, xs.min() - 2), max(0, ys.min() - 2), min(ww, xs.max() + 3), min(hh, ys.max() + 3)
    for st in range(6):
        px = np.dstack([colours[st][y0:y1, x0:x1] * 255, alphas[st][y0:y1, x0:x1, None] * 255]).round().astype(np.uint8)
        Image.fromarray(px, 'RGBA').save(os.path.join(OUT, f'{name}_{st}.png'), optimize=True)
    out['cards'][name] = {'x': int(x0), 'y': int(y0), 'w': int(x1 - x0), 'h': int(y1 - y0), **meta['sprites'][name]}
json.dump(out, open(os.path.join(OUT, 'cards.json'), 'w'), indent=1)
print(len(out['cards']), 'cards')
