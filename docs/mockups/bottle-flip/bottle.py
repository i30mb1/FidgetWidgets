"""Bottle-flip easter egg: a real 3D scene, pre-rendered. A clear plastic bottle a third full of
water is flung high, does a slow-motion triple flip while the camera orbits it, glitter sparks
spiral round it, and it lands on its cap with a shock ring and a flash, then wobbles there.

Usage: python bottle.py OUT.webp [render_px] [out_px]   (preview loop)
       python bottle.py frames/ [render_px] [out_px]    (one WebP per frame for the widget)"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw

OUT = sys.argv[1] if len(sys.argv) > 1 else 'bottle.webp'
N = int(sys.argv[2]) if len(sys.argv) > 2 else 260
PX = int(sys.argv[3]) if len(sys.argv) > 3 else 400
FRAMES = OUT.endswith('/')
FPS = 20 if FRAMES else 30
T_END = 4.0
BG = np.array([20, 20, 22]) / 255.0
rng = np.random.default_rng(5)


def ease(x):
    x = min(1.0, max(0.0, x)); return x * x * (3 - 2 * x)


# ---------------------------------------------------------------- shapes (bottle frame: base at y=0, axis y)

def sd_round_cyl(px, py, pz, r, y0, y1, rr):
    d_r = np.sqrt(px * px + pz * pz) - r + rr
    d_y = np.abs(py - (y0 + y1) / 2) - (y1 - y0) / 2 + rr
    return np.minimum(np.maximum(d_r, d_y), 0) + np.sqrt(np.maximum(d_r, 0) ** 2 + np.maximum(d_y, 0) ** 2) - rr


def sd_cone(px, py, pz, y0, r0, y1, r1):
    """Capped cone between heights y0 (radius r0) and y1 (radius r1)."""
    q = np.sqrt(px * px + pz * pz)
    h = (y1 - y0) / 2
    y = py - (y0 + y1) / 2
    k1x, k1y = r1, h
    k2x, k2y = r1 - r0, 2 * h
    cax = q - np.minimum(q, np.where(y < 0, r0, r1))
    cay = np.abs(y) - h
    t = np.clip(((k1x - q) * k2x + (k1y - y) * k2y) / (k2x * k2x + k2y * k2y), 0, 1)
    cbx = q - k1x + k2x * t
    cby = y - k1y + k2y * t
    s = np.where((cbx < 0) & (cay < 0), -1.0, 1.0)
    return s * np.sqrt(np.minimum(cax * cax + cay * cay, cbx * cbx + cby * cby))


def sd_bottle(px, py, pz, shrink=0.0):
    body = sd_round_cyl(px, py, pz, 15 - shrink, 0 + shrink, 42, 5)
    shoulder = sd_cone(px, py, pz, 40, 15 - shrink, 52, 6 - shrink)
    neck = sd_round_cyl(px, py, pz, 6 - shrink, 50, 58 - shrink * 0.5, 0.8)
    return np.minimum(np.minimum(body, shoulder), neck)


def sd_cap(px, py, pz):
    return sd_round_cyl(px, py, pz, 7.4, 57.5, 65, 1.6)


# ---------------------------------------------------------------- the motion

def bottle_pose(t):
    """Returns position of the bottle's base centre (world), its rotation about z (deg), and the water tilt."""
    if t < 0.35:      # crouch and throw
        y, ang = 0.0, 0.0
    elif t < 2.35:    # slow-motion triple flip and a half, landing on the cap
        u = (t - 0.35) / 2.0
        y = 4 * 150 * u * (1 - u) + 66 * ease((u - 0.6) / 0.4)
        ang = 1260 * (u ** 0.9 * (1.3 - 0.3 * u))
    else:             # on its cap, wobbling
        v = t - 2.35
        y = 66.0
        ang = 1260 + 7 * math.exp(-v * 3.2) * math.sin(v * 16)
    return y, ang


def camera(t):
    """Orbit round the bottle: azimuth, height, distance."""
    az = -25 + 300 * ease((t - 0.2) / 3.6)
    el = 12 + 18 * math.sin(min(1.0, t / 3.0) * math.pi)
    dist = 235 - 30 * ease((t - 0.3) / 1.2) + 25 * ease((t - 2.2) / 1.0)
    return math.radians(az), math.radians(el), dist


# ---------------------------------------------------------------- rendering

ys, xs = np.mgrid[0:N, 0:N]
U = (xs + 0.5) / N * 2 - 1
V = (ys + 0.5) / N * 2 - 1
FOV = 0.42
LIGHT = np.array([-0.5, 0.8, -0.35]); LIGHT /= np.linalg.norm(LIGHT)


def render(t):
    az, el, dist = camera(t)
    by, ang = bottle_pose(t)
    # The camera follows the bottle up, so it never leaves the frame.
    target = np.array([0.0, 38.0 + 0.85 * by, 0.0])
    cam = target + dist * np.array([math.sin(az) * math.cos(el), math.sin(el), -math.cos(az) * math.cos(el)])
    fw = target - cam; fw /= np.linalg.norm(fw)
    rt = np.cross(np.array([0.0, 1.0, 0.0]), fw); rt /= np.linalg.norm(rt)
    up = np.cross(fw, rt)
    D = fw[None, None, :] + (U[..., None] * rt[None, None, :] - V[..., None] * up[None, None, :]) * FOV
    D /= np.linalg.norm(D, axis=-1, keepdims=True)
    # The bottle turns about a point a third of the way up (where the water sits).
    pivot = np.array([0.0, by + 22.0, 0.0])
    ca, sa = math.cos(math.radians(-ang)), math.sin(math.radians(-ang))

    def to_local(p):
        q = p - pivot
        x = q[..., 0] * ca - q[..., 1] * sa
        y = q[..., 0] * sa + q[..., 1] * ca
        return x, y + 22.0, q[..., 2]

    # Water: the inside of the bottle below a plane. In flight it is flung to the base end; on the
    # cap it has run down to the cap end (world down).
    def water_sd(lx, ly, lz):
        inner = sd_bottle(lx, ly, lz, 1.6)
        if t < 2.35:
            level = 17.0 - 3 * math.sin(t * 7)
            plane = ly - level
        else:
            # Upside down: water at the cap end, surface flat in the world.
            plane = (58 - 22) - ly + 2 * math.exp(-(t - 2.35) * 3) * math.sin((t - 2.35) * 14) * lx / 15
        return np.maximum(inner, plane)

    def scene(p):
        lx, ly, lz = to_local(p)
        shell = np.abs(sd_bottle(lx, ly, lz)) - 0.5
        cap = sd_cap(lx, ly, lz)
        water = water_sd(lx, ly, lz)
        floor = p[..., 1]
        return shell, cap, water, floor

    def march(kind):
        tt = np.full(U.shape, 1.0)
        hit = np.zeros(U.shape, bool)
        for _ in range(90):
            p = cam[None, None, :] + D * tt[..., None]
            shell, cap, water, floor = scene(p)
            if kind == 'opaque':
                d = np.minimum(np.minimum(cap, water), floor)
            else:
                d = shell
            hit |= d < 0.05
            tt = np.where(hit, tt, tt + np.maximum(d * 0.9, 0.05))
            if np.all(hit | (tt > 1200)):
                break
        return tt, hit

    def normal(p, which):
        e = 0.3
        n = np.zeros(p.shape)
        for k in ((1, -1, -1), (-1, -1, 1), (-1, 1, -1), (1, 1, 1)):
            off = np.array(k, float) * e
            parts = scene(p + off)
            d = {'shell': parts[0], 'cap': parts[1], 'water': parts[2], 'floor': parts[3]}[which]
            n += np.array(k, float)[None, None, :] * d[..., None]
        return n / (np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9)

    view = -D
    # ---- opaque layer: floor, water, cap
    to, ho = march('opaque')
    p = cam[None, None, :] + D * to[..., None]
    shell, cap, water, floor = scene(p)
    which = np.where(cap < np.minimum(water, floor) + 1e-3, 1, np.where(water < floor, 2, 3))
    col = np.zeros(U.shape + (3,))
    for idx, name in ((1, 'cap'), (2, 'water'), (3, 'floor')):
        m = (which == idx) & ho
        if not m.any():
            continue
        n = normal(p, name)
        dif = np.clip(np.sum(n * LIGHT, -1), 0, 1)
        h = LIGHT[None, None, :] + view; h /= np.linalg.norm(h, axis=-1, keepdims=True)
        spec = np.clip(np.sum(n * h, -1), 0, 1)
        fres = (1 - np.clip(np.sum(n * view, -1), 0, 1)) ** 3
        if name == 'cap':
            c = np.array([1.0, 0.27, 0.2])[None, None, :] * (0.25 + 0.8 * dif[..., None]) + (spec ** 40)[..., None] * 0.8
        elif name == 'water':
            c = np.array([0.18, 0.42, 0.62])[None, None, :] * (0.35 + 0.7 * dif[..., None]) + (spec ** 60)[..., None] * 1.2 + fres[..., None] * np.array([0.4, 0.6, 0.8])
        else:
            # The table: dark, a soft spot of light under the bottle, and the bottle's shadow.
            r = np.sqrt(p[..., 0] ** 2 + p[..., 2] ** 2)
            c = np.array([0.075, 0.075, 0.085])[None, None, :] * (1 + 0.9 * np.exp(-(r / 160) ** 2))[..., None]
            # Shadow: march from the floor point towards the light.
            st = np.full(U.shape, 2.0); sh = np.ones(U.shape)
            for _ in range(28):
                q = p + LIGHT[None, None, :] * st[..., None]
                s1, s2, s3, _f = scene(q)
                dd = np.minimum(np.minimum(s1 + 0.5, s2), s3)
                sh = np.minimum(sh, np.clip(8 * dd / st, 0, 1))
                st += np.clip(dd, 0.5, 20)
            c = c * (0.45 + 0.55 * sh[..., None])
            fade = np.clip(1 - (r - 260) / 200, 0, 1)
            c = c * fade[..., None] + BG[None, None, :] * (1 - fade[..., None])
        col = np.where(m[..., None], c, col)
    col = np.where(ho[..., None], col, BG[None, None, :] * (1 + 0.1 * (1 - V[..., None])))

    # ---- the clear plastic shell over it: rim light, highlights, a faint tint
    ts, hs = march('shell')
    front = hs & ((ts < to) | ~ho)
    ps = cam[None, None, :] + D * ts[..., None]
    ns = normal(ps, 'shell')
    fres = (1 - np.abs(np.sum(ns * view, -1))) ** 2.2
    h = LIGHT[None, None, :] + view; h /= np.linalg.norm(h, axis=-1, keepdims=True)
    spec = np.clip(np.abs(np.sum(ns * h, -1)), 0, 1) ** 70
    alpha = np.clip(0.1 + 0.75 * fres, 0, 0.9) * front
    shell_col = np.array([0.85, 0.92, 1.0])[None, None, :] * (0.3 + 0.7 * fres[..., None])
    col = col * (1 - alpha[..., None]) + shell_col * alpha[..., None] + (spec * front)[..., None] * 1.6
    emis = (spec * front)[..., None] * 1.2 * np.ones(3)
    return col, emis, (cam, fw, rt, up), pivot, ang


def project(pt, cam, fw, rt, up):
    q = pt - cam
    z = q @ fw
    if z <= 1:
        return None
    x = (q @ rt) / z / FOV
    y = -(q @ up) / z / FOV
    return (x * 0.5 + 0.5) * N, (y * 0.5 + 0.5) * N, z


def blur(img, r):
    out = img
    for _ in range(3):
        for axis in (0, 1):
            c = np.cumsum(np.pad(out, [(r + 1, r) if a == axis else (0, 0) for a in range(2)] + [(0, 0)], mode='edge'), axis=axis)
            out = (c[2 * r + 1:] - c[:-2 * r - 1]) / (2 * r + 1) if axis == 0 else (c[:, 2 * r + 1:] - c[:, :-2 * r - 1]) / (2 * r + 1)
    return out


GLITTER = 90
g_phase = rng.uniform(0, 2 * np.pi, GLITTER)
g_rad = rng.uniform(26, 70, GLITTER)
g_h = rng.uniform(-30, 30, GLITTER)
g_speed = rng.uniform(1.5, 3.2, GLITTER)

frames = []
count = int(T_END * FPS)
for f in range(count):
    t = f / FPS
    col, emis, camf, pivot, ang = render(t)
    light = Image.new('RGB', (N, N), (0, 0, 0))
    dl = ImageDraw.Draw(light)
    # Glitter spiralling round the bottle while it flips.
    if 0.45 < t < 2.6:
        k = min(1.0, (t - 0.45) / 0.3) * min(1.0, (2.6 - t) / 0.3)
        for i in range(GLITTER):
            a = g_phase[i] + t * g_speed[i] * 2
            pt = pivot + np.array([math.cos(a) * g_rad[i], g_h[i] + math.sin(t * 3 + i) * 6, math.sin(a) * g_rad[i]])
            pr = project(pt, *camf)
            if pr is None:
                continue
            X, Y, z = pr
            r = max(0.5, 1.6 * 330 / z * N / 260)
            tw = 0.5 + 0.5 * math.sin(t * 25 + i * 1.7)
            v = int(255 * k * tw)
            dl.ellipse((X - r, Y - r, X + r, Y + r), fill=(v, int(v * 0.9), int(v * 0.7)) if i % 3 else (int(v * 0.6), int(v * 0.85), v))
    # Landing on the cap: a shock ring along the table and a flash.
    if t >= 2.35:
        u = (t - 2.35) / 0.7
        if u < 1:
            pts = []
            for s in range(48):
                a = s * 2 * math.pi / 48
                pr = project(np.array([math.cos(a) * (12 + 170 * u ** 0.6), 0.5, math.sin(a) * (12 + 170 * u ** 0.6)]), *camf)
                if pr:
                    pts.append(pr[:2])
            v = int(255 * (1 - u) ** 1.5)
            if len(pts) > 2:
                dl.line(pts + [pts[0]], fill=(v, v, v), width=max(1, int(3 * (1 - u) * N / 260) + 1))
        fl = (t - 2.35) / 0.25
        if fl < 1:
            pr = project(np.array([0.0, 2.0, 0.0]), *camf)
            if pr:
                X, Y, z = pr
                r = (10 + 40 * fl) * N / 260
                v = int(255 * (1 - fl))
                dl.ellipse((X - r, Y - r * 0.5, X + r, Y + r * 0.5), fill=(v, v, v))
    lit = np.asarray(light, dtype=np.float64) / 255.0
    acc = col + lit
    em = emis + lit
    acc = acc + blur(em, max(1, N // 70)) * 0.7 + blur(em, max(2, N // 24)) * 0.4

    def tone(x):
        return np.clip(x / (1 + x * 0.3), 0, 1) ** (1 / 1.1)
    acc = np.clip(tone(acc) + (BG - tone(BG)), 0, 1)
    frame = Image.fromarray((acc * 255 + 0.5).astype(np.uint8)).resize((PX, PX), Image.LANCZOS)
    if FRAMES:
        os.makedirs(OUT, exist_ok=True)
        frame.save(os.path.join(OUT, 'f%02d.webp' % f), quality=72, method=6)
        frames.append(frame)
    else:
        mask = Image.new('L', (PX, PX), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, PX - 1, PX - 1), radius=int(PX * 0.17), fill=255)
        out = Image.new('RGB', (PX, PX), (12, 12, 13))
        out.paste(frame, (0, 0), mask)
        frames.append(out)
    if f % 10 == 0:
        print('frame', f, flush=True)

if FRAMES:
    total = sum(os.path.getsize(os.path.join(OUT, n)) for n in os.listdir(OUT))
    print('frames', len(frames), 'bytes', total)
else:
    frames[0].save(OUT, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0, quality=82)
sheet = Image.new('RGB', (8 * 150, 2 * 150), (40, 40, 44))
for k in range(16):
    sheet.paste(frames[min(len(frames) - 1, k * len(frames) // 16)].resize((146, 146)), ((k % 8) * 150 + 2, (k // 8) * 150 + 2))
sheet.save((OUT.rstrip('/') if FRAMES else OUT.replace('.webp', '')) + '_sheet.png')
print('done')
