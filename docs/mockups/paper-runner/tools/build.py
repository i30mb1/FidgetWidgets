"""raw/ (written by ?job=export: every piece alone over flat black and flat white) -> export/*.png + export/meta.json.

  python tools/build.py [--ss N]      N = the supersampling of the raw renders

Alpha by difference matting: A = 1 - (W - B) / (W0 - B0); colour = (B - (1 - A) B0) / A (straight alpha, no fringe).
Strips are rendered twice, the design shifted by half a period (A, B): rolled back and cross-faded, so the grain is
seamless as well as the shapes. Strips get the soft shadow they cast on the layer behind baked under their edge;
obstacles get a contact shadow. All numbers in meta.json are pixels of the 1560x780 frame.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT = os.path.join(ROOT, 'raw'), os.path.join(ROOT, 'export')
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 2
os.makedirs(OUT, exist_ok=True)
FW, FH, GROUND = 1560, 780, 618


def load(name):
    a = np.asarray(Image.open(os.path.join(RAW, name)).convert('RGB'), dtype=np.float32) / 255.0
    if SS > 1:
        h, w, _ = a.shape
        a = a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    return a


B0, W0 = load('B0.png'), load('W0.png')
SPAN = np.maximum(W0 - B0, 0.05)


def matte(name):
    """-> premultiplied rgb, alpha (full frame)."""
    b, w = load(f'B_{name}.png'), load(f'W_{name}.png')
    a = np.clip(1.0 - ((w - b) / SPAN).mean(axis=2), 0.0, 1.0)
    a[a < 0.012] = 0.0
    a[a > 0.988] = 1.0
    pm = np.clip(b - (1.0 - a[..., None]) * B0, 0.0, 1.0)
    pm[a == 0] = 0
    return pm, a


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


def blur(a, r, wrap=False):
    """Gaussian blur of a float 2D array (wrap: periodic in x)."""
    if wrap:
        a = np.concatenate([a, a, a], axis=1)
    im = Image.fromarray(np.clip(a * 255, 0, 255).astype(np.uint8), 'L').filter(ImageFilter.GaussianBlur(r))
    o = np.asarray(im, dtype=np.float32) / 255.0
    return o[:, o.shape[1] // 3: 2 * o.shape[1] // 3] if wrap else o


def under(pm, a, sh_a, col):
    """Composite (pm, a) over a shadow layer of colour col and alpha sh_a -> premultiplied, alpha."""
    s_pm = col[None, None, :] * sh_a[..., None]
    return pm + (1 - a[..., None]) * s_pm, a + (1 - a) * sh_a


meta_raw = json.load(open(os.path.join(RAW, 'meta.json')))['pieces']
meta = {'frame': FW, 'groundY': GROUND, 'strips': {}, 'clouds': {}, 'puppet': {}, 'obstacles': {}}
R = lambda v: int(round(v))

# ---- sky ----------------------------------------------------------------------------------------------------------
sky = load('sky.png')
Image.fromarray(np.clip(np.rint(sky * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, 'sky.png'), optimize=True)

# ---- strips ---------------------------------------------------------------------------------------------------------
x = np.arange(FW, dtype=np.float32)
ramp = np.clip((np.minimum(x, FW - 1 - x) - 330) / 120.0, 0, 1)           # 1 in the middle (take A), 0 at the sides (take B)
wA = (ramp * ramp * (3 - 2 * ramp))[None, :]
SHADOW = {  # blur px, dx, dy, alpha, colour: the shadow a strip casts on the layer behind it
    'far': (9, 5, 3, 0.22, '#5a5a9a'), 'mid': (10, 6, 2, 0.30, '#4a4a7a'), 'ground': (9, 4, -3, 0.34, '#3f3a5c'), 'front': (8, 5, -1, 0.42, '#3a2c3c'),
}
HAZE = {'far': 0.12, 'mid': 0.13}
for name in ('far', 'mid', 'ground', 'front'):
    pa, aa = matte(name + '_A')
    pb, ab = matte(name + '_B')
    pb, ab = np.roll(pb, FW // 2, axis=1), np.roll(ab, FW // 2, axis=1)
    pm, a = pa * wA[..., None] + pb * (1 - wA[..., None]), aa * wA + ab * (1 - wA)
    if name in HAZE:                                                         # the far layers a step paler: the runner and the obstacles carry the contrast
        pm = pm * (1 - HAZE[name]) + hexrgb('#f4f0e4')[None, None, :] * a[..., None] * HAZE[name]
    r, dx, dy, k, col = SHADOW[name]
    sh = blur(np.roll(np.roll(a, dx, axis=1), dy, axis=0) if dy >= 0 else np.roll(np.roll(a, dx, axis=1), dy, axis=0), r, wrap=True) * k
    if dy < 0:
        sh[-12:, :] = sh[-13:-12, :]                                       # the roll wrapped the bottom rows: keep them plain
    else:
        sh[:dy + 1, :] = 0
    pm, a = under(pm, a, sh, hexrgb(col))
    a[a < 0.012] = 0
    ys = np.where(a.max(axis=1) > 0)[0]
    y0, y1 = int(ys.min()), int(ys.max()) + 1
    if name in ('ground', 'front'):
        y1 = FH
    to_img(pm[y0:y1], a[y0:y1]).save(os.path.join(OUT, name + '.png'), optimize=True)
    meta['strips'][name] = {'y': y0, 'h': y1 - y0}

# ---- free sprites ---------------------------------------------------------------------------------------------------
def sprite(name, out=None, contact=None):
    pm, a = matte(name)
    x0, y0, x1, y1 = bbox(a)
    if contact:                                                              # a soft contact shadow on the ground under the base
        bx, by, half = contact
        yy, xx = np.mgrid[0:FH, 0:FW].astype(np.float32)
        d = ((xx - bx - 5) / (half + 10)) ** 2 + ((yy - by - 3) / 9.0) ** 2
        sh = np.clip(1 - d, 0, 1) ** 1.5 * 0.42
        pm, a = under(pm, a, sh, hexrgb('#4a2f3a'))
        a[a < 0.012] = 0
        x0, y0, x1, y1 = bbox(a)
    to_img(pm[y0:y1, x0:x1], a[y0:y1, x0:x1]).save(os.path.join(OUT, (out or name) + '.png'), optimize=True)
    return x0, y0, x1 - x0, y1 - y0, pm, a


for n in ('cloud_a', 'cloud_b'):
    _, _, w, h, _, _ = sprite(n)
    meta['clouds'][n] = {'w': w, 'h': h}

tx, ty, tw, th, t_pm, t_a = sprite('torso')
feet = meta_raw['torso']['feet']
meta['puppet']['torso'] = {'w': tw, 'h': th, 'feetX': R(feet[0] - tx), 'feetY': R(feet[1] - ty)}
for n in ('arm_back', 'arm_front', 'leg_back', 'leg_front'):
    x0, y0, w, h, _, _ = sprite(n)
    p = meta_raw[n]['pivot']
    meta['puppet'][n] = {'w': w, 'h': h, 'px': R(p[0] - x0), 'py': R(p[1] - y0), 'ax': R(p[0] - tx), 'ay': R(p[1] - ty)}
# the crash face: only where the two torso renders differ (the eye and the mouth), feathered, so no edge is touched
o_pm, o_a = matte('torso_ouch')
diff = (np.abs(o_pm - t_pm).max(axis=2) > 0.03).astype(np.float32)
fm = np.clip(blur(np.clip(blur(diff, 4) * 6, 0, 1), 2) * 1.6, 0, 1) * o_a
fm[fm < 0.02] = 0
x0, y0, x1, y1 = bbox(fm, 0)
to_img(o_pm[y0:y1, x0:x1] / np.maximum(o_a[y0:y1, x0:x1, None], 1e-4) * fm[y0:y1, x0:x1, None], fm[y0:y1, x0:x1]).save(os.path.join(OUT, 'face_ouch.png'), optimize=True)
meta['puppet']['face_ouch'] = {'w': int(x1 - x0), 'h': int(y1 - y0), 'ax': int(x0 - tx), 'ay': int(y0 - ty)}
# the runner's contact shadow: a soft flat ellipse
sw, shh = 150, 26
yy, xx = np.mgrid[0:shh, 0:sw].astype(np.float32)
d = ((xx - sw / 2 + 0.5) / (sw / 2)) ** 2 + ((yy - shh / 2 + 0.5) / (shh / 2)) ** 2
sa = np.clip(1 - d, 0, 1) ** 1.4 * 0.46
to_img(hexrgb('#4a2f3a')[None, None, :] * sa[..., None], sa).save(os.path.join(OUT, 'runner_shadow.png'), optimize=True)
meta['puppet']['shadow'] = {'w': sw, 'h': shh}

for n, half in (('ob_small', 39), ('ob_tall', 39), ('ob_wide', 90)):
    b = meta_raw[n]['base']
    x0, y0, w, h, _, _ = sprite(n, contact=(b[0], b[1], half))
    meta['obstacles'][n] = {'w': w, 'h': h, 'bx': R(b[0] - x0), 'by': R(b[1] - y0)}
bx0, by0, w, h, _, _ = sprite('bird_body')
c, wp = meta_raw['bird_body']['centre'], meta_raw['bird_wing']['pivot']
meta['obstacles']['bird_body'] = {'w': w, 'h': h, 'cx': R(c[0] - bx0), 'cy': R(c[1] - by0)}
x0, y0, w, h, _, _ = sprite('bird_wing')
meta['obstacles']['bird_wing'] = {'w': w, 'h': h, 'px': R(wp[0] - x0), 'py': R(wp[1] - y0), 'ax': R(wp[0] - bx0), 'ay': R(wp[1] - by0)}
for n in ('plane', 'dust', 'star', 'scrap'):
    _, _, w, h, _, _ = sprite(n)
    meta[n] = {'w': w, 'h': h}

with open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8') as f:
    json.dump(meta, f, indent=1)
print(json.dumps(meta))
