"""Mock-ups of three voxel widgets (tower, tree, cube) with the lit renderer of voxel2.py.
Usage: python voxel3.py <out dir>   -> tower_*.png, tree_*.png, cube_*.png (wide 1040x520 and square 520x520)."""
import sys, math, os
from PIL import Image, ImageDraw
import voxel2 as v

BG = (11, 11, 12)
FG = (241, 239, 233); DIM = (142, 140, 134); RED = (255, 59, 65)
DIG = ["01110 10001 10001 10001 10001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00010 00100 01000 11111", "01110 10001 00001 00110 00001 10001 01110",
       "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "01110 10000 11110 10001 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
       "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00001 01110"]

def number(d, text, x, y, pitch, col):
    for i, ch in enumerate(text):
        for r, row in enumerate(DIG[int(ch)].split()):
            for c, bit in enumerate(row):
                if bit == '1':
                    cx, cy = x + (i * 6.2 + c) * pitch, y + r * pitch
                    d.ellipse([cx - pitch * .38, cy - pitch * .38, cx + pitch * .38, cy + pitch * .38], fill=col)

def scene(m, angle=35, size=520, zoom=1.0, ground=0.8):
    return v.cubes_lit(m, angle, size, size / (m.n * 1.55) * zoom, ground=ground, bg=BG)

def card(img, wide, big, small=None, label=None, small_label=None, big_col=FG):
    W = 1040 if wide else 520
    out = Image.new('RGB', (W, 520), BG)
    out.paste(img.convert('RGB'), (0, 0))
    d = ImageDraw.Draw(out)
    if wide:
        number(d, big, 600, 70, 10, big_col)
        if small: number(d, small, 600, 250, 6, DIM)
    else:
        number(d, big, 28, 24, 6, big_col)
        if small: number(d, small, 520 - 28 - len(small) * 6 * 6.2 + 6, 24, 6, DIM)
    return out

def grey(t):  # the tower's slabs: from graphite at the bottom to paper white at the top
    a, b = (58, 61, 67), (241, 239, 233)
    return '#%02x%02x%02x' % tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def tower(layers, moving=None, fallen=None, n=40):
    """layers: list of (x0, x1) for each slab from the bottom; moving: (x0, x1) of the slab riding above."""
    m = v.Model(n)
    y0, y1 = 13, 26
    for i, (x0, x1) in enumerate(layers):
        m.box(x0, y0, i * 2, x1, y1, i * 2 + 1, grey(i / max(1, len(layers) - 1) if len(layers) > 1 else 1))
    top = len(layers) * 2
    if moving: m.box(moving[0], y0, top + 2, moving[1], y1, top + 3, '#ff3b41')
    if fallen: m.box(fallen[0], y0, 0, fallen[1], y1, 1, '#ff3b41')
    return m

def tree(stage, n=32):
    m = v.Model(n)
    m.box(9, 9, 0, 22, 22, 2, '#5a4634'); m.box(9, 9, 3, 22, 22, 3, '#5fae57')
    if stage >= 1:
        h = [2, 5, 8, 11][stage - 1]
        m.box(15, 15, 4, 16, 16, 4 + h, '#7a5536')
        top = 4 + h
        r = [1, 3, 5, 6][stage - 1]
        m.ellipsoid(16, 16, top + r * 0.8, r + 0.5, r + 0.5, r * 0.9 + 0.5, '#3f9b4a', p=2.4)
        if stage == 4:
            for x, y, z in ((12, 13, top + 6), (20, 15, top + 4), (14, 20, top + 8), (18, 11, top + 3), (16, 16, top + 10)): m.put(x, y, z, '#ff3b41')
    return m

def cube(n=24, hot=(2, 0, 2)):
    m = v.Model(n)
    for i in range(3):
        for j in range(3):
            for k in range(3):
                x, y, z = 2 + i * 7, 2 + j * 7, 1 + k * 7
                m.box(x, y, z, x + 5, y + 5, z + 5, '#ff3b41' if (i, j, k) == hot else '#e9e6df')
    return m

def main(out):
    os.makedirs(out, exist_ok=True)
    full = (13, 26)
    states = {
        'tower_1': (tower([full] * 3, moving=(4, 17)), '003', '017'),
        'tower_2': (tower([full, full, (14, 26), (14, 25), (15, 25), (15, 24), (16, 24), (16, 23), (17, 23)], moving=(26, 32)), '009', '017'),
        'tower_3': (tower([full, full, (14, 26), (14, 25), (15, 25), (15, 24), (16, 24), (16, 23), (17, 23), (18, 22)], fallen=(28, 32)), '010', '017'),
    }
    for name, (m, big, small) in states.items():
        img = scene(m, 35, 520, 1.75, 0.9)
        card(img, True, big, small, big_col=RED if name == 'tower_3' else FG).save(f'{out}/{name}_wide.png')
        card(img, False, big, small, big_col=RED if name == 'tower_3' else FG).save(f'{out}/{name}_sq.png')
    for s in range(5):
        img = scene(tree(s), 35, 520, 1.7, 0.9)
        card(img, True, '%02d' % (s * 7), None).save(f'{out}/tree_{s}_wide.png')
        card(img, False, '%02d' % (s * 7), None).save(f'{out}/tree_{s}_sq.png')
    for i, a in enumerate((20, 45, 70)):
        img = scene(cube(), a, 520, 0.8, 0.74)
        card(img, True, '%03d' % (120 + i * 40), None).save(f'{out}/cube_{i}_wide.png')
        card(img, False, '%03d' % (120 + i * 40), None).save(f'{out}/cube_{i}_sq.png')

if __name__ == '__main__':
    main(sys.argv[1])
