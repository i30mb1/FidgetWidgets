"""Voxel candles at night: the flame is the only lamp, the camera circles the scene.

The same cube look as the cat (voxel2.py, cubes_lit), but the light is a point inside the scene:
every face is lit by its distance and angle to the flame, shadows are marched towards the flame
(three points up its height, so the edges are soft), wax glows near the wick, the flame blooms.

The flame itself is made of cubes too: the Glyph Flame particle engine (glyph-flame, FlameEngine.kt)
run in three dimensions and poured into the voxel grid, so it leans, flickers and turns with the camera.

python candle.py sheet <table|lantern|cake|trio|all> out.png
python candle.py board outdir [size]      # 6x6 sheets of the circle, three flickers of every scene
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

from voxel2 import Model, rgb

N = 49
C0 = 24          # the middle voxel
TOP = 6          # the ground's top layer


class Scene(Model):
    def __init__(self):
        super().__init__(N)
        self.e = np.zeros((N, N, N), dtype=np.float32)   # how much a voxel shines by itself
        self.ghost = np.zeros((N, N, N), dtype=bool)     # does not block light (the flame)
        self.wax = np.zeros((N, N, N), dtype=bool)       # glows near a flame
        self.lights = []                                  # points of the flames
        self.halos = []                                   # the middle of every flame
        self.wicks = []
        self.power = 1.0
        self.zoom = 1.0
        self.ground = 0.74

    def glow(self, x, y, z, col, e=1.0):
        self.put(x, y, z, col)
        self.e[x, y, z] = e
        self.ghost[x, y, z] = True


def disc(m, z, r, col, r_in=-1.0, cx=C0 + 0.5, cy=C0 + 0.5, wax=False):
    for x in range(N):
        for y in range(N):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if r_in < d <= r:
                m.put(x, y, z, col(x, y) if callable(col) else col)
                if wax:
                    m.wax[x, y, z] = True


# ---------------------------------------------------------------- the flame: Glyph Flame's puffs, in 3D

def _profile(k):
    rise = 0.30 + 0.70 * math.sin(math.pi / 2 * min(1.0, k / 0.26))
    fall = 1.0 if k < 0.26 else max(0.0, 1 - 0.86 * ((k - 0.26) / 0.74) ** 1.25)
    return rise * fall


def _heat(k):
    return (0.5 + 0.5 * min(1.0, k / 0.2)) * max(0.0, 1 - k) ** 0.55


def flame3d(m, cx, cy, wz, seed, scale=0.5, wind=0.75, size=1.0, lamps=(0.2, 0.5, 0.8)):
    """A flame on the wick voxel (cx, cy, wz). scale: voxels to one LED of the original engine."""
    rng = np.random.default_rng(seed)
    m.put(cx, cy, wz, '#3A2A22')
    m.ghost[cx, cy, wz] = True
    m.e[cx, cy, wz] = 0.5
    m.wicks.append((cx + 0.5, cy + 0.5, wz + 1.0))
    wdir = 0.9 + seed * 0.37                               # where the draught blows, a little different every flicker
    puffs, dt = [], 0.02
    for step in range(90):
        an, lat = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1) * 2.2
        puffs.append([rng.uniform(-0.2, 0.2), rng.uniform(-0.2, 0.2), rng.uniform(-0.2, 0.2),
                      0.5 * rng.uniform(0.88, 1.12), lat * math.cos(an), lat * math.sin(an), 0.0])
        w = wind * (0.55 + 0.45 * math.sin(step * 0.17 + seed * 2.1))
        for p in puffs:
            p[6] += dt
            k = min(1.0, p[6] / p[3])
            f = 0.15 + 0.85 * k
            p[0] += (w * math.cos(wdir) * 17 * f + p[4] * k) * dt
            p[1] += (w * math.sin(wdir) * 17 * f + p[5] * k) * dt
            p[2] += 24 * dt
        puffs = [p for p in puffs if p[6] < p[3]]
    R = 7
    xs = np.arange(cx - R, cx + R + 1)
    ys = np.arange(cy - R, cy + R + 1)
    zs = np.arange(wz + 1, min(N, wz + 16))
    gx, gy, gz = np.meshgrid(xs, ys, zs, indexing='ij')
    px = (gx + 0.5 - (cx + 0.5)) / scale
    py = (gy + 0.5 - (cy + 0.5)) / scale
    pz = (gz + 0.5 - (wz + 1.0)) / scale
    heat = np.zeros(gx.shape)
    for x, y, z, life, _, _, age in puffs:
        k = age / life
        r = 3.5 * size * _profile(k)
        if r <= 0.05:
            continue
        d2 = (px - x) ** 2 + (py - y) ** 2 + (pz - z) ** 2
        heat += _heat(k) * 0.62 / r * np.exp(-d2 * 1.2 / (r * r))
    T = 0.20
    hot = heat > T
    cells = []
    for i, j, k in np.argwhere(hot):
        X, Y, Z = int(xs[i]), int(ys[j]), int(zs[k])
        if not (0 <= X < N and 0 <= Y < N) or m.a[X, Y, Z]:
            continue
        u = min(1.0, (heat[i, j, k] - T) / (1 - T))
        if Z == wz + 1 and u < 0.5:
            col, e = '#7C96FF', 0.92
        elif u > 0.42:
            col, e = '#FFFBE6', 1.0
        elif u > 0.24:
            col, e = '#FFE06A', 1.0
        elif u > 0.10:
            col, e = '#FFA22E', 0.95
        else:
            col, e = '#FF6A1E', 0.92
        m.glow(X, Y, Z, col, e)
        cells.append((X + 0.5, Y + 0.5, Z + 0.5, float(heat[i, j, k])))
    if not cells:
        cells = [(cx + 0.5, cy + 0.5, wz + 2.5, 1.0)]
    c = np.array(cells)
    z0, z1 = c[:, 2].min(), c[:, 2].max()
    for q in lamps:                                        # three lamps up the flame, each in the middle of its slice
        zq = z0 + (z1 - z0) * q
        near = c[np.abs(c[:, 2] - zq) <= 1.0]
        if len(near) == 0:
            near = c
        wgt = near[:, 3]
        m.lights.append((float((near[:, 0] * wgt).sum() / wgt.sum()), float((near[:, 1] * wgt).sum() / wgt.sum()), float(zq)))
    wgt = c[:, 3]
    m.halos.append((float((c[:, 0] * wgt).sum() / wgt.sum()), float((c[:, 1] * wgt).sum() / wgt.sum()), float((c[:, 2] * wgt).sum() / wgt.sum())))


def finish(m):
    """Wax is translucent: it glows near a flame."""
    if not m.wicks:
        return m
    idx = np.argwhere(m.wax & m.a & (m.e == 0))
    for x, y, z in idx:
        d = min(math.dist((x + 0.5, y + 0.5, z + 0.5), w) for w in m.wicks)
        if d < 7.5:
            m.e[x, y, z] = 0.6 * (1 - d / 7.5) ** 1.5
    return m


def candle(m, cx, cy, z0, h, r, seed, wax='#F2E3C2', wax2='#E6D2A8', drip='#FFF6E0', pool='#FFD890', drips=(), puddle=0.0):
    """A wax candle standing on z0 - 1, its wick and its flame. drips: ((dx, dy), length)."""
    c = (cx + 0.5, cy + 0.5)
    if puddle:
        disc(m, z0, r + puddle, drip, cx=c[0], cy=c[1], wax=True)
    for z in range(z0, z0 + h):
        disc(m, z, r, wax if (z - z0) % 4 else wax2, cx=c[0], cy=c[1], wax=True)
    ztop = z0 + h - 1
    if r >= 2:
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            m.put(cx + dx, cy + dy, ztop, pool)
    for (dx, dy), ln in drips:
        for k in range(min(ln, h)):
            m.put(cx + dx, cy + dy, ztop - k, drip)
            m.wax[cx + dx, cy + dy, ztop - k] = True
    flame3d(m, cx, cy, ztop + 1, seed)


# ---------------------------------------------------------------- the scenes

def wood_table(m, r=22.5):
    W1, W2, W3, SEAM, UNDER = '#B07A48', '#A26C3E', '#BC8752', '#7A4E2A', '#5E3B20'

    def plank(x, y):
        if y % 6 == 0:
            return SEAM
        row = y // 6
        if (x + row * 7) % 17 == 0:
            return SEAM
        return (W1, W2, W3)[(row + (x + row * 7) // 17) % 3]

    disc(m, TOP, r, plank)
    disc(m, TOP - 1, r, UNDER)
    disc(m, TOP - 2, r - 1.5, UNDER)
    disc(m, TOP - 3, r - 5.5, '#4A2E18')


def scene_table(seed):
    """A candle in a brass chamberstick on a table: books, a mug, a matchbox."""
    m = Scene()
    wood_table(m)
    B1, B2, B3 = '#D2A64A', '#A67E2E', '#F0CC78'
    disc(m, TOP + 1, 7.3, B1)
    disc(m, TOP + 2, 7.3, B2, r_in=6.1)
    disc(m, TOP + 2, 3.4, B3)
    for x, z in [(32, 2), (33, 2), (34, 2), (34, 3), (34, 4), (34, 5), (33, 5), (32, 5), (32, 4)]:
        m.put(x, C0, TOP + z, B1 if z < 5 else B3)
    candle(m, C0, C0, TOP + 3, 10, 2.6, seed, drips=(((3, 0), 5), ((-2, 2), 3), ((0, -3), 7), ((-3, -1), 2), ((1, 3), 4)))
    m.put(C0, C0 - 4, TOP + 2, '#FFF6E0')
    m.put(C0 + 1, C0 - 4, TOP + 2, '#FFF6E0')
    bx, by = C0 - 16, C0 + 6
    m.box(bx, by, TOP + 1, bx + 5, by + 3, TOP + 2, '#2E5FA8')
    m.box(bx, by, TOP + 1, bx, by + 3, TOP + 2, '#6A4A32')
    m.box(bx + 5, by, TOP + 1, bx + 5, by + 3, TOP + 2, '#6A4A32')
    m.box(bx + 2, by + 1, TOP + 2, bx + 3, by + 2, TOP + 2, '#F2D04A')
    for k in range(5):
        m.put(bx + 3 + k, by + 7 + (k // 3), TOP + 1, '#E8D2A0')
    m.put(bx + 8, by + 8, TOP + 1, '#2A2222')
    kx, ky = C0 + 7, C0 + 9
    m.box(kx, ky, TOP + 1, kx + 9, ky + 6, TOP + 2, '#9A3440')
    m.box(kx + 1, ky, TOP + 1, kx + 9, ky + 6, TOP + 1, '#EFE6D2')
    m.box(kx, ky, TOP + 1, kx, ky + 6, TOP + 2, '#9A3440')
    m.box(kx, ky, TOP + 2, kx + 9, ky + 6, TOP + 2, '#9A3440')
    m.box(kx + 1, ky + 1, TOP + 3, kx + 8, ky + 6, TOP + 4, '#2F7A62')
    m.box(kx + 2, ky + 1, TOP + 3, kx + 8, ky + 6, TOP + 3, '#EFE6D2')
    m.box(kx + 1, ky + 1, TOP + 3, kx + 1, ky + 6, TOP + 4, '#2F7A62')
    m.box(kx + 1, ky + 1, TOP + 4, kx + 8, ky + 6, TOP + 4, '#2F7A62')
    m.box(kx + 3, ky + 3, TOP + 4, kx + 6, ky + 4, TOP + 4, '#E8C460')
    gx, gy = C0 + 2.5, C0 - 14.5
    for z in range(TOP + 1, TOP + 6):
        disc(m, z, 3.3, '#E9EDF2' if z != TOP + 3 else '#5C8FD6', cx=gx, cy=gy)
    disc(m, TOP + 5, 2.3, '#8A4A22', cx=gx, cy=gy)
    for x, z in [(6, 2), (6, 4), (7, 2), (7, 3), (7, 4)]:
        m.put(int(gx) + x - 1, int(gy), TOP + z, '#E9EDF2')
    return finish(m)


def scene_lantern(seed):
    """An iron lantern on a snowy rock: its posts throw four long shadows, a fir tree stands by."""
    m = Scene()
    SNOW, SNOW2, ROCK, ROCK2 = '#EEF3FB', '#DCE6F4', '#6C6F7C', '#555866'
    disc(m, TOP, 22.5, lambda x, y: SNOW if (x * 5 + y * 3) % 7 else SNOW2)
    disc(m, TOP - 1, 22.5, ROCK)
    disc(m, TOP - 2, 20.5, ROCK2)
    disc(m, TOP - 3, 16.0, ROCK2)
    for (sx, sy, sr) in ((C0 - 13, C0 - 10, 4.2), (C0 + 14, C0 + 4, 3.4), (C0 - 4, C0 + 16, 3.0)):   # drifts
        disc(m, TOP + 1, sr, SNOW, cx=sx + 0.5, cy=sy + 0.5)
        disc(m, TOP + 2, sr - 1.8, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    IRON, IRON2, GOLD = '#34343E', '#4A4A58', '#C9A24A'
    a, b = C0 - 4, C0 + 4
    m.box(a - 1, a - 1, TOP + 1, b + 1, b + 1, TOP + 1, IRON)
    m.box(a, a, TOP + 2, b, b, TOP + 2, IRON2)
    for px, py in ((a, a), (a, b), (b, a), (b, b)):
        m.box(px, py, TOP + 3, px, py, TOP + 13, IRON)
    for k in range(a, b + 1):                               # the top frame
        for px, py in ((k, a), (k, b), (a, k), (b, k)):
            m.put(px, py, TOP + 13, IRON)
    m.box(a - 1, a - 1, TOP + 14, b + 1, b + 1, TOP + 14, IRON2)
    m.box(a + 1, a + 1, TOP + 15, b - 1, b - 1, TOP + 15, IRON)
    m.box(a + 2, a + 2, TOP + 16, b - 2, b - 2, TOP + 16, IRON2)
    m.box(C0, C0, TOP + 17, C0, C0, TOP + 17, GOLD)
    for x, z in [(-2, 18), (-2, 19), (-1, 20), (0, 20), (1, 20), (2, 19), (2, 18), (-1, 17), (1, 17)]:   # the ring
        m.put(C0 + x, C0, TOP + z, IRON)
    for px, py in ((a - 1, a - 1), (a - 1, b + 1), (b + 1, a - 1), (b + 1, b + 1)):                    # snow on the roof
        m.put(px, py, TOP + 15, SNOW)
    m.box(a + 1, a + 1, TOP + 16, a + 2, b - 1, TOP + 16, SNOW)
    candle(m, C0, C0, TOP + 3, 3, 1.6, seed, drips=(((1, 1), 2),))
    # a fir tree with snow on its boughs
    tx, ty = C0 - 15, C0 + 5
    m.box(tx, ty, TOP + 1, tx, ty, TOP + 2, '#5A3A22')
    for k, r in enumerate((3.6, 2.9, 2.9, 2.1, 2.1, 1.3, 1.3, 0.6)):
        disc(m, TOP + 3 + k, r, '#2E6B4A' if k % 2 else '#3A7F58', cx=tx + 0.5, cy=ty + 0.5)
        if k % 2 == 0 and r > 1:
            disc(m, TOP + 3 + k, r, SNOW, r_in=r - 1.0, cx=tx + 0.5, cy=ty + 0.5)
    m.put(tx, ty, TOP + 11, SNOW)
    # a few stones and a little snowman
    m.box(C0 + 12, C0 - 12, TOP + 1, C0 + 14, C0 - 10, TOP + 2, ROCK)
    m.box(C0 + 13, C0 - 13, TOP + 1, C0 + 15, C0 - 12, TOP + 1, ROCK2)
    sx, sy = C0 + 6, C0 + 14
    disc(m, TOP + 1, 2.3, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    disc(m, TOP + 2, 2.3, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    disc(m, TOP + 3, 1.6, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    disc(m, TOP + 4, 1.6, SNOW, cx=sx + 0.5, cy=sy + 0.5)
    m.put(sx, sy - 2, TOP + 4, '#FF8A2A')
    m.put(sx - 1, sy - 1, TOP + 4, '#1B1220')
    m.put(sx + 1, sy - 1, TOP + 4, '#1B1220')
    m.box(sx - 1, sy - 1, TOP + 5, sx + 1, sy + 1, TOP + 5, '#B8423C')
    m.put(sx, sy, TOP + 6, '#B8423C')
    m.ground = 0.78
    m.power = 0.62
    return finish(m)


def scene_cake(seed):
    """A small cake with one candle and a slice cut out: a gift, a party hat, confetti."""
    m = Scene()
    wood_table(m)
    disc(m, TOP + 1, 10.5, '#F4F1EA')
    disc(m, TOP + 1, 10.5, '#D9D3C6', r_in=9.4)
    SPONGE, CREAM, CHOC, BERRY = '#F2C98A', '#FFF3E0', '#6B3A22', '#D8334A'
    c = C0 + 0.5

    def cut(x, y):                                          # the wedge that was eaten
        an = math.degrees(math.atan2(y + 0.5 - c, x + 0.5 - c)) % 360
        return 200 <= an <= 262

    for z, col in ((2, SPONGE), (3, SPONGE), (4, CREAM), (5, SPONGE), (6, SPONGE), (7, CHOC)):
        for x in range(N):
            for y in range(N):
                d = math.hypot(x + 0.5 - c, y + 0.5 - c)
                if d <= 6.6 and not cut(x, y):
                    m.put(x, y, TOP + z, CHOC if d > 5.6 else col)   # chocolate round the outside
    for i in range(16):                                     # icing runs over the edge
        an = i / 16 * 6.283
        x, y = int(c + math.cos(an) * 6.1), int(c + math.sin(an) * 6.1)
        if m.a[x, y, TOP + 7]:
            for k in range(1 + (i * 7) % 3):
                m.put(x, y, TOP + 7 - k, CREAM)
    for i in range(7):                                      # berries on top
        an = i / 7 * 6.283 + 0.5
        x, y = int(c + math.cos(an) * 4.3), int(c + math.sin(an) * 4.3)
        if m.a[x, y, TOP + 7]:
            m.put(x, y, TOP + 8, BERRY)
    for z in range(TOP + 8, TOP + 14):                      # the striped candle
        m.put(C0, C0, z, '#FF7AA2' if z % 2 else '#FFFFFF')
        m.wax[C0, C0, z] = True
    flame3d(m, C0, C0, TOP + 14, seed, size=0.9)
    gx, gy = C0 + 11, C0 - 13                               # a gift
    m.box(gx, gy, TOP + 1, gx + 5, gy + 5, TOP + 5, '#3F7FD8')
    m.box(gx + 2, gy, TOP + 1, gx + 3, gy + 5, TOP + 5, '#FFD34D')
    m.box(gx, gy + 2, TOP + 1, gx + 5, gy + 3, TOP + 5, '#FFD34D')
    m.box(gx + 1, gy + 2, TOP + 6, gx + 4, gy + 3, TOP + 6, '#FFD34D')
    m.box(gx + 2, gy + 2, TOP + 6, gx + 3, gy + 3, TOP + 7, '#FFE680')
    hx, hy = C0 - 14, C0 - 8                                # a party hat
    for k, r in enumerate((3.2, 2.7, 2.2, 1.7, 1.2, 0.7, 0.6)):
        disc(m, TOP + 1 + k, r, '#B25CE6' if k % 2 else '#FF7AA2', cx=hx + 0.5, cy=hy + 0.5)
    m.put(hx, hy, TOP + 8, '#FFD34D')
    px, py = C0 - 9, C0 + 12                                # the slice on its saucer
    disc(m, TOP + 1, 4.4, '#F4F1EA', cx=px + 0.5, cy=py + 0.5)
    for z, col in ((2, SPONGE), (3, CREAM), (4, SPONGE), (5, CHOC)):
        for k in range(5):
            for j in range(-(k // 2), k // 2 + 1):
                m.put(px - 2 + k, py + j, TOP + z, col)
    m.put(px + 1, py, TOP + 6, BERRY)
    for i, col in enumerate(('#FF7AA2', '#FFD34D', '#5CC8F0', '#8FD14F', '#B25CE6', '#FFD34D', '#FF7AA2', '#5CC8F0', '#8FD14F', '#FFFFFF')):
        an, r = i * 2.4 + 0.3, 13 + (i * 5) % 7
        x, y = int(c + math.cos(an) * r), int(c + math.sin(an) * r)
        if not m.a[x, y, TOP + 1]:
            m.put(x, y, TOP + 1, col)
    return finish(m)


def scene_trio(seed):
    """Three thick candles of different heights on a stone: wax puddles, crystals, three shadows of everything."""
    m = Scene()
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
    candle(m, C0 - 1, C0 - 5, TOP + 1, 13, 3.1, seed, drips=(((3, 1), 6), ((-3, 0), 9), ((0, 3), 4), ((2, -3), 3), ((-2, 2), 7)), puddle=1.6)
    candle(m, C0 + 7, C0 + 3, TOP + 1, 8, 2.6, seed + 11, wax='#C24A44', wax2='#A93D39', drip='#D9655C', pool='#F08A6A',
           drips=(((3, 0), 4), ((-2, -2), 6), ((0, 3), 3)), puddle=1.5)
    candle(m, C0 - 7, C0 + 5, TOP + 1, 4, 2.6, seed + 23, drips=(((3, 0), 2), ((-2, 2), 3), ((0, -3), 2)), puddle=2.2)
    for (kx, ky, hs) in ((C0 + 13, C0 - 9, (6, 4, 3)), (C0 - 15, C0 - 6, (4, 3)), (C0 + 3, C0 + 15, (3, 5, 2))):     # amethyst
        for i, h in enumerate(hs):
            x, y = kx + i - 1, ky + (i * 2) % 3 - 1
            for z in range(TOP + 1, TOP + 1 + h):
                m.put(x, y, z, '#9B6CF0' if z < TOP + h else '#D8C2FF')
            m.put(x + 1, y, TOP + 1, '#7A4FD0')
    for i in range(9):                                      # fallen leaves
        an, r = i * 1.9 + 0.7, 15 + (i * 4) % 6
        x, y = int(C0 + math.cos(an) * r), int(C0 + math.sin(an) * r)
        if not m.a[x, y, TOP + 1]:
            m.put(x, y, TOP + 1, ('#D9822B', '#B8423C', '#E0A63A')[i % 3])
    m.power = 1.55
    return finish(m)


SCENES = {'table': scene_table, 'lantern': scene_lantern, 'cake': scene_cake, 'trio': scene_trio}


# ---------------------------------------------------------------- the renderer

def render(m, angle, size, elev=34.0, ss=2, bg=(13, 12, 20)):
    n = m.n
    k = size / 52.0 * m.zoom * ss
    W = size * ss
    th = math.radians(angle)
    ct, st = math.cos(th), math.sin(th)
    ce, se = math.cos(math.radians(elev)), math.sin(math.radians(elev))
    cx, cy = W / 2, W * m.ground
    a = m.a

    def proj(x, y, z):
        x -= n / 2
        y -= n / 2
        return cx + (x * ct - y * st) * k, cy + (x * st + y * ct) * k * se - z * k * ce

    pts_list, cols, normals, centres, occs, emis = [], [], [], [], [], []
    idx = np.argwhere(a)
    order = sorted(idx.tolist(), key=lambda v: ((v[0] + 0.5 - n / 2) * st + (v[1] + 0.5 - n / 2) * ct, v[2]))
    for x, y, z in order:
        col = m.c[x, y, z]
        e = m.e[x, y, z]
        for nx, ny, quad in ((1, 0, ((1, 0), (1, 1))), (-1, 0, ((0, 1), (0, 0))), (0, 1, ((1, 1), (0, 1))), (0, -1, ((0, 0), (1, 0)))):
            xx, yy = x + nx, y + ny
            if 0 <= xx < n and 0 <= yy < n and a[xx, yy, z]:
                continue
            if nx * st + ny * ct <= 0.001:
                continue
            (ax, ay), (bx, by) = quad
            pts_list.append([proj(x + ax, y + ay, z + 1), proj(x + bx, y + by, z + 1), proj(x + bx, y + by, z), proj(x + ax, y + ay, z)])
            cols.append(col); normals.append((nx, ny, 0)); centres.append((x + 0.5 + nx * 0.5, y + 0.5 + ny * 0.5, z + 0.5)); emis.append(e)
            occs.append(0.14 if (z + 1 < n and 0 <= xx < n and 0 <= yy < n and a[xx, yy, z + 1] and not m.ghost[xx, yy, z + 1]) else 0.0)
        if z == n - 1 or not a[x, y, z + 1]:
            occ = 0
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < n and 0 <= yy < n and z + 1 < n and a[xx, yy, z + 1] and not m.ghost[xx, yy, z + 1]:
                    occ += 1
            pts_list.append([proj(x, y, z + 1), proj(x + 1, y, z + 1), proj(x + 1, y + 1, z + 1), proj(x, y + 1, z + 1)])
            cols.append(col); normals.append((0, 0, 1)); centres.append((x + 0.5, y + 0.5, z + 1.0)); emis.append(e)
            occs.append(min(0.45, occ * 0.07))
    Nn = np.array(normals, dtype=np.float64)
    P = np.array(centres, dtype=np.float64) + Nn * 0.02
    C = np.array(cols, dtype=np.float64)
    O = np.array(occs, dtype=np.float64)
    Em = np.array(emis, dtype=np.float64)

    solid = a & ~m.ghost
    direct = np.zeros(len(P))
    fill = np.zeros(len(P))             # wax and air scatter the light: shadows are dim, not black
    for lx, ly, lz in m.lights:
        v = np.array([lx, ly, lz]) - P
        d = np.linalg.norm(v, axis=1)
        u = v / d[:, None]
        seen = np.ones(len(P), dtype=bool)
        for step in range(1, 110):
            s = step * 0.45
            live = s < d - 0.9
            if not live.any():
                break
            q = P + u * s
            ix, iy, iz = np.floor(q[:, 0]).astype(int), np.floor(q[:, 1]).astype(int), np.floor(q[:, 2]).astype(int)
            ok = live & (ix >= 0) & (ix < n) & (iy >= 0) & (iy < n) & (iz >= 0) & (iz < n)
            hit = np.zeros(len(P), dtype=bool)
            hit[ok] = solid[ix[ok], iy[ok], iz[ok]]
            seen &= ~hit
        lam = np.clip(0.16 + 0.84 * np.einsum('ij,ij->i', Nn, u), 0, 1)   # a little wrap: round things made of cubes stripe less
        fall = 1.0 / (1.0 + (d / 15.0) ** 2)
        direct += lam * seen * fall
        fill += (0.3 + 0.7 * lam) * fall
    if m.lights:
        direct = (direct * 2.7 + fill * 0.44 * (1 - O)) * m.power / len(m.lights)
    warm = np.array([1.0, 0.74, 0.42])
    cool = np.array([0.50, 0.62, 1.0])
    moon = 1.0 if m.lights else 2.6                 # blown out: the eyes get used to the moonlight
    ambient = (0.115 + 0.05 * Nn[:, 2]) * (1 - O) * moon
    light = ambient[:, None] * cool[None, :] + direct[:, None] * warm[None, :]
    lit_col = C * light
    glow_col = C * (0.35 + 0.65 * Em[:, None]) * np.array([1.0, 0.93, 0.8])[None, :]
    final = np.clip(lit_col * (1 - Em[:, None]) + glow_col * Em[:, None] + lit_col * Em[:, None] * 0.3, 0, 255)
    # the flame's own cubes: the tops a touch lighter, one side a touch deeper, so they read as cubes
    hotface = Em > 0.85
    shade = np.where(Nn[:, 2] > 0.5, 1.0, np.where(Nn[:, 0] * ct - Nn[:, 1] * st > 0, 0.80, 0.90))
    final[hotface] = np.clip(final[hotface] * shade[hotface, None] * np.array([1.0, 0.98, 0.94])[None, :], 0, 255)

    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    hot = Image.new('RGB', (W, W), (0, 0, 0))
    d1, d2 = ImageDraw.Draw(img), ImageDraw.Draw(hot)
    for pts, col, e in zip(pts_list, final, Em):
        c = tuple(int(v) for v in col)
        d1.polygon(pts, fill=c + (255,), outline=c + (255,))
        if e > 0.85:
            d2.polygon(pts, fill=c, outline=c)
        else:
            d2.polygon(pts, fill=(0, 0, 0), outline=(0, 0, 0))
    img = img.resize((size, size), Image.LANCZOS)
    hot = hot.resize((size, size), Image.LANCZOS)

    out = Image.new('RGB', (size, size), bg)
    out.paste(img, (0, 0), img)
    if m.lights:
        # Bloom: a tight one from the flame's own pixels, and a smooth halo round every flame.
        out = ImageChops.screen(out, hot.filter(ImageFilter.GaussianBlur(size * 0.008)).point(lambda v: int(v * 0.4)))
        yy, xx = np.mgrid[0:size, 0:size].astype(np.float64)
        halo = np.zeros((size, size))
        for h in m.halos:
            fx, fy = proj(*h)
            r2 = ((xx - fx / ss) ** 2 + (yy - fy / ss) ** 2) / (size * size)
            many = 1.0 / len(m.halos) ** 0.7              # a dozen small flames must not wash the picture out
            halo += (0.40 * np.exp(-r2 / (2 * 0.045 ** 2)) + 0.18 * np.exp(-r2 / (2 * 0.13 ** 2)) + 0.07 * np.exp(-r2 / (2 * 0.3 ** 2))) * many
        halo = np.clip(halo, 0, 0.8)[:, :, None] * np.array([255.0, 176.0, 92.0])[None, None, :]
        base = np.asarray(out, dtype=np.float64)
        res = 255.0 - (255.0 - base) * (255.0 - np.clip(halo, 0, 255)) / 255.0
        rng = np.random.default_rng(7)
        res += rng.uniform(-0.5, 0.5, res.shape)       # dither, so the dark does not band
        out = Image.fromarray(np.clip(res + 0.5, 0, 255).astype(np.uint8), 'RGB')
    return out


def _job(args):
    name, phase, a, size = args
    return name, phase, a, render(SCENES[name](phase + 1), 25 + a * 10, size)


def main():
    mode = sys.argv[1]
    if mode == 'sheet':
        size = 360
        names = [sys.argv[2]] if sys.argv[2] != 'all' else list(SCENES)
        sheet = Image.new('RGB', (size * 4 + 18, (size + 6) * len(names)), (60, 60, 60))
        for r, name in enumerate(names):
            for c, ang in enumerate((25, 115, 205, 295)):
                sheet.paste(render(SCENES[name](c % 3 + 1), ang, size), (c * (size + 6), r * (size + 6)))
        sheet.save(sys.argv[3])
    elif mode == 'board':
        from multiprocessing import Pool
        out = sys.argv[2]
        os.makedirs(out, exist_ok=True)
        size = int(sys.argv[3]) if len(sys.argv) > 3 else 360
        jobs = [(name, p, a, size) for name in SCENES for p in range(3) for a in range(36)]
        sheets = {(name, p): Image.new('RGB', (size * 6, size * 6)) for name in SCENES for p in range(3)}
        with Pool() as pool:
            for name, p, a, im in pool.imap_unordered(_job, jobs, chunksize=4):
                sheets[(name, p)].paste(im, ((a % 6) * size, (a // 6) * size))
        total = 0
        for (name, p), sh in sheets.items():
            path = os.path.join(out, 'candle3_%s_%d.webp' % (name, p))
            sh.save(path, quality=84, method=6)
            total += os.path.getsize(path)
        print('bytes', total)


if __name__ == '__main__':
    main()
