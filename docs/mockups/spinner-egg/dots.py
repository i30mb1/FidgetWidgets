"""Spinner easter egg, option 1: the spinner dissolves into matrix dots that wind into a tilted
galaxy (real perspective: far dots smaller and dimmer), collapse into a red core, burst in a ring
and spring back into the spinner. Renders an animated WebP preview."""
import math, random, sys
from PIL import Image, ImageDraw

OUT = sys.argv[1] if len(sys.argv) > 1 else 'dots.webp'
FPS, T = 30, 4.6
SIZE = 260.0          # design units of the card
PX = 400              # output pixels
SS = 3                # supersampling
K = PX * SS / SIZE
C = SIZE / 2
REACH, OUTER_R, RING_R, HOLE_R, ARM_HALF = 84, 31, 18.5, 9.5, 10.5
BG = (20, 20, 22)
random.seed(4)


def ease(x):
    x = min(1, max(0, x)); return x * x * (3 - 2 * x)


def back(x):
    x = min(1, max(0, x)) - 1; return 1 + x * x * (2.70158 * x + 1.70158)


def spin_angle(t):
    # Already spinning fast when it starts, a little faster during the egg.
    return t * 760 + 160 * ease(t / 2.4) * t


# Points sampled from the spinner's shape, in its own frame (centre 0,0; a weight up at -y).
pts = []
pitch = 3.9
for blade in range(3):
    a = blade * 2 * math.pi / 3
    for yy in [i * pitch for i in range(-int(OUTER_R / pitch) - 1, int(OUTER_R / pitch) + 2)]:
        for xx in [i * pitch for i in range(-int(OUTER_R / pitch) - 1, int(OUTER_R / pitch) + 2)]:
            r = math.hypot(xx, yy)
            if HOLE_R + 1 < r < OUTER_R:
                px, py = xx, yy - REACH
                pts.append((px * math.cos(a) - py * math.sin(a), px * math.sin(a) + py * math.cos(a)))
    for yy in [i * pitch for i in range(int(OUTER_R / pitch), int((REACH - OUTER_R) / pitch) + 2)]:
        for xx in (-ARM_HALF + 3, 0, ARM_HALF - 3):
            px, py = xx, -yy
            pts.append((px * math.cos(a) - py * math.sin(a), px * math.sin(a) + py * math.cos(a)))
for yy in [i * pitch for i in range(-6, 7)]:
    for xx in [i * pitch for i in range(-6, 7)]:
        if HOLE_R + 1 < math.hypot(xx, yy) < OUTER_R:
            pts.append((xx, yy))
N = len(pts)

# Each point's place in the galaxy: two log-spiral arms with scatter, denser near the middle.
gal = []
for i in range(N):
    if random.random() < 0.18:
        # The bulge: a dense, bright little crowd round the core.
        r = abs(random.gauss(0, 9)) + 3
        a = random.random() * 2 * math.pi
        gal.append((r, a, random.gauss(0, 4), 1.0 + random.random() * 1.2))
        continue
    u = random.random()
    r = 14 + 106 * (u ** 0.75)
    arm = random.randrange(2)
    a = arm * math.pi + math.log(r / 14) * 2.6 + random.gauss(0, 0.16 + 0.1 * (r / 120))
    gal.append((r * (1 + random.gauss(0, 0.04)), a, random.gauss(0, 2.5), 0.8 + random.random() * 1.6))
order = sorted(range(N), key=lambda i: random.random())


def project(x, y, z, tilt, yaw):
    # Turn the disc in its own plane (yaw), then tilt it back about the horizontal axis: the top
    # goes away from the viewer (z > 0 is further), the bottom comes closer. Then perspective.
    x, y = x * math.cos(yaw) - y * math.sin(yaw), x * math.sin(yaw) + y * math.cos(yaw)
    y, z = y * math.cos(tilt) + z * math.sin(tilt), -y * math.sin(tilt) + z * math.cos(tilt)
    d = 420.0
    s = d / (d + z)
    return C + x * s, C + 12 + y * s, s, z


def draw_spinner(dr, ang, glow=0.0):
    def rot(px, py, a):
        return C + px * math.cos(a) - py * math.sin(a), C + px * math.sin(a) + py * math.cos(a)

    def circle(cx, cy, r, col):
        dr.ellipse(((cx - r) * K, (cy - r) * K, (cx + r) * K, (cy + r) * K), fill=col)
    for b in range(3):
        a = math.radians(ang) + b * 2 * math.pi / 3
        poly = [rot(x, y, a) for x, y in ((-ARM_HALF, 0), (ARM_HALF, 0), (ARM_HALF, -REACH), (-ARM_HALF, -REACH))]
        dr.polygon([(x * K, y * K) for x, y in poly], fill=(62, 62, 69))
    for b in range(4):
        if b < 3:
            a = math.radians(ang) + b * 2 * math.pi / 3
            cx, cy = rot(0, -REACH, a)
        else:
            cx, cy = C, C
        circle(cx, cy, OUTER_R, (78, 78, 86) if b < 3 else (92, 92, 101))
        circle(cx, cy, RING_R, (104, 104, 113) if b < 3 else (118, 118, 128))
        circle(cx, cy, HOLE_R, (28, 28, 31))


frames = []
for f in range(int(T * FPS)):
    t = f / FPS
    img = Image.new('RGB', (PX * SS, PX * SS), BG)
    dr = ImageDraw.Draw(img)
    ang = spin_angle(t)
    dissolve = ease((t - 0.35) / 0.4)          # solid spinner -> dots
    form = ease((t - 0.45) / 1.0)              # dots travel to their galaxy places
    tilt = math.radians(66) * ease((t - 0.5) / 0.9) * (1 - ease((t - 3.35) / 0.6))
    yaw = math.radians(-25) * ease((t - 0.5) / 2.0)
    collapse = ease((t - 2.45) / 0.45)
    burst = min(1, max(0, (t - 2.9) / 0.5))
    home = back((t - 3.3) / 0.85)              # spring back into the spinner shape
    solid = ease((t - 4.05) / 0.35)
    if t < 0.75 or t > 4.05:
        draw_spinner(dr, ang)
    if 0.35 < t < 4.4:
        visible = dissolve * (1 - solid)
        items = []
        for i in range(N):
            sx, sy = pts[i]
            a0 = math.atan2(sy, sx) + math.radians(ang)
            r0 = math.hypot(sx, sy)
            gr, ga, gz, gsize = gal[i]
            # Galaxy: inner dots orbit faster than outer ones, and the arms wind up.
            orbit = ga + math.radians(ang) * 0.35 + (t - 0.45) * 3.2 / math.sqrt(gr / 16)
            r = r0 + (gr - r0) * form
            a = a0 + (orbit - a0) * form
            z = gz * form
            # Collapse into the core, spinning ever faster.
            r *= (1 - collapse) ** 1.6
            a += collapse * 5
            # Burst: flung out in a ring, coming at the viewer.
            if burst > 0:
                r = 6 + burst ** 0.6 * (150 + (i % 7) * 14)
                z = -220 * burst
            x, y = r * math.cos(a), r * math.sin(a)
            ring = (i * 2.399963) % (2 * math.pi)
            def ring_at(b):
                rr = 8 + b ** 0.55 * (150 + (i % 9) * 10)
                return C + rr * math.cos(ring), C + rr * 0.92 * math.sin(ring)
            fadeout = 1.0
            if burst > 0 and t < 3.3:
                # The burst: a light ring flying straight at the viewer, fading as it goes.
                X, Y = ring_at(burst)
                s, zz = 1 + burst * 0.6, -100
                fadeout = 1 - burst ** 2 * 0.85
            elif t >= 3.3:
                # Back home: from where the ring left each dot, into the spinner's own shape.
                delay = (order.index(i) / N) * 0.35
                h = back((t - 3.3 - delay) / 0.75)
                hx, hy = ring_at(1.0)
                tx, ty = C + r0 * math.cos(a0), C + r0 * math.sin(a0)
                X, Y = hx + (tx - hx) * h, hy + (ty - hy) * h
                s, zz = 1.0, 0.0
                fadeout = 0.15 + 0.85 * min(1, max(0, h))
            else:
                X, Y, s, zz = project(x, y, z, tilt, yaw)
            size = (1.25 + (gsize - 1.25) * form * (1 - min(1, max(0, (t - 3.3) / 0.6)))) * s
            if burst > 0 and t < 3.3:
                size = 1.1 * (1 + burst * 0.7)
            depth = max(0.25, min(1.0, 0.62 + (-zz) / 160)) * fadeout
            items.append((zz, X, Y, size, depth))
        items.sort(key=lambda v: -v[0])  # far first
        for zz, X, Y, size, depth in items:
            v = int(255 * depth * visible) if visible < 1 else int(255 * depth)
            v = max(0, min(255, v))
            col = (v, v, min(255, v + 4))
            if visible < 1:
                col = tuple(int(BG[k] + (col[k] - BG[k]) * visible) for k in range(3))
            dr.ellipse(((X - size) * K, (Y - size) * K, (X + size) * K, (Y + size) * K), fill=col)
        # The red core: a heartbeat in the galaxy, swelling as everything falls in.
        core = form * (1 - burst) * (1 - ease((t - 3.3) / 0.3))
        if core > 0.02:
            rr = (4.5 + 2.2 * math.sin(t * 9) * (1 - collapse) + 9 * collapse) * core
            dr.ellipse(((C - rr) * K, (C - rr) * K, (C + rr) * K, (C + rr) * K), fill=(255, 69, 51))
    frame = img.resize((PX, PX), Image.LANCZOS)
    mask = Image.new('L', (PX, PX), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, PX - 1, PX - 1), radius=int(PX * 0.17), fill=255)
    out = Image.new('RGB', (PX, PX), (12, 12, 13))
    out.paste(frame, (0, 0), mask)
    frames.append(out)

frames[0].save(OUT, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0, quality=82)
sheet = Image.new('RGB', (6 * 200, 2 * 200), (40, 40, 44))
for k in range(12):
    sheet.paste(frames[min(len(frames) - 1, k * len(frames) // 12)].resize((196, 196)), ((k % 6) * 200 + 2, (k // 6) * 200 + 2))
sheet.save(OUT.replace('.webp', '_sheet.png'))
print('frames', len(frames), 'points', N)
