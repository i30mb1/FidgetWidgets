"""Store screenshots for foldables, in the style of the phone carousel (make_carousel.py).

Google Play wants, from April 2027, three foldable screenshots: unfolded inner screen 1:1, unfolded inner screen 4:3
and folded outer screen 10:16. Each frame here is one of them: a title, a short list of what the app does, and the
pictures — the real gallery as it looks on the unfolded screen, and the same clean widget pictures the phone frames use.

    python make_foldable.py <folder with shot_*.png> <real gallery shot, square>   -> foldable/foldable_1..3.png

The real gallery shot comes from the foldable emulator (see the global CLAUDE.md, «Большие экраны»): window 2152x2152.
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from make_store import HERE, FG, font, rounded
from make_carousel import card, put, glitch, trail

DIM = (196, 182, 222)
ACCENT = (176, 61, 255)
OUT = os.path.join(HERE, 'foldable')

def background(w, h, glows):
    """The carousel's night violet with ultraviolet / pink glows and faint scanlines; glows in fractions of the frame."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    t = y / h
    base = np.stack([14 + 10 * t, 9 + 4 * t, 30 + 16 * t], -1)
    for gx, gy, r, col, a in glows:
        k = np.clip(1 - np.hypot(x - gx * w, y - gy * h) / (r * max(w, h)), 0, 1) ** 2 * a
        base = base * (1 - k[..., None]) + np.array(col) * k[..., None]
    im = Image.fromarray(base.astype(np.uint8), 'RGB')
    lines = Image.new('L', (w, h), 0); d = ImageDraw.Draw(lines)
    for yy in range(0, h, 6): d.line([(0, yy), (w, yy)], fill=10)
    im.paste((255, 255, 255), (0, 0), lines)
    return im

UV, PINK, VIOLET = (122, 43, 255), (255, 61, 190), (176, 61, 255)

def heading(d, x, y, big, small, size):
    """Title and its one-line subtitle; returns where the text ends."""
    d.text((x, y), big, font=font(size, 'Bold'), fill=FG, spacing=size // 12)
    y += (big.count('\n') + 1) * round(size * 1.21) + size // 5
    d.text((x, y), small, font=font(round(size * .44), 'Regular'), fill=DIM)
    return y + round(size * .44 * 1.3)

def bullets(d, x, y, items, size, gap=1.0):
    """What the app does: one short line each, an ultraviolet dot in front."""
    f = font(size, 'SemiBold'); fs = font(round(size * .78), 'Regular')
    for head, tail in items:
        r = size * .2
        d.ellipse([x, y + size * .42 - r, x + 2 * r, y + size * .42 + r], fill=ACCENT)
        d.text((x + size * .9, y - size * .08), head, font=f, fill=FG)
        if tail:
            d.text((x + size * .9, y + size * 1.12), tail, font=fs, fill=DIM)
            y += size * 1.12
        y += size * (1.55 * gap)
    return y

def screen(path, width, radius_frac=0.045):
    """The real app screenshot as a rounded screen, a thin light rim like glass."""
    src = Image.open(path).convert('RGB')
    src = src.resize((width, round(src.height * width / src.width)), Image.LANCZOS)
    rim = 6
    frame = Image.new('RGB', (src.width + 2 * rim, src.height + 2 * rim), (58, 44, 92))
    frame.paste(src, (rim, rim))
    return rounded(frame, round(width * radius_frac))

def inner_square(folder, gallery):
    """1:1, unfolded: everything at once — the real gallery and the list of what is inside."""
    S = 2160
    im = background(S, S, [(.15, .85, .55, UV, .55), (.9, .2, .45, PINK, .28), (.75, .95, .5, VIOLET, .35)])
    trail(im, [(120, 1560), (420, 1620), (760, 1560), (940, 1580)])
    d = ImageDraw.Draw(im)
    y = heading(d, 110, 120, 'Живые виджеты\nна большом экране', 'Раскрыл телефон — всё видно сразу', 120)
    y = bullets(d, 120, y + 90, [('23 живых виджета', 'игры, питомец, полезное'),
                                 ('Глитч ходит в гости', 'и помогает, когда не выходит'),
                                 ('Пасхалка в каждом', 'найди сам — больше двадцати'),
                                 ('Работают сами', 'без открытого приложения')], 66, 1.55)
    sc = screen(gallery, 1040)
    put(im, sc, 1010, 560)
    # along the bottom, widgets as they stand on the home screen
    put(im, card(folder, 'ghostwide', 880), 110, 1680)
    put(im, card(folder, 'catch67sq', 440), 1050, 1680)
    put(im, card(folder, 'watersq', 440), 1560, 1680)
    glitch(im, 1000, 1560, 300, 10)
    return im

def inner_43(folder):
    """4:3, unfolded: the games, a row of real widget pictures beside the list."""
    W, H = 2160, 1620
    im = background(W, H, [(.1, .9, .55, UV, .55), (.55, .1, .45, PINK, .26), (.95, .8, .5, VIOLET, .4)])
    trail(im, [(40, 1590), (380, 1520), (720, 1560), (980, 1600)])
    d = ImageDraw.Draw(im)
    y = heading(d, 110, 120, 'Игры прямо\nна рабочем столе', 'Сыграл партию — и дальше по делам', 104)
    bullets(d, 120, y + 80, [('Башня', 'ставь этажи ровно'), ('Сапёр', 'на целом поле'),
                             ('Маршрут', 'запомни путь'), ('Крестики-нолики', 'с наглым ботом'),
                             ('Поймать 6-7', 'останови табло')], 56, 1.12)
    x0, top, gap = 1150, 110, 36
    wide = 900
    put(im, card(folder, 'tower', wide), x0, top)
    half = (wide - gap) // 2
    row2 = top + round(wide / 2) + gap
    put(im, card(folder, 'minessq', half), x0, row2)
    put(im, card(folder, 'routesq', half), x0 + half + gap, row2)
    row3 = row2 + half + gap
    if row3 + half <= H:
        put(im, card(folder, 'catch67sq', half), x0, row3)
        put(im, card(folder, 'tictacsq', half), x0 + half + gap, row3)
    glitch(im, 1000, 1480, 280, -8)
    return im

def outer_1016(folder):
    """10:16, folded: the outer screen is a phone — Glitch at home and the everyday widgets."""
    W, H = 1080, 1728
    im = background(W, H, [(.1, .85, .7, UV, .55), (.95, .25, .6, PINK, .28)])
    trail(im, [(80, 1700), (420, 1640), (760, 1690), (1040, 1600)])
    d = ImageDraw.Draw(im)
    y = heading(d, 72, 96, 'Полезные\nкаждый день', 'И на внешнем экране тоже', 84)
    y = bullets(d, 80, y + 40, [('Вода за день', None), ('Сколько до конца смены', None),
                                ('Глитч напомнит попить', None)], 40, .95)
    top = round(y) + 20
    put(im, card(folder, 'water', 936), 72, top)
    put(im, card(folder, 'shift', 936), 72, top + 468 + 36)
    glitch(im, 930, 1560, 300, -10)
    return im

def main(folder, gallery):
    os.makedirs(OUT, exist_ok=True)
    for n, im in enumerate((inner_square(folder, gallery), inner_43(folder), outer_1016(folder)), 1):
        im.save(os.path.join(OUT, f'foldable_{n}.png'))
        print(f'foldable_{n}.png', im.size)

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
