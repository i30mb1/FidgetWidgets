"""Nothing-style "Smena" sprites: crop the raw renders, draw the 2D parts (digits, captions, pips, screens), write
export/*.png + export/meta.json, the two mocks and the checks (shots/assembled.png, shots/fringe.png).

  python tools/run.py "job=export"    (3D renders -> raw/, backgrounds -> export/)
  python tools/build.py
"""
import json, math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageEnhance, ImageChops

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, EXP, SHOTS = (os.path.join(ROOT, d) for d in ('raw', 'export', 'shots'))
os.makedirs(EXP, exist_ok=True); os.makedirs(SHOTS, exist_ok=True)
G = json.load(open(os.path.join(RAW, 'geom.json')))
INK, DIM, RED, LIME, MAGENTA, CYAN, YELLOW = (243, 240, 233), (154, 152, 145), (255, 59, 65), (168, 255, 0), (255, 31, 208), (0, 229, 255), (255, 230, 0)
ACID = {'steam', 'heart', 'corn', 'feather', 'zzz', 'pip_on', 'day_plant', 'day_duck', 'day_frame', 'day_cactus', 'day_trophy', 'day_globe', 'day_robot', 'day_rocket'}
SS = 4


def save(im, name):
    im.save(os.path.join(EXP, name + '.png'), optimize=True)
    return im


def crop(name):
    im = Image.open(os.path.join(RAW, name + '.png')).convert('RGBA')
    a = np.array(im)
    a[a[..., 3] < 4] = 0                                   # stray almost-empty pixels: gone, with their colour
    im = Image.fromarray(a)
    x0, y0, x1, y1 = im.getbbox()
    im = im.crop((x0, y0, x1, y1))
    if name in ACID:                                       # acid stays acid after the filmic tone curve
        al = im.getchannel('A'); im = ImageEnhance.Color(im.convert('RGB')).enhance(1.35).convert('RGBA'); im.putalpha(al)
    return im, x0, y0


# ---- 2D parts --------------------------------------------------------------------------------------------------------
FONT = {
    '0': ['.###.', '#...#', '#...#', '#...#', '#...#', '#...#', '.###.'], '1': ['..#..', '.##..', '..#..', '..#..', '..#..', '..#..', '.###.'],
    '2': ['.###.', '#...#', '....#', '...#.', '..#..', '.#...', '#####'], '3': ['.###.', '#...#', '....#', '..##.', '....#', '#...#', '.###.'],
    '4': ['...#.', '..##.', '.#.#.', '#..#.', '#####', '...#.', '...#.'], '5': ['#####', '#....', '####.', '....#', '....#', '#...#', '.###.'],
    '6': ['.###.', '#...#', '#....', '####.', '#...#', '#...#', '.###.'], '7': ['#####', '....#', '...#.', '..#..', '.#...', '.#...', '.#...'],
    '8': ['.###.', '#...#', '#...#', '.###.', '#...#', '#...#', '.###.'], '9': ['.###.', '#...#', '#...#', '.####', '....#', '#...#', '.###.'],
    ':': ['.', '.', '#', '.', '#', '.', '.'],
}
P, R, PAD = 17, 6.7, 14                                    # dot pitch, dot radius, glow padding (frame px)


def dot_tile(r, hi=(255, 254, 250), lo=(206, 203, 196)):
    """One lit dot, SS times oversampled: an off-white bead, lighter at the upper left."""
    n = int(math.ceil(r * SS)) * 2 + 2
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32); c = (n - 1) / 2
    d = np.hypot(xx - c, yy - c) / (r * SS)
    k = np.clip(np.hypot(xx - (c - 0.3 * r * SS), yy - (c - 0.35 * r * SS)) / (1.55 * r * SS), 0, 1)[..., None]
    rgb = np.array(hi, np.float32) * (1 - k) + np.array(lo, np.float32) * k
    a = np.clip((1 - d) * r * SS + 0.5, 0, 1) * 255
    return Image.fromarray(np.dstack([rgb, a]).astype(np.uint8)), n


def glyph(rows):
    cols = len(rows[0]); w, h = cols * P + 2 * PAD, 7 * P + 2 * PAD
    big = Image.new('RGBA', (w * SS, h * SS), (0, 0, 0, 0)); lit = Image.new('L', (w * SS, h * SS), 0)
    d, dl = ImageDraw.Draw(big), ImageDraw.Draw(lit)
    tile, n = dot_tile(R)
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            cx, cy = (PAD + (i + 0.5) * P) * SS, (PAD + (j + 0.5) * P) * SS
            if ch == '#':
                dl.ellipse((cx - R * SS, cy - R * SS, cx + R * SS, cy + R * SS), fill=255)
            else:
                r = 5.2 * SS; d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, 17))
    glow = lit.filter(ImageFilter.GaussianBlur(5 * SS)).point(lambda v: int(v * 0.26))
    big.alpha_composite(Image.merge('RGBA', [Image.new('L', lit.size, c) for c in INK] + [glow]))
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == '#':
                cx, cy = (PAD + (i + 0.5) * P) * SS, (PAD + (j + 0.5) * P) * SS
                big.alpha_composite(tile, (int(round(cx - n / 2)), int(round(cy - n / 2))))
    return big.resize((w, h), Image.LANCZOS)


def font(size):
    f = ImageFont.truetype(r'C:\Windows\Fonts\bahnschrift.ttf', size)
    try:
        f.set_variation_by_name('SemiLight')
    except Exception:
        pass
    return f


def caption(text, dot):
    w, h = 450, 72
    big = Image.new('RGBA', (w * SS, h * SS), (0, 0, 0, 0)); d = ImageDraw.Draw(big)
    m = 5 * SS
    d.rounded_rectangle((m, m, w * SS - m, h * SS - m), radius=(h * SS - 2 * m) // 2, fill=(26, 26, 29, 236), outline=(255, 255, 255, 54), width=int(1.6 * SS))
    cx, cy = 42 * SS, h * SS // 2
    g = Image.new('RGBA', big.size, (0, 0, 0, 0)); gd = ImageDraw.Draw(g); r = 8 * SS
    gd.ellipse((cx - r * 1.5, cy - r * 1.5, cx + r * 1.5, cy + r * 1.5), fill=dot + (150,))
    big.alpha_composite(g.filter(ImageFilter.GaussianBlur(5 * SS)))
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=dot + (255,))
    d.ellipse((cx - r * 0.55, cy - r * 0.6, cx - r * 0.05, cy - r * 0.1), fill=(255, 255, 255, 215))
    f = font(37 * SS); track = 2.2 * SS
    tw = sum(d.textlength(ch, font=f) + track for ch in text) - track
    x = (62 * SS + (w - 26) * SS) / 2 - tw / 2
    for ch in text:
        d.text((x, cy + 1 * SS), ch, font=f, fill=INK + (255,), anchor='lm'); x += d.textlength(ch, font=f) + track
    return big.resize((w, h), Image.LANCZOS)


def pip_off(n=54):
    big = Image.new('RGBA', (n * SS, n * SS), (0, 0, 0, 0)); d = ImageDraw.Draw(big); c = n * SS / 2
    r = 12 * SS; d.ellipse((c - r, c - r, c + r, c + r), fill=(20, 20, 23, 200), outline=DIM + (190,), width=int(2.4 * SS))
    r = 3 * SS; d.ellipse((c - r, c - r, c + r, c + r), fill=DIM + (120,))
    return big.resize((n, n), Image.LANCZOS)


def pip_on(n=54):
    bead, _, _ = crop('pip_on')
    out = Image.new('RGBA', (n, n), (0, 0, 0, 0)); o = ((n - bead.width) // 2, (n - bead.height) // 2)
    mask = Image.new('L', (n, n), 0); mask.paste(bead.getchannel('A'), o)
    glow = mask.filter(ImageFilter.GaussianBlur(6)).point(lambda v: int(min(255, v * 1.5)))
    out.alpha_composite(Image.merge('RGBA', [Image.new('L', (n, n), c) for c in LIME] + [glow.point(lambda v: int(v * 0.62))]))
    out.alpha_composite(bead, o)
    return out


PAL = {'#': (232, 238, 255), 'w': (243, 240, 233), 'L': LIME, 'P': MAGENTA, 'C': CYAN, 'Y': YELLOW, 'R': RED, 'd': (120, 130, 148), '*': (150, 156, 170)}


def screen(w, h, rows, pitch=6.0, bgc=(7, 9, 12), off=(26, 30, 38)):
    """A glowing dot-matrix picture filling a w x h box; rows: strings, one char per dot."""
    nc, nr = len(rows[0]), len(rows)
    big = Image.new('RGB', (w * SS, h * SS), bgc); glow = Image.new('RGB', big.size, (0, 0, 0)); d, gd = ImageDraw.Draw(big), ImageDraw.Draw(glow)
    ox, oy = (w - (nc - 1) * pitch) / 2, (h - (nr - 1) * pitch) / 2
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            cx, cy = (ox + i * pitch) * SS, (oy + j * pitch) * SS
            if ch in PAL:
                r = pitch * 0.4 * SS; d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=PAL[ch]); gd.ellipse((cx - r, cy - r, cx + r, cy + r), fill=PAL[ch])
            else:
                r = pitch * 0.2 * SS; d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=off)
    big = ImageChops.add(big, glow.filter(ImageFilter.GaussianBlur(pitch * 0.9 * SS)).point(lambda v: int(v * 0.75)))
    im = big.resize((w, h), Image.LANCZOS).convert('RGBA')
    m = Image.new('L', (w * SS, h * SS), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, w * SS - 1, h * SS - 1), radius=4 * SS, fill=255)
    im.putalpha(m.resize((w, h), Image.LANCZOS))
    return im


def fit(rows, nc, nr):
    """centre an ascii picture in an nc x nr grid"""
    rows = [r.ljust(max(len(q) for q in rows), '.') for r in rows]
    l = (nc - len(rows[0])) // 2; t = (nr - len(rows)) // 2
    out = ['.' * nc] * t + ['.' * l + r + '.' * (nc - l - len(r)) for r in rows]
    return (out + ['.' * nc] * nr)[:nr]


def chart(nc, nr):
    g = [['.'] * nc for _ in range(nr)]
    hs = [3, 5, 4, 7, 9, 12]; base = nr - 3
    for i in range(1, 19): g[base + 1][i] = 'd'
    for k, hgt in enumerate(hs):
        for c in (1 + k * 3, 2 + k * 3):
            for r in range(hgt): g[base - r][c] = '#'
        if base - hgt - 1 >= 0: g[base - hgt - 1][2 + k * 3] = 'R'
    for r, n in ((3, 6), (5, 7), (7, 4), (9, 7), (11, 5)):
        for c in range(n): g[r][nc - 9 + c] = 'd'
    return [''.join(r) for r in g]


CAT = ['.w.......w.....PP.PP', '.ww.....ww.....PPPPP', '.wwwwwwwww......PPP.', 'wwwwwwwwwww......P..', 'ww.Lwww.Lww', 'ww.Lwww.Lww', 'wwwwwwwwwww', 'wwwwwRwwwww', 'www.w.w.www', '.wwww.wwww.', '..wwwwwww..']
ROCKET = ['.......w.......', '......www.....*', '..*...wCw......', '......www......', '......www...*..', '.....wwwww.....', '....ww.w.ww....', '.......Y.......', '*.....YYY......', '.......Y....*..']
SUNSET = ['.........YY....', '........YYYY...', '........YYYY...', '.........YY....', '....P..........', '...PPP....P....', '..PPPPP..PPP...', '.PPPPPPPPPPPP..', 'PPPPPPPPPPPPPPP', 'CCCCCCCCCCCCCCC', '.C.C.C.C.C.C.C.']


# ---- compose helpers -------------------------------------------------------------------------------------------------
def comp(dst, im, x, y):
    x, y = int(round(x)), int(round(y))
    l, t = max(0, -x), max(0, -y); r, b = min(im.width, dst.width - x), min(im.height, dst.height - y)
    if r > l and b > t: dst.alpha_composite(im.crop((l, t, r, b)), (x + l, y + t))


def comp_rot(dst, im, px, py, x, y, deg):
    """sprite placed by its pivot (px, py) at frame (x, y), turned by deg (clockwise on screen) about the pivot"""
    if not deg: return comp(dst, im, x - px, y - py)
    cs = [(0, 0), (im.width, 0), (0, im.height), (im.width, im.height)]
    Rr = int(math.ceil(max(math.hypot(cx - px, cy - py) for cx, cy in cs))) + 2
    big = Image.new('RGBA', (2 * Rr, 2 * Rr), (0, 0, 0, 0)); big.paste(im, (int(round(Rr - px)), int(round(Rr - py))))
    comp(dst, big.rotate(-deg, Image.BICUBIC), x - Rr, y - Rr)


def main():
    S = {}                                                  # name -> image
    off = {}
    for n in ['w_body', 'w_head', 'w_arm_a', 'w_arm_b', 'desk', 'monitor', 'mug', 'steam', 'sheet', 'r_body', 'r_head', 'r_leg', 'cat_body', 'cat_tail', 'tv', 'bowl',
              'corn', 'zzz', 'feather', 'heart'] + ['day_' + d for d in ('plant', 'duck', 'frame', 'cactus', 'trophy', 'globe', 'robot', 'rocket')]:
        S[n], x0, y0 = crop(n); off[n] = (x0, y0)
    bgw = Image.open(os.path.join(EXP, 'bg_work.png')).convert('RGBA'); bgr = Image.open(os.path.join(EXP, 'bg_rest.png')).convert('RGBA')
    # the desk is in the backdrop too: inside its silhouette take the backdrop's own pixels (same glow, vignette, grain)
    d = np.array(S['desk']); x0, y0 = off['desk']; b = np.array(bgw.crop((x0, y0, x0 + d.shape[1], y0 + d.shape[0])))
    inside = np.array(S['desk'].getchannel('A').filter(ImageFilter.MinFilter(3))) == 255
    d[inside, :3] = b[inside, :3]; S['desk'] = Image.fromarray(d)
    for ch in '0123456789': S['digit_' + ch] = glyph(FONT[ch])
    S['colon'] = glyph(FONT[':'])
    S['cap_work'], S['cap_rest'], S['cap_free'] = caption('до конца работы', RED), caption('до работы', INK), caption('выходной', LIME)
    S['pip_on'], S['pip_off'] = pip_on(), pip_off()
    sb = [int(round(v)) for v in G['screen']]; tb = [int(round(v)) for v in G['tv_screen']]
    sw, sh, tw, th = sb[2] - sb[0], sb[3] - sb[1], tb[2] - tb[0], tb[3] - tb[1]
    nc, nr = int(sw // 6), int(sh // 6)
    S['screen_a'] = screen(sw, sh, chart(nc, nr)); S['screen_b'] = screen(sw, sh, fit(CAT, nc, nr))
    nc, nr = int(tw // 6), int(th // 6)
    S['tv_a'] = screen(tw, th, fit(ROCKET, nc, nr)); S['tv_b'] = screen(tw, th, fit(SUNSET, nc, nr))
    for n, im in S.items(): save(im, n)

    wh = lambda n: {'w': S[n].width, 'h': S[n].height}
    tl = lambda n: {**wh(n), 'x': off[n][0], 'y': off[n][1]}
    pv = lambda n, key=None: {**wh(n), 'px': int(round(G[key or n][0] - off[n][0])), 'py': int(round(G[key or n][1] - off[n][1])), 'x': int(round(G[key or n][0])), 'y': int(round(G[key or n][1]))}
    meta = {
        'frame': 1560,
        'clock': {'w': S['digit_0'].width, 'h': S['digit_0'].height, 'colonW': S['colon'].width, 'x': 348, 'y': 330, 'gap': 13 - 2 * PAD},
        'caption': {**wh('cap_work'), 'x': 348 - 225, 'y': 150},
        'pips': {**wh('pip_on'), 'x': 348 - (9 * 52 + 54) // 2, 'y': 436, 'step': 52},
        'shelf': {'x': int(round(G['shelf'][0])), 'y': int(round(G['shelf'][1])), 'step': G['shelfStep']},
        'work': {
            'body': tl('w_body'), 'head': pv('w_head'), 'arm_a': pv('w_arm_a'), 'arm_b': pv('w_arm_b'), 'desk': tl('desk'), 'monitor': tl('monitor'),
            'screen': {'w': sw, 'h': sh, 'x': sb[0], 'y': sb[1]}, 'mug': pv('mug'), 'steam': wh('steam'), 'sheet': {**tl('sheet'), 'rise': G['rise']},
        },
        'rest': {
            'body': tl('r_body'), 'head': pv('r_head'), 'leg': pv('r_leg'), 'cat_body': tl('cat_body'), 'cat_tail': pv('cat_tail'), 'tv': tl('tv'),
            'tv_screen': {'w': tw, 'h': th, 'x': tb[0], 'y': tb[1]}, 'bowl': pv('bowl'),
            'corn': wh('corn'), 'zzz': wh('zzz'), 'feather': wh('feather'), 'heart': wh('heart'),
        },
        'days': {d: wh('day_' + d) for d in ('plant', 'duck', 'frame', 'cactus', 'trophy', 'globe', 'robot', 'rocket')},
    }
    json.dump(meta, open(os.path.join(EXP, 'meta.json'), 'w'), indent=1)
    M = meta; DAYS = list(M['days'])

    def countdown(c, text, cap, lit):
        k = M['clock']; ws = [k['colonW'] if ch == ':' else k['w'] for ch in text]
        x = k['x'] - (sum(ws) + k['gap'] * (len(ws) - 1)) / 2
        for ch, w in zip(text, ws):
            comp(c, S['colon' if ch == ':' else 'digit_' + ch], x, k['y'] - k['h'] / 2); x += w + k['gap']
        comp(c, S[cap], M['caption']['x'], M['caption']['y'])
        for i in range(10): comp(c, S['pip_on' if i < lit else 'pip_off'], M['pips']['x'] + i * M['pips']['step'], M['pips']['y'])

    def shelf(c, n):
        for i in range(n):
            im = S['day_' + DAYS[i]]; comp(c, im, M['shelf']['x'] + i * M['shelf']['step'] - im.width / 2, M['shelf']['y'] - im.height)

    def work(text='03:24:10', cap='cap_work', lit=6, things=4, arms=0, head=0, pile=12, scr='screen_a'):
        c, w = bgw.copy(), M['work']; shelf(c, things)
        comp(c, S['monitor'], w['monitor']['x'], w['monitor']['y']); comp(c, S[scr], w['screen']['x'], w['screen']['y'])
        comp(c, S['w_body'], w['body']['x'], w['body']['y'])
        for n, s in (('arm_a', 1), ('arm_b', -1)): comp_rot(c, S['w_' + n], w[n]['px'], w[n]['py'], w[n]['x'], w[n]['y'], s * arms)
        comp_rot(c, S['w_head'], w['head']['px'], w['head']['py'], w['head']['x'], w['head']['y'], head)
        comp(c, S['desk'], w['desk']['x'], w['desk']['y'])
        for i in range(pile): comp(c, S['sheet'], w['sheet']['x'], w['sheet']['y'] - i * w['sheet']['rise'])
        comp(c, S['mug'], w['mug']['x'] - w['mug']['px'], w['mug']['y'] - w['mug']['py'])
        comp(c, S['steam'], w['mug']['x'] - w['mug']['px'] + 4, w['mug']['y'] - w['mug']['py'] - w['steam']['h'] - 6)
        countdown(c, text, cap, lit); return c

    def rest(text='13:05:42', cap='cap_rest', lit=3, things=4, leg=0, tail=0, tv='tv_a', extras=True):
        c, r = bgr.copy(), M['rest']; shelf(c, things)
        comp_rot(c, S['cat_tail'], r['cat_tail']['px'], r['cat_tail']['py'], r['cat_tail']['x'], r['cat_tail']['y'], tail)
        comp(c, S['cat_body'], r['cat_body']['x'], r['cat_body']['y']); comp(c, S['r_body'], r['body']['x'], r['body']['y'])
        comp_rot(c, S['r_leg'], r['leg']['px'], r['leg']['py'], r['leg']['x'], r['leg']['y'], -leg)
        comp(c, S['r_head'], r['head']['x'] - r['head']['px'], r['head']['y'] - r['head']['py'])
        comp(c, S['tv'], r['tv']['x'], r['tv']['y']); comp(c, S[tv], r['tv_screen']['x'], r['tv_screen']['y'])
        comp(c, S['bowl'], r['bowl']['x'] - r['bowl']['px'], r['bowl']['y'] - r['bowl']['py'])
        if extras:
            comp(c, S['heart'], r['cat_body']['x'] - 62, r['cat_body']['y'] - 30); comp(c, S['zzz'], r['head']['x'] - 60, r['head']['y'] - 190)
            comp(c, S['corn'], r['bowl']['x'] + 26, r['bowl']['y'] - r['bowl']['h'] - 34)
        countdown(c, text, cap, lit); return c

    work().convert('RGB').save(os.path.join(EXP, 'mock_work.png')); rest().convert('RGB').save(os.path.join(EXP, 'mock_rest.png'))

    # ---- checks -----------------------------------------------------------------------------------------------------
    ws = [work(), work('00:59:07', lit=9, things=8, arms=12, head=8, pile=6, scr='screen_b'), work('18:36:25', 'cap_free', 0, 0, -12, -8, 1)]
    rs = [rest(tail=25), rest('08:47:19', lit=7, things=8, leg=20, tail=-25, tv='tv_b'), rest('26:10:03', 'cap_free', 10, 0, extras=False)]
    g = 10; sheet = Image.new('RGBA', (3 * 520 + 4 * g, 2 * 260 + 2 * 520 + 5 * g), (38, 38, 42, 255))
    for i, im in enumerate(ws): sheet.alpha_composite(im.resize((520, 260), Image.LANCZOS), (g + i * (520 + g), g))
    for i, im in enumerate(rs): sheet.alpha_composite(im.resize((520, 260), Image.LANCZOS), (g + i * (520 + g), 2 * g + 260))
    sheet.alpha_composite(ws[1].resize((1040, 520), Image.LANCZOS), (g, 3 * g + 520)); sheet.alpha_composite(rs[1].resize((1040, 520), Image.LANCZOS), (g, 4 * g + 1040))
    for i, im in enumerate((ws[0], rs[0])): sheet.alpha_composite(im.resize((260, 130), Image.LANCZOS), (2 * g + 1040, 3 * g + 520 + i * (130 + g)))
    sheet.convert('RGB').save(os.path.join(SHOTS, 'assembled.png'))

    free = [n for n in S if n not in ('screen_a', 'screen_b', 'tv_a', 'tv_b')] + ['screen_a', 'screen_b', 'tv_a', 'tv_b']
    Wd, x, y, rowh, pos = 1500, 12, 12, 0, []
    for n in free:
        im = S[n]; w = min(im.width, 700); sc = w / im.width; hgt = int(im.height * sc)
        if x + w + 12 > Wd: x, y, rowh = 12, y + rowh + 12, 0
        pos.append((n, x, y, sc)); x += w + 12; rowh = max(rowh, hgt)
    Hh = y + rowh + 12
    fr = Image.new('RGBA', (Wd, Hh * 2), (232, 232, 228, 255)); fr.paste((16, 16, 18, 255), (0, Hh, Wd, Hh * 2))
    for n, x, y, sc in pos:
        im = S[n] if sc == 1 else S[n].resize((int(S[n].width * sc), int(S[n].height * sc)), Image.LANCZOS)
        fr.alpha_composite(im, (x, y)); fr.alpha_composite(im, (x, y + Hh))
    fr.convert('RGB').save(os.path.join(SHOTS, 'fringe.png'))
    print('ok', len(S), 'sprites;', json.dumps(meta))


if __name__ == '__main__':
    main()
