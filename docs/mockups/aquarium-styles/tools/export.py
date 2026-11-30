"""Aquarium game sprites for one style, by the contract in docs/mockups/aquarium-contract.md.

  python tools/export.py a          render raw parts in headless Edge, then cut sprites into export_a/
  python tools/export.py b --keep   reuse raw_b/ (no rendering): only cut, write meta.json, mock.png and the check images

All meta numbers are pixels of the 1560x780 frame. Checks: export_<s>/shots/assembled.png (1x), assembled_2x.png, fringe.png.
"""
import json, math, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
STYLE = sys.argv[1]
RAW, OUT = os.path.join(ROOT, 'raw_' + STYLE), os.path.join(ROOT, 'export_' + STYLE)
W, H = 1560, 780
COL = {'a': dict(ink='#F3F0E9', dim='#9A9891', accent='#FF2A30'), 'b': dict(ink='#FFFFFF', dim='#D8F1FA', accent='#FFD24A')}[STYLE]

if '--keep' not in sys.argv:
    subprocess.run([sys.executable, os.path.join(ROOT, 'tools', 'run.py'), f'style={STYLE}'], check=True)
os.makedirs(os.path.join(OUT, 'shots'), exist_ok=True)
G = json.load(open(os.path.join(RAW, 'geom.json')))
S, OFF = {}, {}                                   # name -> PIL sprite, its top-left in the frame it was rendered in


def raw(name):
    a = np.array(Image.open(os.path.join(RAW, name + '.png')).convert('RGBA'))
    a[a[..., 3] <= 2] = 0
    return a


def cut(name, a=None, thr=3):
    a = raw(name) if a is None else a
    ys, xs = np.where(a[..., 3] > thr)
    x0, y0, x1, y1 = int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1
    im = Image.fromarray(a[y0:y1, x0:x1], 'RGBA'); im.save(os.path.join(OUT, name + '.png'))
    S[name], OFF[name] = im, (x0, y0)
    return {'w': im.width, 'h': im.height}


def pt(part, key, rel=None):                      # a point of `part`, in the coordinates of sprite `rel` (default: its own)
    ox, oy = OFF[rel or part]
    return int(round(G[part][key][0])) - ox, int(round(G[part][key][1])) - oy


def shrink(name, size):                           # premultiplied resize of a drawn sprite
    im = Image.fromarray(raw(name), 'RGBA').convert('RGBa').resize(size, Image.LANCZOS).convert('RGBA')
    return np.array(im)


for n in ('bg', 'night'):
    Image.open(os.path.join(OUT, n + '.png')).convert('RGB').save(os.path.join(OUT, n + '.png'))
BG = {n: Image.open(os.path.join(OUT, n + '.png')).convert('RGBA') for n in ('bg', 'night')}
Image.fromarray(raw('front'), 'RGBA').save(os.path.join(OUT, 'front.png')); S['front'] = Image.open(os.path.join(OUT, 'front.png'))

sandY = int(round(G['chest_base']['b'][1]))
meta = {'frame': W, 'sandY': sandY, 'waterY': 60, 'ink': COL['ink'], 'dim': COL['dim'], 'accent': COL['accent']}
m = cut('lamp'); meta['lamp'] = {**m, 'x': OFF['lamp'][0], 'y': OFF['lamp'][1]}
m = cut('lamp_glow', thr=2); meta['lamp_glow'] = {**m, 'x': OFF['lamp_glow'][0], 'y': OFF['lamp_glow'][1]}
meta['fish'] = {}
for i in range(1, 5):
    b, t = f'fish{i}_body', f'fish{i}_tail'
    mb, mt = cut(b), cut(t)
    cx, cy = pt(b, 'c'); mx, my = pt(b, 'm'); px, py = pt(t, 'p'); ax, ay = pt(b, 'p')
    meta['fish'][f'fish{i}'] = {'body': {**mb, 'cx': cx, 'cy': cy, 'mx': mx, 'my': my}, 'tail': {**mt, 'px': px, 'py': py, 'ax': ax, 'ay': ay}}
mb, ml = cut('chest_base'), cut('chest_lid')
px, py = pt('chest_lid', 'h')
meta['chest'] = {'base': {**mb, 'x': OFF['chest_base'][0], 'y': OFF['chest_base'][1]}, 'lid': {**ml, 'px': px, 'py': py, 'ax': px + OFF['chest_lid'][0], 'ay': py + OFF['chest_lid'][1]}}
mb, ms = cut('snail_body'), cut('snail_shell')
bx, by = pt('snail_shell', 'b')
meta['snail'] = {'body': {**mb, 'ax': OFF['snail_body'][0] - OFF['snail_shell'][0], 'ay': OFF['snail_body'][1] - OFF['snail_shell'][1]}, 'shell': {**ms, 'bx': bx, 'by': by}}
meta['plants'] = {}
for n in ('plant_a', 'plant_b'):
    mp = cut(n); rx, ry = pt(n, 'r')
    meta['plants'][n] = {**mp, 'rx': rx, 'ry': ry, 'x': rx + OFF[n][0], 'y': ry + OFF[n][1]}
meta['food'] = cut('food'); meta['bubble'] = cut('bubble', shrink('bubble', (36, 36))); meta['heart'] = cut('heart')
meta['monster'] = cut('monster'); meta['eye'] = cut('eye')
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w'), indent=2)
print(json.dumps(meta))


# ---- putting it together from meta only ---------------------------------------------------------------------------------------
def rot_about(im, px, py, ang):                   # rotate about a pivot; returns a square image with the pivot in its middle
    R = int(math.ceil(max(math.hypot(x - px, y - py) for x in (0, im.width) for y in (0, im.height)))) + 2
    c = Image.new('RGBA', (2 * R, 2 * R), (0, 0, 0, 0)); c.alpha_composite(im, (R - px, R - py))
    return c.convert('RGBa').rotate(ang, resample=Image.BICUBIC).convert('RGBA'), R


def put(c, im, x, y):                             # alpha_composite that tolerates sprites hanging over the edge
    L = Image.new('RGBA', c.size, (0, 0, 0, 0)); L.paste(im, (int(x), int(y))); c.alpha_composite(L)


def fish_at(c, n, x, y, tail=0, mirror=False):
    f = meta['fish'][n]; b, t = f['body'], f['tail']; K = 220
    L = Image.new('RGBA', (2 * K, 2 * K), (0, 0, 0, 0)); bx, by = K - b['cx'], K - b['cy']
    r, R = rot_about(S[n + '_tail'], t['px'], t['py'], tail)
    L.alpha_composite(r, (bx + t['ax'] - R, by + t['ay'] - R)); L.alpha_composite(S[n + '_body'], (bx, by))
    put(c, L.transpose(Image.FLIP_LEFT_RIGHT) if mirror else L, x - K, y - K)


def chest_at(c, dx=0, ang=0):
    ch = meta['chest']; put(c, S['chest_base'], ch['base']['x'] + dx, ch['base']['y'])
    r, R = rot_about(S['chest_lid'], ch['lid']['px'], ch['lid']['py'], ang); put(c, r, ch['lid']['ax'] + dx - R, ch['lid']['ay'] - R)


def snail_at(c, x, hidden=False):
    sn = meta['snail']; sx, sy = x - sn['shell']['bx'], meta['sandY'] - sn['shell']['by']
    if hidden:                                    # the body slid back under the shell: only what the shell does not cover peeks out
        body = S['snail_body'].crop((0, 0, sn['body']['w'], sn['body']['h'])); put(c, body.resize((int(body.width * 0.45), body.height)), sx + sn['body']['ax'] + int(body.width * 0.3), sy + sn['body']['ay'])
    else:
        put(c, S['snail_body'], sx + sn['body']['ax'], sy + sn['body']['ay'])
    put(c, S['snail_shell'], sx, sy)


def base(night=False):
    c = BG['night' if night else 'bg'].copy()
    if not night:
        put(c, S['lamp_glow'], meta['lamp_glow']['x'], meta['lamp_glow']['y'])
    for n in ('plant_a', 'plant_b'):
        p = meta['plants'][n]; put(c, S[n], p['x'] - p['rx'], p['y'] - p['ry'])
    return c


def finish(c):
    put(c, S['lamp'], meta['lamp']['x'], meta['lamp']['y']); c.alpha_composite(S['front']); return c


def assembled(night):
    c = base(night)
    chest_at(c, 0, 0); chest_at(c, 240, 70); snail_at(c, 200); snail_at(c, 330, True)
    for j, (ang, mir, y) in enumerate([(-25, False, 190), (0, True, 330), (25, False, 470)]):
        for i in range(4):
            fish_at(c, f'fish{i + 1}', 230 + i * 330, y, ang, mir)
    return finish(c)


asm = Image.new('RGB', (W, H * 2)); asm.paste(assembled(False).convert('RGB'), (0, 0)); asm.paste(assembled(True).convert('RGB'), (0, H))
asm.resize((520, 520), Image.LANCZOS).save(os.path.join(OUT, 'shots', 'assembled.png'))
asm.resize((1040, 1040), Image.LANCZOS).save(os.path.join(OUT, 'shots', 'assembled_2x.png'))

# ---- fringe check: every free sprite on a light and on a dark backdrop -------------------------------------------------------------
names = [f'fish{i}_{p}' for i in range(1, 5) for p in ('body', 'tail')] + ['chest_base', 'chest_lid', 'snail_body', 'snail_shell', 'plant_a', 'plant_b', 'lamp', 'food', 'bubble', 'heart', 'eye', 'monster', 'lamp_glow']
tiles = [S[n] if S[n].width <= 480 else S[n].resize((480, max(1, S[n].height * 480 // S[n].width)), Image.LANCZOS) for n in names]
rows, row, x = [], [], 0
for t in tiles:
    if x + t.width + 16 > 1800 and row:
        rows.append(row); row, x = [], 0
    row.append(t); x += t.width + 16
rows.append(row)
hh = sum(max(t.height for t in r) + 16 for r in rows) + 16
fr = Image.new('RGBA', (1800, hh * 2), (244, 244, 240, 255)); fr.paste((14, 14, 18, 255), (0, hh, 1800, hh * 2))
y = 16
for r in rows:
    x = 16; rh = max(t.height for t in r)
    for t in r:
        for k in (0, 1):
            fr.alpha_composite(t, (x, y + k * hh + (rh - t.height) // 2))
        x += t.width + 16
    y += rh + 16
fr.convert('RGB').save(os.path.join(OUT, 'shots', 'fringe.png'))

# ---- mock.png: a still built from the sprites -------------------------------------------------------------------------------------
c = base(False)
chest_at(c, 0, 24)
bub = S['bubble']; ch = meta['chest']
for i, (dx, dy, k) in enumerate([(70, -40, 0.6), (95, -110, 0.8), (62, -190, 1.0), (104, -275, 0.75), (76, -360, 1.1), (112, -450, 0.9), (66, -520, 0.6)]):
    s = bub.resize((int(36 * k), int(36 * k)), Image.LANCZOS); put(c, s, ch['base']['x'] + dx, ch['base']['y'] + dy)
snail_at(c, 250)
fx, fy = 700, 400                                 # a pellet sinking, fish 1 going for it
put(c, S['food'], fx - S['food'].width // 2, fy - S['food'].height // 2)
f1 = meta['fish']['fish1']['body']; fish_at(c, 'fish1', fx - 26 - (f1['mx'] - f1['cx']), fy + 8 - (f1['my'] - f1['cy']), 12)
fish_at(c, 'fish2', 330, 250, -10); fish_at(c, 'fish3', 1010, 300, 8, True); fish_at(c, 'fish4', 1180, 500, -14)
put(c, S['heart'], 1215, 420)
finish(c)
mask = Image.new('L', (W, H), 0); ImageDraw.Draw(mask).rounded_rectangle([0, 0, W - 1, H - 1], 44, fill=255)
c.putalpha(mask); c.save(os.path.join(OUT, 'mock.png'))
print('ok', STYLE, sorted(os.listdir(OUT)))
