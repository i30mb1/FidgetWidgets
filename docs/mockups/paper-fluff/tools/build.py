"""raw/ (written by ?job=export) -> export/*.png + export/meta.json, to docs/mockups/fluff-contract.md.

  python tools/build.py [--ss N]      N = the supersampling of the raw renders

bg.png is one opaque render. Every sprite is rendered alone over flat black and flat white: alpha by difference matting,
A = 1 - (W - B) / (W0 - B0), colour = (B - (1 - A) B0) / A (straight alpha, no fringe). Fluff gets a torn fuzzy edge
(a noisy threshold of the blurred alpha); the tank's glass is laid under the body at low alpha.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT = os.path.join(ROOT, 'raw'), os.path.join(ROOT, 'export')
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 2
os.makedirs(OUT, exist_ok=True)
FW, FH, GROUND = 1560, 780, 612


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


def fuzz(pm, a, r=3.0, seed=1, amp=0.42):
    """A torn, fibrous edge for fluff: the blurred alpha thresholded through noise; colours spread outward."""
    rng = np.random.default_rng(seed)
    n = blur(rng.random(a.shape).astype(np.float32), 1.1)
    n = (n - n.mean()) / (n.std() + 1e-6)
    soft = blur(a, r)
    a2 = np.clip((soft - 0.5) * 2.2 + 0.5 + n * amp * (soft > 0.03) * (soft < 0.97), 0, 1)
    a2 = blur(a2, 0.7)
    a2[a2 < 0.02] = 0
    wide = blur(a, r * 1.3)
    col = np.dstack([blur(pm[..., c], r * 1.3) for c in range(3)]) / np.maximum(wide[..., None], 1e-3)
    rgb = np.where(a[..., None] > 0.9, pm / np.maximum(a[..., None], 1e-4), np.clip(col, 0, 1))
    return rgb * a2[..., None], a2


def whiten(pm, a, k=0.5, gain=1.05):
    """Fluff is white, not cream: pull the paper's warm tint toward a faintly cool neutral and lift it."""
    rgb = pm / np.maximum(a[..., None], 1e-4)
    lum = (rgb @ np.array([0.299, 0.587, 0.114], dtype=np.float32))[..., None]
    light = np.clip((lum - 0.45) / 0.25, 0, 1)                               # leave the dark seeds alone
    out = rgb * (1 - k * light) + lum * np.array([0.99, 1.0, 1.03], dtype=np.float32) * k * light
    out = np.clip(out * (1 + (gain - 1) * light), 0, 1)
    return out * a[..., None], a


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


R = lambda v: int(round(v))
raw = json.load(open(os.path.join(RAW, 'meta.json')))['pieces']
meta = {'frame': FW, 'groundY': GROUND, 'ink': '#2E3A5C', 'dim': '#587089', 'accent': '#D8473D'}

bg = load('bg.png')
Image.fromarray(np.clip(np.rint(bg * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, 'bg.png'), optimize=True)

pm, a = matte('ground')
ys = np.where(a.max(axis=1) > 0)[0]
y0 = int(ys.min())
to_img(pm[y0:], a[y0:]).save(os.path.join(OUT, 'ground.png'), optimize=True)
meta['ground'] = {'y': y0, 'h': FH - y0}

meta['heaps'] = {}
for i, n in enumerate(('heap_a', 'heap_b')):
    pm, a = whiten(*fuzz(*matte(n), r=3.2, seed=10 + i))
    x0, y0, w, h = save(n, pm, a)
    p = raw[n]['peak']
    col = a[:, R(p[0])]
    meta['heaps'][n] = {'w': w, 'h': h, 'tx': R(p[0] - x0), 'ty': int(np.argmax(col > 0.5)) - y0}
meta['tufts'] = {}
for i, n in enumerate(('tuft_a', 'tuft_b', 'tuft_c')):
    pm, a = whiten(*fuzz(*matte(n), r=2.2, seed=20 + i, amp=0.6))
    _, _, w, h = save(n, pm, a)
    meta['tufts'][n] = {'w': w, 'h': h}
pm, a = whiten(*fuzz(*matte('puff'), r=3.6, seed=30, amp=0.5))
_, _, w, h = save('puff', pm, a)
meta['puff'] = {'w': w, 'h': h}

# the robot: the glass laid under the body at low alpha
pm, a = matte('body')
gpm, ga = matte('glass')
k = 0.34
pm, a = pm + (1 - a[..., None]) * gpm * k, a + (1 - a) * ga * k
bx, by, w, h = save('body', pm, a)
r = raw['body']
rel = lambda p: (R(p[0] - bx), R(p[1] - by))
robot = {'body': {'w': w, 'h': h, 'feetX': rel(r['feet'])[0], 'feetY': rel(r['feet'])[1], 'nozX': rel(r['noz'])[0], 'nozY': rel(r['noz'])[1]}}
_, _, w, h = save('wheel', *matte('wheel'))
robot['wheel'] = {'w': w, 'h': h, 'ax': rel(r['wb'])[0], 'ay': rel(r['wb'])[1], 'bx': rel(r['wf'])[0], 'by': rel(r['wf'])[1]}
pm, a = whiten(*matte('fill'))
x0, y0, x1, y1 = bbox(a, 0)
save('fill', pm, a, (x0, y0, x1, y1))
robot['fill'] = {'w': x1 - x0, 'h': y1 - y0, 'ax': R((x0 + x1) / 2 - bx), 'ay': y1 - by}
sw, shh = 252, 30
yy, xx = np.mgrid[0:shh, 0:sw].astype(np.float32)
d = ((xx - sw / 2 + 0.5) / (sw / 2)) ** 2 + ((yy - shh / 2 + 0.5) / (shh / 2)) ** 2
sa = np.clip(1 - d, 0, 1) ** 1.4 * 0.46
to_img(hexrgb('#4a2f3a')[None, None, :] * sa[..., None], sa).save(os.path.join(OUT, 'robot_shadow.png'), optimize=True)
robot['shadow'] = {'w': sw, 'h': shh}
meta['robot'] = robot

with open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8') as f:
    json.dump(meta, f, indent=1)
print(json.dumps(meta))
