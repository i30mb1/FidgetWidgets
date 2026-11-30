"""The "life" sprites: small cards the phone moves about over the island (export/life/).

  python tools/run.py "job=life&ss=2"      -> raw/life/  (G0, B0, W0, and per card C_ / B_ / W_; meta.json)
  python tools/life.py [--ss 2]            -> export/life/*.png + life.json, shots/life_preview.png, shots/life_check.png

Cards are matted the way tools/matte.py does pieces: alpha from the card alone over flat black and white, colour from
the card over the real ground (same lens and grade) minus the ground seen through it. No ground shadow is baked.
The flat items (cloud shadow, gull shadow, lamp glow) are made here with numpy. Nothing in export/ itself is touched.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, EXP, OUT, SHOTS = (os.path.join(ROOT, *d) for d in (('raw', 'life'), ('export',), ('export', 'life'), ('shots',)))
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 2
os.makedirs(OUT, exist_ok=True)
meta = json.load(open(os.path.join(RAW, 'meta.json')))
pieces = json.load(open(os.path.join(EXP, 'pieces.json'), encoding='utf-8'))['pieces']
FW, FH = 1560, 780


def load(name):
    a = np.asarray(Image.open(os.path.join(RAW, name)).convert('RGB'), dtype=np.float32) / 255.0
    if SS > 1:
        h, w, _ = a.shape
        a = a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    return a


def save_rgba(rgb, alpha, name):
    px = np.dstack([np.clip(np.rint(rgb * 255), 0, 255), np.clip(np.rint(alpha * 255), 0, 255)]).astype(np.uint8)
    Image.fromarray(px, 'RGBA').save(os.path.join(OUT, name), optimize=True)


def bbox(mask, pad=1):
    ys, xs = np.where(mask)
    h, w = mask.shape
    return [max(0, xs.min() - pad), max(0, ys.min() - pad), min(w, xs.max() + 1 + pad), min(h, ys.max() + 1 + pad)]


G0, B0, W0 = load('G0.png'), load('B0.png'), load('W0.png')
span = np.maximum(W0 - B0, 0.05)


def matte(name, under=None):
    B, W, C = load(f'B_{name}.png'), load(f'W_{name}.png'), load(f'C_{name}.png')
    A = np.clip(1.0 - ((W - B) / span).mean(axis=2), 0.0, 1.0)
    A[A < 0.012] = 0.0
    A[A > 0.988] = 1.0
    F = C - (1.0 - A[..., None]) * (G0 if under is None else under)
    rgb = np.clip(np.where(A[..., None] > 0, F / np.maximum(A[..., None], 1e-4), 0.0), 0.0, 1.0)
    return rgb, A


doc = {'frame': {'w': FW, 'h': FH}, 'note': 'straight alpha; px,py = the pivot inside the sprite; no ground shadow baked', 'sprites': {}, 'anchors': {}}
GROUPS = [['gull_a', 'gull_b'], ['butterfly_a', 'butterfly_b'], ['butterfly2_a', 'butterfly2_b'], ['smoke_1'], ['smoke_2'], ['smoke_3'], ['fish_a'], ['splash'], ['turtle']]
BASE = {'fish_a', 'splash'}
for grp in GROUPS:
    res = {n: matte(n) for n in grp}
    bs = [bbox(a > 0) for _, a in res.values()]
    x0, y0, x1, y1 = min(b[0] for b in bs), min(b[1] for b in bs), max(b[2] for b in bs), max(b[3] for b in bs)
    for n, (rgb, a) in res.items():
        save_rgba(rgb[y0:y1, x0:x1], a[y0:y1, x0:x1], n + '.png')
        w, h = int(x1 - x0), int(y1 - y0)
        cx, cy = meta['cards'][n]
        px, py = (round(w / 2, 1), float(h - 1)) if n in BASE else (round(cx - x0, 1), round(cy - y0, 1))
        doc['sprites'][n] = {'w': w, 'h': h, 'px': px, 'py': py, 'pivot': 'base' if n in BASE else 'centre'}

# crab_b: over the ground that carries the crab's own shadow (as p_04 was made); its own crop, the crab's pivot
p04 = next(p for p in pieces if p['id'] == '04')
rgb, a = matte('crab_b', under=load('S_crab_b.png'))
x0, y0, x1, y1 = bbox(a > 0)
x0, y0, x1, y1 = min(x0, p04['x']), min(y0, p04['y']), max(x1, p04['x'] + p04['w']), max(y1, p04['y'] + p04['h'])
save_rgba(rgb[y0:y1, x0:x1], a[y0:y1, x0:x1], 'crab_b.png')
doc['sprites']['crab_b'] = {'w': int(x1 - x0), 'h': int(y1 - y0), 'px': round(p04['hx'] - x0, 1), 'py': round(p04['hy'] - y0, 1), 'pivot': 'hinge of piece 04',
                            'x': int(x0), 'y': int(y0), 'dx04': int(x0 - p04['x']), 'dy04': int(y0 - p04['y']),
                            'use': 'draw at frame x,y (= p_04 x+dx04, y+dy04) instead of p_04; the crop is taller than p_04 because the claws go up'}

# ---- the scene's shadow tint, measured from the exported shadow sprites (how much a full shadow darkens the page) ----
ground = np.asarray(Image.open(os.path.join(EXP, 'ground.png')).convert('RGB'), dtype=np.float32) / 255.0
num, den = np.zeros(3), 0.0
for p in pieces:
    s = np.asarray(Image.open(os.path.join(EXP, f"s_{p['id']}.png")).convert('RGBA'), dtype=np.float32) / 255.0
    g = ground[p['sy']:p['sy'] + p['sh'], p['sx']:p['sx'] + p['sw']]
    m = s[..., 3] > 0.45
    if m.sum() < 50:
        continue
    comp = g * (1 - s[..., 3:4]) + s[..., :3] * s[..., 3:4]
    num += (comp[m] / np.maximum(g[m], 0.05)).sum(axis=0)
    den += m.sum()
ratio = num / den                                   # a full shadow multiplies the page by this, per channel
gmean = ground.reshape(-1, 3).mean(axis=0)
A_FULL = 0.5                                        # the sprite alpha that stands for that full shadow
TINT = np.clip(gmean * (ratio - (1 - A_FULL)) / A_FULL, 0, 1)
print('shadow ratio', ratio.round(3), 'tint', (TINT * 255).round().astype(int))


def blob(w, h, parts, peak, power=1.0):
    """A soft blob: a sum of gaussians [(cx, cy, sx, sy, weight)] in 0..1 box units, squashed, zero at the border."""
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    u, v = (xx + 0.5) / w, (yy + 0.5) / h
    f = np.zeros((h, w), np.float32)
    for cx, cy, sx, sy, k in parts:
        f += k * np.exp(-(((u - cx) / sx) ** 2 + ((v - cy) / sy) ** 2) / 2)
    f = np.clip(f, 0, None)
    f = np.tanh(f * 1.6) ** power
    edge = np.clip(np.minimum(np.minimum(u, 1 - u) * w, np.minimum(v, 1 - v) * h) / (0.18 * min(w, h)), 0, 1)
    f = f * edge * edge * (3 - 2 * edge)
    f = f / f.max() * peak
    f[f < 1.0 / 255] = 0
    return f


def flat(name, a, col):
    save_rgba(np.broadcast_to(np.asarray(col, np.float32), a.shape + (3,)), a, name + '.png')
    doc['sprites'][name] = {'w': a.shape[1], 'h': a.shape[0], 'px': a.shape[1] / 2, 'py': a.shape[0] / 2, 'pivot': 'centre'}


flat('gull_shadow', blob(84, 36, [(0.5, 0.5, 0.2, 0.2, 1.0), (0.3, 0.5, 0.1, 0.12, 0.5), (0.7, 0.5, 0.1, 0.12, 0.5)], 0.30), TINT)
flat('cloud_shadow', blob(700, 380, [(0.34, 0.52, 0.15, 0.2, 1.0), (0.55, 0.42, 0.14, 0.17, 1.0), (0.7, 0.56, 0.11, 0.15, 0.9), (0.2, 0.6, 0.09, 0.12, 0.7), (0.47, 0.64, 0.16, 0.12, 0.8)], 0.22), TINT)
yy, xx = np.mgrid[0:120, 0:120].astype(np.float32)
r = np.hypot(xx - 59.5, yy - 59.5) / 60
glow = np.clip(1 - r, 0, 1) ** 2.2 * 0.8
glow[glow < 1.0 / 255] = 0
flat('lamp_glow', glow, (1.0, 0.925, 0.66))

# ---- anchors (frame px) ----
grid = {(g[0], g[1]): (g[2], g[3]) for g in meta['grid']}
G = lambda x, z: [round(v) for v in grid[(x, z)]]
by = {p['name']: p for p in pieces}
fl = lambda n, fx, fy: [round(by[n]['x'] + by[n]['w'] * fx), round(by[n]['y'] + by[n]['h'] * fy)]
doc['anchors'] = {
    'flame_tip': [round(v) for v in meta['flameTip']], 'fire_base': [round(v) for v in meta['fireBase']],
    'lamp_centre': [round(v) for v in meta['lampCentre']],
    'turtle_spots': [G(2, 6), G(6, 5), G(-6, 6)],
    'fish_spots': [[66, 430], [1462, 236], [1500, 668]],      # open sea inside the frame (the splash stands here, the fish jumps above)
    'butterfly_spots': [fl('red flowers', 0.5, 0.2), fl('yellow flowers', 0.5, 0.15), fl('flower bush', 0.45, 0.2)],
}
with open(os.path.join(OUT, 'life.json'), 'w', encoding='utf-8') as f:
    json.dump(doc, f, indent=1, default=lambda o: o.item())

# ---- preview: everything on the day-30 frame, as the phone would paint it (8-bit source-over) ----
S = lambda n: Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
im = Image.open(os.path.join(SHOTS, 'day30.png')).convert('RGBA')


def put(n, x, y, scale=1.0, rot=0.0):
    s, d = S(n), doc['sprites'][n]
    px, py = d['px'], d['py']
    if scale != 1.0:
        s = s.resize((max(1, round(s.width * scale)), max(1, round(s.height * scale))), Image.LANCZOS); px *= scale; py *= scale
    if rot:
        big = Image.new('RGBA', (s.width * 3, s.height * 3), (0, 0, 0, 0)); big.paste(s, (s.width, s.height))
        big = big.rotate(rot, Image.BICUBIC, center=(s.width + px, s.height + py)); s = big; px += s.width // 3; py += s.height // 3
    im.alpha_composite(s, (round(x - px), round(y - py))) if 0 <= round(x - px) and 0 <= round(y - py) else im.alpha_composite(s.crop((max(0, -round(x - px)), max(0, -round(y - py)), s.width, s.height)), (max(0, round(x - px)), max(0, round(y - py))))


# the crab swap: the ground with every shadow but no crab under the new card
base = Image.open(os.path.join(EXP, 'ground.png')).convert('RGBA')
for p in sorted(pieces, key=lambda p: p['id']):
    base.alpha_composite(Image.open(os.path.join(EXP, f"s_{p['id']}.png")).convert('RGBA'), (p['sx'], p['sy']))
c = doc['sprites']['crab_b']
box = (c['x'], c['y'], c['x'] + c['w'], c['y'] + c['h'])
for p in sorted(pieces, key=lambda p: p['depth']):          # the pieces again over it, crab_b in the crab's turn
    if p['id'] == '04':
        base.alpha_composite(S('crab_b'), box[:2])
    else:
        base.alpha_composite(Image.open(os.path.join(EXP, f"p_{p['id']}.png")).convert('RGBA'), (p['x'], p['y']))
im.paste(base.crop(box), box[:2])
A = doc['anchors']
put('cloud_shadow', 520, 420)
put('gull_shadow', 700, 690); put('gull_a', 640, 560)
put('gull_shadow', 1330, 330); put('gull_b', 1300, 215, rot=-12)
put('gull_a', 1420, 90, rot=10); put('gull_b', 120, 120)
put('lamp_glow', *A['lamp_centre'])
fx, fy = A['flame_tip']
put('smoke_1', fx + 2, fy - 14); put('smoke_2', fx + 10, fy - 52); put('smoke_3', fx + 26, fy - 104)
b = A['butterfly_spots']
put('butterfly_a', *b[0]); put('butterfly2_a', b[1][0], b[1][1]); put('butterfly_b', b[2][0], b[2][1], rot=20); put('butterfly2_b', b[0][0] + 60, b[0][1] - 30, rot=-25)
put('butterfly_a', 640, 380, rot=15)
t = A['turtle_spots']
put('turtle', *t[0]); put('turtle', *t[1], rot=30); put('turtle', *t[2], scale=0.85)
f = A['fish_spots']
put('splash', *f[0]); put('fish_a', f[0][0], f[0][1] - 30)
put('splash', *f[1]); put('fish_a', f[1][0], f[1][1] - 55, rot=25)
put('splash', *f[2]); put('fish_a', f[2][0] - 6, f[2][1] - 8, rot=-70)
im.convert('RGB').save(os.path.join(SHOTS, 'life_preview.png'), optimize=True)
im.convert('RGB').resize((1040, 520), Image.LANCZOS).save(os.path.join(SHOTS, 'life_preview_1040.png'), optimize=True)

# ---- halo check: every sprite at 3x over magenta and over dark teal ----
names = [n for n in doc['sprites'] if n != 'cloud_shadow'] + ['cloud_shadow']
cells = []
for n in names:
    s = S(n)
    k = 3 if n != 'cloud_shadow' else 1
    cells.append((n, s.resize((s.width * k, s.height * k), Image.NEAREST)))
cols, pad = 6, 14
rows, row, x = [], [], 0
for n, s in cells:
    if row and (len(row) == cols or x + s.width + pad > 2000):
        rows.append(row); row, x = [], 0
    row.append((n, s)); x += s.width + pad
rows.append(row)
Wd = max(sum(s.width + pad for _, s in r) for r in rows) + pad
Ht = sum(max(s.height for _, s in r) + pad + 14 for r in rows) + pad
sheet = Image.new('RGBA', (Wd, Ht * 2), '#ff00ff')
sheet.paste(Image.new('RGBA', (Wd, Ht), '#103a44'), (0, Ht))
dr = ImageDraw.Draw(sheet)
for half in (0, 1):
    y = pad + half * Ht
    for r in rows:
        x = pad
        for n, s in r:
            sheet.alpha_composite(s, (x, y)); dr.text((x, y + s.height + 1), n, fill='#ffffff'); x += s.width + pad
        y += max(s.height for _, s in r) + pad + 14
sheet.convert('RGB').save(os.path.join(SHOTS, 'life_check.png'), optimize=True)

g_old = os.path.join(ROOT, 'raw', 'G0.png')
if os.path.exists(g_old):
    d = np.abs(np.asarray(Image.open(g_old).convert('RGB'), dtype=np.int16) - np.asarray(Image.open(os.path.join(RAW, 'G0.png')).convert('RGB'), dtype=np.int16))
    print('ground now vs the export run: max diff', d.max(), 'levels, mean', round(float(d.mean()), 4))
for n, d in doc['sprites'].items():
    a = np.asarray(S(n), dtype=np.float32)[..., 3] / 255
    print(f"{n:<14} {d['w']:>4}x{d['h']:<4} pivot {d['px']},{d['py']}  max a {a.max():.2f}  partial {(((a > 0) & (a < 1)).sum() / max(1, (a > 0).sum())) * 100:4.1f}%  {os.path.getsize(os.path.join(OUT, n + '.png'))} B")
print(json.dumps(doc['anchors']))
