"""The composed still and the checks, built ONLY from export/*.png and export/meta.json (as the phone will):

  export/mock.png        the whole scene, 1560x780
  shots/assembled.png    day and night at 520x260 and at 2x (chest shut / lid at 70 deg, snail out / hidden, fish
                         right and mirrored), then every fish right and mirrored with the tail at -25, 0, +25 deg
  shots/egg.png          the easter egg: the monster behind, the eye at the glass
  shots/fringe.png       every free sprite over a light and a dark backdrop
"""
import json, os
from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT, SHOTS = os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
FW, FH, SAND = M['frame'], M['frame'] // 2, M['sandY']
S = {}


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def turned(size, sprite, at, pivot, deg):
    """sprite with its `pivot` at `at` on an empty layer, turned by deg (counter-clockwise) about it."""
    L = Image.new('RGBA', size, (0, 0, 0, 0)); L.paste(sprite, (int(round(at[0] - pivot[0])), int(round(at[1] - pivot[1]))))
    return L.rotate(deg, resample=Image.BICUBIC, center=at) if deg else L


def fish(n, tail=0, mirror=False):
    """-> (layer, centre in it): the tail behind the body, wagged about its brad."""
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


def chest(dst, lid=0):
    C = M['chest']
    over(dst, spr('chest_base'), C['base']['x'], C['base']['y'])
    dst.alpha_composite(turned(dst.size, spr('chest_lid'), (C['lid']['ax'], C['lid']['ay']), (C['lid']['px'], C['lid']['py']), lid))


def snail(dst, x, hidden=False):
    Sn = M['snail']; tl = (x - Sn['shell']['bx'], SAND - Sn['shell']['by'])
    b = spr('snail_body')
    if hidden:
        b = b.crop((0, 0, int(b.width * 0.42), b.height))
        over(dst, b, tl[0] + Sn['body']['ax'] + 8, tl[1] + Sn['body']['ay'])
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


def scene(night=False, lid=0, hidden=False, mirror=False, tail=0):
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('night' if night else 'bg').convert('RGBA'))
    plants(im); chest(im, lid); snail(im, 560, hidden)
    put_fish(im, 'fish1', 420, 300, tail, mirror); put_fish(im, 'fish2', 980, 250, -tail, mirror)
    put_fish(im, 'fish3', 700, 470, tail, not mirror); put_fish(im, 'fish4', 1180, 430, tail, mirror)
    if lid:
        cx = M['chest']['base']['x'] + M['chest']['base']['w'] / 2
        bubbles(im, [(cx - 10, 560, 0.8), (cx + 14, 500, 1.0), (cx - 6, 430, 0.7), (cx + 8, 360, 1.1), (cx - 12, 280, 0.8), (cx + 4, 200, 0.6)])
    lamp(im, not night)
    im.alpha_composite(spr('front'))
    return im


# ---- mock ----------------------------------------------------------------------------------------------------------
im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg').convert('RGBA'))
plants(im); chest(im, 22); snail(im, 590)
cx = M['chest']['base']['x'] + M['chest']['base']['w'] / 2
bubbles(im, [(cx + 30, 548, 0.7), (cx + 46, 486, 1.0), (cx + 30, 410, 0.75), (cx + 50, 330, 1.1), (cx + 34, 250, 0.8), (cx + 44, 170, 0.6)])
put_fish(im, 'fish2', 1090, 215, 12, True); put_fish(im, 'fish3', 300, 470, -14, True); put_fish(im, 'fish4', 1260, 400, 10)
m = put_fish(im, 'fish1', 560, 330, 18)
over(im, spr('food'), m[0] + 44, m[1] + 20); over(im, spr('food'), 760, 150)
over(im, spr('heart'), 262, 392)
lamp(im, True); im.alpha_composite(spr('front')); label(im)
im.convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)

# ---- assembled -------------------------------------------------------------------------------------------------------
day, night = scene(False, 0, False, False, 0), scene(True, 70, True, True, 25)
cells = []
for n in M['fish']:
    for mir in (False, True):
        for t in (-25, 0, 25):
            L, c = fish(n, t, mir); cell = Image.new('RGBA', (300, 240), (58, 137, 182, 255)); over(cell, L, 150 - c[0], 120 - c[1]); cells.append(cell)
grid = Image.new('RGB', (1040, 4 * 140), (40, 40, 48))
for i, c in enumerate(cells):
    grid.paste(c.resize((173, 138), Image.LANCZOS).convert('RGB'), ((i % 6) * 173, (i // 6) * 140))
sheet = Image.new('RGB', (1040, 260 + 10 + 520 + 10 + 520 + 10 + grid.height), (40, 40, 48))
sheet.paste(day.resize((520, 260), Image.LANCZOS).convert('RGB'), (0, 0)); sheet.paste(night.resize((520, 260), Image.LANCZOS).convert('RGB'), (520, 0))
sheet.paste(day.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 270)); sheet.paste(night.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 800))
sheet.paste(grid, (0, 1330))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- the easter egg ------------------------------------------------------------------------------------------------------
im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg').convert('RGBA'))
over(im, spr('monster'), 10, 60); plants(im); chest(im, 0); snail(im, 560)
put_fish(im, 'fish3', 300, 500, 0, True)
e = spr('eye'); over(im, e, 780 - e.width / 2, 350 - e.height / 2)
lamp(im, True); im.alpha_composite(spr('front'))
im.resize((1040, 520), Image.LANCZOS).convert('RGB').save(os.path.join(SHOTS, 'egg.png'), optimize=True)

# ---- fringe ----------------------------------------------------------------------------------------------------------
names = [f'fish{i}_{p}' for i in range(1, 5) for p in ('body', 'tail')] + ['chest_base', 'chest_lid', 'snail_body', 'snail_shell', 'plant_a', 'plant_b', 'lamp', 'food', 'bubble', 'heart']
# ---- daily: all eight arrivals and the clock in place, day and night -------------------------------------------------
DD = json.load(open(os.path.join(OUT, 'daily.json')))
DJ, CK = DD['items'], DD['clock']


def clock(dst, text='09:41'):
    ws = [CK['colonW'] if ch == ':' else CK['w'] for ch in text]
    x = CK['x'] - (sum(ws) + CK['gap'] * (len(text) - 1)) / 2
    for ch, w in zip(text, ws):
        over(dst, spr('colon' if ch == ':' else 'digit_' + ch), x, CK['y'] - CK['h'] / 2); x += w + CK['gap']


def daily_scene(night):
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('night' if night else 'bg').convert('RGBA'))
    over(im, spr('monster'), -500 if night else 700, 90)
    for it in DJ:
        if it['kind'] == 'prop':
            over(im, spr('day_' + it['name']), it['x'] - it['px'], it['y'] - it['py'])
    plants(im); chest(im, 0); snail(im, 430)
    put_fish(im, 'fish1', 640, 320, 10); put_fish(im, 'fish2', 1040, 250, -10, True); put_fish(im, 'fish3', 760, 490, 0, True); put_fish(im, 'fish4', 1200, 410, 10)
    for it in DJ:
        if it['kind'] != 'prop':
            over(im, spr('day_' + it['name']), it['x'] - it['px'], it['y'] - it['py'])
    clock(im)
    lamp(im, not night); im.alpha_composite(spr('front')); label(im)
    return im


day, night = daily_scene(False), daily_scene(True)
sheet = Image.new('RGB', (1040, 260 + 10 + 520 + 10 + 520), (40, 40, 48))
sheet.paste(day.resize((520, 260), Image.LANCZOS).convert('RGB'), (0, 0)); sheet.paste(night.resize((520, 260), Image.LANCZOS).convert('RGB'), (520, 0))
sheet.paste(day.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 270)); sheet.paste(night.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 800))
sheet.save(os.path.join(SHOTS, 'daily.png'), optimize=True)
names += ['day_' + it['name'] for it in DJ] + ['digit_%d' % d for d in range(10)] + ['colon']
W = sum(spr(n).width + 12 for n in names) + 12; Hh = max(spr(n).height for n in names) + 24
fr = Image.new('RGBA', (W, Hh * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, Hh, W, Hh * 2], fill=(20, 26, 52, 255))
x = 12
for n in names:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, r * Hh + 12))
    x += spr(n).width + 12
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')
