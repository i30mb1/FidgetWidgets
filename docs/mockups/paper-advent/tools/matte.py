"""Turn the raw export renders (raw/, written by ?job=export) into the widget contract (export/, shots/).

  python tools/matte.py [--ss N]      N = the supersampling of the raw renders (they are N times 1560x780)

Per piece k (ids in day order):
  A_k  alpha, from the piece alone over a flat black and a flat white backdrop, both through the same lens and grade:
       A = 1 - (W_k - B_k) / (W_0 - B_0), per pixel (W_0 / B_0: the empty backdrops, so haze, vignette and falloff cancel)
  S_k  the ground with the shadows of pieces 1..k and no piece drawn; C_k the same with piece k drawn (so it carries
       the shadows of the pieces of earlier days, and its own contact shade on the ground)
  D_k  the contact shade piece k adds to the ground next to its foot: C_k / S_k where A_k = 0
  E_k  the ground as the phone will have it after shadows 1..k:  E_k = S_k * D_1 * ... * D_k
  s_k  the shadow sprite: the change E_{k-1} -> E_k as a straight-alpha image, E_k = E_{k-1} (1 - a) + c a
  p_k  the piece sprite: premultiplied F = C_k - (1 - A_k) E_k, so that F + (1 - A_k) E_k reproduces C_k exactly
Painting ground.png, then s_NN in id order, then p_NN in `depth` order gives the frame of any day.
"""
import json, os, sys
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT, SHOTS = (os.path.join(ROOT, d) for d in ('raw', 'export', 'shots'))
SS = int(sys.argv[sys.argv.index('--ss') + 1]) if '--ss' in sys.argv else 1
os.makedirs(OUT, exist_ok=True); os.makedirs(SHOTS, exist_ok=True)


def load(name):
    """A raw render as float RGB 0..1 at the output size (box-filtered down when supersampled)."""
    im = Image.open(os.path.join(RAW, name)).convert('RGB')
    a = np.asarray(im, dtype=np.float32) / 255.0
    if SS > 1:
        h, w, _ = a.shape
        a = a.reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    return a


def save_rgb(a, path):
    Image.fromarray(np.clip(np.rint(a * 255), 0, 255).astype(np.uint8), 'RGB').save(path, optimize=True)


def save_rgba(rgb, alpha, path):
    px = np.dstack([np.clip(np.rint(rgb * 255), 0, 255), np.clip(np.rint(alpha * 255), 0, 255)]).astype(np.uint8)
    Image.fromarray(px, 'RGBA').save(path, optimize=True)


def bbox(mask, pad=1):
    ys, xs = np.where(mask)
    if len(xs) == 0:
        return None
    h, w = mask.shape
    return max(0, xs.min() - pad), max(0, ys.min() - pad), min(w, xs.max() + 1 + pad), min(h, ys.max() + 1 + pad)


def luma(a):
    return a @ np.array([0.299, 0.587, 0.114], dtype=np.float32)


def dilate(m, n=1):
    for _ in range(n):
        p = np.pad(m, 1)
        m = p[1:-1, 1:-1] | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    return m


meta = json.load(open(os.path.join(RAW, 'meta.json')))
W, H = meta['w'] // 1, meta['h'] // 1
G0, B0, W0 = load('G0.png'), load('B0.png'), load('W0.png')
H, W = G0.shape[:2]
span = np.maximum(W0 - B0, 0.05)
save_rgb(G0, os.path.join(OUT, 'ground.png'))

EPS = 0.03                 # keeps ratios sane where a channel of the print is near zero (a saturated starfish)
E_exact = G0.copy()        # the ground after shadows 1..k-1, exact
E_comp = G0.copy()         # the same as the phone composites it from the 8-bit sprites
Dprod = np.ones_like(G0)
pieces = []
for m in meta['pieces']:
    k = m['id']
    Bk, Wk, Sk, Ck = load(f'B_{k}.png'), load(f'W_{k}.png'), load(f'S_{k}.png'), load(f'C_{k}.png')
    A = np.clip(1.0 - ((Wk - Bk) / span).mean(axis=2), 0.0, 1.0)
    A[A < 0.012] = 0.0
    A[A > 0.988] = 1.0
    solid = dilate(A > 0, 2)                                   # the piece and a 2 px guard ring
    # contact shade on the ground beside the piece (never under its own pixels)
    D = np.where(solid[..., None], 1.0, np.clip((Ck + EPS) / (Sk + EPS), 0.0, 1.0))
    D[(Sk - Ck).max(axis=2) < 1.5 / 255] = 1.0
    Dprod = Dprod * D
    E = Sk * Dprod
    # ---- shadow sprite: E_exact -> E as straight alpha; the colour is the shaded ground there, taken a little deeper
    # than needed so low alphas keep a stable colour (alpha = 1.6 x the strongest channel drop)
    changed = (E_exact - E).max(axis=2) >= 1.5 / 255
    drop = np.clip((E_exact - E) / (E_exact + EPS), 0.0, 1.0).max(axis=2)
    sa = np.where(changed, np.clip(drop * 1.6, 0.0, 1.0), 0.0)
    sc = np.where(sa[..., None] > 0, (E - E_exact * (1.0 - sa[..., None])) / np.maximum(sa[..., None], 1e-4), 0.0)
    sc = np.clip(sc, 0.0, 1.0)
    E_exact = E
    sb = bbox(sa > 0)
    rec = dict(id=k, name=m['name'], kind=m['kind'], sway=m['sway'], hx=round(m['hx'], 1), hy=round(m['hy'], 1))
    if sb:
        x0, y0, x1, y1 = sb
        save_rgba(sc[y0:y1, x0:x1], sa[y0:y1, x0:x1], os.path.join(OUT, f's_{k}.png'))
        rec.update(sx=int(x0), sy=int(y0), sw=int(x1 - x0), sh=int(y1 - y0))
        q = np.asarray(Image.open(os.path.join(OUT, f's_{k}.png')), dtype=np.float32) / 255.0      # as the phone reads it
        E_comp[y0:y1, x0:x1] = E_comp[y0:y1, x0:x1] * (1 - q[..., 3:4]) + q[..., :3] * q[..., 3:4]
    else:
        save_rgba(np.zeros((1, 1, 3), np.float32), np.zeros((1, 1), np.float32), os.path.join(OUT, f's_{k}.png'))
        rec.update(sx=0, sy=0, sw=1, sh=1)
    E_prev = E_comp
    # ---- piece sprite: premultiplied over the ground it will be painted on
    F = Ck - (1.0 - A[..., None]) * E_prev
    F = np.where(A[..., None] > 0, F, 0.0)
    rgb = np.clip(F / np.maximum(A[..., None], 1e-4), 0.0, 1.0)
    pb = bbox(A > 0)
    x0, y0, x1, y1 = pb
    save_rgba(rgb[y0:y1, x0:x1], A[y0:y1, x0:x1], os.path.join(OUT, f'p_{k}.png'))
    rec.update(x=int(x0), y=int(y0), w=int(x1 - x0), h=int(y1 - y0), dist=m['dist'])
    pieces.append(rec)

# depth: 0 = the farthest piece (paint first)
for rank, rec in enumerate(sorted(pieces, key=lambda r: -r['dist'])):
    rec['depth'] = rank
for rec in pieces:
    del rec['dist']
order = ['id', 'name', 'kind', 'sway', 'depth', 'x', 'y', 'w', 'h', 'sx', 'sy', 'sw', 'sh', 'hx', 'hy']
doc = dict(frame=dict(w=W, h=H), ground='ground.png',
           paint='ground.png, then every s_NN in id order, then every p_NN in depth order (0 first); right after the board: the digit sprites in their slots; right after the house: door_shut or door_open, the door number, gift_shadow, the gift (see meta.json)',
           pieces=[{k: r[k] for k in order} for r in pieces])
with open(os.path.join(OUT, 'pieces.json'), 'w', encoding='utf-8') as f:
    json.dump(doc, f, indent=1)
print(f'{len(pieces)} pieces -> {OUT}')
