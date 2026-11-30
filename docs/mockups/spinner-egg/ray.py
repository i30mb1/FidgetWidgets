"""Spinner easter egg, option 2: real 3D. A small ray-marcher renders a metal spinner with key light,
specular, fresnel rim and a fake environment, motion blur from sub-frames, weights glowing from
the inside (black-body colours), bloom, 3D sparks, a hyperjump into the distance with warp streaks
and a flash, and a drop back in. Output: an animated WebP preview (frames would be pre-rendered
the same way for the widget)."""
import math, sys
import numpy as np
from PIL import Image, ImageDraw

OUT = sys.argv[1] if len(sys.argv) > 1 else 'ray.webp'
# frames mode: OUT is a folder; one WebP per frame, at FRAME_FPS, up to FRAME_END seconds, square PX, no rounded mask
FRAMES = OUT.endswith('/')
FRAME_FPS, FRAME_END = 20, 3.85
FPS, T = 30, 4.6
N = int(sys.argv[2]) if len(sys.argv) > 2 else 300     # render pixels
PX = int(sys.argv[3]) if len(sys.argv) > 3 else 400        # output pixels
REACH, OUTER_R, RING_R, HOLE_R, ARM_HALF = 84.0, 31.0, 18.5, 9.5, 10.5
CAM_Z, HALF = -480.0, 140.0
rng = np.random.default_rng(3)


def ease(x):
    x = min(1.0, max(0.0, x)); return x * x * (3 - 2 * x)


def back(x):
    x = min(1.0, max(0.0, x)) - 1; return 1 + x * x * (2.70158 * x + 1.70158)


# ---------------------------------------------------------------- the spinner as a distance field

def sd_disc(qx, qy, qz, r, h, rr):
    """Rounded cylinder along z."""
    dx = np.sqrt(qx * qx + qy * qy) - r + rr
    dz = np.abs(qz) - h + rr
    return np.minimum(np.maximum(dx, dz), 0) + np.sqrt(np.maximum(dx, 0) ** 2 + np.maximum(dz, 0) ** 2) - rr


def sd_bearing(qx, qy, qz, thick):
    body = sd_disc(qx, qy, qz, OUTER_R, thick, 3.0)
    ring = np.maximum(sd_disc(qx, qy, qz, RING_R, thick + 1.6, 1.2), -sd_disc(qx, qy, qz, RING_R - 5.5, thick + 3, 0.5))
    hole = sd_disc(qx, qy, qz, HOLE_R, thick + 6, 0.5)
    d = np.minimum(body, ring)
    mat = np.where(ring < body, 2, 1)
    return np.maximum(d, -hole), mat


def scene(px, py, pz):
    """Local frame: spinner in the XY plane, a weight straight up (+y). Returns distance, material, disc-centre distance."""
    hub, hmat = sd_bearing(px, py, pz, 7.5)
    # Fold into one 120-degree sector around +y: one weight and one arm stand for all three.
    a = np.arctan2(px, py)
    sector = 2 * np.pi / 3
    af = np.mod(a + sector / 2, sector) - sector / 2
    r = np.sqrt(px * px + py * py)
    fx, fy = r * np.sin(af), r * np.cos(af)
    wt, wmat = sd_bearing(fx, fy - REACH, pz, 8.0)
    ax, ay = np.abs(fx) - ARM_HALF + 2.5, np.abs(fy - REACH / 2) - REACH / 2 + 2.5
    az = np.abs(pz) - 5.5 + 2.5
    arm = np.sqrt(np.maximum(ax, 0) ** 2 + np.maximum(ay, 0) ** 2 + np.maximum(az, 0) ** 2) + np.minimum(np.maximum(ax, np.maximum(ay, az)), 0) - 2.5
    d = np.minimum(np.minimum(hub, wt), arm)
    mat = np.where(d == hub, hmat, np.where(d == wt, wmat, 3))
    # How far from the centre of its own disc (for the glow): hub or nearest weight.
    centre = np.where(d == hub, r, np.sqrt(fx * fx + (fy - REACH) ** 2))
    centre = np.where(mat == 3, 99.0, centre)
    return d, mat, centre


def rot_x(x, y, z, a):
    c, s = math.cos(a), math.sin(a)
    return x, y * c - z * s, y * s + z * c


def rot_z(x, y, z, a):
    c, s = math.cos(a), math.sin(a)
    return x * c - y * s, x * s + y * c, z


# ---------------------------------------------------------------- one sub-frame

ys, xs = np.mgrid[0:N, 0:N]
U = (xs + 0.5) / N * 2 - 1
V = (ys + 0.5) / N * 2 - 1
DX, DY, DZ = U * HALF / -CAM_Z, -V * HALF / -CAM_Z, np.ones_like(U)
L = np.sqrt(DX * DX + DY * DY + DZ * DZ)
DX, DY, DZ = DX / L, DY / L, DZ / L
KEY = np.array([-0.45, 0.7, -0.55]); KEY /= np.linalg.norm(KEY)
FILL = np.array([0.7, -0.2, -0.6]); FILL /= np.linalg.norm(FILL)


def blackbody(h):
    """0..1 heat to a glow colour: dark red, orange, yellow, white."""
    stops = np.array([[0.35, 0.03, 0.01], [1.0, 0.25, 0.04], [1.0, 0.62, 0.18], [1.0, 0.93, 0.78]])
    x = np.clip(h, 0, 1) * 3
    i = np.minimum(x.astype(int), 2)
    f = (x - i)[..., None]
    return stops[i] * (1 - f) + stops[i + 1] * f


def render(spin, tilt, pos, scale, heat):
    """Returns linear RGB (N, N, 3) and an emission buffer for bloom."""
    def local(px, py, pz):
        x, y, z = (px - pos[0]) / scale, (py - pos[1]) / scale, (pz - pos[2]) / scale
        x, y, z = rot_x(x, y, z, -tilt)
        x, y, z = rot_z(x, y, z, -spin)
        return x, y, z

    t = np.full(U.shape, 300.0)
    hit = np.zeros(U.shape, bool)
    for _ in range(56):
        px, py, pz = DX * t, DY * t + 0, CAM_Z + DZ * t
        d, _, _ = scene(*local(px, py, pz))
        d = d * scale
        hit |= d < 0.08
        t = np.where(hit, t, t + d * 0.92)
        if np.all(hit | (t > 900)):
            break
    px, py, pz = DX * t, DY * t, CAM_Z + DZ * t
    lx, ly, lz = local(px, py, pz)
    _, mat, centre = scene(lx, ly, lz)
    # Normal by the tetrahedron trick, in world space.
    e = 0.35
    n = np.zeros(U.shape + (3,))
    for k in ((1, -1, -1), (-1, -1, 1), (-1, 1, -1), (1, 1, 1)):
        dd, _, _ = scene(*local(px + k[0] * e, py + k[1] * e, pz + k[2] * e))
        n += np.stack([np.full(U.shape, k[0]), np.full(U.shape, k[1]), np.full(U.shape, k[2])], -1) * dd[..., None]
    n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
    view = -np.stack([DX, DY, DZ], -1)
    base = np.where(mat[..., None] == 2, np.array([0.46, 0.46, 0.5]), np.where(mat[..., None] == 3, np.array([0.17, 0.17, 0.19]), np.array([0.24, 0.24, 0.27])))
    diff = np.clip(n @ KEY, 0, 1)[..., None] * 0.9 + np.clip(n @ FILL, 0, 1)[..., None] * 0.25 + 0.12
    half = KEY + view; half /= np.linalg.norm(half, axis=-1, keepdims=True)
    spec = np.clip(np.sum(n * half, -1), 0, 1) ** np.where(mat == 2, 90, 38)
    fres = (1 - np.clip(np.sum(n * view, -1), 0, 1)) ** 3
    refl_y = (2 * np.sum(n * view, -1) * n[..., 1] - view[..., 1])
    env = 0.08 + 0.22 * np.clip(refl_y * 0.5 + 0.5, 0, 1) ** 2
    col = base * diff + (spec * np.where(mat == 2, 1.4, 0.8))[..., None] + (fres * 0.35 + env * 0.6)[..., None] * np.array([0.8, 0.85, 1.0])
    # The glow: each bearing heats from its middle outwards.
    # Hottest in the middle, the metal still showing at the rim.
    glow_amount = heat * np.clip(1 - (centre / (OUTER_R * 0.92)) ** 2, 0, 1) ** 1.8 * np.where(mat == 3, 0.0, 1.0)
    emit = blackbody(heat * np.clip(1.15 - centre / OUTER_R * 0.95, 0, 1)) * (glow_amount * 1.45)[..., None]
    col = col * (1 - np.clip(glow_amount, 0, 0.85))[..., None] + emit
    bg = np.array([0.078, 0.078, 0.086])
    out = np.where(hit[..., None], col, bg)
    emis = np.where(hit[..., None], emit, 0)
    return out, emis


def blur(img, r):
    """Three box blurs: close to a gaussian. img (H, W, 3)."""
    out = img
    for _ in range(3):
        for axis in (0, 1):
            c = np.cumsum(np.pad(out, [(r + 1, r) if a == axis else (0, 0) for a in range(2)] + [(0, 0)], mode='edge'), axis=axis)
            if axis == 0:
                out = (c[2 * r + 1:] - c[:-2 * r - 1]) / (2 * r + 1)
            else:
                out = (c[:, 2 * r + 1:] - c[:, :-2 * r - 1]) / (2 * r + 1)
    return out


def to_screen(x, y, z):
    s = -CAM_Z / (z - CAM_Z)
    return (x * s / HALF * 0.5 + 0.5) * N, (-y * s / HALF * 0.5 + 0.5) * N, s


# Sparks: born at the weights' rims, thrown out tangentially and towards the viewer.
SP = 70
sp_born = rng.uniform(0.9, 2.8, SP)
sp_blade = rng.integers(0, 3, SP)
sp_speed = rng.uniform(120, 260, SP)
sp_toward = rng.uniform(-260, -120, SP)

frames = []
count = int(FRAME_END * FRAME_FPS) if FRAMES else int(T * FPS)
rate = FRAME_FPS if FRAMES else FPS
for f in range(count):
    t = f / rate
    jump = min(1.0, max(0.0, (t - 2.9) / 0.25))
    after = 1.0 if t >= 3.25 else 0.0
    speed = math.radians(700 + 1100 * ease(t / 1.6))
    spin_at = lambda tt: math.radians(700) * tt + math.radians(1100) * (tt - 0.8) * ease(tt / 1.6)
    tilt = math.radians(62) * ease(t / 0.9) * (1 - ease((t - 3.3) / 0.6))
    heat = ease(t / 1.6) * (1 - after) + after * max(0.0, 1 - (t - 3.25) / 0.9) * 0.6
    grow = 1 + (0.2 * ease((t - 0.8) / 1.6) - 0.12 * ease((t - 2.5) / 0.4)) * (1 - after)
    z = 0.0
    y = 0.0
    if 2.9 <= t < 3.25:
        z = 2600 * jump ** 2          # off into the distance
    if t >= 3.25:
        y = 280 * (1 - back((t - 3.25) / 0.8))   # dropping back in from above
    shutter = 16 if t < 3.3 else 10
    acc = np.zeros((N, N, 3)); em = np.zeros((N, N, 3))
    for k in range(shutter):
        tt = t + (k / shutter - 0.5) / FPS * 0.5
        img, e = render(spin_at(tt), tilt, (0.0, y, z), grow, heat)
        acc += img; em += e
    acc /= shutter; em /= shutter

    # Sparks and warp streaks are drawn as light into the emission buffer (they bloom).
    light = Image.new('RGB', (N, N), (0, 0, 0))
    dl = ImageDraw.Draw(light)
    for i in range(SP):
        age = t - sp_born[i]
        if age < 0 or age > 0.9 or t > 2.95:
            continue
        a0 = spin_at(sp_born[i]) + sp_blade[i] * 2 * math.pi / 3
        bx, by = -REACH * math.sin(a0) * grow, REACH * math.cos(a0) * grow
        bx, by, bz = rot_x(bx, by, 0.0, tilt)
        tx, ty = math.cos(a0), math.sin(a0)
        sx, sy, sz = bx + tx * sp_speed[i] * age, by + ty * sp_speed[i] * age - 140 * age * age, bz + sp_toward[i] * age
        X, Y, s = to_screen(sx, sy, sz)
        rr = max(0.6, 1.6 * s * (1 - age / 0.9) * N / 300)
        v = int(255 * (1 - age / 0.9))
        dl.ellipse((X - rr, Y - rr, X + rr, Y + rr), fill=(v, int(v * 0.75), int(v * 0.35)))
    warp = (t - 2.88) / 0.6
    if 0 < warp < 1:
        for i in range(48):
            ang = i * 2 * math.pi / 48 + (i % 3) * 0.05
            r1 = (14 + 230 * warp ** 1.6 + (i % 5) * 5) * N / 260
            r2 = r1 + (20 + 210 * warp + (i % 4) * 30) * N / 260
            v = int(255 * (1 - warp) ** 0.5)
            dl.line((N / 2 + r1 * math.cos(ang), N / 2 + r1 * math.sin(ang), N / 2 + r2 * math.cos(ang), N / 2 + r2 * math.sin(ang)), fill=(int(v * 0.85), int(v * 0.92), v), width=max(1, N // 220))
    fl = (t - 2.98) / 0.35
    if 0 < fl < 1:
        rr = (6 + 260 * fl) * N / 260
        v = int(255 * (1 - fl))
        dl.ellipse((N / 2 - rr, N / 2 - rr, N / 2 + rr, N / 2 + rr), outline=(v, v, v), width=max(1, int(3 * (1 - fl) * N / 260) + 1))
        core = (1 - fl) * 26 * N / 260
        dl.ellipse((N / 2 - core, N / 2 - core, N / 2 + core, N / 2 + core), fill=(255, 250, 240))
    lit = np.asarray(light, dtype=np.float64) / 255.0
    em = em + lit
    acc = acc + lit
    # Bloom: the bright parts spill light around them, near and far.
    acc = acc + blur(em, max(1, N // 60)) * 0.6 + blur(em, max(2, N // 22)) * 0.35
    # Filmic-ish tone curve, then sRGB-ish.
    def tone(x):
        return np.clip(x / (1 + x * 0.35), 0, 1) ** (1 / 1.15)
    # The empty background must come out exactly the widget's colour (20, 20, 22).
    acc = tone(acc) + (np.array([20, 20, 22]) / 255.0 - tone(np.array([0.078, 0.078, 0.086])))
    acc = np.clip(acc, 0, 1)
    frame = Image.fromarray((acc * 255 + 0.5).astype(np.uint8)).resize((PX, PX), Image.LANCZOS)
    if FRAMES:
        import os
        os.makedirs(OUT, exist_ok=True)
        frame.save(os.path.join(OUT, 'f%02d.webp' % f), quality=72, method=6)
        frames.append(frame)
        continue
    mask = Image.new('L', (PX, PX), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, PX - 1, PX - 1), radius=int(PX * 0.17), fill=255)
    out = Image.new('RGB', (PX, PX), (12, 12, 13))
    out.paste(frame, (0, 0), mask)
    frames.append(out)
    if f % 20 == 0:
        print('frame', f, flush=True)

if FRAMES:
    import os
    total = sum(os.path.getsize(os.path.join(OUT, n)) for n in os.listdir(OUT))
    print('frames', len(frames), 'bytes', total)
    sys.exit(0)
frames[0].save(OUT, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0, quality=82)
sheet = Image.new('RGB', (6 * 200, 2 * 200), (40, 40, 44))
for k in range(12):
    sheet.paste(frames[min(len(frames) - 1, k * len(frames) // 12)].resize((196, 196)), ((k % 6) * 200 + 2, (k // 6) * 200 + 2))
sheet.save(OUT.replace('.webp', '_sheet.png'))
print('done', len(frames))
