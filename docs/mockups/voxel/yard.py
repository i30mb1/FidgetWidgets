"""The 4x2 "yard": the voxel cat on a wide island with its things - a bowl (feed), a ball of yarn
(play), a cushion (sleep), a lamp and a potted plant - by day in the sun, by night under the moon
with the lamp lit. Same renderer idea as voxel2.cubes_lit, for a wide picture.

python yard.py still day|night out.png
python yard.py play out.webp     -- smooth play with the yarn (many in-between frames, eased)
python yard.py eat out.webp
"""
import math
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import voxel2 as v
from voxel2 import Model, paste

NX = 72
E = math.radians(30)


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


BALL = (31.5, 31.0, 0.0)


def yard(pose=None, ball=BALL, food=1.0, night=False, extras=None, lift=0, turn=0):
    """ball: x, y and how far it has rolled (for its stripes)."""
    m = Model(NX)
    G1, G2, G3, DIRT, DIRT2, STONE = '#62C24C', '#4FAE3E', '#7AD45C', '#8A5A34', '#6E4528', '#7C7A86'
    TOP = 7
    cx, cy, rx, ry = 36, 18, 33.5, 15.5
    for x in range(NX):
        for y in range(36):
            r = math.hypot((x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry)
            if r > 1:
                continue
            depth = 2 + int((1 - r) * 6)
            for z in range(max(0, TOP - depth), TOP):
                m.put(x, y, z, STONE if z < TOP - 4 and (x * 3 + y + z) % 4 == 0 else (DIRT if (x + y + z) % 3 else DIRT2))
            m.put(x, y, TOP, G1 if (x * 7 + y * 3) % 5 else (G2 if (x + y) % 2 else G3))
    for fx, fy, col in [(9, 25, '#FFD34D'), (44, 31, '#FF7AA2'), (61, 27, '#FFFFFF'), (27, 6, '#B9A6FF'), (52, 8, '#FFD34D')]:
        m.put(fx, fy, TOP + 1, '#3E9A34')
        m.put(fx, fy, TOP + 2, col)
    # A potted plant at the back left.
    m.box(7, 7, TOP + 1, 11, 11, TOP + 5, '#C8683A')
    m.box(7, 7, TOP + 5, 11, 11, TOP + 5, '#A8522A')
    m.ellipsoid(9, 9, TOP + 10, 4.2, 4.2, 4.6, '#3E9A34', p=2.2)
    m.ellipsoid(7, 10, TOP + 13, 2.2, 2.2, 2.6, '#4FB646', p=2.2)
    # A lamp at the back right: a pole and a shade (it glows at night).
    m.box(63, 6, TOP + 1, 64, 7, TOP + 16, '#5A5A64')
    m.ellipsoid(63.5, 6.5, TOP + 19, 3.6, 3.6, 2.6, '#FFE7A0' if night else '#E8E2D0', p=2.6)
    # A cushion on the right: where it sleeps.
    m.ellipsoid(59, 18, TOP + 2, 8, 6.5, 2.4, '#8E6BFF', p=3.2)
    m.ellipsoid(59, 18, TOP + 3.2, 6, 4.6, 1.2, '#A98CFF', p=3.2)
    # The bowl in front, filled as much as it is.
    bx, by = 44, 23
    m.box(bx, by, TOP + 1, bx + 6, by + 6, TOP + 3, '#9A9AA6')
    m.box(bx + 1, by + 1, TOP + 3, bx + 5, by + 5, TOP + 3, '#2A2C31')
    n = int(round(food * 9))
    for i in range(n):
        m.put(bx + 1 + i % 3 + (i // 3) % 2, by + 1 + i // 3 + 1, TOP + 3, '#7FC8F0' if i % 2 else '#5FA8D8')
    # The ball of yarn: stripes that turn as it rolls.
    yx, yy, roll = ball
    m.ellipsoid(yx, yy, TOP + 3.5, 2.8, 2.8, 2.8, '#E8456A', p=2.0)
    m.paint(lambda x, y, z: (np.abs(x - yx) < 3.2) & (np.abs(y - yy) < 3.2) & (z > TOP) & (((x + z + int(roll)) % 3) == 0), '#FF8FAA')
    m.put(int(yx) + 3, int(yy) + 1, TOP + 1, '#E8456A')
    m.put(int(yx) + 4, int(yy) + 2, TOP + 1, '#E8456A')
    # The cat.
    extras = extras or {}
    c = v.cat(False, pose)
    if turn:
        c.a = np.rot90(c.a, turn, axes=(0, 1)).copy()
        c.c = np.rot90(c.c, turn, axes=(0, 1)).copy()
    if (pose or {}).get('lying'):
        paste(m, c, 43, 5, TOP + 3)                         # curled up on the cushion
        hx, hz = 59, TOP + 14
    else:
        paste(m, c, 20, 2, TOP + 1 + lift)
        hx, hz = 36, TOP + 30 + lift
    if extras.get('hearts') is not None:
        t = extras['hearts']
        for k, (ox, col) in enumerate(((-7, '#FF5A78'), (3, '#FF7A94'), (-2, '#FF4466'))):
            tk = (t + k * 0.33) % 1
            v.sprite(m, v.HEART, hx + ox, 21, int(hz + 4 + tk * 9), col)
    if extras.get('zz') is not None:
        t = extras['zz']
        for k in range(2):
            tk = (t + k * 0.5) % 1
            v.sprite(m, v.ZED, hx + 4 + k * 4 + int(tk * 3), 18, int(hz + 2 + tk * 9 + k * 3), '#C9D4FF')
    if extras.get('butterfly'):                                # a butterfly: two wings, flapping
        bx_, by_, bz_, open_ = extras['butterfly']
        w = 2 if open_ else 1
        for dx in range(1, w + 1):
            m.put(bx_ - dx, by_, bz_, '#FFD34D'); m.put(bx_ + dx, by_, bz_, '#FFD34D')
            m.put(bx_ - dx, by_, bz_ + 1, '#FF9A3D'); m.put(bx_ + dx, by_, bz_ + 1, '#FF9A3D')
        m.put(bx_, by_, bz_, '#3A2A20'); m.put(bx_, by_, bz_ + 1, '#3A2A20')
    if extras.get('fly'):                                      # a fly buzzing round its head
        fx_, fy_, fz_ = extras['fly']
        m.put(fx_, fy_, fz_, '#1A1A1E'); m.put(fx_ + 1, fy_, fz_ + 1, '#DDE6FF'); m.put(fx_ - 1, fy_, fz_ + 1, '#DDE6FF')
    if extras.get('want'):                                     # what it wants, in a thought bubble
        want = extras['want']
        m.ellipsoid(hx + 17, 16, hz - 5, 6.5, 2.2, 4.6, '#F4F4F5', p=2.4)
        m.put(hx + 11, 17, hz - 8, '#F4F4F5')
        m.put(hx + 9, 18, hz - 10, '#F4F4F5')
        icon = {'fish': (v.FISH, '#4FA8E0'), 'heart': (v.HEART, '#FF5A78'), 'yarn': (YARN_ICON, '#E8456A'), 'pillow': (PILLOW_ICON, '#8E6BFF')}[want]
        v.sprite(m, icon[0], hx + 14, 19, hz - 3, icon[1])
    if extras.get('bubble'):
        m.ellipsoid(hx + 17, 16, hz - 5, 6.5, 2.2, 4.6, '#F4F4F5', p=2.4)
        m.put(hx + 11, 17, hz - 8, '#F4F4F5')
        m.put(hx + 9, 18, hz - 10, '#F4F4F5')
        v.sprite(m, v.FISH, hx + 13, 19, hz - 3, '#4FA8E0')
    grow = extras.get('flowers', 0)
    if grow:                                                   # the egg: a ring of flowers springs up round the cat
        for i in range(16):
            an = i / 16 * 6.283
            fx, fy = int(36 + math.cos(an) * 14), int(16 + math.sin(an) * 9)
            if fx < 28 and fy > 19:                            # not over the alarm clock
                continue
            h = max(0, min(3, int(grow * 4 - i * 0.12)))
            if h == 0:
                continue
            for z in range(TOP + 1, TOP + 1 + h):
                m.put(fx, fy, z, '#3E9A34')
            col = ['#FF7AA2', '#FFD34D', '#B9A6FF', '#FFFFFF', '#FF9A3D'][i % 5]
            m.put(fx, fy, TOP + 1 + h, col)
            if h >= 3:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    m.put(fx + dx, fy + dy, TOP + 1 + h, col)
                m.put(fx, fy, TOP + 1 + h, '#FFE680')
    return m


YARN_ICON = ['.XXX.', 'XX.XX', 'X.X.X', 'XX.XX', '.XXX.']
PILLOW_ICON = ['.....', 'XXXXX', 'XXXXX', 'XXXXX', '.....']


def render(m, wpx, hpx, angle=12, night=False, scale=None, lamp=False):
    """Lit cubes into a wide picture. By day a warm sun; by night a cool moon, a dim sky and the lamp."""
    n = m.n
    ss = 2
    k = (scale or wpx / 76.8) * ss                         # the island nearly edge to edge
    W, H = wpx * ss, hpx * ss
    th = math.radians(angle)
    ct, st = math.cos(th), math.sin(th)
    ce, se = math.cos(E), math.sin(E)
    cx, cy = W / 2, H * 0.957
    sun = np.array([-0.55, 0.45, 0.72]) if not night else np.array([0.5, 0.35, 0.8])
    sun /= np.linalg.norm(sun)
    lm = np.array([sun[0] * ct + sun[1] * st, -sun[0] * st + sun[1] * ct, sun[2]])
    a = m.a

    def proj(x, y, z):
        x -= n / 2
        y -= 18
        return cx + (x * ct - y * st) * k, cy + (x * st + y * ct) * k * se - z * k * ce

    pts_list, cols, normals, centres, occs = [], [], [], [], []
    idx = np.argwhere(a)
    order = sorted(idx.tolist(), key=lambda q: ((q[0] + 0.5 - n / 2) * st + (q[1] + 0.5 - 18) * ct, q[2]))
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
            occs.append(0.12 if (z + 1 < n and 0 <= xx < n and 0 <= yy < n and a[xx, yy, z + 1]) else 0.0)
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
    lit = np.ones(len(P), dtype=bool)
    for step in range(1, 80):
        q = P + lm * (step * 0.5)
        ix, iy, iz = np.floor(q[:, 0]).astype(int), np.floor(q[:, 1]).astype(int), np.floor(q[:, 2]).astype(int)
        inside = (ix >= 0) & (ix < n) & (iy >= 0) & (iy < n) & (iz >= 0) & (iz < n)
        hit = np.zeros(len(P), dtype=bool)
        hit[inside] = a[ix[inside], iy[inside], iz[inside]]
        lit &= ~hit
    diffuse = np.clip(N @ lm, 0, 1) * lit
    if night or lamp:
        if night:
            key, amb, skyc = np.array([0.55, 0.65, 1.0]), 0.22, np.array([0.45, 0.52, 0.9])
        else:
            key, amb, skyc = np.array([1.0, 0.95, 0.84]), 0.46, np.array([0.66, 0.74, 0.98])
        # The lamp: a warm light falling off with distance from its shade.
        lamp_at = np.array([63.5, 6.5, 26.0])
        d = np.linalg.norm(P - lamp_at, axis=1)
        warm = np.clip(1 - d / 34, 0, 1) ** 2 * 0.9
        glow = warm[:, None] * np.array([1.0, 0.72, 0.38])[None, :]
    else:
        key, amb, skyc = np.array([1.0, 0.95, 0.84]), 0.46, np.array([0.66, 0.74, 0.98])
        glow = 0
    ambient = amb + 0.1 * N[:, 2]
    light = ambient[:, None] * skyc[None, :] * (1 - O)[:, None] + (diffuse * (0.82 if not night else 0.5))[:, None] * key[None, :] + glow * (0.6 if lamp and not night else 1)
    final = np.clip(C * light, 0, 255)
    if night or lamp:   # the lamp's shade shines
        shade = (np.abs(P[:, 0] - 63.5) < 4.5) & (np.abs(P[:, 1] - 6.5) < 4.5) & (P[:, 2] > 23)
        final[shade] = [255, 226, 150]
        glowing = (C[:, 0] > 250) & (C[:, 1] > 160) & (C[:, 1] < 190) & (C[:, 2] < 130)   # the alarm clock's digits
        final[glowing] = [255, 176, 112]
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    for pts, col in zip(pts_list, final):
        c = tuple(int(q) for q in col) + (255,)
        dr.polygon(pts, fill=c, outline=c)
    img = img.resize((wpx, hpx), Image.LANCZOS)
    bg = (20, 20, 22)                                     # the card's colour, so the widget's border does not show
    out = Image.new('RGBA', (wpx, hpx), bg + (255,))
    glowimg = Image.new('RGBA', (wpx, hpx), (0, 0, 0, 0))
    g = ImageDraw.Draw(glowimg)
    if night:
        g.ellipse([wpx * 0.6, hpx * 0.0, wpx * 1.0, hpx * 0.75], fill=(255, 190, 110, 46))
        for sx, sy in [(0.08, 0.12), (0.2, 0.06), (0.33, 0.16), (0.48, 0.05), (0.14, 0.3)]:
            g.ellipse([wpx * sx - 1.5, hpx * sy - 1.5, wpx * sx + 1.5, hpx * sy + 1.5], fill=(230, 235, 255, 200))
        g.ellipse([wpx * 0.05 - 12, hpx * 0.1 - 12, wpx * 0.05 + 12, hpx * 0.1 + 12], fill=(240, 236, 210, 230))
    else:
        g.ellipse([wpx * 0.08, hpx * 0.3, wpx * 0.92, hpx * 1.05], fill=(255, 200, 120, 30))
    out.alpha_composite(glowimg.filter(ImageFilter.GaussianBlur(wpx * 0.04)))
    out.alpha_composite(img)
    return out


def play_frames(n=24):
    """Looks at the yarn, crouches, bats it with a paw; the yarn rolls away and bounces back a little."""
    out = []
    for i in range(n):
        t = i / (n - 1)
        look = 0
        paw = smooth((t - 0.15) / 0.15) * (1 - smooth((t - 0.45) / 0.15)) * 1.4
        head = (-1 * smooth(t / 0.2), 1 * smooth(t / 0.2), -1.5 * smooth(t / 0.2) * (1 - smooth((t - 0.8) / 0.2)))
        hit = smooth((t - 0.32) / 0.3)
        back = smooth((t - 0.65) / 0.3)
        bx = BALL[0] + hit * 7 - back * 2.5
        roll = (hit * 8 + back * 3) * 2
        eyes = 'happy' if t > 0.75 else 'open'
        out.append(({'look': look, 'paw': paw, 'head': head, 'eyes': eyes}, (bx, BALL[1], roll)))
    return out


def eat_frames(n=20):
    out = []
    for i in range(n):
        t = i / (n - 1)
        down = smooth(t / 0.25) * (1 - smooth((t - 0.8) / 0.2))
        chew = (math.sin(t * 6 * math.pi) * 0.5 + 0.5) if 0.25 < t < 0.8 else 0
        pose = {'head': (5 * down, 5 * down, -7 * down + chew), 'mouth': 'open' if chew > 0.5 else 'closed',
                'eyes': 'happy' if 0.25 < t < 0.85 else 'open', 'look': 1 if down < 0.3 and t < 0.3 else 0}
        out.append((pose, 1.0 - smooth((t - 0.3) / 0.5) * 0.6))
    return out


def main():
    W, H = 720, 360
    if sys.argv[1] == 'still':
        night = sys.argv[2] == 'night'
        pose = {'eyes': 'sleep', 'lying': True} if night else {}
        render(yard(pose, night=night), W, H, night=night).save(sys.argv[3])
    elif sys.argv[1] == 'play':
        frames = [render(yard(p, ball=b), W, H).convert('RGB') for p, b in play_frames()]
        frames[0].save(sys.argv[2], save_all=True, append_images=frames[1:] + [frames[-1]] * 8, duration=55, loop=0, quality=88)
    elif sys.argv[1] == 'eat':
        frames = [render(yard(p, food=f), W, H).convert('RGB') for p, f in eat_frames()]
        frames[0].save(sys.argv[2], save_all=True, append_images=frames[1:] + [frames[-1]] * 8, duration=60, loop=0, quality=88)


if __name__ == '__main__' and sys.argv[1] != 'widget':
    main()


# ---------------------------------------------------------------- frames for the 4x2 widget

def widget_frames():
    """(name, base, args for the scene) in the order the widget reads them (see YardScene)."""
    f = []
    f.append(('blink', 'day', dict(pose={'eyes': 'blink'})))
    for k in range(6):                                         # petted on the head
        t = k / 6
        f.append(('pet', 'day', dict(pose={'eyes': 'happy', 'ears': 'down', 'head': (round(math.sin(t * 6.283)), 0, -1)}, extras={'hearts': t})))
    for pose, food in eat_frames(7):                          # eating
        f.append(('eat', 'day', dict(pose=pose, food=food)))
    for pose, ball in play_frames(9):                         # playing with the yarn
        f.append(('play', 'day', dict(pose=pose, ball=ball)))
    f.append(('hungry', 'day', dict(pose={'eyes': 'sad'}, extras={'bubble': True}, food=0.0)))
    f.append(('sad', 'day', dict(pose={'eyes': 'sad', 'ears': 'down', 'head': (0, 0, -1)})))
    lifts = [5, 10, 11, 11, 7, 1, 0]
    turns = [0, 1, 2, 3, 0, 0, 0]
    for k in range(7):                                         # the egg: a leap, a spin, flowers
        f.append(('egg', 'day', dict(pose={'eyes': 'happy', 'ears': 'down' if k >= 5 else 'up'}, lift=lifts[k], turn=turns[k],
                                       extras={'flowers': max(0.0, (k - 3) / 3), 'hearts': (k / 7) if k >= 4 else None})))
    # ---- the new things
    for k in range(4):                                         # tummy: both paws bat at the finger
        f.append(('belly', 'day', dict(pose={'eyes': 'happy' if k % 3 == 2 else 'open', 'paw': (0.9 if k % 2 == 0 else 0.3), 'paw2': (0.3 if k % 2 == 0 else 0.9), 'head': (0, 1, -1)})))
    for k, tail in enumerate(('up', 'left', 'right', 'left')):  # tail: it flicks it, annoyed
        f.append(('tail', 'day', dict(pose={'eyes': 'sad', 'tail': tail})))
    for k in range(4):                                         # the alarm rings: it jumps
        f.append(('startle', 'day', dict(pose={'eyes': 'open', 'mouth': 'o', 'ears': 'up'}, lift=[2, 3, 1, 0][k], clock_shake=[1, -1, 1, 0][k])))
    f.append(('lamp', 'day', dict(lamp=True)))                 # the lamp on, by day
    for k in range(8):                                         # a butterfly out of the bush, the cat watching it
        t = k / 7
        bx = 12 + t * 26
        bz = 7 + 14 + math.sin(t * 9) * 3 + t * 10
        f.append(('butterfly', 'day', dict(pose={'look': -1 if t < 0.45 else (0 if t < 0.75 else 1), 'paw': 0.9 if k == 7 else 0.0}, extras={'butterfly': (int(bx), 14, int(bz), k % 2 == 0)})))
    for k in range(2):                                         # a nap on the cushion, by day
        f.append(('nap', 'day', dict(pose={'eyes': 'sleep', 'lying': True}, extras={'zz': k / 2})))
    for k in range(4):                                         # by itself: washing its face
        f.append(('wash', 'day', dict(pose={'eyes': 'blink', 'paw': [0.8, 1.2, 1.0, 1.2][k], 'head': (-1 if k % 2 else 0, 0, -1)})))
    for k in range(4):                                         # by itself: a yawn
        f.append(('yawn', 'day', dict(pose={'eyes': 'sleep', 'mouth': 'yawn' if 0 < k < 3 else 'closed', 'head': (0, 0, 1 if 0 < k < 3 else 0)})))
    for k in range(6):                                         # by itself: a fly, snap!
        path = [(40, 22, 36), (31, 22, 38), (42, 22, 34), (34, 23, 31), (36, 23, 29), None]
        f.append(('flycatch', 'day', dict(pose={'look': [1, -1, 1, 0, 0, 0][k], 'mouth': 'open' if k == 4 else 'closed', 'eyes': 'happy' if k == 5 else 'open'},
                                            extras={'fly': path[k]} if path[k] else {})))
    for want in ('fish', 'yarn', 'heart', 'pillow'):          # what it wants
        f.append(('want_' + want, 'day', dict(extras={'want': want}, food=0.2 if want == 'fish' else 1.0)))
    for k in range(4):                                         # asleep, the Zs drifting
        f.append(('sleep', 'night', dict(pose={'eyes': 'sleep', 'lying': True}, night=True, extras={'zz': k / 4})))
    for k in range(2):                                         # stroked in its sleep
        f.append(('sleeppet', 'night', dict(pose={'eyes': 'sleep', 'lying': True}, night=True, extras={'hearts': 0.2 + k * 0.3})))
    return f


def build_widget(outdir, W=800, H=400):
    import os
    os.makedirs(outdir, exist_ok=True)
    bases = {
        'day': render(yard({}), W, H).convert('RGB'),
        'night': render(yard({'eyes': 'sleep', 'lying': True}, night=True), W, H, night=True).convert('RGB'),
    }
    total = 0
    for name, im in bases.items():
        path = os.path.join(outdir, name + '.webp')
        im.save(path, quality=82, method=6)
        total += os.path.getsize(path)
    lines = []
    for i, (name, base, args) in enumerate(widget_frames()):
        night = args.get('night', False)
        im = render(yard(**args), W, H, night=night).convert('RGB')
        a = np.asarray(im).astype(int)
        b = np.asarray(bases[base]).astype(int)
        diff = np.abs(a - b).sum(axis=2) > 18
        ys, xs = np.nonzero(diff)
        if len(xs) == 0:
            x0, y0, x1, y1 = 0, 0, 2, 2
        else:
            x0, y0 = max(0, xs.min() - 2), max(0, ys.min() - 2)
            x1, y1 = min(W, xs.max() + 3), min(H, ys.max() + 3)
        crop = im.crop((x0, y0, x1, y1))
        path = os.path.join(outdir, '%02d.webp' % i)
        crop.save(path, quality=78, method=6)
        total += os.path.getsize(path)
        lines.append('%d %s %s %d %d %d %d' % (i, name, base, x0, y0, x1 - x0, y1 - y0))
        print(lines[-1], flush=True)
    open(os.path.join(outdir, 'index.txt'), 'w').write(chr(10).join(lines) + chr(10))
    print('bytes', total)


if __name__ == '__main__' and len(sys.argv) > 1 and sys.argv[1] == 'widget':
    build_widget(sys.argv[2])
