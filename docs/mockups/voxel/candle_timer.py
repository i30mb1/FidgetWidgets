"""Six voxel timers with a still camera: each shows the time left in its own way.

Every scene is built for a number of measures left (0..12), lit or not, so a widget can swipe the
time up and down before it starts and then burn it away measure by measure.

  close    a thick candle up close: one band of wax is one measure
  nails    a candle clock: a nail in the wax at every measure drops onto the tray
  cake     as many candles on the cake as there are measures: they go out one by one
  dial     twelve tea lights laid out as a clock face, seen from above
  lantern  a tall candle in a lantern, seen from the side: the striped shadows grow
  bomb     a fuse coiled round a bomb: the spark runs round it and the bomb's shadow sweeps

python candle_timer.py sheet out.png            # every scene at 12, 6, 1 lit and 5 unlit
python candle_timer.py board outdir [size]      # one sheet per scene: 8 columns, cell = state * 13 + rows
"""
import math
import os
import sys

from PIL import Image

from candle import C0, N, TOP, Scene, disc, finish, flame3d, render, wood_table


def cam(m, angle, elev, zoom, ground):
    m.angle, m.elev, m.zoom, m.ground = angle, elev, zoom, ground
    return m


def pillar(m, cx, cy, z0, rows, per, r, lit, seed, wax=('#F2E3C2', '#DCC393'), drip='#FFF6E0', pool='#FFD890', drips=(), puddle=1.5, size=1.0):
    """A candle of rows measures, per voxels each, banded so the measures can be counted."""
    c = (cx + 0.5, cy + 0.5)
    h = rows * per
    if puddle:
        disc(m, z0, r + puddle, drip, cx=c[0], cy=c[1], wax=True)
    for z in range(z0, z0 + h):
        disc(m, z, r, wax[((z - z0) // per) % 2], cx=c[0], cy=c[1], wax=True)
    if h == 0:
        return
    ztop = z0 + h - 1
    if r >= 2:
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            m.put(cx + dx, cy + dy, ztop, pool)
    for (dx, dy), ln in drips:
        for k in range(min(ln, h)):
            m.put(cx + dx, cy + dy, ztop - k, drip)
            m.wax[cx + dx, cy + dy, ztop - k] = True
    if lit:
        flame3d(m, cx, cy, ztop + 1, seed, size=size)
    else:
        m.put(cx, cy, ztop + 1, '#2A2020')


def stone_slab(m):
    S1, S2, S3, MOSS = '#7E8090', '#6C6E7E', '#8C8E9E', '#5E8A52'

    def stone(x, y):
        if (x * 3 + y * 5) % 23 == 0:
            return MOSS
        if (x // 5 + y // 4) % 3 == 0:
            return S2
        return S1 if (x + y) % 7 else S3

    disc(m, TOP, 22.5, stone)
    disc(m, TOP - 1, 22.5, '#565868')
    disc(m, TOP - 2, 20.5, '#484A58')
    disc(m, TOP - 3, 16.0, '#3E404C')


def t_close(rows, lit, seed):
    m = Scene()
    wood_table(m)
    disc(m, TOP + 1, 6.4, '#D2A64A')
    disc(m, TOP + 2, 6.4, '#A67E2E', r_in=5.3)
    pillar(m, C0, C0, TOP + 2, rows, 2, 3.1, lit, seed, drips=(((3, 1), 6), ((-3, 0), 9), ((0, 3), 4), ((2, -3), 3), ((-2, 2), 7)), puddle=1.2)
    bx, by = C0 - 14, C0 + 8                                 # a matchbox
    m.box(bx, by, TOP + 1, bx + 5, by + 3, TOP + 2, '#2E5FA8')
    m.box(bx, by, TOP + 1, bx, by + 3, TOP + 2, '#6A4A32')
    m.box(bx + 2, by + 1, TOP + 2, bx + 3, by + 2, TOP + 2, '#F2D04A')
    gx, gy = C0 + 12.5, C0 - 9.5                             # a mug
    for z in range(TOP + 1, TOP + 6):
        disc(m, z, 3.3, '#E9EDF2' if z != TOP + 3 else '#5C8FD6', cx=gx, cy=gy)
    disc(m, TOP + 5, 2.3, '#8A4A22', cx=gx, cy=gy)
    return cam(finish(m), 25, 18, 1.15, 0.9)


def t_nails(rows, lit, seed):
    m = Scene()
    wood_table(m)
    disc(m, TOP + 1, 10.2, '#D2A64A')
    disc(m, TOP + 2, 10.2, '#A67E2E', r_in=9.1)
    disc(m, TOP + 2, 3.4, '#F0CC78')
    z0 = TOP + 3
    pillar(m, C0, C0, z0, rows, 2, 2.6, lit, seed, drips=(((0, 3), 5), ((0, -3), 8), ((-1, 3), 3)), puddle=0)
    STEEL, HEAD = '#C2C6D2', '#8A8E9C'
    for k in range(1, 13):
        if k <= rows:                                        # still held by the wax
            side = 1 if k % 2 else -1
            z = z0 + 2 * k - 1
            for d in (3, 4, 5):
                m.put(C0 + side * d, C0, z, STEEL)
            m.put(C0 + side * 6, C0, z, HEAD)
        else:                                                # dropped onto the tray
            an = k * 2.4
            x, y = C0 + int(round(math.cos(an) * 6.3)), C0 + int(round(math.sin(an) * 6.3))
            dx, dy = (1, 0) if abs(math.sin(an)) > 0.7 else (0, 1)
            for d in (-1, 0, 1):
                m.put(x + dx * d, y + dy * d, TOP + 2, STEEL if d < 1 else HEAD)
    return cam(finish(m), 25, 26, 1.15, 0.88)


def t_cake(rows, lit, seed):
    m = Scene()
    wood_table(m)
    disc(m, TOP + 1, 13.0, '#F4F1EA')
    disc(m, TOP + 1, 13.0, '#D9D3C6', r_in=11.9)
    c = C0 + 0.5
    for z, col in ((2, '#F2C98A'), (3, '#F2C98A'), (4, '#FFF3E0'), (5, '#F2C98A'), (6, '#FF9DB8')):
        for x in range(N):
            for y in range(N):
                d = math.hypot(x + 0.5 - c, y + 0.5 - c)
                if d <= 9.0:
                    m.put(x, y, TOP + z, '#6B3A22' if (d > 8.0 and z < 6) else col)
    for i in range(20):                                      # icing runs over the edge
        an = i / 20 * 6.283
        x, y = int(c + math.cos(an) * 8.5), int(c + math.sin(an) * 8.5)
        for k in range(1 + (i * 7) % 3):
            m.put(x, y, TOP + 6 - k, '#FF9DB8')
    for i, col in enumerate(('#FFFFFF', '#FFD34D', '#5CC8F0', '#8FD14F', '#FFFFFF', '#B25CE6', '#FFD34D', '#5CC8F0')):
        an, r = i * 2.4 + 0.3, 1.5 + (i * 3) % 3
        m.put(int(c + math.cos(an) * r), int(c + math.sin(an) * r), TOP + 6, col)
    cols = ('#FF7AA2', '#5CC8F0', '#FFD34D', '#8FD14F', '#B25CE6', '#FF9A3D')
    for i in range(rows):                                    # one candle for every measure left
        an = math.radians(i * 30 - 90)
        x, y = int(c + math.cos(an) * 6.2), int(c + math.sin(an) * 6.2)
        for z in range(TOP + 7, TOP + 11):
            m.put(x, y, z, cols[i % 6] if z % 2 else '#FFFFFF')
            m.wax[x, y, z] = True
        if lit:
            flame3d(m, x, y, TOP + 11, seed + i * 7, size=0.55, lamps=(0.5,))
        else:
            m.put(x, y, TOP + 11, '#2A2020')
    m.power = 0.62 + 0.035 * rows
    return cam(finish(m), 25, 42, 1.3, 0.74)


def t_dial(rows, lit, seed):
    m = Scene()
    stone_slab(m)
    for i in range(12):                                      # twelve tea lights as a clock face, from the top clockwise
        an = math.radians(i * 30)
        x, y = C0 + int(round(15 * math.sin(an))), C0 - int(round(15 * math.cos(an)))
        disc(m, TOP + 1, 2.2, '#C9CCD6', cx=x + 0.5, cy=y + 0.5)
        if i < rows:
            disc(m, TOP + 1, 1.2, '#F7EEDC', cx=x + 0.5, cy=y + 0.5, wax=True)
            if lit:
                flame3d(m, x, y, TOP + 2, seed + i * 7, size=0.55, lamps=(0.5,))
            else:
                m.put(x, y, TOP + 2, '#2A2020')
        else:
            disc(m, TOP + 1, 1.2, '#4E505C', cx=x + 0.5, cy=y + 0.5)
    for i, h in enumerate((7, 5, 4, 3, 6, 3)):               # crystals in the middle: every light throws their shadow
        an = i * 1.05
        x, y = C0 + int(round(math.cos(an) * 2.6)), C0 + int(round(math.sin(an) * 2.6))
        for z in range(TOP + 1, TOP + 1 + h):
            m.put(x, y, z, '#9B6CF0' if z < TOP + h else '#D8C2FF')
    m.box(C0, C0, TOP + 1, C0, C0, TOP + 9, '#B48CFF')
    m.put(C0, C0, TOP + 10, '#E8DCFF')
    for i in range(8):
        an, r = i * 0.8 + 0.4, 7 + (i * 3) % 4
        m.put(C0 + int(math.cos(an) * r), C0 + int(math.sin(an) * r), TOP + 1, ('#D9822B', '#B8423C', '#E0A63A')[i % 3])
    m.power = 0.62 + 0.035 * rows
    return cam(finish(m), 0, 58, 1.08, 0.57)


def t_lantern(rows, lit, seed):
    m = Scene()
    SNOW, SNOW2, ROCK, ROCK2 = '#EEF3FB', '#DCE6F4', '#6C6F7C', '#555866'
    disc(m, TOP, 22.5, lambda x, y: SNOW if (x * 5 + y * 3) % 7 else SNOW2)
    disc(m, TOP - 1, 22.5, ROCK)
    disc(m, TOP - 2, 20.5, ROCK2)
    disc(m, TOP - 3, 16.0, ROCK2)
    for (sx, sy, sr) in ((C0 - 13, C0 - 10, 4.2), (C0 + 14, C0 + 4, 3.4), (C0 - 4, C0 + 16, 3.0)):
        disc(m, TOP + 1, sr, SNOW, cx=sx + 0.5, cy=sy + 0.5)
        disc(m, TOP + 2, sr - 1.8, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    IRON, IRON2, GOLD = '#34343E', '#4A4A58', '#C9A24A'
    a, b, H = C0 - 4, C0 + 4, TOP + 23
    m.box(a - 1, a - 1, TOP + 1, b + 1, b + 1, TOP + 1, IRON)
    m.box(a, a, TOP + 2, b, b, TOP + 2, IRON2)
    for px, py in ((a, a), (a, b), (b, a), (b, b)):
        m.box(px, py, TOP + 3, px, py, H, IRON)
    for k in range(a, b + 1):
        for px, py in ((k, a), (k, b), (a, k), (b, k)):
            m.put(px, py, H, IRON)
    m.box(a - 1, a - 1, H + 1, b + 1, b + 1, H + 1, IRON2)
    m.box(a + 1, a + 1, H + 2, b - 1, b - 1, H + 2, IRON)
    m.box(a + 2, a + 2, H + 3, b - 2, b - 2, H + 3, IRON2)
    m.put(C0, C0, H + 4, GOLD)
    for x, z in [(-2, 5), (-2, 6), (-1, 7), (0, 7), (1, 7), (2, 6), (2, 5), (-1, 4), (1, 4)]:
        m.put(C0 + x, C0, H + z, IRON)
    m.box(a + 1, a + 1, H + 3, a + 2, b - 1, H + 3, SNOW)
    pillar(m, C0, C0, TOP + 3, rows, 1, 1.6, lit, seed, wax=('#F2E3C2', '#D2B47E'), drips=(((1, 1), 3),), puddle=0.9)
    tx, ty = C0 - 15, C0 + 5
    m.box(tx, ty, TOP + 1, tx, ty, TOP + 2, '#5A3A22')
    for k, r in enumerate((3.6, 2.9, 2.9, 2.1, 2.1, 1.3, 1.3, 0.6)):
        disc(m, TOP + 3 + k, r, '#2E6B4A' if k % 2 else '#3A7F58', cx=tx + 0.5, cy=ty + 0.5)
        if k % 2 == 0 and r > 1:
            disc(m, TOP + 3 + k, r, SNOW, r_in=r - 1.0, cx=tx + 0.5, cy=ty + 0.5)
    m.put(tx, ty, TOP + 11, SNOW)
    sx, sy = C0 + 13, C0 + 10
    for z, r in ((1, 2.3), (2, 2.3), (3, 1.6), (4, 1.6)):
        disc(m, TOP + z, r, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    m.put(sx, sy + 2, TOP + 4, '#FF8A2A')
    m.box(sx - 1, sy - 1, TOP + 5, sx + 1, sy + 1, TOP + 5, '#B8423C')
    m.put(sx, sy, TOP + 6, '#B8423C')
    m.power = 0.62
    return cam(finish(m), 25, 16, 1.12, 0.9)


def _fuse_path():
    pts, seen = [], set()
    for i in range(4000):
        t = i / 3999
        an = t * 1.7 * 2 * math.pi + 0.6
        r = 8.2 + (17.5 - 8.2) * t
        p = (C0 + int(round(math.cos(an) * r)), C0 + int(round(math.sin(an) * r)))
        if p not in seen:
            seen.add(p)
            pts.append(p)
    return pts


FUSE = _fuse_path()


def t_bomb(rows, lit, seed):
    m = Scene()
    wood_table(m)
    m.ellipsoid(C0 + 0.5, C0 + 0.5, TOP + 7.0, 6.2, 6.2, 6.2, '#4A4A5C', p=2)
    m.paint(lambda x, y, z: (z >= TOP + 8) & (z <= TOP + 11) & (x >= C0 + 2) & (x <= C0 + 4) & (y >= C0 + 2), '#A8AAC0')
    m.paint(lambda x, y, z: (z == TOP + 10) & (x == C0 + 3) & (y >= C0 + 2), '#FFFFFF')
    m.box(C0 - 1, C0 - 1, TOP + 13, C0 + 1, C0 + 1, TOP + 14, '#9A9CA8')
    m.put(C0, C0, TOP + 15, '#D8C49A')
    m.put(C0 + 1, C0, TOP + 16, '#D8C49A')
    left = int(round(len(FUSE) * rows / 12))
    for i, (x, y) in enumerate(FUSE):
        if i < left:
            m.put(x, y, TOP + 1, '#E0CCA0' if (i // 2) % 2 else '#B89E72')
    for i, (x, y) in enumerate(FUSE):                        # what burnt is a dark trace in the wood
        if i >= left and m.a[x, y, TOP]:
            m.put(x, y, TOP, '#3A2618')
    if left and lit:
        x, y = FUSE[left - 1]
        flame3d(m, x, y, TOP + 1, seed, size=0.6, lamps=(0.3, 0.7))
        for k in range(5):                                   # sparks
            an = seed * 1.7 + k * 1.3
            m.glow(x + int(round(math.cos(an) * 2)), y + int(round(math.sin(an) * 2)), TOP + 2 + (k % 3), '#FFE48A', 0.95)
    for (px, py, w) in ((C0 - 17, C0 + 9, 2), (C0 + 15, C0 - 12, 2), (C0 + 16, C0 + 10, 1)):   # a few crates' worth of shadow
        m.box(px, py, TOP + 1, px + w + 1, py + w + 1, TOP + 1 + w + 1, '#B8834A')
        m.box(px, py, TOP + 1 + w + 1, px + w + 1, py + w + 1, TOP + 1 + w + 1, '#D29C5E')
    m.power = 0.9
    return cam(finish(m), 25, 46, 1.05, 0.72)


SCENES = {'close': t_close, 'nails': t_nails, 'cake': t_cake, 'dial': t_dial, 'lantern': t_lantern, 'bomb': t_bomb}


def shot(name, rows, state, size):
    """state 0..2: lit, three flickers; 3: unlit."""
    lit = state < 3 and rows > 0
    m = SCENES[name](rows, lit, state + 1)
    return render(m, m.angle, size, elev=m.elev)


def _job(args):
    name, rows, state, size = args
    return name, rows, state, shot(name, rows, state, size)


def main():
    mode = sys.argv[1]
    if mode == 'sheet':
        size = 300
        sheet = Image.new('RGB', ((size + 6) * 4, (size + 6) * len(SCENES)), (60, 60, 60))
        for r, name in enumerate(SCENES):
            for c, (rows, state) in enumerate(((12, 0), (6, 1), (1, 2), (5, 3))):
                sheet.paste(shot(name, rows, state, size), (c * (size + 6), r * (size + 6)))
        sheet.save(sys.argv[2])
    elif mode == 'board':
        from multiprocessing import Pool
        out = sys.argv[2]
        os.makedirs(out, exist_ok=True)
        size = int(sys.argv[3]) if len(sys.argv) > 3 else 360
        jobs = [(name, rows, state, size) for name in SCENES for state in range(4) for rows in range(13) if not (state < 3 and rows == 0)]
        sheets = {name: Image.new('RGB', (size * 8, size * 7)) for name in SCENES}
        with Pool() as pool:
            for name, rows, state, im in pool.imap_unordered(_job, jobs, chunksize=2):
                i = state * 13 + rows
                sheets[name].paste(im, ((i % 8) * size, (i // 8) * size))
        total = 0
        for name, sh in sheets.items():
            path = os.path.join(out, 'timer3_%s.webp' % name)
            sh.save(path, quality=84, method=6)
            total += os.path.getsize(path)
        print('bytes', total)


if __name__ == '__main__':
    main()
