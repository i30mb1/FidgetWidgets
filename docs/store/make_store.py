"""Store graphics for Google Play, made from clean widget pictures.

  python make_store.py <folder with shot_<key>.png> [<app res folder>]

The pictures come from the debug self-check on a phone:
  adb shell am broadcast --receiver-foreground -n n7.fidgetwidgets/.advent.AdventCheck --ez ink true --es shots "tower:3,mines:1,..."
Writes into this folder: icon_512.png, feature_1024x500.png, phone_1..5.png (1080x1920).
With the res folder given, also writes the app icon (Glitch on ultraviolet); `--icon <res>` writes only the icon.
"""
import os, sys
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
BG = (5, 5, 6); CARD = (11, 11, 12); FG = (241, 239, 233); DIM = (142, 140, 134); RED = (255, 59, 65)
FONTS = 'C:/Windows/Fonts/'

def font(size, weight='SemiBold'):
    return ImageFont.truetype(FONTS + f'Inter_28pt-{weight}.ttf', size)

def rounded(im, r):
    mask = Image.new('L', im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.width - 1, im.height - 1], r, fill=255)
    out = im.convert('RGBA'); out.putalpha(mask)
    return out

def wallpaper(size):
    """A quiet home-screen wallpaper for see-through widgets (Glitch hangs on the wallpaper, he has no card)."""
    w, h = size
    top, bottom = (78, 104, 124), (34, 46, 58)
    im = Image.new('RGB', size)
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return im

def shot(folder, key, width):
    src = Image.open(os.path.join(folder, f'shot_{key}.png'))
    if src.mode == 'RGBA' and src.getextrema()[3][0] < 250:
        back = wallpaper(src.size); back.paste(src, (0, 0), src); im = back
    else:
        im = src.convert('RGB')
    im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
    return rounded(im, round(width * (0.085 if im.width > im.height * 1.5 else 0.17)))

# ---------------------------------------------------------------- the icon: Glitch, the scanline ghost, on ultraviolet
# Chosen by the owner on 30.11.2026 (board "Иконка с Глитчем", variant 4 in colour C). Same geometry as the widget
# (ghost/GhostArt.kt) and the board: dome with straight sides made of scanlines, four wavy tail bars, capsule eyes.
import math
import numpy as np
from PIL import ImageFilter
UV_A, UV_B = (122, 43, 255), (255, 61, 190)
HB, TAIL, TAILX = 1.75, (.92, .7, .48, .26), (0, .14, -.06, .22)

def _hw(u, yy):
    return math.sqrt(max(0, u * u - (u - yy) ** 2)) if yy < u else u * (1 - (yy - u) / (HB * u) * .06)

def _tail(cx, top, u):
    for j, k in enumerate(TAIL):
        x = cx + TAILX[j] * u + math.sin(1.3 - j * .9) * u * .2 * (j + 1) / 2
        yield x - u * k, top + HB * u + .12 * u + j * .3 * u, x + u * k, top + HB * u + .3 * u + j * .3 * u

def _ghost_mask(S, cx, top, u):
    m = Image.new('L', (S, S), 0); d = ImageDraw.Draw(m)
    sh = u / 8.5
    for i in range(int(HB * u / sh)):
        yy = i * sh; w = _hw(u, yy + sh / 2)
        d.rectangle([cx - w, top + yy, cx + w, top + yy + sh * .72], fill=255)
    for box in _tail(cx, top, u): d.rectangle(box, fill=255)
    return m

def _grid(S):
    y, x = np.mgrid[0:S, 0:S].astype(np.float32) + .5
    return x, y

def _gradient(S, a, b, x0, y0, x1, y1):
    """Linear gradient from colour a at (x0,y0) to colour b at (x1,y1)."""
    x, y = _grid(S); dx, dy = x1 - x0, y1 - y0
    t = np.clip(((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy), 0, 1)[..., None]
    return Image.fromarray((np.array(a) * (1 - t) + np.array(b) * t).astype(np.uint8), 'RGB')

def _radial(S, cx, cy, r, alpha):
    x, y = _grid(S)
    return Image.fromarray((np.clip(1 - np.hypot(x - cx, y - cy) / r, 0, 1) * alpha * 255).astype(np.uint8), 'L')

def _bg(S):
    im = _gradient(S, UV_A, UV_B, 0, 0, S, S)
    im.paste((255, 255, 255), (0, 0), _radial(S, S * .3, S * .2, S * .7, .25))
    return im

def _fg(S, u):
    """The ghost alone on transparency, centred, unit u in pixels."""
    cx = S / 2; top = S / 2 - 2.95 * u / 2
    mask = _ghost_mask(S, cx, top, u)
    out = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    sh = Image.new('L', (S, S)); sh.paste(mask, (round(u * .08), round(u * .14)))
    out.paste((70, 0, 70, 255), (0, 0), sh.filter(ImageFilter.GaussianBlur(u * .06)).point(lambda v: int(v * .35)))
    out.paste((255, 255, 255, 255), (0, 0), mask.filter(ImageFilter.GaussianBlur(u * .12)).point(lambda v: int(v * .35)))
    body = _gradient(S, (255, 255, 255), (240, 194, 255), cx - u, top, cx + u, top + HB * u * 1.4)
    body.paste((255, 255, 255), (0, 0), _radial(S, cx - u * .4, top + u * .6, u * .8, .9))
    side = Image.new('L', (S, S)); ImageDraw.Draw(side).ellipse([cx + u * .5, top + u * .1, cx + u * 1.5, top + u * 2.7], fill=60)
    body.paste((60, 20, 110), (0, 0), side.filter(ImageFilter.GaussianBlur(u * .2)))
    out.paste(body, (0, 0), mask)
    d = ImageDraw.Draw(out); ey = top + u * 1.05; ew, eh = u * .24, u * .44; eye = (58, 12, 79, 255)
    for s_ in (-1, 1):
        ex = cx + s_ * u * .38
        d.rounded_rectangle([ex - ew / 2, ey - eh / 2, ex + ew / 2, ey + eh / 2], ew / 2, fill=eye)
        r = ew * .2; gx, gy = ex - ew * .15, ey - eh * .2
        d.ellipse([gx - r, gy - r, gx + r, gy + r], fill=(255, 255, 255, 255))
    d.rounded_rectangle([cx - u * .09, ey + u * .33, cx + u * .09, ey + u * .38], u * .025, fill=eye)
    return out

def icon(size, pad=0.0, bg=None):
    """The whole icon, square, Glitch at 0.235 of the side per unit (pad and bg are kept for old callers)."""
    S = size * 4
    im = _bg(S).convert('RGBA'); im.alpha_composite(_fg(S, S * .235))
    return im.convert('RGB').resize((size, size), Image.LANCZOS)

VECTOR_BG = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Ultraviolet with a soft light in the corner: made by docs/store/make_store.py -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">
                <item android:offset="0" android:color="#FF7A2BFF" />
                <item android:offset="1" android:color="#FFFF3DBE" />
            </gradient>
        </aapt:attr>
    </path>
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial" android:centerX="32" android:centerY="22" android:gradientRadius="76">
                <item android:offset="0" android:color="#40FFFFFF" />
                <item android:offset="1" android:color="#00FFFFFF" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''

# On the 108dp adaptive canvas only the middle 72dp is seen: the unit is 0.235 of that, as on the board.
U108 = .235 * 72

def vector_mono():
    """Themed icon (Android 13+): one-colour silhouette, eyes cut out (even-odd)."""
    u, cx = U108, 54; top = 54 - 2.95 * u / 2
    f = lambda v: f'{v:.2f}'
    pts = [(cx - _hw(u, HB * u * i / 24), top + HB * u * i / 24) for i in range(25)]
    pts += [(2 * cx - x, y) for x, y in reversed(pts)]
    path = 'M' + ' L'.join(f'{f(x)},{f(y)}' for x, y in pts) + 'Z'
    for x0, y0, x1, y1 in _tail(cx, top, u): path += f' M{f(x0)},{f(y0)} H{f(x1)} V{f(y1)} H{f(x0)}Z'
    ey, ew, eh = top + u * 1.05, u * .24, u * .44
    for s_ in (-1, 1):
        ex = cx + s_ * u * .38; r = ew / 2
        path += (f' M{f(ex - r)},{f(ey - eh / 2 + r)} A{f(r)},{f(r)} 0 0,1 {f(ex + r)},{f(ey - eh / 2 + r)}'
                 f' V{f(ey + eh / 2 - r)} A{f(r)},{f(r)} 0 0,1 {f(ex - r)},{f(ey + eh / 2 - r)}Z')
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Glitch silhouette for themed icons: made by docs/store/make_store.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{path}" />\n</vector>\n')

DPIS = (('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4))

def app_icon(res):
    def w(path, text): open(os.path.join(res, *path), 'w', encoding='utf-8', newline='\n').write(text)
    w(('drawable', 'ic_launcher_background.xml'), VECTOR_BG)
    w(('drawable', 'ic_launcher_monochrome.xml'), vector_mono())
    old = os.path.join(res, 'drawable', 'ic_launcher_foreground.xml')
    if os.path.exists(old): os.remove(old)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="@drawable/ic_launcher_background" />\n    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
           '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n</adaptive-icon>\n')
    for name in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        if os.path.exists(os.path.join(res, 'mipmap-anydpi', name)): w(('mipmap-anydpi', name), xml)
    for dpi, k in DPIS:
        # the glossy ghost is a picture: the 108dp canvas per density, drawn 4x larger and scaled down
        n = round(108 * k); S = n * 4
        _fg(S, S * U108 / 108).resize((n, n), Image.LANCZOS).save(os.path.join(res, f'mipmap-{dpi}', 'ic_launcher_foreground.webp'), lossless=True)
        px = round(48 * k); im = icon(px)
        for name, draw in (('ic_launcher.webp', lambda d, e: d.rounded_rectangle([0, 0, e, e], e * .22, fill=255)),
                           ('ic_launcher_round.webp', lambda d, e: d.ellipse([0, 0, e, e], fill=255))):
            mask = Image.new('L', (px * 4, px * 4), 0); draw(ImageDraw.Draw(mask), px * 4 - 1)
            out = im.convert('RGBA'); out.putalpha(mask.resize((px, px), Image.LANCZOS))
            out.save(os.path.join(res, f'mipmap-{dpi}', name), lossless=True)

# ---------------------------------------------------------------- the pages
def text(d, xy, s, f, fill=FG, spacing=10):
    d.multiline_text(xy, s, font=f, fill=fill, spacing=spacing)

def phone(folder, n, title, sub, rows):
    """rows: lists of widget keys; a row of one is a wide widget, a row of two are squares."""
    im = Image.new('RGB', (1080, 1920), BG)
    d = ImageDraw.Draw(im)
    text(d, (72, 110), title, font(84, 'Bold'), spacing=4)
    lines = title.count('\n') + 1
    # the line under the title is broken to the page's width
    words, sub, line = sub.split(' '), '', ''
    for word in words:
        if line and d.textlength(line + ' ' + word, font=font(38, 'Regular')) > 936: sub += line + '\n'; line = word
        else: line = (line + ' ' + word).strip()
    sub += line
    text(d, (72, 110 + lines * 100 + 26), sub, font(38, 'Regular'), DIM)
    y = 110 + lines * 100 + 26 + (sub.count('\n') + 1) * 52 + 70
    for row in rows:
        if len(row) == 1:
            s = shot(folder, row[0], 936); im.paste(s, (72, y), s); y += s.height + 40
        else:
            for i, key in enumerate(row):
                s = shot(folder, key, 448); im.paste(s, (72 + i * 488, y), s)
            y += 448 + 40
    im.save(os.path.join(HERE, f'phone_{n}.png'))

def feature(folder):
    im = Image.new('RGB', (1024, 500), BG)
    d = ImageDraw.Draw(im)
    ic = rounded(icon(120, 0.12), 28); im.paste(ic, (64, 70), ic)
    text(d, (64, 222), 'Fidget\nWidgets', font(84, 'Bold'), spacing=0)
    text(d, (64, 430), 'Живые виджеты и Глитч на рабочем столе', font(22, 'Regular'), DIM)
    a = shot(folder, 'ghostwide', 480); im.paste(a, (500, 30), a)
    for i, key in enumerate(('watersq', 'minessq', 'towersq')):
        b = shot(folder, key, 150); im.paste(b, (500 + i * 165, 300), b)
    im.save(os.path.join(HERE, 'feature_1024x500.png'))

def main(folder, res=None):
    icon(512).save(os.path.join(HERE, 'icon_512.png'))
    if res: app_icon(res)
    feature(folder)
    phone(folder, 1, 'Глитч —\nживой маскот', 'Тапни — он летит туда. Тапни по нему — пугается. Часы за спиной, пять тем', [['ghostwide'], ['ghost', 'watersq'], ['water']])
    phone(folder, 2, 'Виджеты,\nв которые играют', 'Прямо на рабочем столе, без открытия приложения', [['tower'], ['minessq', 'routesq'], ['tictac']])
    phone(folder, 3, 'Глитч приходит\nпомочь', 'Не получается — он придёт: сыграет вместо бота, подскажет мину, поймает момент в Башне', [['tictacguest'], ['minessqguest', 'towersqguest'], ['mines']])
    phone(folder, 4, 'Полезные', 'Вода за день с одного взгляда, отсчёт до конца смены, остров отдыха от телефона', [['shift'], ['island'], ['watersq', 'catch67sq']])
    phone(folder, 5, 'В каждом\nспрятана пасхалка', 'Найди сам: построй 20 этажей, обыграй бота дважды, выпей норму воды', [['fluff'], ['runner'], ['tictacsq', 'routesq']])

if __name__ == '__main__':
    if sys.argv[1] == '--icon':      # only the app icon and icon_512, no widget pictures needed
        icon(512).save(os.path.join(HERE, 'icon_512.png'))
        app_icon(sys.argv[2])
    else:
        main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
