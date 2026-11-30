"""Three voxel styles for the pet, on a chibi cat (big head, big shiny eyes).

  A cubes   -- real cubes (top and side faces shaded by a fixed light), soft corner shadows,
               supersampled: the "MagicaVoxel" look
  B chunky  -- the same cat at half resolution (16^3), bold flat faces and a dark outline
  C stack   -- sprite stacking of the fine model with an outline: crisp pixel art that turns

python voxel2.py sheet out.png
python voxel2.py anim <A|B|C> out.webp
"""
import math
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

R = 32


def rgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


class Model:
    def __init__(self, n=R):
        self.n = n
        self.c = np.zeros((n, n, n, 3), dtype=np.float32)
        self.a = np.zeros((n, n, n), dtype=bool)

    def put(self, x, y, z, col):
        x, y, z = int(math.floor(x)), int(math.floor(y)), int(math.floor(z))
        if 0 <= x < self.n and 0 <= y < self.n and 0 <= z < self.n:
            self.a[x, y, z] = True
            self.c[x, y, z] = rgb(col)

    def ellipsoid(self, cx, cy, cz, rx, ry, rz, col, p=3.2):
        g = np.indices((self.n, self.n, self.n)).astype(np.float32) + 0.5
        m = np.abs((g[0] - cx) / rx) ** p + np.abs((g[1] - cy) / ry) ** p + np.abs((g[2] - cz) / rz) ** p <= 1
        self.a |= m
        self.c[m] = rgb(col)

    def box(self, x0, y0, z0, x1, y1, z1, col):
        self.a[x0:x1 + 1, y0:y1 + 1, z0:z1 + 1] = True
        self.c[x0:x1 + 1, y0:y1 + 1, z0:z1 + 1] = rgb(col)

    def paint(self, cond, col):
        g = np.indices((self.n, self.n, self.n))
        m = cond(g[0], g[1], g[2]) & self.a
        self.c[m] = rgb(col)

    def half(self):
        """The same model at half resolution: a 2x2x2 block is filled when most of it is."""
        h = Model(self.n // 2)
        a = self.a.reshape(h.n, 2, h.n, 2, h.n, 2)
        cnt = a.sum(axis=(1, 3, 5))
        h.a = cnt >= 3
        c = self.c.reshape(h.n, 2, h.n, 2, h.n, 2, 3)
        w = a[..., None].astype(np.float32)
        # Pick the colour of a filled voxel in the block, preferring the front-top one (faces, eyes).
        for dx, dy, dz in [(0, 1, 1), (1, 1, 1), (0, 1, 0), (1, 1, 0), (0, 0, 1), (1, 0, 1), (0, 0, 0), (1, 0, 0)]:
            sel = a[:, dx, :, dy, :, dz] & ~np.any(h.c != 0, axis=-1)
            h.c[sel] = c[:, dx, :, dy, :, dz][sel]
        return h


def paste(dst, src, dx, dy, dz):
    """Copy src's voxels into dst moved by (dx, dy, dz); what falls outside is dropped."""
    for x, y, z in np.argwhere(src.a):
        X, Y, Z = x + dx, y + dy, z + dz
        if 0 <= X < dst.n and 0 <= Y < dst.n and 0 <= Z < dst.n:
            dst.a[X, Y, Z] = True
            dst.c[X, Y, Z] = src.c[x, y, z]


O, OD, CR, PK, K, W, G = '#F28A3A', '#C8601E', '#FFE6C8', '#FF8FA6', '#1B1220', '#FFFFFF', '#8FD14F'


def cat_head(eyes='open', ears='up', mouth='closed', look=0):
    """mouth: closed, open, yawn, o (startled)."""
    m = Model()
    m.ellipsoid(16, 16, 20.5, 8.6, 6.6, 6.4, O, p=2.8)     # a wide head
    m.ellipsoid(9.2, 17.5, 18.5, 2.6, 2.4, 2.6, O, p=2.2)  # fluffy cheeks
    m.ellipsoid(22.8, 17.5, 18.5, 2.6, 2.4, 2.6, O, p=2.2)
    for side, ex in ((-1, 10.5), (1, 21.5)):               # big pointed ears (laid back and out when sad or petted)
        flat = ears == 'down'
        for k, hw in enumerate((3, 2.5, 2, 1.5, 1, 0.5, 0)):
            cxk = ex + side * k * (1.1 if flat else 0.35)
            zk = 25 + (k // 2 if flat else k)
            m.box(int(round(cxk - hw)), 14 - (k if flat else 0) // 2, zk, int(round(cxk + hw)), 17 - (k > 3), zk, O)
        if not flat:
            m.box(int(round(ex - 1)), 18, 25, int(round(ex + 1)), 18, 26, PK)
    m.paint(lambda x, y, z: (z >= 25) & (abs(x - 16) <= 1) & (y < 18), OD)
    m.paint(lambda x, y, z: (z >= 24) & ((x == 13) | (x == 19)) & (y < 19), OD)
    m.paint(lambda x, y, z: (y >= 21) & (abs(x - 16) <= 2.5) & (z >= 15) & (z <= 18), CR)
    m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z == 18), PK)
    if mouth == 'yawn':                                        # a big yawn, the tongue showing
        m.paint(lambda x, y, z: (y >= 21) & (x >= 14) & (x <= 17) & (z >= 13) & (z <= 16), '#5A1A10')
        m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z == 13), '#FF6A7A')
    elif mouth == 'o':
        m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z >= 15) & (z <= 16), '#5A1A10')
    elif mouth == 'open':
        m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z >= 15) & (z <= 16), '#5A1A10')
        m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z == 15), '#FF6A7A')
    else:
        m.paint(lambda x, y, z: (y >= 21) & (x >= 15) & (x <= 16) & (z == 16), '#7A3A20')
    for ex in (11, 19):
        e = lambda x, y, z, ex=ex: (x >= ex) & (x <= ex + 2) & (y >= 20)
        if eyes == 'open' or eyes == 'sad':
            m.paint(lambda x, y, z, e=e: e(x, y, z) & (z >= 19) & (z <= 22), G)
            px = ex + 1 + look
            m.paint(lambda x, y, z, px=px: (x == px) & (y >= 20) & (z >= 19) & (z <= 22), K)
            m.paint(lambda x, y, z, ex=ex, px=px: (x == (ex + 2 if px == ex else ex)) & (y >= 20) & (z == 22), W)
            if eyes == 'sad':                                # heavy lids, looking down
                m.paint(lambda x, y, z, e=e: e(x, y, z) & (z >= 21) & (z <= 22), OD)
            m.paint(lambda x, y, z, e=e: e(x, y, z) & (z == 23), OD)
        elif eyes == 'happy':                                # ^ ^
            m.paint(lambda x, y, z, ex=ex: (x == ex + 1) & (y >= 20) & (z == 22), K)
            m.paint(lambda x, y, z, ex=ex: ((x == ex) | (x == ex + 2)) & (y >= 20) & (z == 21), K)
        else:                                                # blink / sleep: a closed line
            m.paint(lambda x, y, z, e=e: e(x, y, z) & (z == 20), K)
    for side in (-1, 1):
        for i in range(3):
            m.put(16 + side * (8 + i), 20, 17 - (i == 2), W)
    m.paint(lambda x, y, z: (y >= 20) & ((x == 9) | (x == 23)) & (z == 17), '#FF5A78' if eyes == 'happy' else PK)
    return m


def cat_body(lying=False, paw=0.0, paw2=0.0, tail='down'):
    m = Model()
    if lying:                                               # a loaf: tucked in, low
        m.ellipsoid(16, 13, 4, 8, 8, 4.4, O, p=2.6)
        m.ellipsoid(16, 19, 2.5, 4, 2, 2.5, CR, p=2.4)
        m.paint(lambda x, y, z: (y <= 9) & ((x == 12) | (x == 16) | (x == 20)), OD)
        for x, y in [(9, 8), (8, 11), (8, 14), (9, 17), (11, 20), (14, 21), (17, 21)]:
            m.box(x, y, 0, x + 1, y + 1, 1, O)
        m.box(17, 21, 0, 18, 22, 1, OD)
        return m
    m.ellipsoid(11, 12.5, 5, 4.6, 5.5, 5, O, p=2.4)
    m.ellipsoid(21, 12.5, 5, 4.6, 5.5, 5, O, p=2.4)
    m.ellipsoid(16, 13.5, 9.5, 6, 5.2, 8.5, O, p=2.6)
    m.ellipsoid(16, 17.8, 10, 3.6, 2, 5.5, CR, p=2.4)
    for x0 in (12, 18):
        lift = paw if x0 == 12 else paw2
        if lift > 0:                                         # a front paw raised, reaching forward
            up, fw = int(round(lift * 5)), int(round(lift * 3))
            m.box(x0, 16, up, x0 + 2, 18 + fw, 9, O)
            m.box(x0, 16 + fw, up, x0 + 2, 19 + fw, up + 1, CR)
        else:
            m.box(x0, 16, 0, x0 + 2, 18, 9, O)
            m.box(x0, 16, 0, x0 + 2, 19, 1, CR)
    if tail == 'down':                                       # wrapped round its paws on the ground
        for x, y in [(15, 7), (18, 7), (21, 8), (23, 10), (25, 12), (26, 15), (25, 18), (23, 20)]:
            m.box(x, y, 0, x + 1, y + 1, 1, O)
        m.box(22, 20, 0, 23, 21, 1, OD)
    else:                                                    # up like a question mark, swishing to one side
        lean = {'up': 0, 'left': -1, 'right': 1}[tail]
        for k, (y, z) in enumerate([(7, 2), (6, 4), (5, 6), (4, 8), (4, 10), (4, 12), (4, 14), (5, 16)]):
            x = 15 + int(round(lean * k * 1.4)) + (lean * 3 if k >= 3 else 0)
            m.box(x, y, z, x + 1, y + 1, z + 1, O)
        m.box(15 + int(round(lean * 12.8)), 5, 17, 16 + int(round(lean * 12.8)), 6, 18, OD)
    m.paint(lambda x, y, z: (y <= 9) & ((z == 8) | (z == 12) | (z == 16)), OD)
    return m


def cat(blink=False, pose=None):
    """The cat in a pose: {'eyes', 'ears', 'mouth', 'head': (dx, dy, dz), 'lying'}."""
    pose = dict(pose or {})
    if blink:
        pose.setdefault('eyes', 'blink')
    m = Model()
    lying = pose.get('lying', False)
    paste(m, cat_body(lying, pose.get('paw', 0.0), pose.get('paw2', 0.0), pose.get('tail', 'down')), 0, 0, 0)
    dx, dy, dz = pose.get('head', (0, 0, -9) if lying else (0, 0, 0))
    paste(m, cat_head(pose.get('eyes', 'open'), pose.get('ears', 'up'), pose.get('mouth', 'closed'), pose.get('look', 0)), int(round(dx)), int(round(dy)), int(round(dz)))
    return m


HEART = ['.X.X.', 'XXXXX', 'XXXXX', '.XXX.', '..X..']
ZED = ['XXX', '..X', '.X.', 'X..', 'XXX']
FISH = ['..XX..X', '.XXXXXX', 'XXXXXX.', '.XXXXXX', '..XX..X']


def sprite(m, rows, x0, y, ztop, col):
    """A flat picture standing up, facing the front (rows top to bottom)."""
    for r, line in enumerate(rows):
        for c, ch in enumerate(line):
            if ch == 'X':
                m.put(x0 + c, y, ztop - r, col)


def diorama(blink=False, pose=None, extras=None, lift=0):
    """The cat on a little floating island: grass on top, a chunk of earth hanging below.
    extras: {'hearts': t, 'zz': t, 'bubble': True, 'flowers': t} with t in 0..1."""
    extras = extras or {}
    c = cat(blink, pose)
    m = Model(46)
    G1, G2, G3, DIRT, DIRT2, STONE, ST = '#62C24C', '#4FAE3E', '#7AD45C', '#8A5A34', '#6E4528', '#7C7A86', '#9A9AA6'
    TOP, X0 = 7, 7
    cxi = X0 + 16
    for x in range(X0, X0 + 32):
        for y in range(X0, X0 + 32):
            r = math.hypot(x + 0.5 - cxi, y + 0.5 - cxi)
            if r > 15.5:
                continue
            depth = 2 + int(max(0.0, 15.5 - r) / 2.2)
            for z in range(max(0, TOP - depth), TOP):
                m.put(x, y, z, STONE if z < TOP - 4 and (x * 3 + y + z) % 4 == 0 else (DIRT if (x + y + z) % 3 else DIRT2))
            m.put(x, y, TOP, G1 if (x * 7 + y * 3) % 5 else (G2 if (x + y) % 2 else G3))
    flowers = [(12, 27, '#FFD34D'), (31, 14, '#FF7AA2'), (34, 27, '#FFFFFF'), (14, 14, '#B9A6FF'), (27, 36, '#FFD34D')]
    grow = extras.get('flowers', 0)
    if grow:                                                  # the egg: a ring of flowers springs up
        for i in range(14):
            an = i / 14 * 6.283
            flowers.append((int(cxi + math.cos(an) * 12), int(cxi + math.sin(an) * 12), ['#FF7AA2', '#FFD34D', '#B9A6FF', '#FFFFFF', '#FF9A3D'][i % 5]))
    for i, (fx, fy, col) in enumerate(flowers):
        h = 1 if i < 5 else max(0, min(3, int(grow * 4 - (i - 5) * 0.15)))
        if h == 0:
            continue
        for z in range(TOP + 1, TOP + 1 + h):
            m.put(fx, fy, z, '#3E9A34')
        m.put(fx, fy, TOP + 1 + h, col)
        if h >= 3:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                m.put(fx + dx, fy + dy, TOP + 1 + h, col)
            m.put(fx, fy, TOP + 1 + h, '#FFE680')
    for gx, gy in [(10, 21), (17, 35), (36, 20), (25, 9), (33, 34)]:
        m.put(gx, gy, TOP + 1, G3)
    bx, by = X0 + 23, X0 + 23
    m.box(bx, by, TOP + 1, bx + 5, by + 5, TOP + 2, ST)       # bowl, with food after a feed
    m.box(bx + 1, by + 1, TOP + 2, bx + 4, by + 4, TOP + 2, '#2A2C31')
    if extras.get('food', 1):
        m.box(bx + 2, by + 2, TOP + 2, bx + 3, by + 3, TOP + 2, '#7FC8F0')
    paste(m, c, X0, X0 - 2, TOP + 1 + lift)
    hx = X0 + 16
    if 'hearts' in extras:                                    # hearts float up from its head
        t = extras['hearts']
        for k, (ox, col) in enumerate(((-7, '#FF5A78'), (3, '#FF7A94'), (-2, '#FF4466'))):
            tk = (t + k * 0.33) % 1
            sprite(m, HEART, hx + ox, X0 + 18, int(TOP + 34 + tk * 8), col)
    if 'zz' in extras:
        t = extras['zz']
        for k in range(2):
            tk = (t + k * 0.5) % 1
            sprite(m, ZED, hx + 4 + k * 4 + int(tk * 3), X0 + 18, int(TOP + 24 + tk * 9 + k * 4), '#C9D4FF')
    if extras.get('bubble'):                                  # thinking of fish
        m.ellipsoid(X0 + 28, X0 + 14, TOP + 36, 6.5, 2.2, 4.6, '#F4F4F5', p=2.4)
        m.put(X0 + 23, X0 + 15, TOP + 30, '#F4F4F5')
        m.put(X0 + 22, X0 + 16, TOP + 28, '#F4F4F5')
        sprite(m, FISH, X0 + 25, X0 + 17, TOP + 38, '#4FA8E0')
    return m


# ---------------------------------------------------------------- cube renderer (A, B)

E = math.radians(28)  # camera elevation


def cubes(m, angle, size, scale, outline=False, ao=True, ss=2, bg=(20, 20, 22), toon=False, ground=0.66):
    n = m.n
    k = scale * ss
    W = size * ss
    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    th = math.radians(angle)
    ct, st = math.cos(th), math.sin(th)
    ce, se = math.cos(E), math.sin(E)
    cx, cy = W / 2, W * ground
    L = np.array([-0.55, 0.45])  # light in the camera's horizontal plane (from the left, a little front)
    L /= np.linalg.norm(L)

    def proj(x, y, z):
        x -= n / 2
        y -= n / 2
        rx = x * ct - y * st
        ry = x * st + y * ct
        return cx + rx * k, cy + ry * k * se - z * k * ce

    faces = []
    a = m.a
    idx = np.argwhere(a)
    order = sorted(idx.tolist(), key=lambda v: ((v[0] + 0.5 - n / 2) * st + (v[1] + 0.5 - n / 2) * ct, v[2]))
    for x, y, z in order:
        col = m.c[x, y, z]
        base = 1.0
        # top
        if z == n - 1 or not a[x, y, z + 1]:
            occ = 0
            if ao:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < n and 0 <= yy < n and z + 1 < n and a[xx, yy, z + 1]:
                        occ += 1
            shade = 1.1 * (1 - 0.05 * occ)
            pts = [proj(x, y, z + 1), proj(x + 1, y, z + 1), proj(x + 1, y + 1, z + 1), proj(x, y + 1, z + 1)]
            top_face = (pts, np.clip(col * shade, 0, 255), toon)
        else:
            top_face = None
        # sides: normals in model space, visible when they face the camera
        for nx, ny, quad in ((1, 0, ((1, 0), (1, 1))), (-1, 0, ((0, 1), (0, 0))), (0, 1, ((1, 1), (0, 1))), (0, -1, ((0, 0), (1, 0)))):
            xx, yy = x + nx, y + ny
            if 0 <= xx < n and 0 <= yy < n and a[xx, yy, z]:
                continue
            rnx, rny = nx * ct - ny * st, nx * st + ny * ct
            if rny <= 0.001:
                continue
            lit = max(0.0, rnx * L[0] + rny * L[1])
            occ = 0
            if ao and z + 1 < n:
                if 0 <= xx < n and 0 <= yy < n and a[xx, yy, z + 1]:
                    occ = 1
            shade = (0.66 if lit > 0.3 else 0.5) * (1 - 0.06 * occ)
            (ax, ay), (bx, by) = quad
            pts = [proj(x + ax, y + ay, z + 1), proj(x + bx, y + by, z + 1), proj(x + bx, y + by, z), proj(x + ax, y + ay, z)]
            if toon:
                shade = base * (0.7 if lit > 0.3 else 0.52)
            faces.append((pts, np.clip(col * shade, 0, 255)))
        if top_face:
            faces.append((top_face[0], top_face[1]))
    for pts, col in faces:
        c = tuple(int(v) for v in col)
        d.polygon(pts, fill=c + (255,), outline=c + (255,))
    if outline:
        alpha = img.split()[3]
        grown = alpha.filter(ImageFilter.MaxFilter(2 * ss + 1 + 2))
        ol = Image.new('RGBA', img.size, (28, 22, 34, 255))
        ol.putalpha(grown)
        ol.alpha_composite(img)
        img = ol
    img = img.resize((size, size), Image.LANCZOS if ss > 1 else Image.NEAREST)
    out = Image.new('RGBA', (size, size), bg + (255,))
    sh = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse([size / 2 - size * 0.24, size * 0.66 - size * 0.035, size / 2 + size * 0.24, size * 0.66 + size * 0.05], fill=(0, 0, 0, 120))
    out.alpha_composite(sh.filter(ImageFilter.GaussianBlur(3)))
    out.alpha_composite(img)
    return out


# ---------------------------------------------------------------- sprite stack renderer (C)

def stack(m, angle, size, px=5, squash=0.6, bg=(20, 20, 22)):
    n = m.n
    W = size
    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    cx, cy = W / 2, W * 0.68
    for z in range(n):
        sl = np.zeros((n, n, 4), dtype=np.uint8)
        for x in range(n):
            for y in range(n):
                if m.a[x, y, z]:
                    top = z == n - 1 or not m.a[x, y, z + 1]
                    k = (0.74 + 0.22 * z / n) * (1.16 if top else 1.0)
                    sl[y, x, :3] = np.clip(m.c[x, y, z] * k, 0, 255)
                    sl[y, x, 3] = 255
        s = Image.fromarray(sl, 'RGBA').resize((n * px, n * px), Image.NEAREST).rotate(angle, Image.NEAREST, expand=True)
        s = s.resize((s.width, max(1, int(s.height * squash))), Image.NEAREST)
        for sub in (0, 0.5):
            y = cy - (z + sub) * px * 0.82 - s.height / 2
            img.alpha_composite(s, (int(cx - s.width / 2), int(y)))
    alpha = img.split()[3]
    grown = alpha.filter(ImageFilter.MaxFilter(5))
    ol = Image.new('RGBA', img.size, (28, 22, 34, 255))
    ol.putalpha(grown)
    ol.alpha_composite(img)
    out = Image.new('RGBA', (W, W), bg + (255,))
    sh = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse([cx - W * 0.24, cy - W * 0.035, cx + W * 0.24, cy + W * 0.05], fill=(0, 0, 0, 120))
    out.alpha_composite(sh)
    out.alpha_composite(ol)
    return out


def render(style, angle, size, blink=False, hop=0.0):
    if style == 'A':
        im = cubes(cat(blink), angle, size, size / 46, ao=True, ss=2, ground=0.8)
    elif style == 'B':
        im = cubes(cat(blink), angle, size, size / 40, outline=True, ao=False, ss=2, toon=True, ground=0.7)
    else:
        im = cubes(diorama(blink), angle, size, size / 56, ao=True, ss=2, ground=0.72)
    if hop:
        moved = Image.new('RGBA', im.size, (20, 20, 22, 255))
        moved.alpha_composite(im, (0, -int(hop)))
        im = moved
    return im


def main():
    if sys.argv[1] == 'sheet':
        size = 300
        sheet = Image.new('RGBA', (size * 4 + 18, size * 3 + 12), (60, 60, 60, 255))
        for r, style in enumerate('ABC'):
            for c, ang in enumerate((25, -35, 90, 200)):
                sheet.alpha_composite(render(style, ang, size, blink=(c == 1)), (c * (size + 6), r * (size + 6)))
        sheet.save(sys.argv[2])
    else:
        style, out = sys.argv[2], sys.argv[3]
        frames = []
        n = 48
        for i in range(n):
            t = i / n
            ang = 25 + math.sin(t * 2 * math.pi) * 50 if i < 24 else 25 + (t - 0.5) * 2 * 360
            blink = i in (10, 11)
            hop = max(0.0, math.sin((t - 0.5) * 4 * math.pi)) * 18 if i >= 24 else 0
            frames.append(render(style, ang, 520, blink, hop).convert('RGB'))
        frames[0].save(out, save_all=True, append_images=frames[1:], duration=70, loop=0, quality=90)


if __name__ == '__main__' and sys.argv[1] not in ('lit', 'poses', 'widget'):
    main()


# ---------------------------------------------------------------- lit cubes: sun, cast shadows, warm light, cool shade

def cubes_lit(m, angle, size, scale, ss=2, ground=0.72, bg=(20, 20, 22), sun=(-0.55, 0.45, 0.72), bare=False):
    n = m.n
    k = scale * ss
    W = size * ss
    th = math.radians(angle)
    ct, st = math.cos(th), math.sin(th)
    ce, se = math.cos(E), math.sin(E)
    cx, cy = W / 2, W * ground
    lc = np.array(sun, dtype=np.float64)
    lc /= np.linalg.norm(lc)
    # The sun stays put while the model turns: its direction in model space.
    lm = np.array([lc[0] * ct + lc[1] * st, -lc[0] * st + lc[1] * ct, lc[2]])
    a = m.a

    def proj(x, y, z):
        x -= n / 2
        y -= n / 2
        return cx + (x * ct - y * st) * k, cy + (x * st + y * ct) * k * se - z * k * ce

    pts_list, cols, normals, centres, occs = [], [], [], [], []
    idx = np.argwhere(a)
    order = sorted(idx.tolist(), key=lambda v: ((v[0] + 0.5 - n / 2) * st + (v[1] + 0.5 - n / 2) * ct, v[2]))
    for x, y, z in order:
        col = m.c[x, y, z]
        for nx, ny, quad in ((1, 0, ((1, 0), (1, 1))), (-1, 0, ((0, 1), (0, 0))), (0, 1, ((1, 1), (0, 1))), (0, -1, ((0, 0), (1, 0)))):
            xx, yy = x + nx, y + ny
            if 0 <= xx < n and 0 <= yy < n and a[xx, yy, z]:
                continue
            if nx * st + ny * ct <= 0.001:
                continue
            (ax, ay), (bx, by) = quad
            pts_list.append([proj(x + ax, y + ay, z + 1), proj(x + bx, y + by, z + 1), proj(x + bx, y + by, z), proj(x + ax, y + ay, z)])
            cols.append(col); normals.append((nx, ny, 0)); centres.append((x + 0.5 + nx * 0.5, y + 0.5 + ny * 0.5, z + 0.5))
            below = z > 0 and 0 <= xx < n and 0 <= yy < n and a[xx, yy, z - 1]
            occs.append(0.12 if (z + 1 < n and 0 <= xx < n and 0 <= yy < n and a[xx, yy, z + 1]) else (0.0 if not below else 0.0))
        if z == n - 1 or not a[x, y, z + 1]:
            occ = 0
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < n and 0 <= yy < n and z + 1 < n and a[xx, yy, z + 1]:
                    occ += 1
            pts_list.append([proj(x, y, z + 1), proj(x + 1, y, z + 1), proj(x + 1, y + 1, z + 1), proj(x, y + 1, z + 1)])
            cols.append(col); normals.append((0, 0, 1)); centres.append((x + 0.5, y + 0.5, z + 1.0)); occs.append(min(0.4, occ * 0.06))
    N = np.array(normals, dtype=np.float64)
    P = np.array(centres, dtype=np.float64) + N * 0.02
    C = np.array(cols, dtype=np.float64)
    O = np.array(occs, dtype=np.float64)
    # Cast shadows: march every face towards the sun; blocked faces are in shade.
    lit = np.ones(len(P), dtype=bool)
    for step in range(1, 70):
        q = P + lm * (step * 0.5)
        ix, iy, iz = np.floor(q[:, 0]).astype(int), np.floor(q[:, 1]).astype(int), np.floor(q[:, 2]).astype(int)
        inside = (ix >= 0) & (ix < n) & (iy >= 0) & (iy < n) & (iz >= 0) & (iz < n)
        hit = np.zeros(len(P), dtype=bool)
        hit[inside] = a[ix[inside], iy[inside], iz[inside]]
        lit &= ~hit
    diffuse = np.clip(N @ lm, 0, 1) * lit
    warm = np.array([1.0, 0.95, 0.84])
    cool = np.array([0.66, 0.74, 0.98])
    ambient = 0.46 + 0.1 * N[:, 2]                      # the sky lights tops a little more than sides
    light = ambient[:, None] * cool[None, :] * (1 - O)[:, None] + (diffuse * 0.82)[:, None] * warm[None, :]
    final = np.clip(C * light, 0, 255)

    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for pts, col in zip(pts_list, final):
        c = tuple(int(v) for v in col) + (255,)
        d.polygon(pts, fill=c, outline=c)
    img = img.resize((size, size), Image.LANCZOS)
    if bare:        # the model alone on nothing: a sprite
        return img
    out = Image.new('RGBA', (size, size), bg + (255,))
    # A soft pool of warm light under the island, and a drop shadow below it.
    glow = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([size * 0.12, size * 0.38, size * 0.88, size * 0.98], fill=(255, 200, 120, 34))
    out.alpha_composite(glow.filter(ImageFilter.GaussianBlur(size * 0.08)))
    sh = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse([size * 0.22, size * 0.86, size * 0.78, size * 0.94], fill=(0, 0, 0, 120))
    out.alpha_composite(sh.filter(ImageFilter.GaussianBlur(size * 0.02)))
    out.alpha_composite(img)
    return out


def render_lit(angle, size, blink=False, hop=0.0, pose=None, extras=None, lift=0):
    im = cubes_lit(diorama(blink, pose, extras, lift), angle, size, size / 49, ground=0.86)
    if hop:
        moved = Image.new('RGBA', im.size, (20, 20, 22, 255))
        moved.alpha_composite(im, (0, -int(hop)))
        im = moved
    return im


if __name__ == '__main__' and len(sys.argv) > 1 and sys.argv[1] == 'lit':
    if sys.argv[2] == 'sheet':
        size = 300
        sheet = Image.new('RGBA', (size * 4 + 18, size), (60, 60, 60, 255))
        for c, ang in enumerate((25, -35, 120, 210)):
            sheet.alpha_composite(render_lit(ang, size, blink=(c == 1)), (c * (size + 6), 0))
        sheet.save(sys.argv[3])
    else:
        frames = []
        for i in range(48):
            t = i / 48
            ang = 25 + math.sin(t * 2 * math.pi) * 50 if i < 24 else 25 + (t - 0.5) * 2 * 360
            frames.append(render_lit(ang, 520, i in (10, 11)).convert('RGB'))
        frames[0].save(sys.argv[3], save_all=True, append_images=frames[1:], duration=70, loop=0, quality=90)


POSES = [
    ('спокойно', {}, {}),
    ('моргает', {'eyes': 'blink'}, {}),
    ('гладят', {'eyes': 'happy', 'ears': 'down', 'head': (-1, 0, -1)}, {'hearts': 0.2}),
    ('гладят 2', {'eyes': 'happy', 'ears': 'down', 'head': (1, 0, -1)}, {'hearts': 0.6}),
    ('ест', {'eyes': 'happy', 'mouth': 'open', 'head': (5, 5, -7)}, {'food': 1}),
    ('ест 2', {'eyes': 'blink', 'mouth': 'closed', 'head': (5, 4, -6)}, {'food': 0}),
    ('спит', {'eyes': 'sleep', 'lying': True}, {'zz': 0.3}),
    ('голодный', {'eyes': 'sad', 'ears': 'up'}, {'bubble': True, 'food': 0}),
    ('грустит', {'eyes': 'sad', 'ears': 'down', 'head': (0, 0, -1)}, {}),
    ('пасхалка: прыжок', {'eyes': 'happy'}, {'flowers': 0.3}),
    ('пасхалка: оборот', {'eyes': 'happy'}, {'flowers': 0.7}),
    ('пасхалка: цветы', {'eyes': 'happy', 'ears': 'down'}, {'flowers': 1.0, 'hearts': 0.5}),
]


if __name__ == '__main__' and len(sys.argv) > 1 and sys.argv[1] == 'poses':
    size = 300
    sheet = Image.new('RGBA', (size * 4 + 18, (size + 26) * 3), (36, 36, 40, 255))
    from PIL import ImageFont
    try:
        font = ImageFont.truetype('arial.ttf', 18)
    except OSError:
        font = None
    for i, (name, pose, extras) in enumerate(POSES):
        ang, lift = 20, 0
        if name == 'пасхалка: прыжок':
            lift = 6
        if name == 'пасхалка: оборот':
            ang, lift = 160, 9
        im = render_lit(ang, size, pose=pose, extras=extras, lift=lift)
        x, y = (i % 4) * (size + 6), (i // 4) * (size + 26)
        sheet.alpha_composite(im, (x, y))
        ImageDraw.Draw(sheet).text((x + 8, y + size + 3), name, fill=(200, 200, 210, 255), font=font)
    sheet.save(sys.argv[2])


# ---------------------------------------------------------------- frames for the widget

FRONT = 20.0
TURN = 16


def widget_frames():
    """name, angle, pose, extras, lift: in the order the widget reads them (see PetScene)."""
    out = []
    for i in range(TURN):
        out.append((FRONT + i * 360.0 / TURN, {}, {}, 0))
    out.append((FRONT, {'eyes': 'blink'}, {}, 0))
    for k in range(4):
        out.append((FRONT, {'eyes': 'happy', 'ears': 'down', 'head': ((-1, 0, -1) if k % 2 == 0 else (1, 0, -1))}, {'hearts': k / 4}, 0))
    out.append((FRONT, {'eyes': 'happy', 'mouth': 'open', 'head': (5, 5, -7)}, {'food': 1}, 0))
    out.append((FRONT, {'eyes': 'blink', 'mouth': 'closed', 'head': (5, 4, -6)}, {'food': 0}, 0))
    out.append((FRONT, {'eyes': 'sleep', 'lying': True}, {'zz': 0.0}, 0))
    out.append((FRONT, {'eyes': 'sleep', 'lying': True}, {'zz': 0.5}, 0))
    out.append((FRONT, {'eyes': 'sad'}, {'bubble': True, 'food': 0}, 0))
    out.append((FRONT, {'eyes': 'sad', 'ears': 'down', 'head': (0, 0, -1)}, {}, 0))
    # The egg: a hop, a full turn in the air, landing among flowers that spring up.
    lifts = [3, 6, 8, 9, 9, 9, 9, 9, 6, 2, 0, 0]
    for k in range(12):
        ang = FRONT + (0 if k < 3 else min(360, (k - 2) * 60))
        out.append((ang, {'eyes': 'happy', 'ears': 'down' if k >= 9 else 'up'}, {'flowers': max(0.0, (k - 6) / 5), 'hearts': (k / 12) if k >= 9 else None}, lifts[k]))
    return out


if __name__ == '__main__' and len(sys.argv) > 1 and sys.argv[1] == 'widget':
    import os
    outdir = sys.argv[2]
    os.makedirs(outdir, exist_ok=True)
    size = int(sys.argv[3]) if len(sys.argv) > 3 else 360
    total = 0
    for i, (ang, pose, extras, lift) in enumerate(widget_frames()):
        extras = {k: v for k, v in extras.items() if v is not None}
        im = render_lit(ang, size, pose=pose, extras=extras, lift=lift).convert('RGB')
        path = os.path.join(outdir, '%02d.webp' % i)
        im.save(path, quality=80, method=6)
        total += os.path.getsize(path)
    print('frames', len(widget_frames()), 'bytes', total)
