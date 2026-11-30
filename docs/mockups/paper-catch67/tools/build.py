"""raw/ (written by ?job=export) -> export/*.png + export/meta.json, to docs/mockups/catch67-contract.md.

  python tools/build.py [--ss N]      N = the supersampling of the raw renders

bg.png is a whole opaque render. Every sprite is rendered alone, in its place in the frame, over flat
black and flat white: alpha by difference matting, A = 1 - (W - B) / (W0 - B0), colour = (B - (1 - A) B0) / A.
The cards, lamps and clock numerals get a soft shadow baked under them; glow.png is synthetic (a soft radial halo).
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT = os.path.join(ROOT, 'raw'), os.path.join(ROOT, 'export')
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 2
os.makedirs(OUT, exist_ok=True)
FW, FH = 1560, 780


def load(name):
    a = np.asarray(Image.open(os.path.join(RAW, name)).convert('RGB'), dtype=np.float32) / 255.0
    if SS > 1:
        h, w, _ = a.shape
        a = a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    return a


B0, W0 = load('B0.png'), load('W0.png')
SPAN = np.maximum(W0 - B0, 0.05)


def matte(name):
    b, w = load(f'B_{name}.png'), load(f'W_{name}.png')
    a = np.clip(1.0 - ((w - b) / SPAN).mean(axis=2), 0.0, 1.0)
    a[a < 0.012] = 0.0
    a[a > 0.988] = 1.0
    pm = np.clip(b - (1.0 - a[..., None]) * B0, 0.0, 1.0)
    pm[a == 0] = 0
    return pm, a


def blur(a, r):
    im = Image.fromarray(np.clip(a * 255, 0, 255).astype(np.uint8), 'L').filter(ImageFilter.GaussianBlur(r))
    return np.asarray(im, dtype=np.float32) / 255.0


def to_img(pm, a):
    rgb = np.where(a[..., None] > 0, pm / np.maximum(a[..., None], 1e-4), 0.0)
    px = np.dstack([np.clip(np.rint(rgb * 255), 0, 255), np.clip(np.rint(a * 255), 0, 255)]).astype(np.uint8)
    return Image.fromarray(px, 'RGBA')


def bbox(a, pad=1):
    ys, xs = np.where(a > 0)
    h, w = a.shape
    return int(max(0, xs.min() - pad)), int(max(0, ys.min() - pad)), int(min(w, xs.max() + 1 + pad)), int(min(h, ys.max() + 1 + pad))


def hexrgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], dtype=np.float32) / 255.0


def save(name, pm, a, box=None):
    x0, y0, x1, y1 = box or bbox(a)
    to_img(pm[y0:y1, x0:x1], a[y0:y1, x0:x1]).save(os.path.join(OUT, name + '.png'), optimize=True)
    return x0, y0, x1 - x0, y1 - y0


def sprite(name):
    return save(name, *matte(name))


def shadowed(pm, a, dx=4, dy=6, r=5, k=0.34):
    """The card with the soft shadow it casts on the wall behind it."""
    sh = blur(np.roll(np.roll(a, dx, axis=1), dy, axis=0), r) * k
    col = hexrgb('#2a2444')
    return pm + (1 - a[..., None]) * col[None, None, :] * sh[..., None], a + (1 - a) * sh


def boxed(name, bw, bh, shadow=True):
    """A sprite cut to a fixed box centred on its anchor `c`."""
    pm, a = matte(name)
    if shadow:
        pm, a = shadowed(pm, a)
        a[a < 0.012] = 0
    c = raw[name]['c']
    x0, y0 = R(c[0] - bw / 2) + (2 if shadow else 0), R(c[1] - bh / 2) + (3 if shadow else 0)   # the shadow falls right and down
    bx0, by0, bx1, by1 = bbox(a, 0)
    if not (bx0 >= x0 and by0 >= y0 and bx1 <= x0 + bw and by1 <= y0 + bh):
        print('WARNING: %s does not fit its box by' % name, x0 - bx0, y0 - by0, bx1 - x0 - bw, by1 - y0 - bh)
    save(name, pm, a, (x0, y0, x0 + bw, y0 + bh))
    return x0, y0


R = lambda v: int(round(v))
raw = json.load(open(os.path.join(RAW, 'meta.json')))['pieces']
meta = {'frame': FW, 'ink': '#3b2a2a', 'accent': '#d8473d'}

Image.fromarray(np.clip(np.rint(load('bg.png') * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, 'bg.png'), optimize=True)


def tl(name):
    x0, y0, w, h = save(name, *matte(name))
    return {'w': w, 'h': h, 'x': x0, 'y': y0}


def piv(name, box=None):
    pm, a = matte(name)
    x0, y0, w, h = save(name, pm, a, box)
    p = raw[name]['p']
    return {'w': w, 'h': h, 'px': R(p[0] - x0), 'py': R(p[1] - y0), 'x': R(p[0]), 'y': R(p[1])}


def size(name):
    _, _, w, h = save(name, *matte(name))
    return {'w': w, 'h': h}


# ---- the board: two split-flap cards, the halo, the flashes -------------------------------------------------------------
BW, BH, BGAP = 292, 382, -4
for d in range(10):
    boxed(f'big_{d}', BW, BH)
BX, BY = 570, 384
meta['board'] = {'w': BW, 'h': BH, 'x': BX, 'y': BY, 'gap': BGAP}
GW, GH = 960, 720
yy, xx = np.mgrid[0:GH, 0:GW].astype(np.float32)
# distance outside the board's frame (648 x 444 px, corners 33): bright at the rim, fading over 130 px
qx, qy = np.abs(xx - GW / 2) - (324 - 33), np.abs(yy - GH / 2) - (222 - 33)
d = np.sqrt(np.maximum(qx, 0) ** 2 + np.maximum(qy, 0) ** 2) + np.minimum(np.maximum(qx, qy), 0) - 33
out = np.clip(1 - np.maximum(d, 0) / 135, 0, 1) ** 1.8
ins = np.clip(1 + np.minimum(d, 0) / 60, 0.3, 1)
ga = out * ins * 0.85
core = (out ** 2 * ins)[..., None]
gc = hexrgb('#ffb92e')[None, None, :] * (1 - core) + hexrgb('#fff0b0')[None, None, :] * core
to_img(gc * ga[..., None], ga).save(os.path.join(OUT, 'glow.png'), optimize=True)
meta['glow'] = {'w': GW, 'h': GH, 'x': BX - GW // 2, 'y': BY - GH // 2}
meta['flash_ok'] = size('flash_ok')
meta['flash_bad'] = size('flash_bad')

# ---- the mascot -------------------------------------------------------------------------------------------------------------
heads = ('m_head', 'm_head_joy', 'm_head_sad')
bs = [bbox(matte(n)[1]) for n in heads]
hb = (min(b[0] for b in bs), min(b[1] for b in bs), max(b[2] for b in bs), max(b[3] for b in bs))
hm = [piv(n, hb) for n in heads]
assert all(h == hm[0] for h in hm)
meta['mascot'] = {'body': tl('m_body'), 'head': hm[0], 'arm_a': piv('m_arm_a'), 'arm_b': piv('m_arm_b')}

# ---- lamps, the clock, the places of the best score and the ledge ------------------------------------------------------------
LW, LSTEP = 68, 63
for n in ('lamp_on', 'lamp_off'):
    boxed(n, LW, LW)
meta['lamps'] = {'w': LW, 'h': LW, 'x': 231 - (4 * LSTEP + LW) // 2, 'y': 96 - LW // 2, 'step': LSTEP}
DW, DH, CW, GAP = 58, 76, 34, -11
for d in range(10):
    boxed(f'digit_{d}', DW, DH)
boxed('colon', CW, DH)
meta['clock'] = {'w': DW, 'h': DH, 'colonW': CW, 'x': 1377, 'y': 120, 'gap': GAP}
meta['best'] = {'x': 1188, 'y': 138}
meta['ledge'] = {'x': 966, 'y': 301, 'step': 76}

# ---- confetti, the token, the prizes -----------------------------------------------------------------------------------------
for n in ('confetti_a', 'confetti_b', 'confetti_c'):
    boxed(n, 38, 38, shadow=False)
meta['confetti'] = {'w': 38, 'h': 38}
meta['coin'] = size('coin')
meta['days'] = {n: size('day_' + n) for n in ('balloon', 'ticket', 'cup', 'bell', 'dice', 'star', 'bear', 'crown')}

# ---- the square 2x2 version (260 x 260 units = 780 px): bg_sq is rendered inside the wide frame at px 390..1170 --------------
Image.fromarray(np.clip(np.rint(load('bg_sq.png')[:, 390:1170] * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, 'bg_sq.png'), optimize=True)
meta['square'] = {'board': {'x': 390, 'y': 384}, 'lamps': {'x': 204 - (4 * LSTEP + LW) // 2, 'y': 105 - LW // 2}, 'best': {'x': 729, 'y': 123}, 'ledge': {'x': 124, 'y': 690}}

with open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8') as f:
    json.dump(meta, f, indent=1)
print(json.dumps(meta))
