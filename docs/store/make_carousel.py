"""Store screenshots, variant "carousel": six 1080x1920 frames cut from ONE wide picture.

The background, Glitch's flight trail and big Glitches run across the frame borders, so in Google Play the row of
screenshots reads as one scene and invites a swipe. Widget pictures are the same phone shots make_store.py uses
(AdventCheck --es shots, see docs/release.md). Google's rules kept: real widget pictures in the first three frames,
the title takes under 20% of a frame, no "best/#1/new", no calls to action, no device frames.

    python make_carousel.py shots     -> carousel_1.png ... carousel_6.png (+ carousel_wide.png)

shots/ holds the cards at the size they stand here: replace one (AdventCheck --es shots) and run again.
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from make_store import HERE, FG, font, rounded, wallpaper, _fg

W, H, N = 1080, 1920, 6
PW = W * N
DIM = (196, 182, 222)

def background():
    """Deep night violet with soft ultraviolet / pink glows drifting across the whole strip."""
    y, x = np.mgrid[0:H, 0:PW].astype(np.float32)
    t = y / H
    base = np.stack([14 + 10 * t, 9 + 4 * t, 30 + 16 * t], -1)
    for gx, gy, r, col, a in ((700, 1500, 900, (122, 43, 255), .55), (1700, 500, 800, (255, 61, 190), .30),
                              (2700, 1300, 1000, (122, 43, 255), .45), (3800, 600, 850, (176, 61, 255), .40),
                              (4700, 1500, 950, (255, 61, 190), .30), (5300, 300, 600, (122, 43, 255), .35), (6100, 1300, 900, (122, 43, 255), .40)):
        k = np.clip(1 - np.hypot(x - gx, y - gy) / r, 0, 1) ** 2 * a
        base = base * (1 - k[..., None]) + np.array(col) * k[..., None]
    im = Image.fromarray(base.astype(np.uint8), 'RGB')
    # a faint scanline texture: Glitch is made of lines
    lines = Image.new('L', (PW, H), 0); d = ImageDraw.Draw(lines)
    for yy in range(0, H, 6): d.line([(0, yy), (PW, yy)], fill=10)
    im.paste((255, 255, 255), (0, 0), lines)
    return im

def card(folder, key, width):
    """A widget picture on a rounded card; see-through ones (Glitch) get a quiet wallpaper."""
    src = Image.open(os.path.join(folder, f'shot_{key}.png')).convert('RGBA')
    if src.getextrema()[3][0] < 250:
        back = wallpaper(src.size).convert('RGBA'); back.alpha_composite(src); src = back
    src = src.resize((width, round(src.height * width / src.width)), Image.LANCZOS).convert('RGB')
    return rounded(src, round(width * (0.075 if src.width > src.height * 1.5 else 0.15)))

def put(im, c, x, y):
    """Paste a card with a soft drop shadow (2.5D, like the widgets)."""
    sh = Image.new('L', im.size, 0)
    sh.paste(c.split()[3].point(lambda v: v * 0.55), (x + 14, y + 28))
    im.paste((5, 0, 18), (0, 0), sh.filter(ImageFilter.GaussianBlur(26)))
    im.paste(c, (x, y), c)

def glitch(im, cx, cy, size, tilt=0.0):
    g = _fg(size, size * .235)
    if tilt: g = g.rotate(tilt, Image.BICUBIC)
    glow = Image.new('L', (size, size), 0); glow.paste(g.split()[3])
    im.paste((150, 70, 255), (cx - size // 2, cy - size // 2), glow.filter(ImageFilter.GaussianBlur(size * .08)).point(lambda v: v * .5))
    im.paste(g, (cx - size // 2, cy - size // 2), g)

def trail(im, pts):
    """Glitch's flight: one smooth curve (Catmull-Rom through the points), dashes evenly spaced and turned along it."""
    pts = [pts[0]] + list(pts) + [pts[-1]]
    path = []
    for i in range(1, len(pts) - 2):
        p0, p1, p2, p3 = pts[i - 1], pts[i], pts[i + 1], pts[i + 2]
        for k in range(80):
            t = k / 80; t2, t3 = t * t, t * t * t
            path.append(tuple(.5 * (2 * p1[j] + (-p0[j] + p2[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t2
                                    + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * t3) for j in (0, 1)))
    path.append(pts[-2])
    layer = Image.new('RGBA', im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    step, dash, gone = 36.0, 16.0, 0.0
    for (x0, y0), (x1, y1) in zip(path, path[1:]):
        L = math.hypot(x1 - x0, y1 - y0)
        if not L: continue
        while gone <= L:
            x, y = x0 + (x1 - x0) * gone / L, y0 + (y1 - y0) * gone / L
            ux, uy = (x1 - x0) / L * dash / 2, (y1 - y0) / L * dash / 2
            d.line([(x - ux, y - uy), (x + ux, y + uy)], fill=(232, 205, 255, 230), width=8)
            gone += step
        gone -= L
    im.paste(layer, (0, 0), layer)

def title(d, n, big, small):
    x = n * W + 72
    d.text((x, 104), big, font=font(86, 'Bold'), fill=FG, spacing=6)
    d.text((x, 104 + (big.count('\n') + 1) * 104 + 18), small, font=font(38, 'Regular'), fill=DIM)

def main(folder):
    im = background()
    # the flight trail is under the cards: it seems to dive behind them and come out
    # under the cards; through the free bottoms, the gap between rows and the corridor between frames 4 and 5
    trail(im, [(160, 1880), (520, 1800), (900, 1560), (1150, 1426), (1620, 1426), (2080, 1430), (2280, 1640), (2630, 1860),
               (3280, 1880), (3830, 1820), (4230, 1660), (4580, 1426), (5080, 1426), (5398, 1300), (5400, 800), (5390, 470)])
    d = ImageDraw.Draw(im)
    titles = [('Глитч живёт\nна экране', 'Тапни — летит туда, часы за спиной'),
              ('Антистресс\nпод пальцем', 'Домино, плазма, желе, маятник, магнитная капля'),
              ('Игры прямо\nна рабочем столе', 'Башня, Сапёр, Маршрут, крестики-нолики'),
              ('Не выходит?\nГлитч поможет', 'Сыграет вместо бота, подскажет мину'),
              ('Полезные\nкаждый день', 'Вода за день, конец смены, отдых'),
              ('В каждом\nпасхалка', 'Найди сам — их больше двадцати')]
    for n, (a, b) in enumerate(titles): title(d, n, a, b)
    top, row = 430, 508            # wide card 936x468 + 40 gap; three rows end at 1914
    def wide(n, key, r): put(im, card(folder, key, 936), n * W + 72, top + r * row)
    def pair(n, a, b, r):
        put(im, card(folder, a, 448), n * W + 72, top + r * row)
        put(im, card(folder, b, 448), n * W + 560, top + r * row)
    wide(0, 'ghostwide', 0); pair(0, 'ghost', 'watersq', 1)                 # 1: Glitch at home
    wide(1, 'domino', 0); pair(1, 'plasma', 'jelly', 1); pair(1, 'newton', 'ferro', 2)   # 2: toys
    wide(2, 'tower', 0); pair(2, 'minessq', 'routesq', 1)                   # 3: games
    wide(3, 'tictacguest', 0); pair(3, 'minessqguest', 'towersqguest', 1)   # 4: Glitch visiting
    wide(4, 'water', 0); wide(4, 'shift', 1); wide(4, 'island', 2)          # 5: useful
    wide(5, 'runner', 0); wide(5, 'fluff', 1); pair(5, 'catch67sq', 'tictacsq', 2)   # 6: eggs
    # big Glitches on the flight; the second one over the border: half in one frame, half in the next
    glitch(im, 640, 1655, 560, 12)
    glitch(im, 4230, 1650, 540, -10)
    glitch(im, 5390, 380, 190, 6)       # the trail ends with him peeking between frames 5 and 6
    for n in range(N):
        im.crop((n * W, 0, (n + 1) * W, H)).save(os.path.join(HERE, f'carousel_{n + 1}.png'))
    im.resize((PW // 4, H // 4), Image.LANCZOS).save(os.path.join(HERE, 'carousel_wide.png'))

if __name__ == '__main__':
    main(sys.argv[1])
