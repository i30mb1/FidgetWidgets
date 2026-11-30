"""Voxel pets rendered by sprite stacking: a voxel model is cut into horizontal slices, each slice is a
small pixel image; to draw, every slice is scaled up (nearest), rotated (nearest), squashed for the
top-down tilt and stacked from the bottom up, each a little higher. Turning the stack reads as 3D.

python voxel.py sheet out.png       -- stills of every pet at a few angles (for checking)
python voxel.py anim <pet> out.webp -- a full turn with a hop, looping
"""
import math
import sys

import numpy as np
from PIL import Image

N = 24          # model size, voxels per side
S = 9           # screen pixels per voxel
SQUASH = 0.62   # vertical squash of the slices (camera tilt)
LIFT = 0.92     # screen pixels per voxel of height, in units of S

def rgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


class Model:
    def __init__(self):
        self.c = np.zeros((N, N, N, 3), dtype=np.float32)  # x, y, z
        self.a = np.zeros((N, N, N), dtype=bool)

    def put(self, x, y, z, color):
        x, y, z = int(round(x)), int(round(y)), int(round(z))
        if 0 <= x < N and 0 <= y < N and 0 <= z < N:
            self.a[x, y, z] = True
            self.c[x, y, z] = rgb(color)

    def ellipsoid(self, cx, cy, cz, rx, ry, rz, color, cut=None):
        for x in range(N):
            for y in range(N):
                for z in range(N):
                    d = ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2 + ((z + 0.5 - cz) / rz) ** 2
                    if d <= 1 and (cut is None or cut(x, y, z)):
                        self.put(x, y, z, color)

    def box(self, x0, y0, z0, x1, y1, z1, color):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.put(x, y, z, color)

    def paint(self, cond, color):
        """Recolour existing voxels where cond(x, y, z) holds."""
        for x, y, z in zip(*np.nonzero(self.a)):
            if cond(x, y, z):
                self.c[x, y, z] = rgb(color)

    def slices(self):
        """One RGBA image per height, with baked light: top faces brighter, lower slices darker."""
        out = []
        for z in range(N):
            img = np.zeros((N, N, 4), dtype=np.uint8)
            for x in range(N):
                for y in range(N):
                    if not self.a[x, y, z]:
                        continue
                    col = self.c[x, y, z].copy()
                    top = z == N - 1 or not self.a[x, y, z + 1]
                    front = y == N - 1 or not self.a[x, y + 1, z]
                    left = x == 0 or not self.a[x - 1, y, z]
                    k = 0.72 + 0.28 * z / N
                    if top:
                        k += 0.22
                    elif front:
                        k += 0.06
                    if left and not top:
                        k += 0.05
                    col = np.clip(col * k, 0, 255)
                    img[y, x, :3] = col
                    img[y, x, 3] = 255
            out.append(Image.fromarray(img, 'RGBA'))
        return out


def cat():
    m = Model()
    O, D, CR, PK, K, W = '#F58A3A', '#C9601F', '#FFE2BE', '#FF9DB0', '#1C120C', '#FFFFFF'
    m.ellipsoid(12, 11.5, 5.5, 6.2, 7.2, 5.2, O)                       # body
    m.ellipsoid(12, 16.8, 6, 3.6, 1.8, 3.6, CR)                        # chest
    m.box(8, 15, 0, 10, 18, 1, CR)                                     # front paws
    m.box(14, 15, 0, 16, 18, 1, CR)
    m.ellipsoid(12, 15, 13.5, 5.8, 5.2, 5.0, O)                        # head
    for x, y, z in [(12, 4, 4), (12, 3, 6), (12, 2, 8), (12, 2, 10), (13, 2, 12), (13, 3, 14)]:
        m.box(x, y, z, x + 1, y + 1, z + 1, O)                         # a thick tail curling up
    m.box(13, 3, 15, 14, 4, 15, D)
    for side in (-1, 1):                                               # solid triangular ears
        ex = 12 + side * 3.5
        for k, half in enumerate((2, 2, 1, 1, 0)):
            x0, x1 = int(round(ex - half)), int(round(ex + half))
            m.box(x0, 13, 17 + k, x1, 15 - (k > 2), 17 + k, O)
        m.box(int(round(ex)) - (1 if side < 0 else 0), 16, 17, int(round(ex)) + (0 if side < 0 else 1), 16, 18, PK)
    m.paint(lambda x, y, z: z >= 17 and abs(x - 12) <= 1 and y < 15, D)   # stripes on the head
    m.paint(lambda x, y, z: z == 16 and abs(x - 12) <= 3 and y < 13, D)
    for side in (-1, 1):                                               # eyes, muzzle
        ex = 12 + side * 2.4
        m.box(int(ex), 19, 13, int(ex), 20, 14, K)
        m.put(ex, 20, 14.6, W)
    m.box(11, 20, 12, 12, 20, 12, PK)
    m.box(10, 19, 11, 13, 20, 11, CR)
    return m


def bunny():
    m = Model()
    Wt, Sh, PK, K = '#F4F2F8', '#D9D5E3', '#FFB8C6', '#14151F'
    m.ellipsoid(12, 11.5, 5.2, 5.6, 6.5, 5.0, Wt)
    m.box(9, 15, 0, 10, 18, 1, Wt)
    m.box(14, 15, 0, 15, 18, 1, Wt)
    m.ellipsoid(12, 4.5, 4.5, 2.4, 2.0, 2.2, '#FFFFFF')               # cotton tail
    m.ellipsoid(12, 14.5, 12.5, 5.0, 4.6, 4.6, Wt)                    # head
    for side in (-1, 1):                                               # long ears, a little apart
        ex = 12 + side * 2.4
        for z in range(16, 24):
            lean = side * (z - 16) * 0.12
            m.box(int(round(ex + lean)), 13, z, int(round(ex + lean)) + (1 if side < 0 else 0), 14, z, Wt)
            m.put(ex + lean + (0.5 if side < 0 else 0), 15, z, PK if 17 <= z <= 22 else Wt)
    for side in (-1, 1):
        ex = 12 + side * 2.2
        m.box(int(ex), 18, 12, int(ex), 18, 13, K)
    m.put(12, 19, 11, PK)
    m.paint(lambda x, y, z: z <= 3 and m.a[x, y, z], Sh)
    return m


def capybara():
    m = Model()
    B, Dk, K, OR, LF = '#A8744A', '#7E5232', '#1A0F08', '#FF9A2E', '#5FC46A'
    m.ellipsoid(12, 10.5, 6, 6.0, 8.5, 5.5, B)                         # loaf body
    m.ellipsoid(12, 17.5, 9.5, 4.6, 4.6, 4.2, B)                       # head, low and forward
    m.box(10, 20, 7, 14, 22, 10, B)                                    # long square snout
    m.box(10, 22, 8, 14, 22, 9, Dk)
    m.box(11, 22, 9, 11, 22, 9, K)
    m.box(13, 22, 9, 13, 22, 9, K)
    for side in (-1, 1):
        m.put(12 + side * 3.2, 16, 14, Dk)                             # little ears
        m.put(12 + side * 3.2, 19.5, 11, K)                            # sleepy eyes
        m.put(12 + side * 3.2, 19.5, 11.6, Dk)
    m.ellipsoid(12, 16, 15.2, 2.0, 2.0, 1.6, OR)                       # the orange on its head
    m.put(12, 16, 17, LF)
    m.put(13, 16, 17, LF)
    return m


def water():
    """A flat pool around the capybara (drawn as one translucent slice)."""
    img = np.zeros((N + 8, N + 8, 4), dtype=np.uint8)
    c = (N + 8) / 2
    for x in range(N + 8):
        for y in range(N + 8):
            if ((x + 0.5 - c) / 15) ** 2 + ((y + 0.5 - c) / 15) ** 2 <= 1:
                img[y, x] = (90, 200, 240, 170) if (x + y) % 7 else (200, 240, 255, 200)
    return Image.fromarray(img, 'RGBA')


PETS = {'cat': cat, 'bunny': bunny, 'capybara': capybara}


def draw(slices, angle, size=520, lift=0.0, squash_body=1.0, bg=(20, 20, 22, 255), pool=None):
    """Stack the slices turned by angle (degrees)."""
    canvas = Image.new('RGBA', (size, size), bg)
    cx, cy = size / 2, size * 0.72
    shadow = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    from PIL import ImageDraw
    ImageDraw.Draw(shadow).ellipse([cx - 110, cy - 22, cx + 110, cy + 26], fill=(0, 0, 0, 110))
    canvas.alpha_composite(shadow)
    layers = [(-1, pool)] if pool is not None else []
    layers += list(enumerate(slices))
    for z, sl in layers:
        big = sl.resize((sl.width * S, sl.height * S), Image.NEAREST)
        rot = big.rotate(angle, resample=Image.NEAREST, expand=True)
        h = max(1, int(round(rot.height * SQUASH)))
        flat = rot.resize((rot.width, h), Image.NEAREST)
        step = S * LIFT * squash_body
        # Each slice is drawn twice, half a step apart, so no gaps show between layers.
        for sub in (0.0, 0.5) if z >= 0 else (0.0,):
            y = cy - (max(z, 0) + sub) * step - lift - flat.height / 2
            canvas.alpha_composite(flat, (int(round(cx - flat.width / 2)), int(round(y))))
    return canvas


def main():
    if sys.argv[1] == 'sheet':
        frames = []
        for name, make in PETS.items():
            sl = make().slices()
            pool = water() if name == 'capybara' else None
            row = [draw(sl, a, 300, pool=pool) for a in (0, 30, 90, 160, 220)]
            frames.append(row)
        sheet = Image.new('RGBA', (300 * 5 + 24, 300 * 3 + 12), (60, 60, 60, 255))
        for r, row in enumerate(frames):
            for c, im in enumerate(row):
                sheet.alpha_composite(im, (c * 306, r * 306))
        sheet.save(sys.argv[2])
    else:
        name, out = sys.argv[2], sys.argv[3]
        sl = PETS[name]().slices()
        pool = water() if name == 'capybara' else None
        frames = []
        n = 48
        for i in range(n):
            t = i / n
            angle = math.sin(t * 2 * math.pi) * 35 if name == 'capybara' else t * 360
            hop = max(0.0, math.sin(t * 4 * math.pi)) * 22 if name != 'capybara' else 0
            squash = 1 - 0.06 * max(0.0, -math.sin(t * 4 * math.pi)) if name != 'capybara' else 1 + 0.02 * math.sin(t * 6 * math.pi)
            frames.append(draw(sl, angle, 520, hop, squash, pool=pool).convert('RGB'))
        frames[0].save(out, save_all=True, append_images=frames[1:], duration=70, loop=0, lossless=False, quality=88)


if __name__ == '__main__':
    main()
