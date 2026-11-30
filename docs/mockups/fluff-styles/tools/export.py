"""Game sprites for one style, by the contract in docs/mockups/fluff-contract.md.

  python tools/export.py a          render raw parts in headless Edge, then cut sprites into export_a/
  python tools/export.py b --keep   reuse raw_b/ (no rendering), only cut, write meta.json and the check images

Output: export_<s>/{bg,ground,heap_a,heap_b,tuft_a,tuft_b,tuft_c,puff,body,wheel,fill,robot_shadow,mock}.png, meta.json,
shots/assembled.png (1x), shots/assembled_2x.png, shots/fringe.png. All meta numbers are pixels of the 1560x780 frame.
"""
import json, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
STYLE = sys.argv[1]
RAW, OUT = os.path.join(ROOT, 'raw_' + STYLE), os.path.join(ROOT, 'export_' + STYLE)
W, H = 1560, 780
COL = {'a': dict(ink='#F3F0E9', dim='#9A9891', accent='#FF2A30', shadow=(0, 0, 0), sh_a=150),
       'b': dict(ink='#FFFFFF', dim='#D3DAF2', accent='#FFD24A', shadow=(26, 22, 70), sh_a=120)}[STYLE]

if '--keep' not in sys.argv:
    subprocess.run([sys.executable, os.path.join(ROOT, 'tools', 'run.py'), f'style={STYLE}&part=export'], check=True)
os.makedirs(os.path.join(OUT, 'shots'), exist_ok=True)
geom = json.load(open(os.path.join(RAW, 'geom.json')))
GROUND_Y = int(round(geom['feet'][1]))           # where the near wheels touch the ground


def raw(name):
    a = np.array(Image.open(os.path.join(RAW, name + '.png')).convert('RGBA'))
    a[a[..., 3] <= 2] = 0
    return a


def bbox(a, thr=3):
    ys, xs = np.where(a[..., 3] > thr)
    return int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1


def save(name, a):
    Image.fromarray(a, 'RGBA').save(os.path.join(OUT, name + '.png'))
    return Image.fromarray(a, 'RGBA')


def resize_premult(a, size):
    f = a.astype(np.float32); f[..., :3] *= f[..., 3:4] / 255
    im = Image.merge('RGBA', [Image.fromarray(f[..., i].astype(np.uint8)).resize(size, Image.LANCZOS) for i in range(4)])
    f = np.array(im).astype(np.float32); al = np.maximum(f[..., 3:4], 1)
    f[..., :3] = np.clip(f[..., :3] * 255 / al, 0, 255)
    return f.astype(np.uint8)


def soften(a, radius=2.5, mix=0.5):               # cotton, not pebbles: melt the creases between lumps a little
    f = a.astype(np.float32); al = f[..., 3:4] / 255
    bl = lambda ch: np.array(Image.fromarray(ch).filter(ImageFilter.GaussianBlur(radius)), np.float32)
    ba = np.maximum(bl((al[..., 0] * 255).astype(np.uint8)), 1)
    for i in range(3):
        f[..., i] = f[..., i] * (1 - mix) + mix * np.clip(bl((f[..., i] * al[..., 0]).astype(np.uint8)) * 255 / ba, 0, 255)
    if STYLE == 'b':                              # the warm key light turns white fluff pink: pull it back to a cool white
        lum = f[..., :3].mean(-1, keepdims=True); f[..., :3] = np.clip((f[..., :3] * 0.35 + lum * 0.65) * np.array([1.03, 1.035, 1.08]), 0, 255)
    return f.astype(np.uint8)


meta = {'frame': W, 'groundY': GROUND_Y, 'ink': COL['ink'], 'dim': COL['dim'], 'accent': COL['accent']}
S = {}                                            # name -> PIL sprite

# ---- backdrop and the front of the ground ---------------------------------------------------------------------------
bg = Image.open(os.path.join(OUT, 'bg.png')).convert('RGB'); bg.save(os.path.join(OUT, 'bg.png'))
GY, RAMP = GROUND_Y - 6, 8                        # soft top edge: the fluff fades into the ground instead of being cut by a line
g = np.dstack([np.array(bg)[GY:], np.full((H - GY, W), 255, np.uint8)])
for i in range(RAMP):
    g[i, :, 3] = int(255 * (i + 0.5) / RAMP)
S['ground'] = save('ground', g)
meta['ground'] = {'y': GY, 'h': H - GY}

# ---- heaps -------------------------------------------------------------------------------------------------------------
meta['heaps'] = {}
for n in ('heap_a', 'heap_b'):
    a = raw(n)
    a[int(geom['heapBase'][1]) + 6:] = 0          # nothing below the base
    x0, y0, x1, y1 = bbox(a); a = soften(a[y0:y1, x0:x1])
    solid = a[..., 3] > 128
    cols = np.where(solid.any(0))[0]; tx = int(round((cols.min() + cols.max()) / 2))
    top = np.array([np.argmax(solid[:, c]) if solid[:, c].any() else 10 ** 6 for c in range(a.shape[1])])
    tx = int(np.argmin(np.convolve(top, np.ones(15) / 15, 'same')[20:-20]) + 20) if n == 'heap_b' else tx
    ty = int(top[max(0, tx - 8):tx + 9].min())
    S[n] = save(n, a); meta['heaps'][n] = {'w': a.shape[1], 'h': a.shape[0], 'tx': tx, 'ty': ty}

# ---- tufts and the puff --------------------------------------------------------------------------------------------------
meta['tufts'] = {}
for n in ('tuft_a', 'tuft_b', 'tuft_c'):
    a = resize_premult(raw(n), (58, 58)); a[a[..., 3] <= 5] = 0
    x0, y0, x1, y1 = bbox(a, 5); a = a[y0:y1, x0:x1]
    S[n] = save(n, a); meta['tufts'][n] = {'w': a.shape[1], 'h': a.shape[0]}
a = raw('puff'); x0, y0, x1, y1 = bbox(a); a = soften(a[y0:y1, x0:x1])
S['puff'] = save('puff', a); meta['puff'] = {'w': a.shape[1], 'h': a.shape[0]}

# ---- the robot -------------------------------------------------------------------------------------------------------------
a = raw('body'); bx, by, x1, y1 = bbox(a); a = a[by:y1, bx:x1]
S['body'] = save('body', a)
body = {'w': a.shape[1], 'h': a.shape[0], 'feetX': int(round(geom['feet'][0])) - bx, 'feetY': GROUND_Y - by,
        'nozX': int(round(geom['nozzle'][0])) - bx, 'nozY': int(round(geom['nozzle'][1])) - by}
a = raw('wheel'); x0, y0, x1, y1 = bbox(a); d = max(x1 - x0, y1 - y0)
cx, cy = int(round(geom['centre'][0])), int(round(geom['centre'][1])); r = (d + 1) // 2 + 1
a = a[cy - r:cy + r, cx - r:cx + r]               # square, the axle exactly in the middle
S['wheel'] = save('wheel', a)
wheel = {'w': a.shape[1], 'h': a.shape[0], 'ax': int(round(geom['wheelBack'][0])) - bx, 'ay': int(round(geom['wheelBack'][1])) - by,
         'bx': int(round(geom['wheelFront'][0])) - bx, 'by': int(round(geom['wheelFront'][1])) - by}
f, fgl = raw('fill'), raw('fillglass')
a = fgl.copy(); a[..., 3] = f[..., 3]; a[a[..., 3] == 0] = 0     # colour seen through the glass, shape of the fluff
x0, y0, x1, y1 = bbox(a); a = a[y0:y1, x0:x1]
S['fill'] = save('fill', a)
fill = {'w': a.shape[1], 'h': a.shape[0], 'ax': (x0 + x1) // 2 - bx, 'ay': y1 - by}
sw, sh = 250, 40
sm = Image.new('L', (sw, sh), 0); ImageDraw.Draw(sm).ellipse([26, 11, sw - 26, sh - 11], fill=COL['sh_a'])
sm = sm.filter(ImageFilter.GaussianBlur(6))
a = np.dstack([np.full((sh, sw, 3), COL['shadow'], np.uint8), np.array(sm)])
S['robot_shadow'] = save('robot_shadow', a)
meta['robot'] = {'body': body, 'wheel': wheel, 'fill': fill, 'shadow': {'w': sw, 'h': sh}}
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w'), indent=2)
print(json.dumps(meta))


# ---- putting it together from meta only ---------------------------------------------------------------------------------------
def robot_layer(x_feet, fill_k, mirror=False):
    L = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    X = W - x_feet if mirror else x_feet
    b, wl, fl, sd = meta['robot']['body'], meta['robot']['wheel'], meta['robot']['fill'], meta['robot']['shadow']
    ox, oy = X - b['feetX'], meta['groundY'] - b['feetY']
    L.alpha_composite(S['robot_shadow'], (X - sd['w'] // 2, meta['groundY'] - sd['h'] // 2))
    L.alpha_composite(S['body'], (ox, oy))
    for k in ('a', 'b'):
        L.alpha_composite(S['wheel'], (ox + wl[k + 'x'] - wl['w'] // 2, oy + wl[k + 'y'] - wl['h'] // 2))
    hh = int(round(fl['h'] * fill_k))
    if hh > 0:
        L.alpha_composite(S['fill'].resize((fl['w'], hh), Image.LANCZOS), (ox + fl['ax'] - fl['w'] // 2, oy + fl['ay'] - hh))
    return L.transpose(Image.FLIP_LEFT_RIGHT) if mirror else L


def scene(heights, robots, extra=None):
    c = bg.convert('RGBA')
    for i, hgt in enumerate(heights):
        n = 'heap_a' if i % 2 == 0 else 'heap_b'; m = meta['heaps'][n]
        c.alpha_composite(S[n], ((20 + 40 * i) * 3 - m['tx'], meta['groundY'] - int(hgt * 3) - m['ty']))
    c.alpha_composite(S['ground'], (0, meta['ground']['y']))
    for r_ in robots:
        c.alpha_composite(robot_layer(*r_))
    if extra:
        extra(c)
    return c


asm = scene([8, 20, 34, 48, 56, 40, 26, 12, 0, 18, 38, 52, 30], [(250, 0.0), (640, 0.5), (1010, 1.0), (1330, 0.5, True)])
asm.convert('RGB').resize((520, 260), Image.LANCZOS).save(os.path.join(OUT, 'shots', 'assembled.png'))
asm.convert('RGB').resize((1040, 520), Image.LANCZOS).save(os.path.join(OUT, 'shots', 'assembled_2x.png'))

# ---- fringe check: every free sprite on a light and on a dark backdrop ----------------------------------------------------------
names = ['heap_a', 'heap_b', 'puff', 'body', 'wheel', 'fill', 'robot_shadow', 'tuft_a', 'tuft_b', 'tuft_c']
cw = sum(S[n].width + 20 for n in names) + 20; chh = max(S[n].height for n in names) + 40
fr = Image.new('RGBA', (cw, chh * 2), (244, 244, 240, 255)); fr.paste((14, 14, 18, 255), (0, chh, cw, chh * 2))
x = 20
for n in names:
    for row in (0, 1):
        fr.alpha_composite(S[n], (x, row * chh + (chh - S[n].height) // 2))
    x += S[n].width + 20
fr.convert('RGB').save(os.path.join(OUT, 'shots', 'fringe.png'))


# ---- mock.png: the still, built from the sprites -----------------------------------------------------------------------------------
def extra(c):
    tn = ['tuft_a', 'tuft_b', 'tuft_c']
    air = [(150, 94, 1.1), (338, 92, 1.15), (446, 122, 1.05), (58, 148, 1.05), (232, 100, 0.95), (118, 76, 0.9), (287, 124, 0.95), (372, 46, 0.9), (402, 98, 0.85), (344, 152, 0.9), (262, 52, 0.85),
           (30, 102, 0.8), (204, 62, 0.75), (300, 30, 0.7), (424, 62, 0.7), (474, 102, 0.8), (142, 130, 0.8), (498, 44, 0.6), (88, 112, 0.7)]
    b = meta['robot']['body']; nx, ny = 557 - b['feetX'] + b['nozX'], meta['groundY'] - b['feetY'] + b['nozY']
    for i in range(7):                            # the stream: an arc from the heap into the nozzle
        t = i / 6; px = 915 + (nx + 8 - 915) * t; py = 520 + (ny - 520) * t - 62 * np.sin(np.pi * t ** 0.8) + 8 * np.sin(t * 9); air.append((px / 3, py / 3, 1.0 - 0.55 * t))
    for i, (fx, fy, k) in enumerate(air):
        s = S[tn[i % 3]].rotate(i * 67, resample=Image.BICUBIC, expand=True); s = s.resize((max(4, int(s.width * k)), max(4, int(s.height * k))), Image.LANCZOS)
        c.alpha_composite(s, (int(fx * 3 - s.width / 2), int(fy * 3 - s.height / 2)))
    c.alpha_composite(Image.open(os.path.join(RAW, 'hud.png')).convert('RGBA'))


mock = scene([-9, -9, -9, -9, -9, -9, 4, 20, 31, 38, 30, 42, 35], [(557, 0.58)], extra)
mask = Image.new('L', (W, H), 0); ImageDraw.Draw(mask).rounded_rectangle([0, 0, W - 1, H - 1], 44, fill=255)
mock.putalpha(mask); mock.save(os.path.join(OUT, 'mock.png'))
print('ok', STYLE, sorted(os.listdir(OUT)))
