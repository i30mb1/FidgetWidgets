"""The composed stills and the checks, built ONLY from export/*.png, export/meta.json and the game's fixed grid:

  export/mock.png, export/mock_won.png
  shots/assembled.png    all sixteen pictures on faces; a mixed board; the banner with a line of type; the mascot with each head at
                         0 and +-10; clock 09:41 and 23:58; at 520x520 and at 260x260
  shots/fringe.png       every free sprite over a light and a dark backdrop
"""
import json, os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT, SHOTS = os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
F = M['frame']
S = {}
FONT = lambda px: ImageFont.truetype('C:/Windows/Fonts/segoeuib.ttf', px)


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def piv(dst, name, m, deg=0):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(spr(name), (m['x'] - m['px'], m['y'] - m['py']))
    dst.alpha_composite(L.rotate(deg, resample=Image.BICUBIC, center=(m['x'], m['y'])) if deg else L)


def frame(cards, clock='09:41', head='m_head', deg=0, moves='7', won=False):
    """cards: sixteen entries, None = face down, else the picture's number."""
    im = Image.new('RGBA', (F, F)); im.paste(spr('bg').convert('RGBA'))
    for p, c in enumerate(cards):
        x, y = (16 + (p % 4) * 124) * 3, (56 + (p // 4) * 114) * 3
        if c is None:
            over(im, spr('back'), x, y)
        else:
            over(im, spr('face'), x, y); over(im, spr('pic_%02d' % c), x + M['pic']['x'], y + M['pic']['y'])
    m = M['mascot']; over(im, spr('m_body'), m['body']['x'], m['body']['y']); piv(im, head, m['head'], deg)
    k = M['clock']; ws = [k['colonW'] if ch == ':' else k['w'] for ch in clock]
    x = k['x'] - (sum(ws) + k['gap'] * (len(clock) - 1)) / 2
    for ch, w in zip(clock, ws):
        over(im, spr('colon' if ch == ':' else 'digit_' + ch), x, k['y'] - k['h'] / 2); x += w + k['gap']
    dr = ImageDraw.Draw(im)
    f = FONT(48); t = 'ходов '; wn = dr.textlength(moves, font=f); wt = dr.textlength(t, font=f)
    dr.text((M['moves']['x'] - wn, M['moves']['y']), moves, font=f, fill=M['ink'], anchor='ls'); dr.text((M['moves']['x'] - wn - wt, M['moves']['y']), t, font=f, fill=M['dim'], anchor='ls')
    if won:
        w = M['won']; over(im, spr('won'), w['x'], w['y'])
        ImageDraw.Draw(im).text((w['lineX'], w['lineY']), 'тап — новая игра', font=FONT(42), fill=M['dim'], anchor='ms')
        for i, (sx, sy) in enumerate(((250, 520), (1290, 560), (330, 1040), (1230, 1010))):
            over(im, spr('spark'), sx, sy)
    return im


N = None
mixed = [0, N, N, 5, N, 8, 0, N, N, N, 13, N, 5, N, N, N]
frame(mixed).convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)
allup = [0, 7, 3, 5, 1, 4, 6, 2, 3, 0, 5, 1, 7, 2, 4, 6]
frame(allup, head='m_head_joy', moves='23', won=True).convert('RGB').save(os.path.join(OUT, 'mock_won.png'), optimize=True)

# ---- assembled --------------------------------------------------------------------------------------------------------------
frames = [frame(list(range(16)), '09:41', 'm_head', 0), frame(mixed, '23:58', 'm_head', 10, '12'), frame(mixed[::-1], '09:41', 'm_head_joy', -10, '4'),
          frame([8, 9, 10, 11, 12, 13, 14, 15] * 2, '23:58', 'm_head_joy', 10, '31', True)]
sheet = Image.new('RGB', (1560, 1060 + 800), (40, 40, 48))
for i, f in enumerate(frames[:3]):
    sheet.paste(f.resize((520, 520), Image.LANCZOS).convert('RGB'), (i * 520, 0))
sheet.paste(frames[3].resize((520, 520), Image.LANCZOS).convert('RGB'), (0, 530))
for i, f in enumerate(frames):
    sheet.paste(f.resize((260, 260), Image.LANCZOS).convert('RGB'), (530 + (i % 2) * 265, 530 + (i // 2) * 265))
# the mascot close up: each head at 0 and +-10
m = M['mascot']
for j, (hd, a) in enumerate((('m_head', 0), ('m_head', 10), ('m_head', -10), ('m_head_joy', 0), ('m_head_joy', 10), ('m_head_joy', -10))):
    L = Image.new('RGBA', (F, F), (242, 181, 138, 255)); over(L, spr('m_body'), m['body']['x'], m['body']['y']); piv(L, hd, m['head'], a)
    sheet.paste(L.crop((m['body']['x'] - 50, 0, m['body']['x'] + 190, 160)).convert('RGB'), (1070 + (j % 2) * 245, 530 + (j // 2) * 170))
# the first frame at full size (top part): the pictures as the phone draws them at 3 px per unit
sheet.paste(frames[0].crop((0, 0, 1560, 800)).convert("RGB"), (0, 1060))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- fringe -----------------------------------------------------------------------------------------------------------------
names = ['back', 'face'] + ['pic_%02d' % i for i in range(16)] + ['won', 'm_body', 'm_head', 'm_head_joy'] + ['digit_%d' % d for d in range(10)] + ['colon', 'spark']
rows, x, y, rh = [], 12, 12, 0
for n in names:
    s = spr(n)
    if x + s.width + 12 > 2200:
        x, y, rh = 12, y + rh + 12, 0
    rows.append((n, x, y)); x += s.width + 12; rh = max(rh, s.height)
H = y + rh + 12
fr = Image.new('RGBA', (2200, H * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, H, 2200, H * 2], fill=(24, 26, 48, 255))
for n, x, y in rows:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, y + r * H))
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')
