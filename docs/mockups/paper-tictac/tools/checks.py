"""The composed stills and the checks, built ONLY from export/*.png, export/meta.json and the game's fixed board geometry:

  export/mock.png, export/mock_win.png
  shots/assembled.png    a full board of mixed marks; strikes on a row, a column and both diagonals; the bot with each head, each
                         hat, head at +-10 (the hat turning with it), arms at 0 and thrown up 140; the bubble with two lines of 20
                         characters; scores in the scene's digits; at 520x260 and 2x
  shots/fringe.png       every free sprite over a light and a dark backdrop
"""
import json, os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT, SHOTS = os.path.join(ROOT, 'export'), os.path.join(ROOT, 'shots')
os.makedirs(SHOTS, exist_ok=True)
M = json.load(open(os.path.join(OUT, 'meta.json')))
FW, FH = M['frame'], M['frame'] // 2
BX, BY = 54, 72                                    # the board's top-left, fixed by the game
S = {}
FONT = lambda px: ImageFont.truetype('C:/Windows/Fonts/segoeuib.ttf', px)


def spr(n):
    if n not in S:
        S[n] = Image.open(os.path.join(OUT, n + '.png')).convert('RGBA')
    return S[n]


def over(dst, src, x, y):
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(src, (int(round(x)), int(round(y)))); dst.alpha_composite(L)


def piv(dst, name, m, deg=0, about=None):
    """The sprite with its anchor at (x, y), turned by deg (counter-clockwise) about `about` (default: its own anchor)."""
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(spr(name), (m['x'] - m['px'], m['y'] - m['py']))
    dst.alpha_composite(L.rotate(deg, resample=Image.BICUBIC, center=about or (m['x'], m['y'])) if deg else L)


def number(dst, text, cx, cy):
    k = M['clock']; ws = [k['colonW'] if ch == ':' else k['w'] for ch in text]
    x = cx - (sum(ws) + k['gap'] * (len(text) - 1)) / 2
    for ch, w in zip(text, ws):
        over(dst, spr('colon' if ch == ':' else 'digit_' + ch), x, cy - k['h'] / 2); x += w + k['gap']


def cell(r, c):
    return BX + 108 + c * 210, BY + 108 + r * 210


def frame(marks='.........', strike=None, head='b_head', hat=0, deg=0, arms=0, lines=None, score=('3', '5'), clock='09:41'):
    """marks: nine chars of x / o / . ; strike: ('row', i) / ('col', i) / ('diag', 0 or 1)."""
    im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg').convert('RGBA'))
    over(im, spr('board'), BX, BY)
    for i, ch in enumerate(marks):
        if ch != '.':
            x, y = cell(i // 3, i % 3); over(im, spr(ch), x - M['mark']['w'] / 2, y - M['mark']['h'] / 2)
    if strike:
        s = spr('strike'); kind, i = strike; cx, cy = cell(1, 1); deg_s = 0
        if kind == 'row':
            cx, cy = cell(i, 1)
        elif kind == 'col':
            cx, cy = cell(1, i); deg_s = 90
        else:
            s = s.resize((int(s.width * 1.3), s.height), Image.LANCZOS); deg_s = -45 if i == 0 else 45
        L = Image.new('RGBA', im.size, (0, 0, 0, 0)); L.paste(s, (int(cx - s.width / 2), int(cy - s.height / 2)))
        im.alpha_composite(L.rotate(deg_s, resample=Image.BICUBIC, center=(cx, cy)) if deg_s else L)
    b = M['bot']
    over(im, spr('b_body'), b['body']['x'], b['body']['y']); piv(im, head, b['head'], deg)
    if hat:
        piv(im, 'hat_%d' % hat, M['hat'], deg, (b['head']['x'], b['head']['y']))
    piv(im, 'b_arm_a', b['arm_a'], -arms); piv(im, 'b_arm_b', b['arm_b'], arms)
    if lines:
        u = M['bubble']; over(im, spr('bubble'), u['x'], u['y']); dr = ImageDraw.Draw(im)
        dr.text((u['textX'], u['line1']), lines[0], font=FONT(45), fill=M['ink'], anchor='ms'); dr.text((u['textX'], u['line2']), lines[1], font=FONT(45), fill=M['ink'], anchor='ms')
    number(im, score[0], M['score']['youX'], M['score']['y']); number(im, score[1], M['score']['botX'], M['score']['y'])
    number(im, clock, M['clock']['x'], M['clock']['y'])
    return im


T1 = ('Моя бабушка ходит', 'лучше. И она кошка.')
frame('x.o.x.x.o', None, 'b_head_talk', 6, 0, 0, T1).convert('RGB').save(os.path.join(OUT, 'mock.png'), optimize=True)
frame('xxoxo.o.x', ('diag', 1), 'b_head_win', 2, 0, 140, ('Ха! Как и ожидалось.', 'Я опять гениален.'), ('3', '6')).convert('RGB').save(os.path.join(OUT, 'mock_win.png'), optimize=True)

# ---- assembled --------------------------------------------------------------------------------------------------------------
W20 = ('Двадцать знаков тут.', 'И ещё двадцать штук!')
frames = [frame('xoxoxxoxo', ('row', 0), 'b_head', 1, 0, 0, W20, ('0', '0'), '09:41'),
          frame('oxxxooxox', ('col', 2), 'b_head_talk', 3, 10, 0, T1, ('12', '9'), '23:58'),
          frame('xoooxxxox', ('diag', 0), 'b_head_lose', 4, -10, 140, ('Так нечестно!', 'Ты жульничал.'), ('99', '99'), '09:41'),
          frame('xxoxo.o.x', ('diag', 1), 'b_head_win', 5, 10, 140, ('Ха! Как и ожидалось.', 'Я опять гениален.'), ('3', '6'), '23:58'),
          frame('.........', None, 'b_head', 0, 0, 0, None, ('7', '10'), '09:41'),
          frame('x.o.x.x.o', ('row', 1), 'b_head_talk', 7, -10, 0, T1, ('3', '5'), '09:41')]
sheet = Image.new('RGB', (1560, 2 * 270 + 2 * 530 + 330), (40, 40, 48))
for i, f in enumerate(frames):
    sheet.paste(f.resize((520, 260), Image.LANCZOS).convert('RGB'), ((i % 3) * 520, (i // 3) * 270))
for j, i in enumerate((1, 2)):
    sheet.paste(frames[i].resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 540 + j * 530))
# beside: the four heads with hats 6, 8, 2, 7 at full size; below: all eight hats on the smug head
b = M['bot']; ox, oy = b['head']['x'] - 200, b['head']['y'] - 370
for j, (hd, ht, dg, ar) in enumerate((('b_head', 6, 0, 0), ('b_head_talk', 8, 10, 0), ('b_head_win', 2, -10, 140), ('b_head_lose', 7, 0, 140))):
    L = Image.new('RGBA', (FW, FH), (219, 162, 60, 255)); over(L, spr('b_body'), b['body']['x'], b['body']['y']); piv(L, hd, b['head'], dg); piv(L, 'hat_%d' % ht, M['hat'], dg, (b['head']['x'], b['head']['y']))
    piv(L, 'b_arm_a', b['arm_a'], -ar); piv(L, 'b_arm_b', b['arm_b'], ar)
    sheet.paste(L.crop((ox, oy, ox + 400, oy + 520)).resize((250, 325), Image.LANCZOS).convert('RGB'), (1045 + (j % 2) * 258, 540 + (j // 2) * 335))
for h in range(8):
    L = Image.new('RGBA', (FW, FH), (219, 162, 60, 255)); piv(L, 'b_head', b['head']); piv(L, 'hat_%d' % (h + 1), M['hat'])
    sheet.paste(L.crop((ox + 10, oy + 20, ox + 390, oy + 400)).resize((190, 190), Image.LANCZOS).convert('RGB'), (4 + h * 194, 1600 + 5))
sheet = sheet.crop((0, 0, 1560, 1810))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- fringe -----------------------------------------------------------------------------------------------------------------
names = ['board', 'x', 'o', 'strike', 'bubble', 'b_body', 'b_head', 'b_head_talk', 'b_head_win', 'b_head_lose', 'b_arm_a', 'b_arm_b'] + ['hat_%d' % i for i in range(1, 9)] + ['digit_%d' % d for d in range(10)] + ['colon']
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
