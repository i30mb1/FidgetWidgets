"""The composed stills and the checks, built ONLY from export/*.png and export/meta.json (as the phone will):

  export/mock_work.png, export/mock_rest.png
  shots/assembled.png    work (arms 0 / +-12, head +-8, piles of 12 / 6 / 1, both screens), rest (leg 0 / 20, tail +-25,
                         both TV pictures), every caption, the shelf with 0 and 8 things; at 520x260 and at 2x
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


def tl(dst, name, m):
    over(dst, spr(name), m['x'], m['y'])


def piv(dst, name, m, deg=0, dx=0, dy=0):
    """The sprite with its pivot at (x, y), turned by deg (counter-clockwise) about it."""
    L = Image.new('RGBA', dst.size, (0, 0, 0, 0)); L.paste(spr(name), (m['x'] - m['px'] + dx, m['y'] - m['py'] + dy))
    dst.alpha_composite(L.rotate(deg, resample=Image.BICUBIC, center=(m['x'] + dx, m['y'] + dy)) if deg else L)


def countdown(dst, cap, text, lit):
    c = M['caption']; over(dst, spr(cap), c['x'], c['y'])
    k = M['clock']; ws = [k['colonW'] if ch == ':' else k['w'] for ch in text]
    x = k['x'] - (sum(ws) + k['gap'] * (len(text) - 1)) / 2
    for ch, w in zip(text, ws):
        over(dst, spr('colon' if ch == ':' else 'digit_' + ch), x, k['y'] - k['h'] / 2); x += w + k['gap']
    p = M['pips']
    for i in range(10):
        over(dst, spr('pip_on' if i < lit else 'pip_off'), p['x'] + i * p['step'], p['y'])


def shelf(dst, n):
    s = M['shelf']
    for i in range(n):
        d = spr('day_' + DAYS[i]); over(dst, d, s['x'] + i * s['step'] - d.width / 2, s['y'] - d.height)


def work(arms=0, head=0, pile=12, screen='screen_a', cap=('cap_work', '03:24:10', 6), things=4, steam=True):
    W = M['work']; im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg_work').convert('RGBA'))
    shelf(im, things)
    tl(im, 'monitor', W['monitor']); over(im, spr(screen), W['screen']['x'], W['screen']['y'])
    tl(im, 'w_body', W['body']); piv(im, 'w_arm_a', W['arm_a'], arms); piv(im, 'w_arm_b', W['arm_b'], -arms); piv(im, 'w_head', W['head'], head)
    tl(im, 'desk', W['desk'])
    for i in range(pile):
        over(im, spr('sheet'), W['sheet']['x'] + (i * 7) % 5 - 2, W['sheet']['y'] - i * W['sheet']['rise'])
    piv(im, 'mug', W['mug'])
    if steam:
        st = spr('steam'); over(im, st, W['mug']['x'] - st.width / 2 - 2, W['mug']['y'] - 62 - st.height)
    countdown(im, *cap)
    return im


def rest(leg=0, tail=0, tv='tv_a', cap=('cap_rest', '13:05:42', 3), things=4, extras=True):
    Rr = M['rest']; im = Image.new('RGBA', (FW, FH)); im.paste(spr('bg_rest').convert('RGBA'))
    shelf(im, things)
    piv(im, 'cat_tail', Rr['cat_tail'], tail); tl(im, 'cat_body', Rr['cat_body'])
    tl(im, 'r_body', Rr['body']); piv(im, 'r_leg', Rr['leg'], leg); piv(im, 'r_head', Rr['head'])
    tl(im, 'tv', Rr['tv']); over(im, spr(tv), Rr['tv_screen']['x'], Rr['tv_screen']['y'])
    piv(im, 'bowl', Rr['bowl'])
    if extras:
        over(im, spr('corn'), Rr['bowl']['x'] + 30, Rr['bowl']['y'] - 150); over(im, spr('corn'), Rr['bowl']['x'] - 4, Rr['bowl']['y'] - 118)
        over(im, spr('zzz'), Rr['head']['x'] + 30, Rr['head']['y'] - 210); over(im, spr('heart'), Rr['cat_body']['x'] - 50, Rr['cat_body']['y'] - 20)
    countdown(im, *cap)
    return im


work().convert('RGB').save(os.path.join(OUT, 'mock_work.png'), optimize=True)
rest().convert('RGB').save(os.path.join(OUT, 'mock_rest.png'), optimize=True)

# ---- assembled --------------------------------------------------------------------------------------------------------------
frames = [work(0, 0, 12, 'screen_a', ('cap_work', '03:24:10', 6), 0), work(12, 8, 6, 'screen_b', ('cap_work', '00:59:07', 9), 8),
          work(-12, -8, 1, 'screen_a', ('cap_free', '18:36:25', 0), 4, False), rest(0, 25, 'tv_a', ('cap_rest', '13:05:42', 3), 0),
          rest(20, -25, 'tv_b', ('cap_rest', '08:47:19', 7), 8), rest(20, 0, 'tv_a', ('cap_free', '26:10:03', 10), 4, False)]
sheet = Image.new('RGB', (1560, 3 * 270 + 2 * 530), (40, 40, 48))
for i, f in enumerate(frames):
    sheet.paste(f.resize((520, 260), Image.LANCZOS).convert('RGB'), ((i % 3) * 520, (i // 3) * 270))
sheet.paste(frames[1].resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 540)); sheet.paste(frames[4].resize((1040, 520), Image.LANCZOS).convert('RGB'), (0, 1070))
sheet = sheet.crop((0, 0, 1560, 1600))
sheet.save(os.path.join(SHOTS, 'assembled.png'), optimize=True)

# ---- fringe -----------------------------------------------------------------------------------------------------------------
names = ['digit_%d' % d for d in range(10)] + ['colon', 'cap_work', 'cap_rest', 'cap_free', 'pip_on', 'pip_off', 'w_body', 'w_head', 'w_arm_a', 'w_arm_b', 'monitor', 'screen_a', 'screen_b', 'mug', 'steam', 'sheet',
         'r_body', 'r_head', 'r_leg', 'cat_body', 'cat_tail', 'tv', 'tv_a', 'tv_b', 'bowl', 'corn', 'zzz', 'feather', 'heart'] + ['day_' + d for d in DAYS] + ['desk']
rows, x, y, rh = [], 12, 12, 0
for n in names:
    s = spr(n)
    if x + s.width + 12 > 1800:
        x, y, rh = 12, y + rh + 12, 0
    rows.append((n, x, y)); x += s.width + 12; rh = max(rh, s.height)
H = y + rh + 12
fr = Image.new('RGBA', (1800, H * 2), (244, 240, 230, 255)); ImageDraw.Draw(fr).rectangle([0, H, 1800, H * 2], fill=(24, 26, 48, 255))
for n, x, y in rows:
    for r in (0, 1):
        fr.alpha_composite(spr(n), (x, y + r * H))
fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'), optimize=True)
print('checks written')
