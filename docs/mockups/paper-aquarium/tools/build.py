"""raw/ (written by ?job=export) -> export/*.png + export/meta.json, to docs/mockups/aquarium-contract.md.

  python tools/build.py [--ss N]      N = the supersampling of the raw renders

bg.png / night.png are whole opaque renders. Every sprite is rendered alone over flat black and flat white: alpha by
difference matting, A = 1 - (W - B) / (W0 - B0), colour = (B - (1 - A) B0) / A (straight alpha, no fringe).
Made here, not rendered: the lamp's glow, the glass (front.png: the card rim's shadow, soft reflections, a vignette),
the bubble's see-through middle and the monster's blurred silhouette.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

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


def flat(col, a):
    return hexrgb(col)[None, None, :] * a[..., None], a


R = lambda v: int(round(v))
raw = json.load(open(os.path.join(RAW, 'meta.json')))['pieces']
meta = {'frame': FW, 'sandY': 660, 'waterY': 60, 'ink': '#FFFFFF', 'dim': '#D5ECF5', 'accent': '#FFD24A'}

for n in ('bg', 'night'):
    Image.fromarray(np.clip(np.rint(load(n + '.png') * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, n + '.png'), optimize=True)

# ---- the lamp and its light ---------------------------------------------------------------------------------------------
x0, y0, w, h = sprite('lamp')
meta['lamp'] = {'w': w, 'h': h, 'x': x0, 'y': y0}
cx, top = x0 + w / 2 - 6, y0 + h - 42                                     # under the shade
gw, gh = 760, 600
yy, xx = np.mgrid[0:gh, 0:gw].astype(np.float32)
half = 110 + (yy / gh) * 250                                              # the cone widens downward
side = np.clip(1 - np.abs(xx - gw / 2) / half, 0, 1)
cone = (side ** 0.8) * np.clip(1 - yy / gh, 0, 1) ** 1.3 * np.clip(yy / 30, 0, 1)
halo = np.exp(-(((xx - gw / 2) / 150) ** 2 + ((yy - 30) / 90) ** 2))
ga = np.clip(blur(np.clip(cone * 0.42 + halo * 0.46, 0, 1), 10), 0, 1)
to_img(*flat('#fff3c4', ga)).save(os.path.join(OUT, 'lamp_glow.png'), optimize=True)
meta['lamp_glow'] = {'w': gw, 'h': gh, 'x': R(cx - gw / 2), 'y': R(top - 20)}

# ---- fish ---------------------------------------------------------------------------------------------------------------
meta['fish'] = {}
for i in range(1, 5):
    n = f'fish{i}'
    bx, by, w, h = sprite(n + '_body')
    r = raw[n + '_body']
    body = {'w': w, 'h': h, 'cx': R(r['c'][0] - bx), 'cy': R(r['c'][1] - by), 'mx': R(r['m'][0] - bx), 'my': R(r['m'][1] - by)}
    tx, ty, w, h = sprite(n + '_tail')
    p = raw[n + '_tail']['p']
    meta['fish'][n] = {'body': body, 'tail': {'w': w, 'h': h, 'px': R(p[0] - tx), 'py': R(p[1] - ty), 'ax': R(p[0] - bx), 'ay': R(p[1] - by)}}

# ---- chest, snail, plants -----------------------------------------------------------------------------------------------
x0, y0, w, h = sprite('chest_base')
lx, ly, lw, lh = sprite('chest_lid')
hg = raw['chest_lid']['hinge']
meta['chest'] = {'base': {'w': w, 'h': h, 'x': x0, 'y': y0}, 'lid': {'w': lw, 'h': lh, 'px': R(hg[0] - lx), 'py': R(hg[1] - ly), 'ax': R(hg[0]), 'ay': R(hg[1])}}
sx, sy, sw, sh = sprite('snail_shell')
bx, by, bw, bh = sprite('snail_body')
b = raw['snail_shell']['base']
meta['snail'] = {'body': {'w': bw, 'h': bh, 'ax': bx - sx, 'ay': by - sy}, 'shell': {'w': sw, 'h': sh, 'bx': R(b[0] - sx), 'by': R(b[1] - sy)}}
meta['plants'] = {}
for n in ('plant_a', 'plant_b'):
    x0, y0, w, h = sprite(n)
    r = raw[n]['root']
    meta['plants'][n] = {'w': w, 'h': h, 'rx': R(r[0] - x0), 'ry': R(r[1] - y0), 'x': R(r[0]), 'y': R(r[1])}

# ---- small things -------------------------------------------------------------------------------------------------------
_, _, w, h = sprite('food'); meta['food'] = {'w': w, 'h': h}
pm, a = matte('bubble')                                                   # a vellum disc: a firm ring, a see-through middle
x0, y0, x1, y1 = bbox(a)
yy, xx = np.mgrid[0:FH, 0:FW].astype(np.float32)
rr = np.hypot((xx - (x0 + x1) / 2) / ((x1 - x0) / 2 - 1), (yy - (y0 + y1) / 2) / ((y1 - y0) / 2 - 1))
lum = (pm / np.maximum(a[..., None], 1e-4)).min(axis=2)
k = np.clip(0.34 + 0.66 * np.clip((rr - 0.62) / 0.3, 0, 1) + np.clip((lum - 0.9) / 0.06, 0, 1) * 0.6, 0, 1)
_, _, w, h = save('bubble', pm * k[..., None], a * k); meta['bubble'] = {'w': w, 'h': h}
_, _, w, h = sprite('heart'); meta['heart'] = {'w': w, 'h': h}

# ---- the easter egg -----------------------------------------------------------------------------------------------------
mw, mh = 1540, 600
im = Image.new('L', (mw, mh), 0); d = ImageDraw.Draw(im)
d.ellipse([330, 110, 1500, 520], fill=255)                                # the body, the head to the right
d.polygon([(420, 300), (120, 250), (30, 90), (200, 200), (60, 330), (40, 520), (230, 380), (480, 380)], fill=255)   # the tail flukes
d.polygon([(760, 130), (640, 20), (930, 120)], fill=255)                 # the back fin
d.polygon([(900, 480), (760, 590), (1060, 500)], fill=255)               # a flipper
ma = np.asarray(im.filter(ImageFilter.GaussianBlur(16)), dtype=np.float32) / 255.0 * 0.46     # a pale misty silhouette: it reads on the night water too
to_img(*flat('#b4d2f0', ma)).save(os.path.join(OUT, 'monster.png'), optimize=True)
meta['monster'] = {'w': mw, 'h': mh}
_, _, w, h = sprite('eye'); meta['eye'] = {'w': w, 'h': h}

# ---- front.png: the card rim, its shadow on the tank, the glass --------------------------------------------------------
pm, a = matte('rim')
yy, xx = np.mgrid[0:FH, 0:FW].astype(np.float32)
shadow = blur(np.roll(np.roll(a, 7, axis=1), 9, axis=0), 12) * 0.5
vig = np.clip((np.hypot((xx - FW / 2) / (FW / 2), (yy - FH / 2) / (FH / 2)) - 0.72) / 0.7, 0, 1) ** 1.5 * 0.3
dark = np.clip(shadow + vig, 0, 0.6)
u = (xx + yy * 0.55)                                                       # diagonal reflections
refl = (np.exp(-((u - 520) / 46) ** 2) * 0.085 + np.exp(-((u - 640) / 16) ** 2) * 0.06 + np.exp(-((u - 1620) / 60) ** 2) * 0.06) * np.clip(1 - yy / (FH * 0.95), 0, 1)
g_a = dark + (1 - dark) * refl                                             # dark first, the reflection over it
g_pm = (hexrgb('#0c1a3c')[None, None, :] * dark[..., None]) * (1 - refl[..., None]) + refl[..., None]
out_pm, out_a = pm + (1 - a[..., None]) * g_pm, a + (1 - a) * g_a
to_img(out_pm, out_a).save(os.path.join(OUT, 'front.png'), optimize=True)

# ---- the things that arrive day by day, and the clock (daily.json) ------------------------------------------------------
DAILY = [('starfish', 'sitter'), ('jellyfish', 'floater'), ('crab', 'crawler'), ('castle', 'prop'), ('seahorse', 'floater'), ('shell', 'sitter'), ('helmet', 'prop'), ('submarine', 'floater')]
items = []
for n, kind in DAILY:
    x0, y0, w, h = sprite('day_' + n)
    p = raw['day_' + n]['a']
    it = {'name': n, 'kind': kind, 'w': w, 'h': h, 'px': R(p[0] - x0), 'py': R(p[1] - y0), 'x': R(p[0]), 'y': R(p[1])}
    if kind == 'crawler':
        it['range'] = 66
    items.append(it)
DW, DH, CW = 84, 104, 44                                                  # one box for all ten digits; the colon's box
for n, bw in [(f'digit_{d}', DW) for d in range(10)] + [('colon', CW)]:
    pm, a = matte(n)
    c = raw[n]['c']
    x0, y0 = R(c[0] - bw / 2), R(c[1] - DH / 2)
    bx0, by0, bx1, by1 = bbox(a, 0)
    assert bx0 >= x0 and by0 >= y0 and bx1 <= x0 + bw and by1 <= y0 + DH, (n, bx0 - x0, by0 - y0, x0 + bw - bx1, y0 + DH - by1)
    save(n, pm, a, (x0, y0, x0 + bw, y0 + DH))
clock = {'w': DW, 'h': DH, 'colonW': CW, 'x': 780, 'y': 104, 'gap': -8}
with open(os.path.join(OUT, 'daily.json'), 'w', encoding='utf-8') as f:
    json.dump({'items': items, 'clock': clock}, f, indent=1)
print(json.dumps({'items': items, 'clock': clock}))

with open(os.path.join(OUT, 'meta.json'), 'w', encoding='utf-8') as f:
    json.dump(meta, f, indent=1)
print(json.dumps(meta))
