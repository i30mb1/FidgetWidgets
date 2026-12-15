"""Sprites of the five toys of 15.12.2026 (plasma, domino, ferro, newton, jelly), ray-traced with numpy.
Each is one still piece (a chrome ball, a jelly cube, a spike); the widgets move them by formulas.
  python sprites.py            -> app/src/main/assets/<toy>/*.webp and _sheet.png here (not committed)
"""
import os, sys
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "../../../app/src/main/assets")
SS = 2          # supersampling
sheet = []

def norm(v): return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)
def dot(a, b): return (a * b).sum(-1, keepdims=True)
def sm(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def refl(d, n): return d - 2 * dot(d, n) * n
def tone(c): c = np.maximum(c, 0); c = c / (1 + c * .35); return np.clip(c, 0, 1) ** (1 / 2.2)
def rgb(h): return (np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)]) / 255.) ** 2.2
def grid(w, h): y, x = np.mgrid[0:h, 0:w]; return (x + .5), (y + .5)

def studio(d, violet=1.0):
    """The room the shiny things stand in: dark, a soft box above, an ultraviolet strip on the left, a warm pink one on the right."""
    x, y, z = d[..., 0:1], d[..., 1:2], d[..., 2:3]
    c = np.full(d.shape, .004) + np.array([.16, .15, .20]) * sm(.75, -.02, y) * (y > 0) + np.array([.11, .085, .15]) * np.exp(-np.maximum(-y, 0) * 5) * (y <= 0)
    c = c + np.array([.10, .05, .16]) * sm(-.55, -1, y)
    top = sm(.55, .62, y) * sm(.62, .50, np.abs(x + .08)) * sm(-.62, -.45, z)
    c = c + top * np.array([2.6, 2.6, 2.8])
    left = sm(-.66, -.84, x) * sm(.56, .10, np.abs(y - .04)) * sm(-.9, .1, z + .2)
    c = c + left * np.array([1.25, .32, 2.4]) * violet
    right = sm(.74, .88, x) * sm(.50, .10, np.abs(y + .03)) * sm(-.9, .1, z + .2)
    c = c + right * np.array([2.0, .42, .95]) * violet
    horizon = np.exp(-((y - .01) / .018) ** 2) * .22
    return c + horizon

def save(toy, name, rgba, q=88):
    """rgba: linear colour (not premultiplied) + alpha, supersampled."""
    h, w = rgba.shape[0] // SS, rgba.shape[1] // SS
    col = tone(rgba[..., :3]); a = np.clip(rgba[..., 3:4], 0, 1)
    pm = (col * a).reshape(h, SS, w, SS, 3).mean((1, 3)); al = a.reshape(h, SS, w, SS, 1).mean((1, 3))
    col = np.where(al > 1e-4, pm / np.maximum(al, 1e-4), 0)
    im = Image.fromarray((np.concatenate([col, al], -1) * 255 + .5).astype(np.uint8), "RGBA")
    os.makedirs(os.path.join(OUT, toy), exist_ok=True)
    p = os.path.join(OUT, toy, name + ".webp"); im.save(p, quality=q, method=6, alpha_quality=95)
    sheet.append((toy + "/" + name, im)); print(f"{toy}/{name} {w}x{h} {os.path.getsize(p)}")
    return im

def sphere(n, violet=1.0, tint=(1, 1, 1), rough=0.):
    """A mirror ball filling an n x n picture."""
    s = n * SS; x, y = grid(s, s); X = (x / s * 2 - 1) * 1.02; Y = -(y / s * 2 - 1) * 1.02
    r2 = X * X + Y * Y; Z = np.sqrt(np.maximum(1 - r2, 0)); N = np.stack([X, Y, Z], -1)
    V = np.zeros_like(N); V[..., 2] = -1
    R = refl(V, N)
    F = .62 + .38 * (1 - np.clip(N[..., 2:3], 0, 1)) ** 4
    col = studio(R, violet) * F * np.array(tint)
    col = col + np.array([.02, .02, .024])
    a = np.clip((1 - np.sqrt(r2)) * s * .5 + .5, 0, 1)[..., None]
    return np.concatenate([col, a], -1)

def soft(n, color, power=2.0, peak=1.0):
    """A round glow fading to nothing."""
    s = n * SS; x, y = grid(s, s); r = np.hypot(x / s * 2 - 1, y / s * 2 - 1)
    a = np.clip(1 - r, 0, 1) ** power * peak
    return np.concatenate([np.ones((s, s, 3)) * rgb(color) * 1.4, a[..., None]], -1)

# ------------------------------------------------------------------ the cradle
def newton():
    save("newton", "wall", soft(260, "9A7BD0", 1.5, .22)); save("newton", "ball", sphere(150)); save("newton", "big", sphere(420))

# ------------------------------------------------------------------ the plasma ball
def plasma():
    n = 660; s = n * SS; x, y = grid(s, s); X = x / s * 2 - 1; Y = -(y / s * 2 - 1); r = np.hypot(X, Y)
    edge = np.clip((1 - r) * s * .5, 0, 1)
    inner = rgb("3A1466") * np.exp(-(r / .42) ** 2)[..., None] * 1.5 + rgb("1A0A30") * (1 - r[..., None]) * .9 + rgb("08050F")
    inner = inner + rgb("5A2AA0") * (np.clip(r, 0, 1) ** 9)[..., None] * .55
    save("plasma", "back", np.concatenate([inner, edge[..., None]], -1), 80)
    # the glass in front: a rim light, the soft box as a curved window, its faint twin below
    Z = np.sqrt(np.maximum(1 - r * r, 0)); N = np.stack([X, Y, Z], -1); V = np.zeros_like(N); V[..., 2] = -1
    R = refl(V, N); F = .035 + .965 * (1 - Z) ** 4
    ref = studio(R)
    win = sm(.50, .56, Y + .10 * X) * sm(.90, .84, r) * sm(-.72, -.60, X) * sm(.18, .02, X)
    lum = (ref * F[..., None]).max(-1) * .8 + win * .30 * (.35 + .65 * sm(.50, .9, Y)) + sm(.955, .995, r) * .22
    low = sm(.80, .86, r) * sm(.95, .90, r) * sm(-.35, -.75, Y) * sm(.75, .2, np.abs(X - .25)) * .18
    a = np.clip(lum + low, 0, .85) * edge
    col = np.clip(ref * F[..., None] * .7 + .75, 0, 1.4) * np.array([.94, .88, 1.0])
    save("plasma", "glass", np.concatenate([col, a[..., None]], -1), 84)
    save("plasma", "core", sphere(110, 1.4, (.95, .85, 1.1)))
    save("plasma", "glow", soft(160, "C46BFF", 2.2, .95)); save("plasma", "hot", soft(120, "FFD9F4", 2.6, 1.0))

# ------------------------------------------------------------------ the magnetic liquid
def ferro():
    # a spike: a flared cone of black oil, seen a little from above; its foot spreads into the pool
    w, h = 132, 300; W, H = w * SS, h * SS; x, y = grid(W, H)
    foot = .02                                            # the share of the picture under the foot's middle line
    v = 1 - y / H; t = np.clip((v - foot) / (1 - foot), 0, 1)
    rad = (.74 * np.exp(-t * 5.2) + .25 * (1 - t) ** .95) * np.sqrt(np.clip((1 - t) * 40, 0, 1))
    X = x / W * 2 - 1
    below = np.clip((foot - v) / foot, 0, 1); rb = .99 * np.sqrt(np.clip(1 - below ** 2, 0, 1))
    half = np.where(v >= foot, rad, rb)
    u = np.clip(X / np.maximum(half, 1e-4), -1, 1)
    drdt = np.gradient(rad, axis=0) * -1                  # how fast it widens going down
    slope = np.clip(np.abs(drdt) * W * .5 / 1., 0, 6)
    nz = np.sqrt(np.clip(1 - u * u, 0, 1))
    N = norm(np.stack([u, np.where(v >= foot, .22 + slope * .9, 1.2 - below * 1.4), nz], -1))
    V = np.broadcast_to(norm(np.array([0., -.42, -1.])), N.shape)
    R = refl(V, N); F = .07 + .93 * (1 - np.clip(-dot(V, N), 0, 1)) ** 4
    col = studio(R, 1.6) * np.clip(F * 2.0 + .16, 0, 1.2) + np.array([.004, .003, .008])
    a = np.clip((half - np.abs(X)) * W * .5, 0, 1) * sm(.02, .20, t + .03 * np.cos(u * 1.5))
    save("ferro", "spike", np.concatenate([col, a[..., None]], -1))
    # the pool
    w, h = 660, 372; W, H = w * SS, h * SS; x, y = grid(W, H); X = x / W * 2 - 1; Y = (y / H * 2 - 1)
    ang = np.arctan2(Y, X); r = np.hypot(X, Y) / (.965 + .012 * np.sin(ang * 3 + 1) + .012 * np.sin(ang * 5 + 2.2))
    e = np.clip((1 - r) / .16, 0, 1); tilt = (1 - e) ** 1.6
    N = norm(np.stack([np.cos(ang) * tilt * 1.5, np.ones_like(X), np.sin(ang) * tilt * 1.5], -1))
    V = np.broadcast_to(norm(np.array([0., -.62, -1.])), N.shape)
    R = refl(V, N); F = .09 + .91 * (1 - np.clip(-dot(V, N), 0, 1)) ** 4
    col = studio(R, 1.4) * np.clip(F * 1.9, 0, 1.2) + np.array([.004, .003, .008])
    col = col + rgb("7A2BFF") * (.05 * np.exp(-((X + .35) / .3) ** 2 - ((Y - .35) / .25) ** 2))[..., None]
    a = np.clip((1 - r) * H * .5, 0, 1)
    save("ferro", "pool", np.concatenate([col, a[..., None]], -1), 84)
    b = sphere(300, 1.6, (.42, .40, .48)); save("ferro", "ball", b)

# ------------------------------------------------------------------ the jelly
def box(p, b, r): q = np.abs(p) - b + r; return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - r
JB = np.array([1.0, .80, 1.0]); JR = .30
def jsdf(p):
    k = 1 + .07 * np.clip(-p[..., 1:2], -1, 1)            # a little wider at the foot
    q = p / np.concatenate([k, np.ones_like(k), k], -1)
    return box(q, JB, JR) * .93
def jn(p):
    e = 1e-3; out = []
    for i in range(3): d = np.zeros(3); d[i] = e; out.append(jsdf(p + d) - jsdf(p - d))
    return norm(np.stack(out, -1))
JELLY = {"violet": ("9A2BFF", "E6A8FF"), "pink": ("FF2E7E", "FFB9D6"), "lime": ("59C414", "E4FF9C"), "orange": ("FF7A0A", "FFE08A")}
SLICES = 16; LAP = 3      # the body is cut into slices the widget leans one by one; each laps over the next by LAP px
def slices(name, img):
    """The body, cut bottom (0) to top; widget code: toys/Jelly.kt."""
    Y0, Y1 = 14, 350                                       # rows the body takes
    h, w = img.shape[0] // SS, img.shape[1] // SS
    step = (Y1 - Y0) // SLICES
    for i in range(SLICES):
        y1 = Y1 - i * step; y0 = y1 - step
        a = max(y0 - LAP, 0) if i < SLICES - 1 else y0 - LAP
        part = img[a * SS:y1 * SS, :]
        save("jelly", f"{name}_{i}", part, 92)

def sph(p, c, r): return np.linalg.norm(p - np.array(c), axis=-1) - r
def ell(p, c, r): q = (p - np.array(c)) / np.array(r); k0 = np.linalg.norm(q, axis=-1); return (k0 - 1) * min(r)
def cap(p, a, b, r):
    a = np.array(a, float); b = np.array(b, float); t = np.clip(((p - a) @ (b - a)) / ((b - a) @ (b - a)), 0, 1)
    return np.linalg.norm(p - a - t[..., None] * (b - a), axis=-1) - r
def torus(p, c, R_, r): q = p - np.array(c); return np.hypot(np.hypot(q[..., 0], q[..., 1]) - R_, q[..., 2]) - r
def star(p):
    an = np.arctan2(p[..., 0], p[..., 1]); rr = np.hypot(p[..., 0], p[..., 1]); s5 = 2 * np.pi / 5
    f = np.abs((an + s5 / 2) % s5 - s5 / 2)
    x, y = rr * np.sin(f), rr * np.cos(f)
    a = np.array([0, .86]); b = np.array([.40 * np.sin(s5 / 2), .40 * np.cos(s5 / 2)]); n = np.array([a[1] - b[1], b[0] - a[0]]); n = n / np.hypot(*n)
    d = (x - a[0]) * n[0] + (y - a[1]) * n[1]
    return np.maximum(d + np.abs(p[..., 2]) * .9, np.abs(p[..., 2]) - .4) * .7
ITEMS = {       # (distance, colour) parts; the colour of the jelly it sits in is baked over it
    "violet": [(lambda p: ell(p, (0, -.28, 0), (.72, .42, .5)), "FFC400"), (lambda p: sph(p, (.34, .34, 0), .36), "FFC400"), (lambda p: ell(p, (.74, .28, .05), (.22, .09, .16)), "FF6A00"), (lambda p: sph(p, (.48, .44, .29), .075), "120A14"), (lambda p: ell(p, (-.2, -.2, .42), (.34, .2, .14)), "FFA800")],
    "pink": [(star, "FFD21E")],
    "lime": [(lambda p: sph(p, (-.42, -.42, 0), .40), "E3122B"), (lambda p: sph(p, (.44, -.34, .1), .40), "E3122B"), (lambda p: cap(p, (-.40, -.05, 0), (.12, .78, 0), .05), "5A3512"), (lambda p: cap(p, (.42, .02, .1), (.12, .78, 0), .05), "5A3512"), (lambda p: ell(p, (.42, .72, 0), (.34, .13, .10)), "0F7A28")],
    "orange": [(lambda p: torus(p, (-.52, 0, 0), .28, .10), "C9D2E6"), (lambda p: cap(p, (-.24, 0, 0), (.82, 0, 0), .095), "C9D2E6"), (lambda p: cap(p, (.56, 0, 0), (.56, -.30, 0), .085), "C9D2E6"), (lambda p: cap(p, (.80, 0, 0), (.80, -.24, 0), .085), "C9D2E6")],
}
def items():
    n = 190; s = n * SS; x, y = grid(s, s); X = (x / s * 2 - 1) * 1.02; Y = -(y / s * 2 - 1) * 1.02
    for name, parts in ITEMS.items():
        o = np.stack([X, Y, np.full(X.shape, 2.)], -1); d = np.array([0, 0, -1.])
        f = lambda p: np.min([g(p) for g, _ in parts], 0)
        t = np.zeros(X.shape); m = np.full(X.shape, 9.)
        for _ in range(64): D = f(o + d * t[..., None]); m = np.minimum(m, D); t = np.minimum(t + D * .9, 4)
        p = o + d * t[..., None]; e = 1e-3
        N = norm(np.stack([f(p + e * np.eye(3)[i]) - f(p - e * np.eye(3)[i]) for i in range(3)], -1))
        which = np.argmin([g(p) for g, _ in parts], 0); base = np.array([rgb(c) for _, c in parts])[which]
        lit = np.clip(dot(N, norm(np.array([-.4, .9, .5]))), 0, 1) * .9 + .35 + np.clip(-N[..., 1:2], 0, 1) * .2
        col = base * lit + np.clip(dot(refl(np.broadcast_to(d, N.shape), N), norm(np.array([-.35, .75, .6]))), 0, 1) ** 40 * .8
        A, B = (rgb(c) for c in JELLY[name])
        col = col * (B * .75 + .25) * 1.9 + A * .06
        save("jelly", "item_" + name, np.concatenate([col, np.clip(1.5 - m / (2.04 / s), 0, 1)[..., None] * .94], -1), 90)
JW, JH = 420, 372                                          # 140 x 124 units at 3 px a unit
def jelly():
    W, H = JW * SS, JH * SS; x, y = grid(W, H); sc = 2.72 / W
    X = (x - W / 2) * sc; Y = -(y - H * .5) * sc
    el = np.radians(24.); yaw = np.radians(0.)
    f = np.array([0, -np.sin(el), -np.cos(el)]); up = np.array([0, np.cos(el), -np.sin(el)]); rt = np.array([1., 0, 0])
    o = X[..., None] * rt + Y[..., None] * up - f * 4; d = np.broadcast_to(f, o.shape)
    t = np.zeros(o.shape[:2]); mind = np.full(t.shape, 9.)
    for _ in range(70): D = jsdf(o + d * t[..., None]); mind = np.minimum(mind, D); t = np.minimum(t + D, 9)
    hit = mind < .004; cover = np.clip(1 - mind / (sc * 1.2), 0, 1)
    p = o + d * t[..., None]; N = jn(p)
    ior = 1 / 1.33; c1 = -dot(d, N); k2 = 1 - ior ** 2 * (1 - c1 ** 2); rd = norm(ior * d + (ior * c1 - np.sqrt(np.maximum(k2, 0))) * N)
    s = np.full(t.shape, .02)
    for _ in range(60): s = np.minimum(s + np.maximum(-jsdf(p + rd * s[..., None]), .002), 5)
    q = p + rd * s[..., None]; M = -jn(q)
    R = refl(d, N); F = .04 + .96 * (1 - np.clip(c1, 0, 1)) ** 4
    L = norm(np.array([-.45, 1.0, .25]))
    # light comes in from above and gathers at the far lower side; edges of the far walls show as bright lines
    gather = sm(.6, -1.0, q[..., 1]) * .55 + sm(-.2, 1.0, q[..., 0] + .5 * -q[..., 1] - .3) * .55
    wall = (1 - np.clip(np.abs(M).max(-1), 0, 1)) * 2.2
    env = studio(refl(rd, M), .4).mean(-1)
    for name, (deep, pale) in JELLY.items():
        A = rgb(deep); B = rgb(pale)
        trans = A ** (np.clip(s, 0, 3)[..., None] * .42 + .12)
        body = trans * (.34 + gather[..., None] * 1.0 + wall[..., None] * .35) + B * (wall * .16 + env * .25)[..., None] + A * .16
        rimlit = np.clip(1 - c1, 0, 1) ** 2.2 * .5
        col = body + B * rimlit + studio(R, .55) * F * 1.15 + np.clip(dot(R, L), 0, 1) ** 220 * 5
        # the soft box on the top face
        topf = sm(.80, .97, N[..., 1]) * sm(.62, .50, np.abs(p[..., 0] + .12)) * sm(.50, .38, np.abs(p[..., 2] + .18))
        col = col + topf[..., None] * (B * .35 + .28)
        a = np.where(hit, 1, cover)[..., None]
        # colour for the soft edge pixels: the nearest body colour
        col = np.where(hit[..., None], col, (A * .6 + B * .15))
        img = np.concatenate([col, a], -1)
        slices(name, img)
    items()
    # drops of it, one picture tinted by its colour each
    for name, (deep, pale) in JELLY.items():
        n = 120; s_ = n * SS; x, y = grid(s_, s_); X = (x / s_ * 2 - 1) * 1.02; Y = -(y / s_ * 2 - 1) * 1.02
        r2 = X * X + Y * Y; Z = np.sqrt(np.maximum(1 - r2, 0)); N = np.stack([X, Y, Z], -1); V = np.zeros_like(N); V[..., 2] = -1
        A = rgb(deep); B = rgb(pale); F = .04 + .96 * (1 - Z) ** 4
        low = sm(.2, -.9, Y + X * -.4)
        col = A ** (Z[..., None] * .7 + .25) * (.45 + low[..., None] * .9) + B * (low ** 2 * .35)[..., None] + studio(refl(V, N), .5) * F[..., None] * 1.3
        g = np.exp(-(((X + .36) / .20) ** 2 + ((Y - .46) / .13) ** 2) * 1.3); col = col + g[..., None] * 2.2
        a = np.clip((1 - np.sqrt(r2)) * s_ * .5 + .5, 0, 1)
        save("jelly", "drop_" + name, np.concatenate([col, a[..., None]], -1))

# ------------------------------------------------------------------ the dominoes
def domino():
    # the gloss over a lying tile: light from the upper left, a darker foot (white / black with alpha, stretched over the tile)
    w, h = 150, 90; W, H = w * SS, h * SS; x, y = grid(W, H); X = x / W; Y = y / H
    g = sm(.75, .15, X * .55 + Y * .75) * .34 + np.exp(-((X * .6 + Y - .42) / .05) ** 2) * .30
    dark = sm(.55, 1.2, X * .4 + Y * .8) * .42
    a = np.maximum(g, dark); col = np.where((g >= dark)[..., None], 1., 0.) * np.ones(3)
    save("domino", "gloss", np.concatenate([col, a[..., None]], -1), 90)
    # the giant that falls on the viewer: a real tile with sunken pips, five and five
    w, h = 900, 460; W, H = w * SS, h * SS; x, y = grid(W, H); sc = 4.2 / W
    X = (x - W / 2) * sc; Y = -(y - H / 2) * sc
    spots = [(sx * 1.0 + a, b) for sx in (-1, 1) for a, b in ((-.5, -.5), (.5, -.5), (0, 0), (-.5, .5), (.5, .5))]
    def f(p):
        q = p.copy(); body = box(q, np.array([2., .98, .30]), .17)
        groove = np.maximum(np.abs(p[..., 0]) - .022 - .0, np.abs(p[..., 1]) - .80); groove = np.maximum(groove, .25 - p[..., 2])
        pits = np.min([sph(p, (a, b, .49), .27) for a, b in spots], 0)
        return np.maximum(np.maximum(body, -groove), -pits), pits
    o = np.stack([X, Y, np.full(X.shape, 3.)], -1); d = norm(np.stack([np.zeros_like(X), np.full(X.shape, -.10), np.full(X.shape, -1.)], -1)); o = o - d * 0 + np.array([0, .27, 0])
    t = np.full(X.shape, 2.4); m = np.full(X.shape, 9.)
    for _ in range(60): D = f(o + d * t[..., None])[0]; m = np.minimum(m, D); t = np.minimum(t + D * .9, 5)
    p = o + d * t[..., None]; e = 2e-3
    N = norm(np.stack([f(p + e * np.eye(3)[i])[0] - f(p - e * np.eye(3)[i])[0] for i in range(3)], -1))
    pit = sm(.03, .0, f(p)[1])[..., None]
    L = norm(np.array([-.45, .75, .7])); lit = np.clip(dot(N, L), 0, 1)
    body = (rgb("7A2BFF") * (1 - (X * .5 + .5)[..., None] * .25) + rgb("FF3DBE") * np.clip(X * .25 + .25, 0, 1)[..., None] * .5) * (lit * 1.1 + .25)
    col = body * (1 - pit) + np.array([.92, .90, .98]) * (lit * .9 + .25) * pit
    R = refl(d, N); F = .05 + .95 * (1 - np.clip(-dot(d, N), 0, 1)) ** 4
    band = np.exp(-((Y + X * .42 - .35) / .17) ** 2) * .13 + np.exp(-((Y + X * .42 - .02) / .04) ** 2) * .08
    col = col + studio(R, .5) * F * 1.2 + (band * (N[..., 2] > .98) * (1 - pit[..., 0]))[..., None] + np.clip(dot(R, L), 0, 1) ** 90 * 1.2
    save("domino", "giant", np.concatenate([col, np.clip(1.6 - m / sc, 0, 1)[..., None]], -1), 88)

if __name__ == "__main__":
    todo = sys.argv[1:] or ["newton", "plasma", "ferro", "jelly", "domino"]
    for k in todo: globals()[k]()
    W = 1500; x = y = rowh = 0; o = Image.new("RGB", (W, 1500), (20, 20, 22))
    for name, im in sheet:
        if im.width > 420: im = im.resize((420, im.height * 420 // im.width))
        if x + im.width > W: x = 0; y += rowh + 6; rowh = 0
        o.paste(im, (x, y), im); x += im.width + 6; rowh = max(rowh, im.height)
    o.crop((0, 0, W, y + rowh)).save(os.path.join(HERE, "_sheet.png"))
