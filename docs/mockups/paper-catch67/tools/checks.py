"""The composed stills and the checks, built ONLY from export/*.png and export/meta.json (as the phone will):

  export/mock.png, export/mock_idle.png
  shots/assembled.png    the board at 67 / 42 / 10 / 88, a card squashed to 40 % (the flip), the mascot with each head, arms at 0
                         and thrown up by 150, lamps 0 / 3 / 5, clock 09:41 and 23:58, the ledge with 0 and 8 things; 520x260 and 2x
  shots/fringe.png       every free sprite over a light and a dark backdrop
"""
import json, os
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT, SHOTS = os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
FW, FH = M['frame'], M['frame'] // 2
DAYS = list(M['days'])
S = {}


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def piv(dst, name, m, deg=0):
    """The sprite with its pivot at (x, y), turned by deg (counter-clockwise) about it."""
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(spr(name), (m['x'] - m['px'], m['y'] - m['py']))
    dst.alpha_composite(L.rotate(deg, resample=Image.BICUBIC, center=(m['x'], m['y'])) if deg else L)


def frame(num='67', glow=False, head='m_head', arms=0, lit=0, clock='09:41', things=0, squash=(1, 1), flash=None, confetti=False):
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg').convert('RGBA'))
    b = M['board']
    if glow:
        over(im, spr('glow'), M['glow']['x'], M['glow']['y'])
    for i, ch in enumerate(num):
        c = spr('big_' + ch); h = max(1, int(round(b['h'] * squash[i])))
        if h != b['h']:
            c = c.resize((b['w'], h), Image.LANCZOS)
        over(im, c, b['x'] - b['gap'] / 2 - b['w'] + i * (b['w'] + b['gap']), b['y'] - h / 2)
    if flash:
        f = spr(flash); over(im, f, b['x'] - f.width / 2, b['y'] - f.height / 2)
    p = M['lamps']
    for i in range(5):
        over(im, spr('lamp_on' if i < lit else 'lamp_off'), p['x'] + i * p['step'], p['y'])
    k = M['clock']; ws = [k['colonW'] if ch == ':' else k['w'] for ch in clock]
    x = k['x'] - (sum(ws) + k['gap'] * (len(clock) - 1)) / 2
    for ch, w in zip(clock, ws):
        over(im, spr('colon' if ch == ':' else 'digit_' + ch), x, k['y'] - k['h'] / 2); x += w + k['gap']
    s = M['ledge']
    for i in range(things):
        d = spr('day_' + DAYS[i]); over(im, d, s['x'] + i * s['step'] - d.width / 2, s['y'] - d.height)
    m = M['mascot']
    over(im, spr('m_body'), m['body']['x'], m['body']['y']); piv(im, head, m['head'])
    piv(im, 'm_arm_a', m['arm_a'], -arms); piv(im, 'm_arm_b', m['arm_b'], arms)
    if confetti:
        for i in range(26):
            n = 'confetti_' + 'abc'[i % 3]; x = 120 + (i * 397) % 1300; y = 40 + (i * 211) % 560
            over(im, spr(n).rotate(i * 47, resample=Image.BICUBIC), x, y)
    # the best score, as the code would print it (plain type): its right end and baseline
    dr = ImageDraw.Draw(im); bx, by = M['best']['x'], M['best']['y']
    dr.rectangle([bx - 46, by - 34, bx, by], outline=M['accent'], width=3); dr.line([bx - 60, by, bx, by], fill=M['ink'], width=3)
    return im


frame('67', True, 'm_head_joy', 150, 3, '09:41', 4).convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)
frame('42', False, 'm_head', 0, 0, '09:41', 4).convert('RGB').save(os.path.join(OUT, 'mock_idle.png'), optimize=True)

# ---- assembled --------------------------------------------------------------------------------------------------------------
frames = [frame('67', True, 'm_head_joy', 150, 3, '09:41', 4), frame('42', False, 'm_head', 0, 0, '23:58', 0),
          frame('10', False, 'm_head_sad', 0, 5, '09:41', 8, flash='flash_bad'), frame('88', False, 'm_head', 0, 3, '23:58', 8, squash=(0.4, 1)),
          frame('67', True, 'm_head_joy', 150, 5, '09:41', 8, flash='flash_ok', confetti=True), frame('67', False, 'm_head_sad', 150, 0, '23:58', 4, squash=(1, 0.4))]
sheet = Image.new('RGB', (1560, 2 * 270 + 3 * 530), (40, 40, 48))
for i, f in enumerate(frames):
    sheet.paste(f.resize((520, 260), Image.LANCZOS).convert('RGB'), ((i % 3) * 520, (i // 3) * 270))
for j, i in enumerate((0, 2, 3)):
    sheet.paste(frames[i].resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 540 + j * 530))
# beside the 2x frames: the three heads on the body, arms down and up, the coin
side = Image.new('RGBA', (520, 1590), (40, 40, 48, 255)); m = M['mascot']; ox, oy = m['body']['x'] - 60, m['body']['y'] - 260
for j, (hd, a) in enumerate((('m_head', 0), ('m_head_joy', 150), ('m_head_sad', 0), ('m_head_sad', 150))):
    L = Image.new('RGBA', (FW, FH), (0, 0, 0, 0)); over(L, spr('m_body'), m['body']['x'], m['body']['y']); piv(L, hd, m['head']); piv(L, 'm_arm_a', m['arm_a'], -a); piv(L, 'm_arm_b', m['arm_b'], a)
    side.alpha_composite(L.crop((ox, oy, ox + 400, oy + 480)).resize((320, 384), Image.LANCZOS), (10 + (j % 2) * 250 - 40 * (j % 2), 10 + (j // 2) * 400))
side.alpha_composite(spr('coin'), (40, 830)); side.alpha_composite(spr('flash_bad').resize((180, 180), Image.LANCZOS), (160, 820))
side.alpha_composite(spr('flash_ok').resize((390, 390), Image.LANCZOS), (60, 1020))
sheet.paste(side.convert('RGB'), (1040, 540))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- the square 2x2 version -------------------------------------------------------------------------------------------------
def square(num='67', glow=True, lit=3, things=8, squash=(1, 1)):
    Q = M['square']; im = Image.new('RGBA', (780, 780)); im.paste(spr('bg_sq').convert('RGBA'))
    b = M['board']; bx, by = Q['board']['x'], Q['board']['y']
    if glow:
        over(im, spr('glow'), M['glow']['x'] + bx - b['x'], M['glow']['y'] + by - b['y'])
    for i, ch in enumerate(num):
        c = spr('big_' + ch); h = max(1, int(round(b['h'] * squash[i])))
        if h != b['h']:
            c = c.resize((b['w'], h), Image.LANCZOS)
        over(im, c, bx - b['gap'] / 2 - b['w'] + i * (b['w'] + b['gap']), by - h / 2)
    p = M['lamps']
    for i in range(5):
        over(im, spr('lamp_on' if i < lit else 'lamp_off'), Q['lamps']['x'] + i * p['step'], Q['lamps']['y'])
    if 'ledge' in Q:
        for i in range(things):
            d = spr('day_' + DAYS[i]); over(im, d, Q['ledge']['x'] + i * M['ledge']['step'] - d.width / 2, Q['ledge']['y'] - d.height)
    dr = ImageDraw.Draw(im); x, y = Q['best']['x'], Q['best']['y']
    dr.rectangle([x - 46, y - 34, x, y], outline=M['accent'], width=3); dr.line([x - 60, y, x, y], fill=M['ink'], width=3)
    return im


sq = [square('67', True, 3, 4), square('42', False, 0, 0), square('88', False, 5, 8, (0.4, 1))]
sq[0].convert('RGB').save(os.path.join(OUT, 'mock_sq.png'), optimize=True)
sh2 = Image.new('RGB', (1310, 790), (40, 40, 48))
for i, f in enumerate(sq):
    sh2.paste(f.resize((260, 260), Image.LANCZOS).convert('RGB'), (0, i * 265))
for i, f in enumerate(sq[::2]):
    sh2.paste(f.resize((520, 520), Image.LANCZOS).convert('RGB'), (270 + i * 525, 0))
sh2.save(os.path.join(SHOTS, 'square.png'), optimize=True)

# ---- fringe -----------------------------------------------------------------------------------------------------------------
names = ['big_%d' % d for d in range(10)] + ['glow', 'flash_ok', 'flash_bad', 'm_body', 'm_head', 'm_head_joy', 'm_head_sad', 'm_arm_a', 'm_arm_b', 'lamp_on', 'lamp_off'] + ['digit_%d' % d for d in range(10)] + \
        ['colon', 'confetti_a', 'confetti_b', 'confetti_c', 'coin'] + ['day_' + d for d in DAYS]
rows, x, y, rh = [], 12, 12, 0
for n in names:
    s = spr(n)
    if x + s.width + 12 > 2400:
        x, y, rh = 12, y + rh + 12, 0
    rows.append((n, x, y)); x += s.width + 12; rh = max(rh, s.height)
H = y + rh + 12
fr = Image.new('RGBA', (2400, H * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, H, 2400, H * 2], fill=(24, 26, 48, 255))
for n, x, y in rows:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, y + r * H))
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')
