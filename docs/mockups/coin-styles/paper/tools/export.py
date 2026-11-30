"""raw/x/ (written by ?job=export, 1560x1560) -> export/ : the phone's sprites in the 780x780 frame's coordinates.

  bg.png         the scene without the coin and without its shadow (opaque)
  shadow.png     the lying coin's contact shadow, straight alpha, warm (bg over-painted with it gives the shaded page)
  turn_00..23    the coin alone, 15 deg per frame about the horizontal screen axis through its centre; ONE crop rect
  edge.png       the coin on its edge; meta has its rect and the pivot (where it touches the page)
  glasses.png    cut-paper sunglasses for the DA face of turn_00
  meta.json, check_rest.png, check_glasses.png, turns.png

Alpha by difference matting: the piece alone over flat black and flat white through the same lens and grade,
A = 1 - (W - B) / (W0 - B0); colour premultiplied F = B - (1 - A) B0. Matted at 1560, box-filtered to 780.
"""
import json, os
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RAW, OUT = os.path.join(ROOT, 'raw', 'x'), os.path.join(ROOT, 'export')
os.makedirs(OUT, exist_ok=True)
N = 780


def load(name):
    return np.asarray(Image.open(os.path.join(RAW, name + '.png')).convert('RGB'), dtype=np.float32) / 255.0


def half(a):
    h, w = a.shape[:2]
    return a.reshape(h // 2, 2, w // 2, 2, -1).mean(axis=(1, 3)).squeeze()


def rgba(F, A):
    """premultiplied F + alpha A (780) -> straight RGBA uint8"""
    c = np.where(A[..., None] > 1e-4, F / np.maximum(A[..., None], 1e-4), 0)
    return np.dstack([np.clip(np.rint(c * 255), 0, 255), np.clip(np.rint(A * 255), 0, 255)]).astype(np.uint8)


def bbox(mask, pad=2):
    ys, xs = np.where(mask)
    return [int(max(0, xs.min() - pad)), int(max(0, ys.min() - pad)), int(min(N, xs.max() + 1 + pad)), int(min(N, ys.max() + 1 + pad))]


def dilate(m, n=1):
    for _ in range(n):
        p = np.pad(m, 1)
        m = p[1:-1, 1:-1] | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    return m


B0, W0 = load('B_0'), load('W_0')
span = np.maximum(W0 - B0, 0.05)
print('backdrops: black', B0.reshape(-1, 3).mean(0).round(3), 'white', W0.reshape(-1, 3).mean(0).round(3))


def matte(name):
    B, W = load('B_' + name), load('W_' + name)
    A = np.clip(1.0 - ((W - B) / span).mean(axis=2), 0.0, 1.0)
    A[A < 0.012] = 0.0
    A[A > 0.988] = 1.0
    F = np.clip(B - (1 - A[..., None]) * B0, 0, 1)
    return rgba(half(F), half(A))


def over(dst, src, x, y):
    """straight RGBA uint8 `src` over float RGB `dst` at (x, y)"""
    h, w = src.shape[:2]
    a = src[..., 3:4].astype(np.float32) / 255
    dst[y:y + h, x:x + w] = dst[y:y + h, x:x + w] * (1 - a) + src[..., :3].astype(np.float32) / 255 * a


meta0 = json.load(open(os.path.join(RAW, 'meta.json')))
# ---- turn frames: one union rect -----------------------------------------------------------------------------------
turns = [matte(f't{k:02d}') for k in range(24)]
x0, y0, x1, y1 = bbox(np.any([t[..., 3] > 0 for t in turns], axis=0))
assert x1 - x0 <= 600 and y1 - y0 <= 600, (x1 - x0, y1 - y0)
for k, t in enumerate(turns):
    Image.fromarray(t[y0:y1, x0:x1], 'RGBA').save(os.path.join(OUT, f'turn_{k:02d}.png'), optimize=True)
meta = {'frame': N, 'turn': {'x': x0, 'y': y0, 'w': x1 - x0, 'h': y1 - y0}}
touch = [k for k, t in enumerate(turns) if t[..., 3][:, [0, -1]].max() or t[..., 3][[0, -1], :].max()]
print('turn rect', meta['turn'], 'frames touching the 780 frame edge:', touch)

# ---- background and the contact shadow -----------------------------------------------------------------------------
G0, S, C = half(load('G0')), half(load('S')), half(load('C'))
Image.fromarray(np.clip(np.rint(G0 * 255), 0, 255).astype(np.uint8), 'RGB').save(os.path.join(OUT, 'bg.png'), optimize=True)
A0 = turns[0][..., 3] > 0
E = np.where(dilate(A0, 2)[..., None], S, np.minimum(S, C))     # beside the coin the direct render also has its contact shade
d = np.clip(G0 - E, 0, 1)
a = np.clip(1.35 * (d / np.maximum(G0, 0.03)).max(axis=2), 0, 1)
a[d.max(axis=2) < 1.5 / 255] = 0
yy, xx = np.mgrid[0:N, 0:N]
a[((xx - meta0['rest'][0]) / 300.0) ** 2 + ((yy - meta0['rest'][1]) / 270.0) ** 2 > 1] = 0     # the coin's own shade only: nothing far from it
col = np.where(a[..., None] > 0, G0 - d / np.maximum(a[..., None], 1e-4), 0)
# one flat warm colour (the median of the fully shaded page) and the alpha that fits each pixel best, so the sprite
# carries no print of the mat and can be moved, scaled and faded
core = a > 0.9
flatc = np.median(col[core], axis=0) * 0.9
gdiff = G0 - flatc
a = np.where(a > 0, np.clip((d * gdiff).sum(axis=2) / np.maximum((gdiff * gdiff).sum(axis=2), 1e-4), 0, 1), 0)
col = np.broadcast_to(flatc, G0.shape)
print('shadow colour', np.rint(flatc * 255))
sx0, sy0, sx1, sy1 = bbox(a > 3 / 255)
sh = np.dstack([np.clip(np.rint(col * 255), 0, 255), np.rint(a * 255)]).astype(np.uint8)[sy0:sy1, sx0:sx1]
Image.fromarray(sh, 'RGBA').save(os.path.join(OUT, 'shadow.png'), optimize=True)
meta['shadow'] = {'x': sx0, 'y': sy0, 'w': sx1 - sx0, 'h': sy1 - sy0}

# ---- edge pose, glasses --------------------------------------------------------------------------------------------
e = matte('edge'); ex0, ey0, ex1, ey1 = bbox(e[..., 3] > 0)
Image.fromarray(e[ey0:ey1, ex0:ex1], 'RGBA').save(os.path.join(OUT, 'edge.png'), optimize=True)
meta['edge'] = {'x': ex0, 'y': ey0, 'w': ex1 - ex0, 'h': ey1 - ey0, 'px': meta0['edgePivot'][0], 'py': meta0['edgePivot'][1]}
gl = matte('glasses'); gx0, gy0, gx1, gy1 = bbox(gl[..., 3] > 0)
Image.fromarray(gl[gy0:gy1, gx0:gx1], 'RGBA').save(os.path.join(OUT, 'glasses.png'), optimize=True)
meta['glasses'] = {'x': gx0, 'y': gy0, 'w': gx1 - gx0, 'h': gy1 - gy0}
meta['rest'] = {'cx': meta0['rest'][0], 'cy': meta0['rest'][1]}
json.dump(meta, open(os.path.join(OUT, 'meta.json'), 'w'), indent=1)
print(json.dumps(meta))

# ---- checks --------------------------------------------------------------------------------------------------------
comp = np.asarray(Image.open(os.path.join(OUT, 'bg.png')).convert('RGB'), dtype=np.float32) / 255
over(comp, np.asarray(Image.open(os.path.join(OUT, 'shadow.png'))), sx0, sy0)
over(comp, np.asarray(Image.open(os.path.join(OUT, 'turn_00.png'))), x0, y0)
diff = np.abs(comp - C)
print('check_rest: mean |diff| %.4f, max %.3f, pixels over 8/255: %.3f %%, over 24/255: %.3f %%' % (diff.mean(), diff.max(), 100 * (diff.max(axis=2) > 8 / 255).mean(), 100 * (diff.max(axis=2) > 24 / 255).mean()))
u8 = lambda a: np.clip(np.rint(a * 255), 0, 255).astype(np.uint8)
row = np.full((N, 3 * N + 40, 3), 17, np.uint8)
row[:, :N] = u8(comp); row[:, N + 20:2 * N + 20] = u8(C); row[:, 2 * N + 40:] = u8(np.clip(diff * 6, 0, 1))
Image.fromarray(row, 'RGB').save(os.path.join(OUT, 'check_rest.png'))      # composed | direct | 6x difference
g2 = comp.copy(); over(g2, gl[gy0:gy1, gx0:gx1], gx0, gy0)
Image.fromarray(u8(g2), 'RGB').save(os.path.join(OUT, 'check_glasses.png'))
w, h = x1 - x0, y1 - y0
sheet = np.full((4 * h + 5 * 8, 6 * w + 7 * 8, 3), 128, np.float32) / 255
for k, t in enumerate(turns):
    over(sheet, t[y0:y1, x0:x1], 8 + (k % 6) * (w + 8), 8 + (k // 6) * (h + 8))
Image.fromarray(u8(sheet), 'RGB').save(os.path.join(OUT, 'turns.png'))
ed = np.full((N, N, 3), 128, np.float32) / 255; over(ed, e[ey0:ey1, ex0:ex1], ex0, ey0)
ed = u8(ed); px, py = int(round(meta['edge']['px'])), int(round(meta['edge']['py'])); ed[py - 2:py + 3, px - 12:px + 13] = (255, 0, 255); ed[py - 12:py + 13, px - 2:px + 3] = (255, 0, 255)
Image.fromarray(ed, 'RGB').save(os.path.join(ROOT, 'raw', 'check_edge.png'))
