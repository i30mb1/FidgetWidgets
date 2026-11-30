"""The composed still and the checks, built ONLY from export/*.png and export/meta.json (as the phone will):

  export/mock.png        the whole scene, 1560x780
  shots/assembled.png    the robot from its parts on bg.png, 13 heaps under ground.png, the tank at 0 / 50 / 100 %,
                         once mirrored; at 520x260 and at 2x
  shots/fringe.png       every free sprite over a light and a dark backdrop, 2x
"""
import json, os
from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT, SHOTS = os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
FW, FH, GY = M['frame'], M['frame'] // 2, M['groundY']
S = {}


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def robot(fill=0.5, mirror=False):
    """The robot on its own layer; returns (image, feet point in it)."""
    R = M['robot']; pad = 60
    b = spr('body'); L = Image.new('RGBA', (b.width + pad * 2, b.height + pad * 2), (0, 0, 0, 0))
    over(L, b, pad, pad)
    f = spr('fill'); fh = max(1, int(round(f.height * fill)))
    if fill > 0:
        over(L, f.resize((f.width, fh), Image.LANCZOS), pad + R['fill']['ax'] - f.width / 2, pad + R['fill']['ay'] - fh)
    w = spr('wheel')
    for k, (cx, cy) in enumerate(((R['wheel']['ax'], R['wheel']['ay']), (R['wheel']['bx'], R['wheel']['by']))):
        over(L, w.rotate(40 * k + fill * 90, resample=Image.BICUBIC), pad + cx - w.width / 2, pad + cy - w.height / 2)
    feet = (pad + R['body']['feetX'], pad + R['body']['feetY'])
    if mirror:
        L = ImageOps.mirror(L); feet = (L.width - feet[0], feet[1])
    return L, feet


def put_robot(dst, x, fill=0.5, mirror=False):
    s = spr('robot_shadow'); over(dst, s, x - s.width / 2, GY - s.height / 2 + 4)
    L, feet = robot(fill, mirror); over(dst, L, x - feet[0], GY - feet[1])
    R = M['robot']['body']; nx = R['nozX'] - R['feetX']
    return (x - nx if mirror else x + nx, GY - R['feetY'] + R['nozY'])


def heaps(dst, hs):
    for i, hgt in enumerate(hs):
        n = 'heap_a' if i % 2 == 0 else 'heap_b'; h = M['heaps'][n]
        over(dst, spr(n), (20 + i * 40) * 3 - h['tx'], GY - hgt * 3 - h['ty'])


def scene(hs):
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg').convert('RGBA'))
    heaps(im, hs); over(im, spr('ground'), 0, M['ground']['y'])
    return im


def tufts(dst, pts):
    for i, (x, y, rot) in enumerate(pts):
        t = spr('tuft_' + 'abc'[i % 3]).rotate(rot, resample=Image.BICUBIC, expand=True)
        over(dst, t, x - t.width / 2, y - t.height / 2)


def label(dst):
    d = ImageDraw.Draw(dst)
    try:
        f1, f2 = ImageFont.truetype('segoeui.ttf', 40), ImageFont.truetype('segoeuib.ttf', 40)
    except OSError:
        return
    d.text((84, 62), 'собрано', font=f1, fill=M['dim']); d.text((84 + d.textlength('собрано ', font=f1), 62), '128', font=f2, fill=M['ink'])


# ---- mock ----------------------------------------------------------------------------------------------------------
HS = [4, -8, -20, -20, -6, 10, 22, 30, 24, 34, 28, 18, 26]
im = scene(HS)
noz = put_robot(im, 150 * 3, 0.6)
tufts(im, [(noz[0] + 30, noz[1] - 22, 20), (noz[0] + 62, noz[1] - 50, 70), (noz[0] + 110, noz[1] - 64, 130)])
tufts(im, [(x * 3, y * 3, (x * 7) % 360) for x, y in [(60, 96), (118, 58), (200, 110), (246, 40), (290, 84), (332, 132), (368, 52), (410, 100), (452, 30), (486, 128), (30, 150), (96, 132), (222, 150), (500, 70), (310, 20), (160, 78)]])
label(im)
im.convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)

# ---- assembled -------------------------------------------------------------------------------------------------------
im = scene([34, 26, 12, -4, 20, 30, 8, -10, 16, 28, 36, 22, 30])
put_robot(im, 70 * 3, 0.0); put_robot(im, 190 * 3, 0.5); put_robot(im, 310 * 3, 1.0); put_robot(im, 440 * 3, 0.5, mirror=True)
sheet = Image.new('RGB', (1040, 260 + 520 + 10), (40, 40, 48))
sheet.paste(im.resize((520, 260), Image.LANCZOS).convert('RGB'), (0, 0)); sheet.paste(im.resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 270))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- fringe ----------------------------------------------------------------------------------------------------------
names = ['body', 'wheel', 'fill', 'robot_shadow', 'heap_a', 'heap_b', 'tuft_a', 'tuft_b', 'tuft_c', 'puff']
W = sum(spr(n).width + 12 for n in names) + 12; Hh = max(spr(n).height for n in names) + 24
fr = Image.new('RGBA', (W, Hh * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, Hh, W, Hh * 2], fill=(34, 34, 48, 255))
x = 12
for n in names:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, r * Hh + 12))
    x += spr(n).width + 12
fr.resize((fr.width * 2, fr.height * 2), Image.LANCZOS).convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')
