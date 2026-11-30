"""Aquarium sprites, the Nothing style with acid glossy creatures (contracts: ../aquarium-contract.md, ../aquarium-daily-contract.md).

  python tools/build.py          render the raw parts in headless Edge (scene.js), cut the sprites, write the json, make the checks
  python tools/build.py --keep   reuse raw/ (no rendering)

Everything in export/meta.json and export/daily.json is in pixels of the 1560x780 frame. The checks in shots/ are put
together with PIL from export/ and the two json files only.
"""
import json, math, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT, SHOTS = os.path.join(ROOT, 'raw'), os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
W, H = 1560, 780
INK, DIM, ACCENT = '#F3F0E9', '#9A9891', '#FF3B41'

if '--keep' not in sys.argv:
    subprocess.run([sys.executable, os.path.join(ROOT, 'tools', 'run.py'), '--timeout', '900'], check=True)
os.makedirs(SHOTS, exist_ok=True)
G = json.load(open(os.path.join(RAW, 'geom.json')))
S, OFF = {}, {}


def raw(name):
    a = np.array(Image.open(os.path.join(RAW, name + '.png')).convert('RGBA'))
    a[a[..., 3] <= 2] = 0
    return a


def cut(name, a=None, thr=3):
    a = raw(name) if a is None else a
    ys, xs = np.where(a[..., 3] > thr)
    x0, y0, x1, y1 = int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1
    im = Image.fromarray(a[y0:y1, x0:x1], 'RGBA'); im.save(os.path.join(OUT, name + '.png'), optimize=True)
    S[name], OFF[name] = im, (x0, y0)
    return {'w': im.width, 'h': im.height}


def pt(part, key, rel=None):
    ox, oy = OFF[rel or part]
    return int(round(G[part][key][0])) - ox, int(round(G[part][key][1])) - oy


def shrink(name, size):
    return np.array(Image.fromarray(raw(name), 'RGBA').convert('RGBa').resize(size, Image.LANCZOS).convert('RGBA'))


for n in ('bg', 'night'):
    Image.open(os.path.join(OUT, n + '.png')).convert('RGB').save(os.path.join(OUT, n + '.png'), optimize=True)
Image.fromarray(raw('front'), 'RGBA').save(os.path.join(OUT, 'front.png'), optimize=True)

# ---- meta.json -------------------------------------------------------------------------------------------------------
sandY = int(round(G['chest_base']['b'][1]))
meta = {'frame': W, 'sandY': sandY, 'waterY': 60, 'ink': INK, 'dim': DIM, 'accent': ACCENT}
m = cut('lamp'); meta['lamp'] = {**m, 'x': OFF['lamp'][0], 'y': OFF['lamp'][1]}
m = cut('lamp_glow', thr=2); meta['lamp_glow'] = {**m, 'x': OFF['lamp_glow'][0], 'y': OFF['lamp_glow'][1]}
meta['fish'] = {}
for i in range(1, 5):
    b, t = f'fish{i}_body', f'fish{i}_tail'
    mb, mt = cut(b), cut(t)
    cx, cy = pt(b, 'c'); mx, my = pt(b, 'm'); px, py = pt(t, 'p'); ax, ay = pt(b, 'p')
    meta['fish'][f'fish{i}'] = {'body': {**mb, 'cx': cx, 'cy': cy, 'mx': min(mx, mb['w'] - 1), 'my': my}, 'tail': {**mt, 'px': px, 'py': py, 'ax': ax, 'ay': ay}}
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
meta['food'] = cut('food'); meta['bubble'] = cut('bubble', shrink('bubble', (38, 38))); meta['heart'] = cut('heart')
meta['monster'] = cut('monster', thr=5); meta['eye'] = cut('eye')
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w'), indent=1)

# ---- daily.json: the eight arrivals ----------------------------------------------------------------------------------
KIND = [('starfish', 'sitter'), ('jellyfish', 'floater'), ('crab', 'crawler'), ('castle', 'prop'), ('seahorse', 'floater'), ('shell', 'sitter'), ('helmet', 'prop'), ('submarine', 'floater')]
items = []
for name, kind in KIND:
    n = 'day_' + name; mm = cut(n)
    px, py = pt(n, 'c' if kind == 'floater' else 'b')
    it = {'name': name, 'kind': kind, **mm, 'px': px, 'py': py, 'x': px + OFF[n][0], 'y': py + OFF[n][1]}
    if kind == 'crawler':
        it['range'] = 60
    items.append(it)

# ---- the clock: dot-matrix digits, all in one box ---------------------------------------------------------------------
FONT = {'0': '01110 10001 10001 10001 10001 10001 01110', '1': '00100 01100 00100 00100 00100 00100 01110', '2': '01110 10001 00001 00010 00100 01000 11111',
        '3': '11110 00001 00001 01110 00001 00001 11110', '4': '00010 00110 01010 10010 11111 00010 00010', '5': '11111 10000 11110 00001 00001 10001 01110',
        '6': '00110 01000 10000 11110 10001 10001 01110', '7': '11111 00001 00010 00100 01000 01000 01000', '8': '01110 10001 10001 01110 10001 10001 01110',
        '9': '01110 10001 10001 01111 00001 00010 01100'}
DW, DH, CW, PITCH, DOT, K = 84, 108, 40, 13, 5.3, 4
ink = tuple(int(INK[i:i + 2], 16) for i in (1, 3, 5))


def dots(w, pts):
    """off-white beads with a glint and a soft halo; pts are dot centres in sprite pixels"""
    core = Image.new('L', (w * K, DH * K), 0); d = ImageDraw.Draw(core)
    for x, y in pts:
        d.ellipse([(x - DOT) * K, (y - DOT) * K, (x + DOT) * K, (y + DOT) * K], fill=255)
    core = core.resize((w, DH), Image.LANCZOS)
    halo = core.filter(ImageFilter.GaussianBlur(5)).point(lambda v: min(255, int(v * 0.5)))
    dark = core.filter(ImageFilter.GaussianBlur(3)).point(lambda v: min(255, int(v * 0.9)))            # a dark seat: keeps the digit readable over the lamp's light
    im = Image.new('RGBA', (w, DH), (0, 0, 0, 0))
    im.alpha_composite(Image.merge('RGBA', [Image.new('L', (w, DH), 8)] * 3 + [dark.transform((w, DH), Image.AFFINE, (1, 0, -2, 0, 1, -3))]))
    im.alpha_composite(Image.merge('RGBA', [Image.new('L', (w, DH), c) for c in ink] + [halo]))
    im.alpha_composite(Image.merge('RGBA', [Image.new('L', (w, DH), c) for c in ink] + [core]))
    gl = Image.new('L', (w * K, DH * K), 0); d = ImageDraw.Draw(gl)
    for x, y in pts:
        d.ellipse([(x - 2.6) * K, (y - 3.0) * K, (x - 0.2) * K, (y - 0.8) * K], fill=235)
    im.alpha_composite(Image.merge('RGBA', [Image.new('L', (w, DH), 255)] * 3 + [gl.resize((w, DH), Image.LANCZOS)]))
    return im


for ch, rows in FONT.items():
    rows = rows.split(); x0, y0 = (DW - 4 * PITCH) / 2, (DH - 6 * PITCH) / 2
    im = dots(DW, [(x0 + c * PITCH, y0 + r * PITCH) for r in range(7) for c in range(5) if rows[r][c] == '1'])
    im.save(os.path.join(OUT, f'digit_{ch}.png'), optimize=True); S['digit_' + ch] = im
im = dots(CW, [(CW / 2, DH / 2 - 1.5 * PITCH), (CW / 2, DH / 2 + 1.5 * PITCH)]); im.save(os.path.join(OUT, 'colon.png'), optimize=True); S['colon'] = im
daily = {'items': items, 'clock': {'w': DW, 'h': DH, 'colonW': CW, 'x': 780, 'y': 124, 'gap': -10}}
json.dump(daily, open(os.path.join(OUT, 'daily.json'), 'w'), indent=1)
print(json.dumps(meta)); print(json.dumps(daily))

# ======================================================================================================================
# From here on: only export/*.png and the two json files, as the phone will use them.
M = json.load(open(os.path.join(OUT, 'meta.json'))); DD = json.load(open(os.path.join(OUT, 'daily.json'))); DJ, CK = DD['items'], DD['clock']
SAND = M['sandY']; S = {}


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def turned(size, sprite, at, pivot, deg):
    L = Image.new('RGBA', size, (0, 0, 0, 0)); L.paste(sprite, (int(round(at[0] - pivot[0])), int(round(at[1] - pivot[1]))))
    return L.convert('RGBa').rotate(deg, resample=Image.BICUBIC, center=at).convert('RGBA') if deg else L


def fish(n, tail=0, mirror=False):
    F = M['fish'][n]; pad = 90
    b, t = spr(n + '_body'), spr(n + '_tail')
    L = Image.new('RGBA', (b.width + pad * 2, b.height + pad * 2), (0, 0, 0, 0))
    L.alpha_composite(turned(L.size, t, (pad + F['tail']['ax'], pad + F['tail']['ay']), (F['tail']['px'], F['tail']['py']), tail))
    over(L, b, pad, pad)
    c = (pad + F['body']['cx'], pad + F['body']['cy'])
    if mirror:
        L = ImageOps.mirror(L); c = (L.width - c[0], c[1])
    return L, c


def put_fish(dst, n, x, y, tail=0, mirror=False):
    L, c = fish(n, tail, mirror); over(dst, L, x - c[0], y - c[1])
    F = M['fish'][n]['body']; dx = F['mx'] - F['cx']
    return (x - dx if mirror else x + dx, y + F['my'] - F['cy'])


def chest(dst, lid=0, dx=0):
    C = M['chest']
    over(dst, spr('chest_base'), C['base']['x'] + dx, C['base']['y'])
    dst.alpha_composite(turned(dst.size, spr('chest_lid'), (C['lid']['ax'] + dx, C['lid']['ay']), (C['lid']['px'], C['lid']['py']), lid))


def snail(dst, x, hidden=False):
    Sn = M['snail']; tl = (x - Sn['shell']['bx'], SAND - Sn['shell']['by'])
    b = spr('snail_body')
    if hidden:
        b = b.crop((0, 0, int(b.width * 0.42), b.height)); over(dst, b, tl[0] + Sn['body']['ax'] + 8, tl[1] + Sn['body']['ay'])
    else:
        over(dst, b, tl[0] + Sn['body']['ax'], tl[1] + Sn['body']['ay'])
    over(dst, spr('snail_shell'), *tl)


def plants(dst):
    for n, p in M['plants'].items():
        over(dst, spr(n), p['x'] - p['rx'], p['y'] - p['ry'])


def bubbles(dst, pts):
    b = spr('bubble')
    for x, y, k in pts:
        s = b.resize((max(2, int(b.width * k)), max(2, int(b.height * k))), Image.LANCZOS); over(dst, s, x - s.width / 2, y - s.height / 2)


def lamp(dst, on=True):
    if on:
        over(dst, spr('lamp_glow'), M['lamp_glow']['x'], M['lamp_glow']['y'])
    over(dst, spr('lamp'), M['lamp']['x'], M['lamp']['y'])


def label(dst):
    d = ImageDraw.Draw(dst)
    try:
        f1, f2 = ImageFont.truetype('segoeui.ttf', 38), ImageFont.truetype('segoeuib.ttf', 38)
    except OSError:
        return
    d.text((92, 84), 'накормлены', font=f1, fill=M['dim']); d.text((92 + d.textlength('накормлены ', font=f1), 84), '12', font=f2, fill=M['ink'])


def clock(dst, text='09:41'):
    ws = [CK['colonW'] if ch == ':' else CK['w'] for ch in text]
    x = CK['x'] - (sum(ws) + CK['gap'] * (len(text) - 1)) / 2
    for ch, w in zip(text, ws):
        over(dst, spr('colon' if ch == ':' else 'digit_' + ch), x, CK['y'] - CK['h'] / 2); x += w + CK['gap']


def start(night):
    im = Image.new('RGBA', (W, H)); im.paste(spr('night' if night else 'bg').convert('RGBA')); return im


def rounded(im):
    mask = Image.new('L', im.size, 0); ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.width - 1, im.height - 1], 44, fill=255)
    out = Image.new('RGBA', im.size, (40, 40, 48, 255)); out.paste(im, (0, 0), mask); return out


def sheet_of(day, night, extra=None):
    day, night = rounded(day), rounded(night)
    sh = Image.new('RGB', (1040, 260 + 10 + 520 + 10 + 520 + (10 + extra.height if extra else 0)), (40, 40, 48))
    sh.paste(day.resize((520, 260), Image.LANCZOS).convert('RGB'), (0, 0)); sh.paste(night.resize((520, 260), Image.LANCZOS).convert('RGB'), (520, 0))
    sh.paste(day.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 270)); sh.paste(night.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 800))
    if extra:
        sh.paste(extra, (0, 1330))
    return sh


# ---- mock.png ----------------------------------------------------------------------------------------------------------
im = start(False); plants(im); chest(im, 24); snail(im, 560)
cx = M['chest']['base']['x'] + M['chest']['base']['w'] / 2
bubbles(im, [(cx + 30, 540, 0.7), (cx + 46, 478, 1.0), (cx + 30, 400, 0.75), (cx + 50, 320, 1.1), (cx + 34, 240, 0.8), (cx + 44, 170, 0.6)])
put_fish(im, 'fish2', 1090, 235, 12, True); put_fish(im, 'fish3', 330, 400, -14, True); put_fish(im, 'fish4', 1240, 420, 10)
mth = put_fish(im, 'fish1', 600, 330, 18)
over(im, spr('food'), mth[0] + 40, mth[1] + 18); over(im, spr('food'), 760, 190)
over(im, spr('heart'), 1290, 330)
lamp(im, True); im.alpha_composite(spr('front')); label(im)
im.convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)


# ---- shots/assembled.png -------------------------------------------------------------------------------------------------
def scene(night, lid, hidden, mirror, tail):
    im = start(night); plants(im); chest(im, lid); snail(im, 560, hidden)
    put_fish(im, 'fish1', 420, 320, tail, mirror); put_fish(im, 'fish2', 980, 270, -tail, mirror)
    put_fish(im, 'fish3', 680, 430, tail, not mirror); put_fish(im, 'fish4', 1180, 450, tail, mirror)
    if lid:
        bubbles(im, [(cx - 10, 540, 0.8), (cx + 14, 480, 1.0), (cx - 6, 410, 0.7), (cx + 8, 340, 1.1), (cx - 12, 260, 0.8), (cx + 4, 190, 0.6)])
    lamp(im, not night); im.alpha_composite(spr('front')); return im


cells = []
for n in M['fish']:
    for mir in (False, True):
        for t in (-25, 0, 25):
            L, c = fish(n, t, mir); cell = Image.new('RGBA', (300, 240), (11, 11, 12, 255)); over(cell, L, 150 - c[0], 120 - c[1]); cells.append(cell)
grid = Image.new('RGB', (1040, 4 * 140), (40, 40, 48))
for i, c in enumerate(cells):
    grid.paste(c.resize((173, 138), Image.LANCZOS).convert('RGB'), ((i % 6) * 173, (i // 6) * 140))
sheet_of(scene(False, 0, False, False, 0), scene(True, 70, True, True, 25), grid).save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- shots/egg.png: the monster behind and the eye at the glass, by day (as the code dims it) and by night --------------------
def egg(night):
    im = start(night)
    if not night:
        im = Image.blend(im, start(True), 0.7)
    mo = spr('monster').copy(); mo.putalpha(mo.getchannel('A').point(lambda v: int(v * 0.85))); over(im, mo, 10, 120)
    plants(im); chest(im, 0); snail(im, 560); put_fish(im, 'fish3', 300, 470, 0, True); put_fish(im, 'fish1', 1300, 300, 0)
    e = spr('eye'); e = e.resize((int(e.width * 1.5), int(e.height * 1.5)), Image.LANCZOS) if night else e
    over(im, e, 780 - e.width / 2, 390 - e.height / 2)
    over(im, spr('lamp'), M['lamp']['x'], M['lamp']['y']); im.alpha_composite(spr('front')); return rounded(im)


eg = Image.new('RGB', (1040, 1050), (40, 40, 48))
eg.paste(egg(False).resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 0)); eg.paste(egg(True).resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 530))
eg.save(os.path.join(SHOTS, 'egg.png'), optimize=True)


# ---- shots/daily.png: all eight arrivals and the clock, day and night ------------------------------------------------------
def daily_scene(night):
    im = start(night)
    for it in DJ:
        if it['kind'] == 'prop':
            over(im, spr('day_' + it['name']), it['x'] - it['px'], it['y'] - it['py'])
    plants(im); chest(im, 0); snail(im, 596)
    put_fish(im, 'fish1', 680, 350, 10); put_fish(im, 'fish2', 1040, 270, -10, True); put_fish(im, 'fish3', 930, 440, 0, True); put_fish(im, 'fish4', 1210, 420, 10)
    for it in DJ:
        if it['kind'] != 'prop':
            over(im, spr('day_' + it['name']), it['x'] - it['px'], it['y'] - it['py'])
    lamp(im, not night); im.alpha_composite(spr('front')); clock(im); label(im)
    return im


d0, d1 = daily_scene(False), daily_scene(True)
sheet_of(d0, d1).save(os.path.join(SHOTS, 'daily.png'), optimize=True)
rounded(d0).convert('RGB').save(os.path.join(SHOTS, 'daily_day_full.png'), optimize=True)
rounded(d1).convert('RGB').save(os.path.join(SHOTS, 'daily_night_full.png'), optimize=True)

# ---- shots/fringe.png: every free sprite on a light and on a dark backdrop ---------------------------------------------------
names = [f'fish{i}_{p}' for i in range(1, 5) for p in ('body', 'tail')] + ['chest_base', 'chest_lid', 'snail_body', 'snail_shell', 'plant_a', 'plant_b', 'lamp', 'food', 'bubble', 'heart']
names += ['day_' + it['name'] for it in DJ] + ['digit_%d' % d for d in range(10)] + ['colon', 'eye', 'monster', 'lamp_glow']
tiles = [spr(n) if spr(n).width <= 480 else spr(n).resize((480, max(1, spr(n).height * 480 // spr(n).width)), Image.LANCZOS) for n in names]
rows, row, x = [], [], 0
for t in tiles:
    if x + t.width + 16 > 1800 and row:
        rows.append(row); row, x = [], 0
    row.append(t); x += t.width + 16
rows.append(row)
hh = sum(max(t.height for t in r) + 16 for r in rows) + 16
fr = Image.new('RGBA', (1800, hh * 2), (244, 244, 240, 255)); fr.paste((11, 11, 12, 255), (0, hh, 1800, hh * 2))
y = 16
for r in rows:
    x = 16; rh = max(t.height for t in r)
    for t in r:
        for k in (0, 1):
            fr.alpha_composite(t, (x, y + k * hh + (rh - t.height) // 2))
        x += t.width + 16
    y += rh + 16
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('ok', len(os.listdir(OUT)), 'files in export')
